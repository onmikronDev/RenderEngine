package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.text.FontManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;
import org.lwjgl.opengl.GL11;

/** Draws what {@link Screen} offers, with OpenGL. Nobody else uses it. */
final class ScreenShapes {
    private static final int ARC_PARTS = 64;
    private static boolean initialized;
    private static ShaderProgram roundedRectShader;
    private static ShaderProgram roundedGradientShader;

    private ScreenShapes() {
    }

    static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        roundedRectShader = new ShaderProgram("scene/quad.vsh", "screen/rounded_rect.fsh");
        roundedGradientShader = new ShaderProgram("scene/quad.vsh", "screen/rounded_gradient.fsh");
    }

    static void drawRect(float x, float y, float w, float h, int color) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        if (FontManager.isUsingMsdf()) {
            Batch2D.rect(x, y, w, h, color);
            drawUnlessBatched();
            return;
        }
        begin2D();
        setColor(Batch2D.faded(color));
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glVertex2f(x, y);
        GL11.glVertex2f(x, y + h);
        GL11.glVertex2f(x + w, y + h);
        GL11.glVertex2f(x + w, y);
        GL11.glEnd();
        end2D();
    }

    /**
     * The bar along the top of a panel: equally thick wherever it is, while a rectangle can come out a pixel thicker.
     *
     * @param inset width of the panel's border, inside of which the given bounds are
     */
    static void drawBar(float x, float y, float w, float h, float inset, int leftColor, int rightColor) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        if (FontManager.isUsingMsdf()) {
            Batch2D.bar(x, y, w, h, inset, leftColor, rightColor);
            drawUnlessBatched();
        } else {
            drawRoundedGradient(x, y, w, h, 0.0F, leftColor, rightColor, rightColor, leftColor);
        }
    }

    static void drawTriangle(float x1, float y1, float x2, float y2, float x3, float y3, int color) {
        begin2D();
        setColor(Batch2D.faded(color));
        GL11.glBegin(GL11.GL_TRIANGLES);
        GL11.glVertex2f(x1, y1);
        GL11.glVertex2f(x2, y2);
        GL11.glVertex2f(x3, y3);
        GL11.glEnd();
        end2D();
    }

    /** A part of a ring. @param from in degrees clockwise from the top, as {@code sweep} */
    static void drawArc(float centerX, float centerY, float radius, float width, float from, float sweep, int color) {
        if (radius <= 0.0F || width <= 0.0F || sweep == 0.0F) {
            return;
        }
        float half = (float) Math.toRadians(Math.min(360.0F, Math.abs(sweep)) * 0.5D);
        float middle = (float) Math.toRadians((from + sweep * 0.5D) % 360.0D);
        if (FontManager.isUsingMsdf()) {
            Batch2D.arc(centerX, centerY, radius, width, middle, half, color);
            drawUnlessBatched();
            return;
        }
        begin2D();
        setColor(Batch2D.faded(color));
        GL11.glBegin(GL11.GL_TRIANGLE_STRIP);
        for (int i = 0; i <= ARC_PARTS; i++) {
            double angle = middle - half + 2.0D * half * i / ARC_PARTS;
            float right = (float) Math.sin(angle);
            float up = (float) Math.cos(angle);
            float inner = Math.max(0.0F, radius - width);
            GL11.glVertex2f(centerX + right * radius, centerY - up * radius);
            GL11.glVertex2f(centerX + right * inner, centerY - up * inner);
        }
        GL11.glEnd();
        end2D();
    }

    private static void drawUnlessBatched() {
        if (!Batch2D.isActive()) {
            Batch2D.flush();
        }
    }

    /** A rectangle turned around its middle. */
    static void drawTurnedRect(float centerX, float centerY, float w, float h, float degrees, int color) {
        if (Batch2D.isActive()) {
            Batch2D.turnedRect(centerX, centerY, w, h, degrees, color);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(centerX, centerY, 0.0F);
        GlStateManager.rotate(degrees, 0.0F, 0.0F, 1.0F);
        drawRect(-w / 2.0F, -h / 2.0F, w, h, color);
        GlStateManager.popMatrix();
    }

    /** An item as in the inventory, 16 pixels wide. */
    static void drawItem(ItemStack stack, float x, float y) {
        drawItem(stack, x, y, 16.0F);
    }

    static void drawItem(ItemStack stack, float x, float y, float size) {
        Batch2D.flush();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        if (size != 16.0F) {
            GlStateManager.scale(size / 16.0F, size / 16.0F, 1.0F);
        }
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableDepth();
        RenderHelper.enableGUIStandardItemLighting();
        Minecraft.getMinecraft().getRenderItem().renderItemAndEffectIntoGUI(stack, 0, 0);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableRescaleNormal();
        // Items leave the color of their light behind.
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }

    /**
     * An arrowhead that points away from a center.
     *
     * @param distance from the center to the back of the arrow
     * @param degrees  clockwise from up
     */
    static void drawArrow(float centerX, float centerY, float distance, float degrees, float size, int scaleFactor,
                                 int color, int outline) {
        double angle = Math.toRadians(degrees);
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        // Tip, right, notch, left: sideways and outwards.
        float[] shape = {0.0F, distance + size, size * 0.6F, distance, 0.0F, distance + size * 0.3F, -size * 0.6F, distance};
        float[] points = new float[shape.length];
        for (int i = 0; i < shape.length; i += 2) {
            points[i] = centerX + shape[i] * cos + shape[i + 1] * sin;
            points[i + 1] = centerY + shape[i] * sin - shape[i + 1] * cos;
        }
        // The inner half ends up below the arrow.
        drawLines(GL11.GL_LINE_LOOP, scaleFactor * 2, outline, points);
        begin2D();
        setColor(Batch2D.faded(color));
        // Starts at the notch, from where all of the shape can be seen.
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        for (int i = 0; i < points.length; i += 2) {
            int from = (i + 4) % points.length;
            GL11.glVertex2f(points[from], points[from + 1]);
        }
        GL11.glEnd();
        end2D();
    }

    /** Smooth lines one GUI pixel wide, in interface units within {@link UiScale}; {@code points} holds x, y pairs read according to {@code mode}. */
    static void drawLines(int mode, int scaleFactor, int color, float... points) {
        begin2D();
        setColor(Batch2D.faded(color));
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(Math.max(1.0F, scaleFactor * UiScale.current()));
        GL11.glBegin(mode);
        for (int i = 0; i + 1 < points.length; i += 2) {
            GL11.glVertex2f(points[i], points[i + 1]);
        }
        GL11.glEnd();
        GL11.glLineWidth(1.0F);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        end2D();
    }

    static void drawRoundedPanel(float x, float y, float w, float h, float radius, int fillColor, float borderWidth, int borderColor) {
        drawRoundedPanel(x, y, w, h, radius, radius, radius, radius, fillColor, borderWidth, borderColor);
    }

    static void drawRoundedPanel(float x, float y, float w, float h,
                                        float rTL, float rTR, float rBR, float rBL,
                                        int fillColor, float borderWidth, int borderColor) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        init();
        if (!roundedRectShader.isValid()) {
            drawRect(x, y, w, h, fillColor);
            return;
        }

        if (FontManager.isUsingMsdf() && rTL == rTR && rTL == rBR && rTL == rBL) {
            Batch2D.panel(x, y, w, h, corner(rTL, w, h), fillColor, Math.max(0.0F, borderWidth),
                    borderColor);
            drawUnlessBatched();
            return;
        }
        begin2D();
        roundedRectShader.bind();
        roundedRectShader.setUniform2f("uSize", w, h);
        roundedRectShader.setUniform4f("uRadii",
                corner(rTL, w, h), corner(rTR, w, h), corner(rBR, w, h), corner(rBL, w, h));
        roundedRectShader.color("uFillColor", Batch2D.faded(fillColor));
        roundedRectShader.color("uBorderColor", Batch2D.faded(borderColor));
        roundedRectShader.setUniform1f("uBorderWidth", Math.max(0.0F, borderWidth));

        drawTexturedQuad(x, y, w, h);
        end2D();
    }

    /**
     * A panel that shows the blurred {@link Backdrop}; only after {@link Backdrop#prepare} said there is one.
     *
     * @param color its alpha is that of the panel with everything in it
     * @param tint  from 0 to 1, how much the color covers of the picture
     */
    static void drawBlurredPanel(float x, float y, float w, float h, float radius, int color, float tint,
                                        float borderWidth, int borderColor) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        Batch2D.blurredPanel(x, y, w, h, corner(radius, w, h), color, tint, borderWidth, borderColor);
        drawUnlessBatched();
    }

    /** The radius, as far as there is room for it. */
    private static float corner(float radius, float w, float h) {
        return Math.min(Math.min(w, h) * 0.5F, Math.max(0.0F, radius));
    }

    static void drawRoundedGradient(float x, float y, float w, float h, float radius,
                                           int topLeft, int topRight, int bottomRight, int bottomLeft) {
        if (w <= 0.0F || h <= 0.0F) {
            return;
        }
        init();
        if (!roundedGradientShader.isValid()) {
            drawRect(x, y, w, h, topLeft);
            return;
        }

        begin2D();
        roundedGradientShader.bind();
        roundedGradientShader.setUniform2f("uSize", w, h);
        roundedGradientShader.setUniform1f("uRadius", corner(radius, w, h));
        roundedGradientShader.color("uColorTL", Batch2D.faded(topLeft));
        roundedGradientShader.color("uColorTR", Batch2D.faded(topRight));
        roundedGradientShader.color("uColorBR", Batch2D.faded(bottomRight));
        roundedGradientShader.color("uColorBL", Batch2D.faded(bottomLeft));

        drawTexturedQuad(x, y, w, h);
        end2D();
    }

    /** A rectangle filled by a shader. {@code uniforms} runs while it is bound. */
    static void drawShaded(ShaderProgram shader, float x, float y, float w, float h, Runnable uniforms) {
        begin2D();
        shader.bind();
        uniforms.run();
        drawTexturedQuad(x, y, w, h);
        end2D();
    }

    static void drawTexturedQuad(float x, float y, float w, float h) {
        GL11.glBegin(GL11.GL_QUADS);
        addPicture(x, y, w, h, 0.0F, 0.0F, 1.0F, 1.0F);
        GL11.glEnd();
    }

    /** Before any number of {@link #drawPicture} calls. */
    static void beginPictures() {
        Batch2D.flush();
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** The part of the bound texture from {@code u0, v0} to {@code u1, v1}, where 1 is all of it. */
    static void drawPicture(float x, float y, float w, float h, float u0, float v0, float u1, float v1, float alpha) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
        GL11.glBegin(GL11.GL_QUADS);
        addPicture(x, y, w, h, u0, v0, u1, v1);
        GL11.glEnd();
    }

    static void endPictures() {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.disableBlend();
    }

    private static void addPicture(float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        GL11.glTexCoord2f(u0, v0);
        GL11.glVertex2f(x, y);
        GL11.glTexCoord2f(u0, v1);
        GL11.glVertex2f(x, y + h);
        GL11.glTexCoord2f(u1, v1);
        GL11.glVertex2f(x + w, y + h);
        GL11.glTexCoord2f(u1, v0);
        GL11.glVertex2f(x + w, y);
    }

    static void begin2D() {
        Batch2D.flush();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.disableDepth();
    }

    static void end2D() {
        ShaderProgram.unbind();
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void setColor(int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255.0F;
        float r = ((argb >>> 16) & 0xFF) / 255.0F;
        float g = ((argb >>> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        GlStateManager.color(r, g, b, a);
    }
}
