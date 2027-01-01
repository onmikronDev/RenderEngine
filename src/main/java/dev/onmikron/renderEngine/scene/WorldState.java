package dev.onmikron.renderEngine.scene;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/** For those that draw in the world with OpenGL themselves, within {@link Scene#custom}: sees both sides, and what is before it hides it. */
public final class WorldState {
    private WorldState() {
    }

    /** Colors without a picture, blended by their alpha. */
    public static void begin() {
        GL20.glUseProgram(0);
        GlStateManager.enableBlend();
        blendByAlpha();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
        GlStateManager.enableDepth();
    }

    /** For light, which a shader draws. @param target how much of what is behind it stays, as for glBlendFunc */
    public static void beginLight(int target) {
        begin();
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        // The alpha of the picture stays as it is.
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, target, GL11.GL_ZERO, GL11.GL_ONE);
    }

    public static void endLight() {
        blendByAlpha();
        GlStateManager.resetColor();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.enableAlpha();
        end();
    }

    public static void end() {
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GL20.glUseProgram(0);
    }

    private static void blendByAlpha() {
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }
}
