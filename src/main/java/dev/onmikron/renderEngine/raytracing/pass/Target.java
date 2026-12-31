package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL45C;

/** Pictures of one size that a {@link Pass} draws into together. */
public final class Target {
    public final int width;
    public final int height;
    public final int framebuffer;
    final int[] textures;

    public Target(int width, int height, int... formats) {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.framebuffer = GL45C.glCreateFramebuffers();
        this.textures = new int[formats.length];
        int[] outputs = new int[formats.length];
        for (int i = 0; i < formats.length; i++) {
            this.textures[i] = picture(this.width, this.height, formats[i], formats[i] == GL30C.GL_R32F ? GL11C.GL_NEAREST : GL11C.GL_LINEAR);
            outputs[i] = GL30C.GL_COLOR_ATTACHMENT0 + i;
            GL45C.glNamedFramebufferTexture(this.framebuffer, outputs[i], this.textures[i], 0);
        }
        GL45C.glNamedFramebufferDrawBuffers(this.framebuffer, outputs);
    }

    public static int picture(int width, int height, int format, int filter) {
        int texture = GL45C.glCreateTextures(GL11C.GL_TEXTURE_2D);
        GL45C.glTextureStorage2D(texture, 1, format, width, height);
        GL45C.glTextureParameteri(texture, GL11C.GL_TEXTURE_MIN_FILTER, filter);
        GL45C.glTextureParameteri(texture, GL11C.GL_TEXTURE_MAG_FILTER, filter);
        GL45C.glTextureParameteri(texture, GL11C.GL_TEXTURE_WRAP_S, GL12C.GL_CLAMP_TO_EDGE);
        GL45C.glTextureParameteri(texture, GL11C.GL_TEXTURE_WRAP_T, GL12C.GL_CLAMP_TO_EDGE);
        return texture;
    }

    public int texture() {
        return this.textures[0];
    }

    public void delete() {
        GL30C.glDeleteFramebuffers(this.framebuffer);
        GL11C.glDeleteTextures(this.textures);
    }
}
