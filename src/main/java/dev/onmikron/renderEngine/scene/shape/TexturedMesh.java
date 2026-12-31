package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.scene.Frame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Sides with pictures on them, thousands of them if need be, such as a body in pieces:
 *
 * <pre>scene.textured().texture(skin).color(0xFFFFFFFF).corner(x, y, z, u, v)...</pre>
 *
 * Every four corners make a side, seen from both sides. If some of it is see-through, only what is nearest is seen of it.
 */
public final class TexturedMesh {
    /** Numbers of a corner, as the game lays out POSITION_TEX_COLOR. Setting them one by one is several times slower. */
    private static final int CORNER = 6;
    private static final int COLOR = 5;
    private static final double NEAR_PLANE = 0.05D;
    /** Of a depth buffer with 24 bits. */
    private static final double DEPTH_STEPS = 1 << 24;
    /** The game leaves out what is fainter than a tenth. */
    private static final float FAINT = 0.004F;
    /** Used again by the next ones, as new ones for thousands of sides in each frame cost much. */
    private static final ArrayDeque<int[]> SPARE = new ArrayDeque<>();
    private static final int MOST_SPARE = 32;

    private static final class Part {
        private final ResourceLocation texture;
        private final int from;

        private Part(ResourceLocation texture, int from) {
            this.texture = texture;
            this.from = from;
        }
    }

    private final Frame origin;
    private final List<Part> parts = new ArrayList<>();
    private int[] corners = SPARE.isEmpty() ? new int[1 << 12] : SPARE.pop();
    private int size;
    /** As the game keeps it: alpha, blue, green, red. */
    private int color = -1;
    private boolean seeThrough;
    private int light = -1;
    private float nearer;
    private boolean onlyColor;

    public TexturedMesh(Frame origin) {
        this.origin = origin;
    }

    /** Of the corners from now on. Comes before the first of them. */
    public TexturedMesh texture(ResourceLocation texture) {
        if (this.parts.isEmpty() || !this.parts.get(this.parts.size() - 1).texture.equals(texture)) {
            this.parts.add(new Part(texture, this.size));
        }
        return this;
    }

    /** ARGB of the corners from now on, which the picture is multiplied by. */
    public TexturedMesh color(int argb) {
        this.color = argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >> 16 & 0xFF;
        this.seeThrough |= argb >>> 24 < 0xFF;
        return this;
    }

    /** @param u where in the picture it is, from 0 to 1, also {@code v} */
    public TexturedMesh corner(double x, double y, double z, float u, float v) {
        if (this.size + CORNER > this.corners.length) {
            this.corners = Arrays.copyOf(this.corners, this.corners.length * 2);
        }
        int[] to = this.corners;
        int at = this.size;
        to[at] = Float.floatToRawIntBits((float) (x - this.origin.originX()));
        to[at + 1] = Float.floatToRawIntBits((float) (y - this.origin.originY()));
        to[at + 2] = Float.floatToRawIntBits((float) (z - this.origin.originZ()));
        to[at + 3] = Float.floatToRawIntBits(u);
        to[at + 4] = Float.floatToRawIntBits(v);
        to[at + COLOR] = this.color;
        this.size = at + CORNER;
        return this;
    }

    /** As bright as it is there. @param packed from {@code getBrightnessForRender}, or below 0 for full brightness */
    public TexturedMesh light(int packed) {
        this.light = packed;
        return this;
    }

    /** Is not hidden by what is less than about half a block before it. @param distance from the eye */
    public TexturedMesh nearer(double distance) {
        this.nearer = (float) (-0.5D * NEAR_PLANE / Math.max(1.0D, distance * distance) * DEPTH_STEPS);
        return this;
    }

    /** Shows the color itself where the picture is not see-through, as for something that glows. */
    public TexturedMesh onlyColor() {
        this.onlyColor = true;
        return this;
    }

    /** Once only. */
    public void draw() {
        if (this.size > 0) {
            drawAll();
        }
        if (SPARE.size() < MOST_SPARE) {
            SPARE.push(this.corners);
        }
        this.corners = null;
        this.size = 0;
    }

    private void drawAll() {
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        if (this.light >= 0) {
            Minecraft.getMinecraft().entityRenderer.enableLightmap();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, this.light % 65536, this.light / 65536);
        }
        if (this.nearer != 0.0F) {
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(0.0F, this.nearer);
        }
        if (this.seeThrough && !this.onlyColor) {
            GlStateManager.colorMask(false, false, false, false);
            draw(0xFF000000);
            GlStateManager.colorMask(true, true, true, true);
        }
        if (this.seeThrough || this.onlyColor) {
            GlStateManager.alphaFunc(GL11.GL_GREATER, FAINT);
        }
        if (this.onlyColor) {
            replaceColor();
        }
        draw(0);
        if (this.onlyColor) {
            GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        }
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        if (this.nearer != 0.0F) {
            GlStateManager.doPolygonOffset(0.0F, 0.0F);
            GlStateManager.disablePolygonOffset();
        }
        if (this.light >= 0) {
            Minecraft.getMinecraft().entityRenderer.disableLightmap();
        }
        GlStateManager.disableBlend();
        GlStateManager.enableCull();
        GlStateManager.resetColor();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** @param more bits for all colors */
    private void draw(int more) {
        for (int i = 0; i < this.parts.size(); i++) {
            Part part = this.parts.get(i);
            int to = i + 1 < this.parts.size() ? this.parts.get(i + 1).from : this.size;
            if (to == part.from) {
                continue;
            }
            int[] now = Arrays.copyOfRange(this.corners, part.from, to);
            for (int at = COLOR; more != 0 && at < now.length; at += CORNER) {
                now[at] |= more;
            }
            Minecraft.getMinecraft().getTextureManager().bindTexture(part.texture);
            WorldRenderer out = Tessellator.getInstance().getWorldRenderer();
            out.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
            out.addVertexData(now);
            Tessellator.getInstance().draw();
        }
    }

    private static void replaceColor() {
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_RGB, GL11.GL_REPLACE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_RGB, GL13.GL_PRIMARY_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_COMBINE_ALPHA, GL11.GL_MODULATE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE0_ALPHA, GL11.GL_TEXTURE);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_SOURCE1_ALPHA, GL13.GL_PRIMARY_COLOR);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
    }
}
