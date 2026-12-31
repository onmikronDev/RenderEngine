package dev.onmikron.renderEngine.scene.light;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import dev.onmikron.renderEngine.post.Blur;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.scene.shape.Batch;
import dev.onmikron.renderEngine.scene.shape.Material;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.Map;

/**
 * The light around shapes with {@link dev.onmikron.renderEngine.scene.shape.Shape#glow Shape#glow}. They are drawn once more on a picture of their own, and that one goes over the
 * world blurred. All of the same size share it, so it costs the same for one shape and for a thousand.
 */
public final class Halo {
    private static final int BLURRED_UNIT = 0;
    private static ShaderProgram shader;

    private final Picture shapes = Picture.color(false);
    private final Picture depth = Picture.depth();
    private final Blur blur = new Blur();

    /** With the matrices of the world, after everything else. @param shapes by how far their light reaches */
    public void draw(Map<Float, List<Batch>> shapes) {
        float strength = RenderStyle.light();
        if (shapes.isEmpty() || strength <= 0.0F || !isPossible()) {
            return;
        }
        Place place = RenderEngine.getPlace();
        int[] view = place.view();
        try (GlState state = GlState.save()) {
            this.shapes.fit(view[2], view[3]);
            this.depth.fit(view[2], view[3]);
            this.depth.copy(view[0], view[1]);
            shapes.forEach((size, batches) -> draw(size, batches, strength, place));
        } finally {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, place.framebuffer());
            GlStateManager.viewport(view[0], view[1], view[2], view[3]);
        }
    }

    private void draw(float size, List<Batch> batches, float strength, Place place) {
        int[] view = place.view();
        // The menu draws within a part of the screen, which the pictures are not.
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        this.shapes.target();
        this.shapes.useDepth(this.depth);
        GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
        for (Batch batch : batches) {
            Batch.setUp();
            batch.draw(Material.PAINT);
        }

        // What is below the water is cut off in a reflection, which only makes sense for the shapes.
        GL11.glDisable(GL11.GL_CLIP_PLANE0);
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.enableTexture2D();
        // Twice, as a wide blur alone would leave stripes next to thin lines.
        this.blur.blur(this.shapes, size / 3.0F);
        Picture soft = this.blur.further(size);

        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, place.framebuffer());
        GlStateManager.viewport(view[0], view[1], view[2], view[3]);
        GlStateManager.enableBlend();
        // Light adds up, but never to more than white. The alpha of the picture stays as it is.
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_COLOR, GL11.GL_ZERO, GL11.GL_ONE);
        soft.bind();
        shader.bind();
        shader.setUniform1i("uSoft", BLURRED_UNIT);
        shader.setUniform1f("uStrength", strength);
        if (place.within()) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
        Picture.fill();
        if (place.clipped()) {
            GL11.glEnable(GL11.GL_CLIP_PLANE0);
        }
    }

    private static boolean isPossible() {
        if (!OpenGlHelper.isFramebufferEnabled() || !Blur.isPossible()) {
            return false;
        }
        if (shader == null) {
            shader = new ShaderProgram("entity/chams_picture.vsh", "scene/halo.fsh");
        }
        return shader.isValid();
    }
}
