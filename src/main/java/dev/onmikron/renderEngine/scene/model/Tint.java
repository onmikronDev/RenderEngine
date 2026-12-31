package dev.onmikron.renderEngine.scene.model;

import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.TextureUtil;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * Colors what the game draws itself, or makes it see-through. Models of the game bring a color for each corner, so one that is set
 * before has no effect: here a texture unit that nothing else uses multiplies what comes out of the others.
 */
public final class Tint {
    public static final int NONE = 0xFFFFFFFF;
    private static final int UNIT = GL13.GL_TEXTURE2;

    private Tint() {
    }

    public static int of(int argb, float opacity) {
        return Math.round((argb >>> 24) * Numbers.clamp(opacity, 0.0F, 1.0F)) << 24 | argb & 0xFFFFFF;
    }

    /** A flat thing, which has nothing behind itself. */
    public static void flat(int argb, Runnable drawing) {
        if (argb == NONE) {
            drawing.run();
            return;
        }
        if (argb >>> 24 == 0) {
            return;
        }
        begin(argb);
        try {
            drawing.run();
        } finally {
            end();
        }
    }

    /** A body. If it is see-through, only its nearest sides are seen, not those behind them. */
    public static void body(int argb, Runnable drawing) {
        flat(argb, () -> {
            if (argb >>> 24 < 0xFF) {
                // Items leave the matrix changed.
                GlStateManager.pushMatrix();
                GlStateManager.colorMask(false, false, false, false);
                try {
                    drawing.run();
                } finally {
                    GlStateManager.colorMask(true, true, true, true);
                    GlStateManager.popMatrix();
                }
            }
            drawing.run();
        });
    }

    private static void begin(int argb) {
        GlStateManager.setActiveTexture(UNIT);
        GlStateManager.enableTexture2D();
        // What is on it does not matter, but without one the unit is off.
        GlStateManager.bindTexture(TextureUtil.missingTexture.getGlTextureId());
        set(GL11.GL_TEXTURE_ENV_MODE, GL13.GL_COMBINE);
        set(GL13.GL_COMBINE_RGB, GL11.GL_MODULATE);
        set(GL13.GL_SOURCE0_RGB, GL13.GL_PREVIOUS);
        set(GL13.GL_OPERAND0_RGB, GL11.GL_SRC_COLOR);
        set(GL13.GL_SOURCE1_RGB, GL13.GL_CONSTANT);
        set(GL13.GL_OPERAND1_RGB, GL11.GL_SRC_COLOR);
        set(GL13.GL_COMBINE_ALPHA, GL11.GL_MODULATE);
        set(GL13.GL_SOURCE0_ALPHA, GL13.GL_PREVIOUS);
        set(GL13.GL_OPERAND0_ALPHA, GL11.GL_SRC_ALPHA);
        set(GL13.GL_SOURCE1_ALPHA, GL13.GL_CONSTANT);
        set(GL13.GL_OPERAND1_ALPHA, GL11.GL_SRC_ALPHA);
        GL11.glTexEnv(GL11.GL_TEXTURE_ENV, GL11.GL_TEXTURE_ENV_COLOR, GlArrays.floats((argb >> 16 & 0xFF) / 255.0F,
                (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F));
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void end() {
        GlStateManager.setActiveTexture(UNIT);
        set(GL11.GL_TEXTURE_ENV_MODE, GL11.GL_MODULATE);
        GlStateManager.bindTexture(0);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void set(int what, int value) {
        GL11.glTexEnvi(GL11.GL_TEXTURE_ENV, what, value);
    }
}
