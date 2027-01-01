package dev.onmikron.renderEngine.post;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/** Makes a soft copy of a {@link Picture}, of half its size. */
public final class Blur {
    private static ShaderProgram shader;

    private final Picture across = Picture.color(true);
    private final Picture soft = Picture.color(true);

    private int width;
    private int height;

    public static boolean isPossible() {
        if (shader == null) {
            shader = new ShaderProgram("entity/chams_picture.vsh", "scene/glow_blur.fsh");
        }
        return shader.isValid();
    }

    /** With depth and blending off. Leaves its own picture as what is drawn on. @param size how far it reaches, in pixels of the first */
    public Picture blur(Picture of, float size) {
        fit(of);
        return pass(of, size);
    }

    /** Blurs the soft copy itself once more. */
    public Picture further(float size) {
        return pass(this.soft, size);
    }

    private Picture pass(Picture from, float size) {
        shader.bind();
        shader.setUniform1i("uPicture", 0);
        this.across.target();
        from.bind();
        Picture.filter(true);
        shader.setUniform2f("uStep", size / 8.0F / this.width, 0.0F);
        Picture.fill();
        this.soft.target();
        this.across.bind();
        shader.setUniform2f("uStep", 0.0F, size / 8.0F / this.height);
        Picture.fill();
        return this.soft;
    }

    /** Makes it empty, as far as the scissors allow. Only once it was used. */
    public void clear() {
        this.across.target();
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
        this.soft.target();
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
    }

    /** Makes it as large as it has to be for that one. @return whether what is in it now is left to chance */
    public boolean fit(Picture of) {
        this.width = of.width();
        this.height = of.height();
        return this.across.fit(this.width / 2, this.height / 2) | this.soft.fit(this.width / 2, this.height / 2);
    }

    public void delete() {
        this.across.delete();
        this.soft.delete();
    }
}
