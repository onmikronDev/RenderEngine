package dev.onmikron.renderEngine.scene.shape;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/** How a shape mixes with the world behind it. */
public enum Material {
    /** Covers it, as much as the color's alpha says. */
    PAINT(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA),
    /** Makes it brighter, never darker. */
    LIGHT(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE);

    private final int source;
    private final int destination;
    /** For the alpha of the picture, which reflections need and which stays 1 on the screen. */
    private final int sourceAlpha;
    private final int destinationAlpha;

    Material(int source, int destination, int sourceAlpha, int destinationAlpha) {
        this.source = source;
        this.destination = destination;
        this.sourceAlpha = sourceAlpha;
        this.destinationAlpha = destinationAlpha;
    }

    public void apply() {
        GlStateManager.tryBlendFuncSeparate(this.source, this.destination, this.sourceAlpha, this.destinationAlpha);
    }
}
