package dev.onmikron.renderEngine.picture;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** A picture to draw on instead of the screen. Works from OpenGL 2 on, unlike those of the raytracing. */
public final class Picture {
    private final int format;
    private final boolean smooth;
    private int texture;
    private int framebuffer;
    private int width;
    private int height;
    /** What {@link #useDepth} has set: attaching it again would make the driver check everything again. */
    private int behind;

    private Picture(int format, boolean smooth) {
        this.format = format;
        this.smooth = smooth;
    }

    /** With transparency. */
    public static Picture color(boolean smooth) {
        return new Picture(GL11.GL_RGBA8, smooth);
    }

    /** Without transparency, but with finer steps between colors. */
    public static Picture fine() {
        return new Picture(GL11.GL_RGB10_A2, true);
    }

    /** With so many steps between colors that something faint can fade until nothing of it is left. */
    public static Picture exact() {
        return new Picture(GL30.GL_RGBA16F, false);
    }

    /** How far away everything is; for {@link #useDepth} and shaders, not to draw on. */
    public static Picture depth() {
        return new Picture(GL14.GL_DEPTH_COMPONENT24, false);
    }

    /** Gives it that size. Changes the texture that is bound if it did not have it. @return whether it is a new one */
    public boolean fit(int width, int height) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        if (this.texture != 0 && this.width == w && this.height == h) {
            return false;
        }
        if (this.texture == 0) {
            this.texture = GL11.glGenTextures();
        }
        this.width = w;
        this.height = h;
        boolean depth = this.format == GL14.GL_DEPTH_COMPONENT24;
        GlStateManager.bindTexture(this.texture);
        filter(this.smooth);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, this.format, w, h, 0, depth ? GL11.GL_DEPTH_COMPONENT : GL11.GL_RGBA,
                depth ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        return true;
    }

    /** Drawing goes there now, all over it. The caller goes back to where it was. */
    public void target() {
        if (this.framebuffer == 0) {
            this.framebuffer = OpenGlHelper.glGenFramebuffers();
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, this.framebuffer);
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, this.texture, 0);
        }
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, this.framebuffer);
        GlStateManager.viewport(0, 0, this.width, this.height);
    }

    /** While it is the {@link #target}: what is behind that depth, of the same size, does not show. Null for none. */
    public void useDepth(Picture depth) {
        int next = depth == null ? 0 : depth.texture;
        if (this.behind != next) {
            this.behind = next;
            OpenGlHelper.glFramebufferTexture2D(OpenGlHelper.GL_FRAMEBUFFER, OpenGlHelper.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, next, 0);
        }
    }

    /** Takes what is on the screen, or whatever is drawn on now, from that corner on. */
    public void copy(int x, int y) {
        bind();
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, x, y, this.width, this.height);
    }

    /** Only a part of it: to that place in it from that place on the screen. */
    public void copy(int toX, int toY, int x, int y, int width, int height) {
        bind();
        GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, toX, toY, x, y, width, height);
    }

    public void bind() {
        GlStateManager.bindTexture(this.texture);
    }

    /** For the texture that is bound. */
    public static void filter(boolean smooth) {
        int filter = smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
    }

    /** Fills what is drawn on with the shader in use, which gets places from -1 to 1. */
    public static void fill() {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(-1.0F, -1.0F);
        GL11.glVertex2f(1.0F, -1.0F);
        GL11.glVertex2f(1.0F, 1.0F);
        GL11.glVertex2f(-1.0F, 1.0F);
        GL11.glEnd();
    }

    /** Only after {@link #target}. */
    public int framebuffer() {
        return this.framebuffer;
    }

    public int width() {
        return this.width;
    }

    public int height() {
        return this.height;
    }

    public void delete() {
        if (this.framebuffer != 0) {
            OpenGlHelper.glDeleteFramebuffers(this.framebuffer);
            this.framebuffer = 0;
            this.behind = 0;
        }
        if (this.texture != 0) {
            GlStateManager.deleteTexture(this.texture);
            this.texture = 0;
        }
    }
}
