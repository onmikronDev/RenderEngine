package dev.onmikron.renderEngine.fog;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/** The fog of the game's own drawing, and what its blocks need to fade into the sky. What it is like, {@link dev.onmikron.renderEngine.fog.FogRenderer} works out. */
public final class FogState {
    /** Of the extension that measures the real distance: GL_FOG_DISTANCE_MODE_NV and GL_EYE_RADIAL_NV. */
    private static final int DISTANCE_MODE = 34138;
    private static final int EYE_RADIAL = 34139;
    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(16);

    private FogState() {
    }

    /** For what is drawn next. */
    public static void begin() {
        GL11.glNormal3f(0.0F, -1.0F, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.enableColorMaterial();
        GlStateManager.enableFog();
        GlStateManager.colorMaterial(GL11.GL_FRONT_AND_BACK, GL11.GL_AMBIENT_AND_DIFFUSE);
    }

    /** @param radial by distance and not by depth, which changes as the head turns; not every card can */
    public static void color(float red, float green, float blue, boolean radial) {
        COLOR.clear();
        COLOR.put(red).put(green).put(blue).put(1.0F).flip();
        GL11.glFog(GL11.GL_FOG_COLOR, COLOR);
        if (radial) {
            GL11.glFogi(DISTANCE_MODE, EYE_RADIAL);
        }
    }

    /** Thicker the further away, as under water. */
    public static void density(float density) {
        GlStateManager.setFog(GL11.GL_EXP);
        GlStateManager.setFogDensity(density);
    }

    /** From nothing to all of it, in blocks. */
    public static void range(float start, float end) {
        GlStateManager.setFog(GL11.GL_LINEAR);
        GlStateManager.setFogStart(start);
        GlStateManager.setFogEnd(end);
    }

    /** What the picture is before anything is drawn. */
    public static void behind(float red, float green, float blue) {
        GlStateManager.clearColor(red, green, blue, 0.0F);
    }

    /** Leaves out what has less alpha than that. */
    public static void cutoff(float alpha) {
        GlStateManager.alphaFunc(GL11.GL_GREATER, alpha);
    }

    /** For blocks that become the sky. */
    public static void beginFading() {
        GlStateManager.enableAlpha();
        cutoff(0.0F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
    }

    /** @param alpha as in {@link #cutoff} @param on whether anything is left out */
    public static void endFading(float alpha, boolean on) {
        GlStateManager.disableBlend();
        cutoff(alpha);
        if (!on) {
            GlStateManager.disableAlpha();
        }
    }
}
