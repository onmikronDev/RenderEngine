package dev.onmikron.renderEngine.scene.light;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.scene.WorldState;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;
import org.lwjgl.opengl.GL11;

/** Draws the light of hits: quads whose texture coordinates tell impact.fsh the place, the shape and its age. */
public final class HitLight {
    /** Shapes of impact.fsh. */
    public static final float FLASH = 0.0F;
    public static final float SPARK = 1.0F;
    public static final float WAVE = 2.0F;
    public static final float CUT = 3.0F;
    public static final float PILLAR = 4.0F;
    public static final float STAR = 5.0F;
    public static final float BAND = 6.0F;

    private static ShaderProgram shader;

    private HitLight() {
    }

    /** @return false if it does not work on this computer; then nothing has changed */
    public static boolean begin() {
        if (shader == null) {
            shader = new ShaderProgram("scene/impact.vsh", "scene/impact.fsh");
        }
        if (!shader.isValid()) {
            return false;
        }
        // Light adds up, but never to more than white.
        WorldState.beginLight(GL11.GL_ONE_MINUS_SRC_COLOR);
        shader.bind();
        GL11.glBegin(GL11.GL_QUADS);
        return true;
    }

    public static void end() {
        GL11.glEnd();
        ShaderProgram.unbind();
        WorldState.endLight();
    }

    public static void color(int rgb, float alpha) {
        GL11.glColor4f((rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, Numbers.clamp(alpha, 0.0F, 1.0F) * RenderStyle.light());
    }
}
