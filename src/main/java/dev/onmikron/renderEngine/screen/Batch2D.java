package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.text.MsdfFont;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;

import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * Collects the rectangles, rounded panels and texts drawn between {@link #begin} and {@link #end} and draws them with as
 * few draw calls as possible. {@link dev.onmikron.renderEngine.screen.Screen}, {@link FontManager} and the scissors take part on their own. Code that
 * draws anything else, or changes the matrix, has to call {@link #flush} before it does so and before it changes the
 * matrix back. Client thread only.
 */
public final class Batch2D {
    /**
     * x, y, u, v, color, then the shape and four shorts. For a panel these are width, height, radius, border width and
     * the border color, over the blurred {@link Backdrop} also the tint plus 1 above the border's alpha; for a glyph -1, the baseline, the size of an em, an em in the atlas, and its part of the atlas;
     * for a rectangle 0, and the way to the opposite corner, for a bar also 1 and its inset; for an arc 0, its width, and where its middle and its ends are. ui.vsh needs them to put everything on whole pixels.
     */
    private static final int VERTEX_INTS = 11;
    private static final int VERTEX_BYTES = VERTEX_INTS * 4;
    /** Neither Minecraft nor the shader mod reads these texture coordinates. */
    private static final int SHAPE_UNIT = GL13.GL_TEXTURE2;
    private static final int BORDER_UNIT = GL13.GL_TEXTURE3;
    /** Marks a plain rectangle for ui.fsh; the atlas has no such coordinates. */
    private static final float NO_TEXTURE = -1.0F;
    /** Marks one that is turned, whose corners stay where they are. */
    private static final float TURNED = -2.0F;
    /** The middle of an arc, whose coordinates are all below {@link #TURNED}. */
    private static final float ARC = -8.0F;
    private static final int GLYPH = Float.floatToRawIntBits(-1.0F);

    private static int[] data = new int[VERTEX_INTS * 4 * 256];
    private static int size;
    private static IntBuffer upload = BufferUtils.createIntBuffer(data.length);
    private static int vbo;
    private static boolean active;
    /** Whether something collected shows the {@link Backdrop}. */
    private static boolean blurred;
    /** Of the glyphs collected, which all have to be in the same atlas; null for none yet. */
    private static MsdfFont font;
    private static float opacity = 1.0F;
    /** Something that is drawn before whatever comes next. */
    private static Runnable waiting;

    private Batch2D() {
    }

    /** Without the font and its shader everything is drawn right away instead. */
    public static void begin() {
        active = FontManager.isUsingMsdf();
    }

    public static void end() {
        flush();
        active = false;
    }

    /** Whether drawing is being collected. */
    public static boolean isActive() {
        return active;
    }

    /** Draws that as soon as anything else is, so that until then more can be said about it. */
    public static void waitFor(Runnable drawing) {
        settle();
        waiting = drawing;
    }

    /** Nothing waits any longer. */
    public static void settle() {
        if (waiting != null) {
            Runnable drawing = waiting;
            waiting = null;
            drawing.run();
        }
    }

    /** Draws what was collected so far. */
    public static void flush() {
        settle();
        if (size > 0) {
            GlStateManager.disableDepth();
            draw();
            GlStateManager.enableDepth();
        }
    }

    /** How much is collected, for {@link #rollBack}. */
    public static int mark() {
        settle();
        return size;
    }

    /** Forgets what was collected since then, as something went wrong. What was drawn already stays. */
    public static void rollBack(int mark) {
        waiting = null;
        size = Math.min(size, mark);
    }

    /** Makes everything drawn from now on more see-through, except items; whoever sets it sets it back to 1. */
    public static void setOpacity(float value) {
        settle();
        opacity = value;
    }

    public static float getOpacity() {
        return opacity;
    }

    /** The color with the opacity in effect. */
    public static int faded(int argb) {
        return opacity >= 1.0F ? argb : argb & 0x00FFFFFF | Math.round((argb >>> 24) * opacity) << 24;
    }

    public static void rect(float x, float y, float w, float h, int color) {
        reserve();
        int rgba = rgba(color);
        int right = Float.floatToRawIntBits(w);
        int down = Float.floatToRawIntBits(h);
        int left = Float.floatToRawIntBits(-w);
        int up = Float.floatToRawIntBits(-h);
        vertex(x, y, NO_TEXTURE, NO_TEXTURE, rgba, 0, right, down, 0, 0, 0);
        vertex(x, y + h, NO_TEXTURE, NO_TEXTURE, rgba, 0, right, up, 0, 0, 0);
        vertex(x + w, y + h, NO_TEXTURE, NO_TEXTURE, rgba, 0, left, up, 0, 0, 0);
        vertex(x + w, y, NO_TEXTURE, NO_TEXTURE, rgba, 0, left, down, 0, 0, 0);
    }

    /**
     * A bar along the top of a panel, as thick in pixels wherever it is.
     *
     * @param inset width of the panel's border, which the bar stays inside of; the bounds are those of the bar
     */
    public static void bar(float x, float y, float w, float h, float inset, int leftColor, int rightColor) {
        reserve();
        int leftRgba = rgba(leftColor);
        int rightRgba = rgba(rightColor);
        int right = Float.floatToRawIntBits(w);
        int down = Float.floatToRawIntBits(h);
        int left = Float.floatToRawIntBits(-w);
        int up = Float.floatToRawIntBits(-h);
        int mark = Float.floatToRawIntBits(1.0F + inset);
        vertex(x, y, NO_TEXTURE, NO_TEXTURE, leftRgba, 0, right, down, mark, 0, 0);
        vertex(x, y + h, NO_TEXTURE, NO_TEXTURE, leftRgba, 0, right, up, mark, 0, 0);
        vertex(x + w, y + h, NO_TEXTURE, NO_TEXTURE, rightRgba, 0, left, up, mark, 0, 0);
        vertex(x + w, y, NO_TEXTURE, NO_TEXTURE, rightRgba, 0, left, down, mark, 0, 0);
    }

    public static void panel(float x, float y, float w, float h, float radius, int color, float borderWidth, int borderColor) {
        panel(x, y, w, h, radius, color, borderWidth, faded(borderColor), 0);
    }

    /**
     * A panel over the blurred {@link Backdrop}, which has to be prepared.
     *
     * @param color its alpha is that of the panel with everything in it
     * @param tint  from 0 to 1, how much the color covers of the picture
     */
    public static void blurredPanel(float x, float y, float w, float h, float radius, int color, float tint, float borderWidth,
                             int borderColor) {
        blurred = true;
        panel(x, y, w, h, radius, color, borderWidth, borderColor, 1 + Math.round(Numbers.clamp(tint, 0.0F, 1.0F) * 126.0F));
    }

    private static void panel(float x, float y, float w, float h, float radius, int color, float borderWidth,
                              int borderColor, int tint) {
        reserve();
        float right = x + w;
        float bottom = y + h;
        int rgba = rgba(color);
        int width = Float.floatToRawIntBits(w);
        int height = Float.floatToRawIntBits(h);
        int corner = Float.floatToRawIntBits(radius);
        int border = Float.floatToRawIntBits(borderWidth);
        int borderRedGreen = borderColor >>> 16 & 0xFF | (borderColor >>> 8 & 0xFF) << 16;
        int borderBlueAlpha = borderColor & 0xFF | (borderColor >>> 24 | tint << 8) << 16;
        vertex(x, y, 0.0F, 0.0F, rgba, width, height, corner, border, borderRedGreen, borderBlueAlpha);
        vertex(x, bottom, 0.0F, 1.0F, rgba, width, height, corner, border, borderRedGreen, borderBlueAlpha);
        vertex(right, bottom, 1.0F, 1.0F, rgba, width, height, corner, border, borderRedGreen, borderBlueAlpha);
        vertex(right, y, 1.0F, 0.0F, rgba, width, height, corner, border, borderRedGreen, borderBlueAlpha);
    }

    /** Before its glyphs. Draws what was collected first if there are some of another one. */
    public static void useFont(MsdfFont next) {
        settle();
        if (font != null && font != next) {
            flush();
        }
        font = next;
    }

    /**
     * A part of the font's atlas.
     *
     * @param em      size of the text
     * @param atlasEm the same in the atlas, whose width is 1
     */
    public static void glyph(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int color,
                             float baseline, float em, float atlasEm) {
        reserve();
        int rgba = rgba(color);
        int base = Float.floatToRawIntBits(baseline);
        int size = Float.floatToRawIntBits(em);
        int inAtlas = Float.floatToRawIntBits(atlasEm);
        int from = part(u0) | part(v0) << 16;
        int to = part(u1) | part(v1) << 16;
        vertex(x0, y0, u0, v0, rgba, GLYPH, base, size, inAtlas, from, to);
        vertex(x0, y1, u0, v1, rgba, GLYPH, base, size, inAtlas, from, to);
        vertex(x1, y1, u1, v1, rgba, GLYPH, base, size, inAtlas, from, to);
        vertex(x1, y0, u1, v0, rgba, GLYPH, base, size, inAtlas, from, to);
    }

    /** A texture coordinate as a short. */
    private static int part(float coordinate) {
        return Math.round(coordinate * Short.MAX_VALUE);
    }

    /** A plain rectangle turned around its middle. */
    public static void turnedRect(float centerX, float centerY, float w, float h, float degrees, int color) {
        double angle = Math.toRadians(degrees);
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float dx = w / 2.0F;
        float dy = h / 2.0F;
        reserve();
        int rgba = rgba(color);
        for (int i = 0; i < 4; i++) {
            float cornerX = i < 2 ? -dx : dx;
            float cornerY = i == 0 || i == 3 ? -dy : dy;
            vertex(centerX + cornerX * cos - cornerY * sin, centerY + cornerX * sin + cornerY * cos,
                    TURNED, TURNED, rgba, 0, 0, 0, 0, 0, 0);
        }
    }

    /**
     * A part of a ring with round ends.
     *
     * @param radius to its outer edge
     * @param from   where its middle is, in radians clockwise from the top
     * @param half   from there to an end, or from pi on for all of it
     */
    static void arc(float centerX, float centerY, float radius, float width, float from, float half, int color) {
        reserve();
        int rgba = rgba(color);
        int thick = Float.floatToRawIntBits(width / radius);
        int middle = Float.floatToRawIntBits(from);
        int side = Float.floatToRawIntBits(half);
        // A bit more on each side, for pixels that it only touches.
        float far = 1.0F + Math.min(1.0F, 1.0F / radius);
        for (int i = 0; i < 4; i++) {
            float right = i < 2 ? -far : far;
            float down = i == 0 || i == 3 ? -far : far;
            vertex(centerX + right * radius, centerY + down * radius, ARC + right, ARC + down, rgba, 0, thick, middle, side, 0, 0);
        }
    }

    private static void vertex(float x, float y, float u, float v, int rgba, int width, int height, int radius,
                               int borderWidth, int borderRedGreen, int borderBlueAlpha) {
        int[] out = data;
        int i = size;
        out[i] = Float.floatToRawIntBits(x);
        out[i + 1] = Float.floatToRawIntBits(y);
        out[i + 2] = Float.floatToRawIntBits(u);
        out[i + 3] = Float.floatToRawIntBits(v);
        out[i + 4] = rgba;
        out[i + 5] = width;
        out[i + 6] = height;
        out[i + 7] = radius;
        out[i + 8] = borderWidth;
        out[i + 9] = borderRedGreen;
        out[i + 10] = borderBlueAlpha;
        size = i + VERTEX_INTS;
    }

    /** Makes room for four vertices. */
    private static void reserve() {
        settle();
        if (size + VERTEX_INTS * 4 > data.length) {
            data = Arrays.copyOf(data, data.length * 2);
        }
    }

    /** ARGB to the byte order of glColorPointer, with the opacity in effect. */
    private static int rgba(int argb) {
        argb = faded(argb);
        return argb & 0xFF00FF00 | argb >>> 16 & 0xFF | (argb & 0xFF) << 16;
    }

    /** Draws what was collected, with the depth test as it is. Outside a batch the font calls it for each text. */
    public static void draw() {
        if (size == 0) {
            return;
        }
        if (upload.capacity() < size) {
            upload = BufferUtils.createIntBuffer(data.length);
        }
        upload.clear();
        upload.put(data, 0, size).flip();
        int vertices = size / VERTEX_INTS;
        size = 0;

        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.enableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        boolean backdrop = blurred;
        blurred = false;
        if (backdrop) {
            Backdrop.bind();
        }
        FontManager.bindForBatch(font, Backdrop.UNIT);
        font = null;

        if (vbo == 0) {
            vbo = GL15.glGenBuffers();
        }
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, upload, GL15.GL_STREAM_DRAW);
        GL11.glVertexPointer(2, GL11.GL_FLOAT, VERTEX_BYTES, 0L);
        GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
        texCoords(OpenGlHelper.defaultTexUnit, 2, GL11.GL_FLOAT, 8L);
        GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, VERTEX_BYTES, 16L);
        GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
        texCoords(SHAPE_UNIT, 4, GL11.GL_FLOAT, 20L);
        texCoords(BORDER_UNIT, 4, GL11.GL_SHORT, 36L);

        GL11.glDrawArrays(GL11.GL_QUADS, 0, vertices);

        disableTexCoords(BORDER_UNIT);
        disableTexCoords(SHAPE_UNIT);
        disableTexCoords(OpenGlHelper.defaultTexUnit);
        GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
        GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        // An array leaves the current value undefined.
        GL13.glMultiTexCoord4f(SHAPE_UNIT, 0.0F, 0.0F, 0.0F, 1.0F);
        GL13.glMultiTexCoord4f(BORDER_UNIT, 0.0F, 0.0F, 0.0F, 1.0F);

        ShaderProgram.unbind();
        if (backdrop) {
            Backdrop.unbind();
        }
        GlStateManager.bindTexture(0);
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.disableBlend();
        // The vertices had colors of their own, which GlStateManager does not know about.
        GlStateManager.resetColor();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Leaves the default unit selected. */
    private static void texCoords(int unit, int count, int type, long offset) {
        OpenGlHelper.setClientActiveTexture(unit);
        GL11.glTexCoordPointer(count, type, VERTEX_BYTES, offset);
        GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void disableTexCoords(int unit) {
        OpenGlHelper.setClientActiveTexture(unit);
        GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
        OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
    }
}
