package dev.onmikron.renderEngine.text;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.screen.Batch2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.util.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class FontManager {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/FontManager");
    private static final String PNG_PATH = "/assets/renderengine/fonts/google_sans.png";
    private static final String JSON_PATH = "/assets/renderengine/fonts/google_sans.json";
    private static final float VANILLA_BASE_SIZE = 9.0F;

    private static boolean initialized;
    private static MsdfFont msdfFont;
    private static ShaderProgram msdfShader;
    private static ShaderProgram worldShader;

    private FontManager() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        msdfFont = MsdfFont.load(PNG_PATH, JSON_PATH);
        if (msdfFont != null) {
            msdfShader = new ShaderProgram("screen/ui.vsh", "screen/ui.fsh");
            if (!msdfShader.isValid()) {
                LOGGER.warn("MSDF shader failed to compile; falling back to vanilla FontRenderer.");
                msdfFont = null;
            } else {
                msdfFont.setUniforms(msdfShader);
            }
        } else {
            LOGGER.warn("MSDF font assets not found at {} / {}; falling back to vanilla FontRenderer.", PNG_PATH, JSON_PATH);
        }
    }

    public static boolean isUsingMsdf() {
        init();
        return msdfFont != null;
    }

    /** The atlas font for text in the world, or null when it could not be loaded. */
    public static MsdfFont getWorldFont() {
        return isUsingMsdf() && getWorldShader().isValid() ? msdfFont : null;
    }

    public static ShaderProgram getWorldShader() {
        if (worldShader == null) {
            worldShader = new ShaderProgram("text/msdf_world.vsh", "text/msdf_world.fsh");
        }
        return worldShader;
    }

    public static void drawString(String text, float x, float y, float size, int color) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (isUsingMsdf()) {
            msdfFont.add(RenderEngine.host().text(text), x, y, size, color);
            drawUnlessBatched();
        } else {
            drawVanilla(text, x, y, size, color, false);
        }
    }

    public static void drawStringWithShadow(String text, float x, float y, float size, int color) {
        drawStringWithShadow(text, x, y, size, at -> color);
    }

    /** Each letter in its own color; the vanilla font has the first one's throughout. */
    public static void drawStringWithShadow(String text, float x, float y, float size, TextColor colors) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (isUsingMsdf()) {
            text = RenderEngine.host().text(text);
            float offset = Math.max(0.5F, size * 0.075F);
            msdfFont.add(text, x + offset, y + offset, size, at -> shadow(colors.at(at - offset)));
            msdfFont.add(text, x, y, size, colors);
            drawUnlessBatched();
        } else {
            drawVanilla(text, x, y, size, colors.at(x), true);
        }
    }

    /** A quarter of the text's brightness at the same alpha. */
    private static int shadow(int color) {
        return (color & 0xFF000000) | ((color >> 2) & 0x003F3F3F);
    }

    private static void drawUnlessBatched() {
        if (!Batch2D.isActive()) {
            Batch2D.draw();
        }
    }

    /** For {@link Batch2D}: its shader and the atlas. */
    public static void bindForBatch(int backdropUnit) {
        msdfFont.bind(msdfShader);
        msdfShader.setUniform1i("uBackdrop", backdropUnit);
    }

    public static void drawCenteredString(String text, float x, float y, float size, int color) {
        float w = getStringWidth(text, size);
        drawString(text, x - w / 2.0F, y, size, color);
    }

    public static float getStringWidth(String text, float size) {
        if (text == null || text.isEmpty()) {
            return 0.0F;
        }
        if (isUsingMsdf()) {
            return msdfFont.getStringWidth(RenderEngine.host().text(text), size);
        }
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        if (fr == null) {
            return 0.0F;
        }
        return fr.getStringWidth(text) * (size / VANILLA_BASE_SIZE);
    }

    /** From the top of a text to the line its letters stand on. */
    public static float getAscent(float size) {
        return isUsingMsdf() ? msdfFont.getAscent(size) : size * 0.875F;
    }

    public static float getHeight(float size) {
        return isUsingMsdf() ? msdfFont.getHeight(size) : size;
    }

    public static String truncate(String text, float maxWidth, float size, String ellipsis) {
        // Or half of a name could be left.
        text = RenderEngine.host().text(text);
        if (text == null || text.isEmpty() || getStringWidth(text, size) <= maxWidth) {
            return text == null ? "" : text;
        }
        String suffix = ellipsis != null ? ellipsis : "...";
        float suffixW = getStringWidth(suffix, size);
        if (suffixW >= maxWidth) {
            return suffix;
        }
        int fits = 0;
        int tooLong = text.length();
        while (tooLong - fits > 1) {
            int middle = (fits + tooLong) >>> 1;
            if (getStringWidth(text.substring(0, middle), size) + suffixW <= maxWidth) {
                fits = middle;
            } else {
                tooLong = middle;
            }
        }
        return text.substring(0, fits) + suffix;
    }

    private static void drawVanilla(String text, float x, float y, float size, int color, boolean shadow) {
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        color = Batch2D.faded(color);
        // The game takes a color that is all but invisible for one without alpha.
        if (fr == null || Batch2D.faded(0xFF000000) != 0xFF000000 && color >>> 24 < 4) {
            return;
        }
        float scale = size / VANILLA_BASE_SIZE;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        fr.drawString(text, 0.0F, 0.0F, color, shadow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
    }
}
