package dev.onmikron.renderEngine.post;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;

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
        this.width = of.width();
        this.height = of.height();
        this.across.fit(this.width / 2, this.height / 2);
        this.soft.fit(this.width / 2, this.height / 2);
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

    public void delete() {
        this.across.delete();
        this.soft.delete();
    }
}
