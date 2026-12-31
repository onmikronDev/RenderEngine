package dev.onmikron.renderEngine.raytracing.pass;

import dev.onmikron.renderEngine.gl.GlArrays;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL45;

/** Pictures of one size that a {@link Pass} draws into together. */
public final class Target {
    public final int width;
    public final int height;
    public final int framebuffer;
    final int[] textures;

    public Target(int width, int height, int... formats) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.framebuffer = GL45.glCreateFramebuffers();
        this.textures = new int[formats.length];
        int[] outputs = new int[formats.length];
        for (int i = 0; i < formats.length; i++) {
            this.textures[i] = picture(this.width, this.height, formats[i], formats[i] == GL30.GL_R32F ? GL11.GL_NEAREST : GL11.GL_LINEAR);
            outputs[i] = GL30.GL_COLOR_ATTACHMENT0 + i;
            GL45.glNamedFramebufferTexture(this.framebuffer, outputs[i], this.textures[i], 0);
        }
        GL45.glNamedFramebufferDrawBuffers(this.framebuffer, GlArrays.ints(outputs));
    }

    public static int picture(int width, int height, int format, int filter) {
        int texture = GL45.glCreateTextures(GL11.GL_TEXTURE_2D);
        GL45.glTextureStorage2D(texture, 1, format, width, height);
        GL45.glTextureParameteri(texture, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL45.glTextureParameteri(texture, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GL45.glTextureParameteri(texture, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL45.glTextureParameteri(texture, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return texture;
    }

    public int texture() {
        return this.textures[0];
    }

    public void delete() {
        GL30.glDeleteFramebuffers(this.framebuffer);
        GlArrays.deleteTextures(this.textures);
    }
}
