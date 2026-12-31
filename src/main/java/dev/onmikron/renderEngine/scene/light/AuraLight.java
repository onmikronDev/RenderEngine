package dev.onmikron.renderEngine.scene.light;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.scene.WorldState;
import dev.onmikron.renderEngine.style.RenderStyle;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/** Draws wings, bubbles and rings with aura.fsh. They glow, and unlike {@link HitLight} show before a bright sky too. */
public final class AuraLight {
    /** Shapes of aura.fsh; those below are the wings, in the order of their styles. */
    public static final int BUBBLE = 5;
    public static final int CIRCLE = 6;
    public static final int RING = 7;

    private static final long START = RenderStyle.nanos();
    private static ShaderProgram shader;

    private AuraLight() {
    }

    /** Seconds, from 0 again after a while so that they stay exact. */
    public static float time() {
        return (RenderStyle.nanos() - START) % 1_000_000_000_000L / 1.0E9F;
    }

    /** @return false if it does not work on this computer; then nothing has changed */
    public static boolean begin() {
        if (shader == null) {
            shader = new ShaderProgram("scene/aura.vsh", "scene/aura.fsh");
        }
        if (!shader.isValid()) {
            return false;
        }
        WorldState.beginLight(GL11.GL_ONE_MINUS_SRC_ALPHA);
        shader.bind();
        GL11.glBegin(GL11.GL_QUADS);
        return true;
    }

    public static void end() {
        GL11.glEnd();
        ShaderProgram.unbind();
        WorldState.endLight();
    }

    /** @param seconds for what moves in it */
    public static void colors(int rgb, int second, float alpha, float seconds) {
        HitLight.color(rgb, alpha);
        GL13.glMultiTexCoord4f(GL13.GL_TEXTURE2, (second >> 16 & 0xFF) / 255.0F, (second >> 8 & 0xFF) / 255.0F, (second & 0xFF) / 255.0F, seconds);
    }
}
