package dev.onmikron.renderEngine.world;

import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/** A sky of our own over the game's or the texture pack's, which sun, moon and stars are drawn on. It comes and goes softly. */
public final class OwnSky {
    /** Far enough from the eye and within every render distance that has a sky. */
    private static final double SIZE = 32.0D;
    private static final Smooth STRENGTH = new Smooth(2.5F);
    private static ShaderProgram program;
    private static int kind;

    private OwnSky() {
    }

    /**
     * RenderGlobal#renderSky, after the texture pack's.
     *
     * @param wanted which one, from 1, or 0 for none
     * @param strength how much of the sky below it goes, from 0 to 1
     */
    public static void draw(int wanted, float strength, float partialTicks) {
        // Another kind waits until the last one is gone.
        boolean same = wanted == kind;
        float shown = STRENGTH.to(same && wanted != 0 ? strength : 0.0F);
        if (!same && shown < 0.01F) {
            kind = wanted;
        }
        if (kind == 0 || shown < 0.005F || PackBridge.isOn()) {
            return;
        }
        if (program == null) {
            program = new ShaderProgram("world/sky.vsh", "world/sky.fsh");
        }
        if (!program.isValid()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        try (GlState state = GlState.light()) {
            GlStateManager.disableTexture2D();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            program.bind();
            program.setUniform1i("Kind", kind);
            program.setUniform1f("Strength", shown * (1.0F - 0.8F * mc.theWorld.getRainStrength(partialTicks)));
            program.setUniform1f("Night", 1.0F - Numbers.clamp((float) Math.cos(mc.theWorld.getCelestialAngleRadians(partialTicks)) * 2.0F + 0.5F, 0.0F, 1.0F));
            program.setUniform1f("Seconds", (float) (RenderStyle.nanos() / 1.0E9D % 3600.0D));
            program.color("First", RenderStyle.color());
            program.color("Second", RenderStyle.second());
            cube();
        }
    }

    private static void cube() {
        WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        for (int side = -1; side <= 1; side += 2) {
            for (int axis = 0; axis < 3; axis++) {
                for (int corner = 0; corner < 4; corner++) {
                    double u = corner == 0 || corner == 3 ? -SIZE : SIZE;
                    double v = corner < 2 ? -SIZE : SIZE;
                    double w = side * SIZE;
                    buffer.pos(axis == 0 ? w : u, axis == 1 ? w : axis == 0 ? u : v, axis == 2 ? w : v).endVertex();
                }
            }
        }
        Tessellator.getInstance().draw();
    }
}
