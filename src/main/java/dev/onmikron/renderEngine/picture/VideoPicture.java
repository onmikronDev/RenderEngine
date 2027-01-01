package dev.onmikron.renderEngine.picture;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.screen.Batch2D;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/** A picture of a video on the graphics card, in the colors it is stored with. Client thread. */
public final class VideoPicture {
    private static final String[] SAMPLERS = {"uLight", "uBlue", "uRed"};
    private static ShaderProgram shader;

    /** Brightness, and the two color planes, which are half as wide and high. */
    private final int[] textures = new int[SAMPLERS.length];
    private int width;
    private int height;

    /**
     * @param planes  each plane, in direct memory
     * @param strides how many bytes each row of a plane takes
     */
    public void upload(int width, int height, ByteBuffer[] planes, int[] strides) {
        boolean fresh = width != this.width || height != this.height;
        if (fresh) {
            delete();
            this.width = width;
            this.height = height;
        }
        int alignment = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        for (int i = 0; i < this.textures.length; i++) {
            int w = i == 0 ? width : (width + 1) / 2;
            int h = i == 0 ? height : (height + 1) / 2;
            if (fresh) {
                this.textures[i] = GL11.glGenTextures();
            }
            GlStateManager.bindTexture(this.textures[i]);
            if (fresh) {
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, w, h, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
            }
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, strides[i]);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, w, h, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, planes[i]);
        }
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, alignment);
        GlStateManager.bindTexture(0);
    }

    /** All planes one after another, without anything between their rows. */
    void upload(int width, int height, ByteBuffer planes) {
        int half = (width + 1) / 2;
        int blue = width * height;
        int red = blue + half * ((height + 1) / 2);
        upload(width, height, new ByteBuffer[]{from(planes, 0), from(planes, blue), from(planes, red)}, new int[]{width, half, half});
    }

    private static ByteBuffer from(ByteBuffer all, int at) {
        ByteBuffer part = all.duplicate();
        part.position(at);
        return part;
    }

    public boolean isEmpty() {
        return this.width == 0;
    }

    /** As large as fits, in the middle. */
    public void draw(float x, float y, float w, float h, float alpha) {
        if (isEmpty() || w <= 0.0F || h <= 0.0F) {
            return;
        }
        if (!isPossible()) {
            return;
        }
        float scale = Math.min(w / this.width, h / this.height);
        float shownW = this.width * scale;
        float shownH = this.height * scale;
        Screen.get().shaded(shader, x + (w - shownW) * 0.5F, y + (h - shownH) * 0.5F, shownW, shownH, () -> {
            bind(true);
            set(alpha * Batch2D.getOpacity());
        });
        bind(false);
    }

    private static boolean isPossible() {
        if (shader == null) {
            shader = new ShaderProgram("scene/quad.vsh", "picture/video.fsh");
        }
        return shader.isValid();
    }

    private static void set(float alpha) {
        for (int i = 0; i < SAMPLERS.length; i++) {
            shader.setUniform1i(SAMPLERS[i], i);
        }
        shader.setUniform1f("uAlpha", alpha);
    }

    /** What is drawn until {@link #end} shows it, with coordinates from 0 to 1. */
    void begin(float alpha) {
        if (isPossible()) {
            bind(true);
            shader.bind();
            set(alpha);
        }
    }

    void end() {
        ShaderProgram.unbind();
        bind(false);
    }

    private void bind(boolean on) {
        for (int i = this.textures.length - 1; i >= 0; i--) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + i);
            GlStateManager.bindTexture(on ? this.textures[i] : 0);
        }
    }

    public void delete() {
        for (int i = 0; i < this.textures.length; i++) {
            if (this.textures[i] != 0) {
                GlStateManager.deleteTexture(this.textures[i]);
                this.textures[i] = 0;
            }
        }
        this.width = 0;
        this.height = 0;
    }
}
