package dev.onmikron.renderEngine.raytracing.world;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.camera.CameraMatrices;
import dev.onmikron.renderEngine.entity.DrawnPosition;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.pass.Pass;
import dev.onmikron.renderEngine.raytracing.pass.Shot;
import dev.onmikron.renderEngine.raytracing.pass.Target;
import dev.onmikron.renderEngine.setting.NumberSetting;
import dev.onmikron.renderEngine.util.Buffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL45C;

import java.nio.ByteBuffer;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;

/**
 * Reflections of entities and of what modules draw in the world. Rays only know blocks, so all of it is drawn a second time, mirrored
 * behind the water, glass or puddle, and shown where that is. That takes one picture for each {@link Surface}: only
 * those that fill most of the screen get it.
 */
public final class Mirror {
    private static final int LOOKS_X = 11;
    private static final int LOOKS_Y = 7;
    private static final double REACH = 64.0D;
    private static final double ENTITY_REACH = 48.0D;
    private static final int MAX_ENTITIES = 40;
    static final int MAX_SURFACES = 4;
    private static final long LOOK_EVERY = 100_000_000L;
    /** Of a puddle, above the ground. */
    private static final double WATER_LEVEL = 0.03D;

    private final int vertices = GL45C.glCreateVertexArrays();
    private final Pass pass = new Pass("random.glsl", "puddle.glsl", "mirror.fsh");
    /** What modules draw. */
    private Target picture;
    /** Entities. */
    private Target models;
    private int depth;
    private long lastLook;
    private final Random random = new Random();
    private World world;
    /** How often each was seen lately. */
    private final Map<Surface, Double> seen = new HashMap<>();
    /** Those that are drawn, and what is where on them. */
    private List<Surface> chosen = ImmutableList.of();
    private final int[] maps = new int[MAX_SURFACES];
    private final int[][] corners = new int[MAX_SURFACES][2];
    private final ByteBuffer map = BufferUtils.createByteBuffer(Surface.ROW * Surface.ROW);

    public Mirror() {
        for (int i = 0; i < MAX_SURFACES; i++) {
            this.maps[i] = Target.picture(Surface.ROW, Surface.ROW, GL30C.GL_R8UI, GL11C.GL_NEAREST);
        }
    }

    /** @param toWorld from the screen to around the viewer. @param pool how much water is on the ground */
    public void look(World world, double[] viewer, float[] eye, float[] toWorld, float pool) {
        long now = System.nanoTime();
        if (now - this.lastLook < LOOK_EVERY) {
            return;
        }
        this.lastLook = now;
        if (this.world != world) {
            this.world = world;
            this.seen.clear();
        }
        // Elsewhere each time, so that small water is found too.
        float shiftX = this.random.nextFloat();
        float shiftY = this.random.nextFloat();
        Map<Surface, Integer> found = new HashMap<>();
        Vec3 from = new Vec3(viewer[0] + eye[0], viewer[1] + eye[1], viewer[2] + eye[2]);
        for (int i = 0; i < LOOKS_X * LOOKS_Y; i++) {
            float x = (i % LOOKS_X + shiftX) / LOOKS_X * 2.0F - 1.0F;
            float y = (i / LOOKS_X + shiftY) / LOOKS_Y * 2.0F - 1.0F;
            double[] point = new double[4];
            for (int row = 0; row < 4; row++) {
                point[row] = toWorld[row] * x + toWorld[4 + row] * y + toWorld[8 + row] * 0.9D + toWorld[12 + row];
            }
            double dx = point[0] / point[3] - eye[0];
            double dy = point[1] / point[3] - eye[1];
            double dz = point[2] / point[3] - eye[2];
            double by = REACH / Math.sqrt(dx * dx + dy * dy + dz * dz);
            MovingObjectPosition hit = world.rayTraceBlocks(from, from.addVector(dx * by, dy * by, dz * by), true, false, false);
            Surface surface = hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK ? null : Surface.of(world, hit, pool);
            if (surface != null && surface.before(from) > 0.0D) {
                found.merge(surface, 1, Integer::sum);
            }
        }
        choose(found);
        readMaps(world, viewer);
    }

    /** One that was missed once is still there, or reflections would flicker. */
    private void choose(Map<Surface, Integer> found) {
        this.seen.replaceAll((surface, count) -> count * 0.85D);
        found.forEach((surface, count) -> this.seen.merge(surface, (double) count, Double::sum));
        this.seen.values().removeIf(count -> count < 0.3D);
        // Glass last, as it is before what is seen through it.
        this.chosen = this.seen.entrySet().stream().sorted(Map.Entry.<Surface, Double>comparingByValue().reversed())
                .limit(MAX_SURFACES).map(Map.Entry::getKey).sorted(Comparator.comparing(Surface::kind).thenComparingDouble(Surface::at)).collect(Collectors.toList());
    }

    private void readMaps(World world, double[] viewer) {
        GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, 0);
        GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_ROWS, 0);
        GL11C.glPixelStorei(GL11C.GL_UNPACK_SKIP_PIXELS, 0);
        GL11C.glPixelStorei(GL11C.GL_UNPACK_ALIGNMENT, 4);
        for (int i = 0; i < this.chosen.size(); i++) {
            Surface surface = this.chosen.get(i);
            int[] corner = this.corners[i];
            corner[0] = (int) Math.floor(viewer[surface.axis() == 0 ? 1 : 0]) - Surface.REACH;
            corner[1] = (int) Math.floor(viewer[surface.axis() == 2 ? 1 : 2]) - Surface.REACH;
            Buffers.write(this.map, surface.read(world, corner[0], corner[1]));
            GL45C.glTextureSubImage2D(this.maps[i], 0, 0, 0, Surface.ROW, Surface.ROW, GL30C.GL_RED_INTEGER, GL11C.GL_UNSIGNED_BYTE, this.map);
        }
    }

    /**
     * For reflect.fsh, which leaves out bodies there: three numbers for each and its axis. Where it is, from the block
     * the viewer is in, and which way it looks.
     */
    public float[] describe(double[] viewer) {
        float[] out = new float[MAX_SURFACES * 4];
        for (int i = 0; i < this.chosen.size(); i++) {
            Surface surface = this.chosen.get(i);
            out[i * 4] = surface.axis();
            out[i * 4 + 1] = (float) (surface.at() - Math.floor(viewer[surface.axis()]));
            out[i * 4 + 2] = surface.side();
        }
        return out;
    }

    public int count() {
        return this.chosen.size();
    }

    /** What stays the same for all of them. @param worldDepth of the screen. @param oldDepth of the picture with the water */
    public static final class View {
        private final Shot now;
        private final Shot shown;
        private final int water;
        private final int worldDepth;
        private final int oldDepth;
        private final float[] planes;
        private final float partialTicks;
        private final float time;
        private final float pool;

        public View(Shot now, Shot shown, int water, int worldDepth, int oldDepth, float[] planes, float partialTicks, float time, float pool) {
            this.now = now;
            this.shown = shown;
            this.water = water;
            this.worldDepth = worldDepth;
            this.oldDepth = oldDepth;
            this.planes = planes;
            this.partialTicks = partialTicks;
            this.time = time;
            this.pool = pool;
        }

        public Shot now() {
            return this.now;
        }

        public Shot shown() {
            return this.shown;
        }

        public int water() {
            return this.water;
        }

        public int worldDepth() {
            return this.worldDepth;
        }

        public int oldDepth() {
            return this.oldDepth;
        }

        public float[] planes() {
            return this.planes;
        }

        public float partialTicks() {
            return this.partialTicks;
        }

        public float time() {
            return this.time;
        }

        public float pool() {
            return this.pool;
        }
    }

    /** While the matrices of the world are set. */
    public void draw(View view) {
        for (int i = 0; i < this.chosen.size(); i++) {
            draw(this.chosen.get(i), i, view);
        }
    }

    private void draw(Surface surface, int slot, View view) {
        Shot now = view.now;
        if (surface.kind() == Surface.Kind.PUDDLE) {
            surface = new Surface(surface.kind(), surface.axis(), surface.side(), surface.at() + WATER_LEVEL);
        }
        Vec3 eye = new Vec3(now.viewer[0] + now.eye[0], now.viewer[1] + now.eye[1], now.viewer[2] + now.eye[2]);
        if (surface.before(eye) <= 0.0D) {
            return;
        }
        List<Entity> entities = Visuals.BODIES.on.get() ? findEntities(now, eye, surface, view.partialTicks) : ImmutableList.of();
        boolean pets = Visuals.BODIES.visuals.get() && RenderEngine.hasSolid();
        if (entities.isEmpty() && !Visuals.BODIES.visuals.get()) {
            return;
        }
        int axis = surface.axis();
        double at = surface.at() - now.viewer[axis];
        Framebuffer screen = Minecraft.getMinecraft().getFramebuffer();
        resize(screen.framebufferTextureWidth, screen.framebufferTextureHeight);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(axis == 0 ? at * 2.0D : 0.0D, axis == 1 ? at * 2.0D : 0.0D, axis == 2 ? at * 2.0D : 0.0D);
            GlStateManager.scale(axis == 0 ? -1.0F : 1.0F, axis == 1 ? -1.0F : 1.0F, axis == 2 ? -1.0F : 1.0F);
            // Not what is behind it. Feet in a puddle are, but without their soles one would look into them.
            double[] plane = {0.0D, 0.0D, 0.0D, -at * surface.side() + (surface.kind() == Surface.Kind.PUDDLE ? 0.2D : 0.0D)};
            plane[axis] = surface.side();
            GL11.glClipPlane(GL11.GL_CLIP_PLANE0, plane);
            GL11C.glEnable(GL11.GL_CLIP_PLANE0);
            CameraMatrices.without(() -> {
                if (!entities.isEmpty() || pets) {
                    clear(this.models);
                    drawEntities(entities, view.partialTicks);
                    if (pets) {
                        RenderEngine.drawSolidReflection(view.partialTicks, this.models.framebuffer);
                    }
                }
                if (Visuals.BODIES.visuals.get()) {
                    clear(this.picture);
                    RenderEngine.drawReflection(view.partialTicks, this.picture.framebuffer);
                }
            });
        } finally {
            GL11C.glDisable(GL11.GL_CLIP_PLANE0);
            GlStateManager.popMatrix();
            screen.bindFramebuffer(true);
        }

        GL30C.glBindVertexArray(this.vertices);
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        if (!entities.isEmpty() || pets) {
            GlStateManager.tryBlendFuncSeparate(GL11C.GL_ONE, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ZERO, GL11C.GL_ONE);
            show(this.models, true, surface, slot, view);
        }
        if (Visuals.BODIES.visuals.get()) {
            GlStateManager.tryBlendFuncSeparate(GL11C.GL_ONE, GL11C.GL_ONE_MINUS_SRC_ALPHA, GL11C.GL_ZERO, GL11C.GL_ONE);
            show(this.picture, false, surface, slot, view);
        }
        // This never runs with a shader pack, so there was nothing before it.
        GL20C.glUseProgram(0);
        GL30C.glBindVertexArray(0);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
    }

    private void show(Target from, boolean solid, Surface surface, int slot, View view) {
        Shot now = view.now;
        float strength = Math.min(1.0F, VisualPart.share(strengthOf(surface.kind()))) * (solid ? 1.0F : VisualPart.share(Visuals.BODIES.strength));
        int[] block = new int[3];
        float[] inBlock = new float[3];
        for (int i = 0; i < 3; i++) {
            block[i] = (int) Math.floor(now.viewer[i]);
            inBlock[i] = (float) (now.viewer[i] - block[i]);
        }
        int[] corner = this.corners[slot];
        view.shown.tellBorder(this.pass.begin()).texture("uMirror", from.texture()).texture("uWater", view.water).texture("uDepth", view.worldDepth)
                .texture("uOldDepth", view.oldDepth).texture("uMap", this.maps[slot]).set("uPlanes", view.planes[0], view.planes[1])
                .matrix("uToWorld", now.toWorld).set("uEye", now.eye).matrix("uOldView", view.shown.view).set("uMoved", now.movedSince(view.shown))
                .set("uAxis", surface.axis()).set("uKind", surface.kind().ordinal())
                .set("uAt", (float) (surface.at() - now.viewer[surface.axis()])).set("uBase", block).set("uInBlock", inBlock)
                .set("uCorner", new int[]{corner[0], corner[1], 0}).set("uPool", view.pool)
                .set("uFalling", Minecraft.getMinecraft().theWorld.getRainStrength(view.partialTicks))
                .set("uPlace", (float) (now.viewer[0] % 1024.0D), (float) (now.viewer[2] % 1024.0D))
                .set("uTime", view.time).set("uStrength", strength).set("uSolid", solid).set("uLevel", (int) Math.floor(surface.at()) & 7).fill();
    }

    private static void clear(Target target) {
        GL45C.glClearNamedFramebufferfv(target.framebuffer, GL11C.GL_COLOR, 0, new float[4]);
        GL45C.glClearNamedFramebufferfv(target.framebuffer, GL11C.GL_DEPTH, 0, new float[]{1.0F});
        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, target.framebuffer);
    }

    /** The nearest ones whose reflection is on the screen, the viewer included. */
    private static List<Entity> findEntities(Shot now, Vec3 eye, Surface surface, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        if (viewer == null) {
            return ImmutableList.of();
        }
        Frustum view = new Frustum();
        view.setPosition(now.viewer[0], now.viewer[1], now.viewer[2]);
        return mc.theWorld.loadedEntityList.stream()
                .filter(entity -> entity.getDistanceSqToEntity(viewer) < ENTITY_REACH * ENTITY_REACH && !RenderEngine.host().hides(entity))
                .sorted(Comparator.comparingDouble(viewer::getDistanceSqToEntity))
                .filter(entity -> {
                    AxisAlignedBB box = DrawnPosition.box(entity, partialTicks).expand(0.3D, 0.3D, 0.3D);
                    Vec3 low = new Vec3(box.minX, box.minY, box.minZ);
                    Vec3 high = new Vec3(box.maxX, box.maxY, box.maxZ);
                    if (Math.max(surface.before(low), surface.before(high)) <= 0.0D) {
                        return false;
                    }
                    Vec3 a = surface.mirror(low);
                    Vec3 b = surface.mirror(high);
                    return view.isBoundingBoxInFrustum(new AxisAlignedBB(a.x, a.y, a.z, b.x, b.y, b.z)) && isLit(mc.theWorld, eye, box, surface);
                }).limit(MAX_ENTITIES).collect(Collectors.toList());
    }

    /** Whether nothing is between the surface and the top or the middle of it. */
    private static boolean isLit(World world, Vec3 eye, AxisAlignedBB box, Surface surface) {
        for (double part : new double[]{0.8D, 0.5D}) {
            Vec3 body = new Vec3((box.minX + box.maxX) / 2.0D, box.minY + (box.maxY - box.minY) * part, (box.minZ + box.maxZ) / 2.0D);
            double far = surface.before(body);
            if (far <= 0.0D) {
                continue;
            }
            // Where the light from there meets the surface on its way to the eye.
            double near = surface.before(eye);
            Vec3 way = surface.mirror(body).subtract(eye);
            double at = near / (near + far) - 0.01D / way.lengthVector();
            Vec3 meets = eye.addVector(way.x * at, way.y * at, way.z * at);
            if (world.rayTraceBlocks(meets, body, false, true, false) == null) {
                return true;
            }
        }
        return false;
    }

    private void drawEntities(List<Entity> entities, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager manager = mc.getRenderManager();
        boolean shadows = manager.isRenderShadow();
        boolean noGui = mc.gameSettings.hideGUI;
        manager.setRenderShadow(false);
        // Without name tags.
        mc.gameSettings.hideGUI = true;
        // What is mirrored also turns the other way.
        GL11C.glFrontFace(GL11C.GL_CW);
        GlStateManager.enableCull();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        RenderHelper.enableStandardItemLighting();
        mc.entityRenderer.enableLightmap();
        try {
            for (Entity entity : entities) {
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                manager.renderEntityStatic(entity, partialTicks, true);
            }
        } finally {
            mc.entityRenderer.disableLightmap();
            RenderHelper.disableStandardItemLighting();
            GL11C.glFrontFace(GL11C.GL_CCW);
            mc.gameSettings.hideGUI = noGui;
            manager.setRenderShadow(shadows);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.enableAlpha();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }
    }

    private void resize(int width, int height) {
        if (this.picture != null && this.picture.width == width && this.picture.height == height) {
            return;
        }
        deletePicture();
        this.picture = new Target(width, height, GL11C.GL_RGBA8);
        this.depth = Target.picture(width, height, GL14C.GL_DEPTH_COMPONENT24, GL11C.GL_NEAREST);
        this.models = new Target(width, height, GL11C.GL_RGBA8);
        GL45C.glNamedFramebufferTexture(this.picture.framebuffer, GL30C.GL_DEPTH_ATTACHMENT, this.depth, 0);
        GL45C.glNamedFramebufferTexture(this.models.framebuffer, GL30C.GL_DEPTH_ATTACHMENT, this.depth, 0);
    }

    private void deletePicture() {
        if (this.picture != null) {
            this.picture.delete();
            this.models.delete();
            GL11C.glDeleteTextures(this.depth);
            this.picture = null;
        }
    }

    public void delete() {
        deletePicture();
        this.pass.delete();
        GL11C.glDeleteTextures(this.maps);
        GL30C.glDeleteVertexArrays(this.vertices);
    }

    private static NumberSetting strengthOf(Surface.Kind kind) {
        switch (kind) {
            case WATER:
                return Visuals.WATER.strength;
            case PUDDLE:
                return Visuals.WEATHER.strength;
            default:
                return Visuals.GLASS.strength;
        }
    }
}
