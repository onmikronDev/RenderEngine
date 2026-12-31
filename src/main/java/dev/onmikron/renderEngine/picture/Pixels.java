package dev.onmikron.renderEngine.picture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

/** What is in a picture that the graphics card has, such as a skin: reads and changes it. */
public final class Pixels {
    private final int wide;
    private final int high;
    private final ByteBuffer rgba;

    public Pixels(int wide, int high, ByteBuffer rgba) {
        this.wide = wide;
        this.high = high;
        this.rgba = rgba;
    }

    public int wide() {
        return this.wide;
    }

    public int high() {
        return this.high;
    }

    public ByteBuffer rgba() {
        return this.rgba;
    }

    /** Waits for the card, so not for every picture. */
    public static Pixels of(ResourceLocation picture) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(picture);
        int wide = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
        int high = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
        ByteBuffer rgba = BufferUtils.createByteBuffer(Math.max(1, wide * high * 4));
        if (wide > 0 && high > 0) {
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, rgba);
        }
        return new Pixels(wide, high, rgba);
    }

    /** Puts these colors, as ARGB row by row, there in a texture and makes its smaller copies anew. */
    public static void write(int texture, int x, int y, int wide, int high, int[] argb) {
        IntBuffer pixels = MemoryUtil.memAllocInt(wide * high);
        try {
            pixels.put(argb, 0, wide * high).flip();
            GlStateManager.bindTexture(texture);
            GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, x, y, wide, high, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, pixels);
        } finally {
            MemoryUtil.memFree(pixels);
        }
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
    }

    /**
     * Smooths a texture that is seen from far away, which the game does not do for its own.
     *
     * @param halved how many smaller copies it gets @param sharper below 0 for larger copies than usual
     */
    public static void soften(int texture, int halved, float sharper) {
        GlStateManager.bindTexture(texture);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, halved);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, halved);
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_LOD_BIAS, sharper);
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    /** From 0 to 255. */
    public int alpha(int x, int y) {
        return this.rgba.get((y * this.wide + x) * 4 + 3) & 0xFF;
    }
}
