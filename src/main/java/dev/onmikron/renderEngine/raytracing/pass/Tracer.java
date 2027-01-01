package dev.onmikron.renderEngine.raytracing.pass;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.measure.Costs;
import dev.onmikron.renderEngine.raytracing.world.BlockGrid;
import dev.onmikron.renderEngine.util.Buffers;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL44;
import org.lwjgl.opengl.GL45;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * Follows rays through the blocks around the viewer for shadows and reflections, and draws the clouds. Uses only the
 * graphics context it was made in: that of the game, or one on another card.
 */
public final class Tracer {
    public static final int CLOUDS = 0;
    public static final int SHADOWS = 1;
    public static final int REFLECTIONS = 2;
    public static final int LIGHT = 3;
    /** From shaders of effects. */
    public static final int OWN = 4;
    public static final int FOG = 5;
    public static final int PICTURES = 6;
    /** As in reflect.fsh: how many states of blocks are in a row of {@link #skins}. */
    private static final int SKINS_A_ROW = 146;
    private static final int NOISE = 128;
    /** Full light of the sky, which has the upper four bits, for where there is nothing. */
    private static final ByteBuffer OPEN_SKY = BufferUtils.createByteBuffer(4).put(0, (byte) 0xF0);

    private final int vertices = GL45.glCreateVertexArrays();
    private final int voxels = volume(BlockGrid.SIZE, GL11.GL_RGBA8, GL11.GL_NEAREST);
    final int ids = volume(BlockGrid.SIZE, GL30.GL_R16UI, GL11.GL_NEAREST);
    private final int light = volume(BlockGrid.SIZE, GL30.GL_R8UI, GL11.GL_NEAREST);
    private final int bricks = volume(BlockGrid.SIZE / 4, GL30.GL_R8UI, GL11.GL_NEAREST);
    final int noise = volume(NOISE, GL11.GL_RGBA8, GL11.GL_LINEAR);
    final int skins = Target.picture(SKINS_A_ROW * Shot.SKIN_TEXELS, 65536 / SKINS_A_ROW + 1, GL30.GL_RGBA32F, GL11.GL_NEAREST);
    private final int falls = Target.picture(BlockGrid.SIZE, BlockGrid.SIZE, GL30.GL_RG8UI, GL11.GL_NEAREST);
    int atlas;
    private final Pass widen = new Pass("trace.glsl", "place.glsl", "widen.fsh");
    /** Null without a border. */
    private Target wide;
    private final CloudPass clouds = new CloudPass();
    private final ShadowPass shadows = new ShadowPass();
    private final LightPass lights = new LightPass();
    private final ReflectPass reflections = new ReflectPass();
    private final FogPass fog = new FogPass();
    private final OwnPass own = new OwnPass();
    /** In the order they are drawn: reflections show clouds and shadows. */
    private final List<TracePass> passes = ImmutableList.of(this.clouds, this.shadows, this.lights, this.reflections, this.fog, this.own);
    private final Clock clock;
    /** The one before this. */
    final Shot last = new Shot();
    private boolean hasTargets;
    int frame;
    /** What {@link #run} was given for this one. */
    int depth;
    private int picture;
    private boolean measures;

    /** Measures steps. */
    public interface Clock {
        void begin(String name);

        void end();
    }

    /** @param clock null for none */
    public Tracer(Clock clock) {
        this.clock = clock;
        GL44.glClearTexImage(this.voxels, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL44.glClearTexImage(this.light, 0, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, OPEN_SKY);
        GL44.glClearTexImage(this.bricks, 0, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL44.glClearTexImage(this.falls, 0, GL30.GL_RG_INTEGER, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL44.glClearTexImage(this.skins, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (ByteBuffer) null);
        GL30.glBindVertexArray(this.vertices);
        Pass pass = new Pass("noise.fsh");
        int framebuffer = GL45.glCreateFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer);
        GL11.glViewport(0, 0, NOISE, NOISE);
        for (int layer = 0; layer < NOISE; layer++) {
            GL45.glNamedFramebufferTextureLayer(framebuffer, GL30.GL_COLOR_ATTACHMENT0, this.noise, 0, layer);
            pass.begin().set("uLayer", (layer + 0.5F) / NOISE).fill();
        }
        GL30.glDeleteFramebuffers(framebuffer);
        pass.delete();
    }

    private static int volume(int size, int format, int filter) {
        int texture = GL45.glCreateTextures(GL12.GL_TEXTURE_3D);
        GL45.glTextureStorage3D(texture, 1, format, size, size, size);
        GL45.glTextureParameteri(texture, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL45.glTextureParameteri(texture, GL11.GL_TEXTURE_MAG_FILTER, filter);
        return texture;
    }

    // ---------------------------------------------------------------- blocks

    private void upload(Shot shot) {
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        for (int i = 0; i < shot.emptiedCount; i++) {
            int slot = shot.emptied[i];
            int x = (slot & 15) * 16;
            int y = (slot >> 8) * 16;
            int z = (slot >> 4 & 15) * 16;
            GL44.glClearTexSubImage(this.voxels, 0, x, y, z, 16, 16, 16, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            GL44.glClearTexSubImage(this.light, 0, x, y, z, 16, 16, 16, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, OPEN_SKY);
            GL44.glClearTexSubImage(this.bricks, 0, x / 4, y / 4, z / 4, 4, 4, 4, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
        for (int i = 0; i < shot.filledCount; i++) {
            int slot = shot.filled[i];
            int x = (slot & 15) * 16;
            int y = (slot >> 8) * 16;
            int z = (slot >> 4 & 15) * 16;
            int from = i * Shot.SECTION_BYTES;
            GL45.glTextureSubImage3D(this.voxels, 0, x, y, z, 16, 16, 16, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, Buffers.slice(shot.blocks, from, Shot.COLORS));
            from += Shot.COLORS;
            GL45.glTextureSubImage3D(this.ids, 0, x, y, z, 16, 16, 16, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_SHORT, Buffers.slice(shot.blocks, from, Shot.IDS));
            from += Shot.IDS;
            GL45.glTextureSubImage3D(this.light, 0, x, y, z, 16, 16, 16, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, Buffers.slice(shot.blocks, from, Shot.LIGHT));
            from += Shot.LIGHT;
            GL45.glTextureSubImage3D(this.bricks, 0, x / 4, y / 4, z / 4, 4, 4, 4, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, Buffers.slice(shot.blocks, from, Shot.BRICKS));
        }
        for (Shot.Skin skin : shot.skins) {
            GL45.glTextureSubImage2D(this.skins, 0, skin.id() % SKINS_A_ROW * Shot.SKIN_TEXELS, skin.id() / SKINS_A_ROW, Shot.SKIN_TEXELS, 1,
                    GL11.GL_RGBA, GL11.GL_FLOAT, GlArrays.floats(skin.values()));
        }
        if (!shot.falls.isEmpty()) {
            ByteBuffer values = BufferUtils.createByteBuffer(16 * 16 * 2);
            for (Shot.Falls chunk : shot.falls) {
                Buffers.write(values, chunk.values());
                GL45.glTextureSubImage2D(this.falls, 0, (chunk.chunkX() & 15) * 16, (chunk.chunkZ() & 15) * 16, 16, 16, GL30.GL_RG_INTEGER,
                        GL11.GL_UNSIGNED_BYTE, values);
            }
        }
        if (shot.atlas != null) {
            uploadAtlas(shot.atlas);
        }
    }

    private void uploadAtlas(Shot.Atlas from) {
        GL11.glDeleteTextures(this.atlas);
        this.atlas = GL45.glCreateTextures(GL11.GL_TEXTURE_2D);
        // Smaller than that one block runs into the next.
        GL45.glTextureStorage2D(this.atlas, 5, GL11.GL_RGBA8, from.width(), from.height());
        GL45.glTextureParameteri(this.atlas, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST_MIPMAP_LINEAR);
        GL45.glTextureParameteri(this.atlas, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL45.glTextureSubImage2D(this.atlas, 0, 0, 0, from.width(), from.height(), GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, from.pixels());
        GL45.glGenerateTextureMipmap(this.atlas);
    }

    // ---------------------------------------------------------------- pictures

    private void resize(Shot shot) {
        if (this.hasTargets && this.last.hasSizeOf(shot)) {
            return;
        }
        deleteTargets();
        this.passes.forEach(pass -> pass.resize(shot));
        this.wide = shot.borderX + shot.borderY == 0 ? null : new Target(shot.width, shot.height, GL30.GL_R32F);
        this.hasTargets = true;
    }

    /**
     * @param screen  depth of what is on the screen, in the size of the shot without its border
     * @param picture its colors, in any size
     */
    public void run(Shot shot, int screen, int picture) {
        GL30.glBindVertexArray(this.vertices);
        resize(shot);
        this.frame++;
        this.picture = picture;
        this.depth = screen;
        this.measures = this.clock != null && Costs.isMeasuring();
        measured("Blocks", () -> upload(shot));
        if (this.wide != null) {
            measured("Border", () -> begin(this.widen, shot).texture("uScreenDepth", screen).matrix("uView", shot.view).draw(this.wide));
            this.depth = this.wide.texture();
        }
        for (TracePass pass : this.passes) {
            if (pass.isWanted(shot)) {
                pass.run(this, shot);
            } else {
                pass.skip();
            }
        }
        this.last.copyFrame(shot);
    }

    void measured(String name, Runnable drawing) {
        if (!this.measures) {
            drawing.run();
            return;
        }
        this.clock.begin(name);
        drawing.run();
        this.clock.end();
    }

    /** With what trace.glsl and place.glsl need. */
    Pass begin(Pass pass, Shot shot) {
        int[] block = new int[3];
        float[] inBlock = new float[3];
        for (int i = 0; i < 3; i++) {
            block[i] = (int) Math.floor(shot.viewer[i]);
            inBlock[i] = (float) (shot.viewer[i] - block[i]);
        }
        return shot.tellBorder(pass.begin()).texture("uVoxels", this.voxels).texture("uLight", this.light).texture("uBricks", this.bricks).texture("uDepth", this.depth)
                .matrix("uToWorld", shot.toWorld).set("uEye", shot.eye).set("uBase", block).set("uInBlock", inBlock)
                .set("uFull", shot.fullWidth, shot.fullHeight);
    }

    /** Also with the pictures that a ray needs to tell what something looks like. */
    Pass beginSeeing(Pass pass, Shot shot) {
        return begin(pass, shot).texture("uPicture", this.picture).texture("uFalls", this.falls).texture("uIds", this.ids)
                .texture("uSkins", this.skins).texture("uAtlas", this.atlas).set("uHasAtlas", this.atlas != 0)
                .texture("uShade", this.shadows.texture()).set("uHasShade", shot.shadows != null)
                .texture("uClouds", this.clouds.texture()).set("uHasClouds", shot.clouds != null).matrix("uView", shot.view);
    }

    /** Whether the last picture is of about the same place. */
    boolean isNear(Shot shot, float[] moved) {
        return shot.world == this.last.world && Math.abs(moved[0]) + Math.abs(moved[1]) + Math.abs(moved[2]) < 16.0F;
    }

    /** What the last {@link #run} made, one of {@link #CLOUDS}, {@link #SHADOWS}, {@link #REFLECTIONS}, {@link #LIGHT}, {@link #OWN} and {@link #FOG}. */
    public int texture(int which) {
        switch (which) {
            case CLOUDS:
                return this.clouds.texture();
            case SHADOWS:
                return this.shadows.texture();
            case LIGHT:
                return this.lights.texture();
            case OWN:
                return this.own.texture();
            case FOG:
                return this.fog.texture();
            default:
                return this.reflections.texture();
        }
    }

    private void deleteTargets() {
        if (!this.hasTargets) {
            return;
        }
        this.hasTargets = false;
        this.passes.forEach(TracePass::deleteTargets);
        if (this.wide != null) {
            this.wide.delete();
            this.wide = null;
        }
    }

    public void delete() {
        deleteTargets();
        this.passes.forEach(TracePass::delete);
        this.widen.delete();
        GlArrays.deleteTextures(this.voxels, this.ids, this.light, this.bricks, this.noise, this.skins, this.falls, this.atlas);
        GL30.glDeleteVertexArrays(this.vertices);
    }
}
