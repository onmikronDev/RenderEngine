package dev.onmikron.renderEngine.text;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.screen.Batch2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.util.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Draws and measures text on the screen in the font that is in use, see {@link TextFont}. */
public final class FontManager {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/FontManager");
    private static final String PNG_PATH = "/assets/renderengine/fonts/google_sans.png";
    private static final String JSON_PATH = "/assets/renderengine/fonts/google_sans.json";
    private static final float VANILLA_BASE_SIZE = 9.0F;

    private static boolean initialized;
    private static MsdfFont msdfFont;
    private static ShaderProgram msdfShader;
    private static ShaderProgram worldShader;
    /** That of the text being drawn, or null for that of the host. */
    private static TextFont asked;

    /** Something that is measured, or drawn, in a font. */
    interface Measure {
        float get();
    }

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
            }
        } else {
            LOGGER.warn("MSDF font assets not found at {} / {}; falling back to vanilla FontRenderer.", PNG_PATH, JSON_PATH);
        }
    }

    public static boolean isUsingMsdf() {
        init();
        return msdfFont != null;
    }

    /** What is in there has that font; null for that of the host. */
    static float with(TextFont font, Measure measure) {
        TextFont before = asked;
        asked = font;
        try {
            return measure.get();
        } finally {
            asked = before;
        }
    }

    /** What text is drawn with now, for those who keep how wide it is. Null for the game's font. */
    static Object letters() {
        return glyphs();
    }

    /** Null for the game's font. */
    private static MsdfFont glyphs() {
        if (!isUsingMsdf()) {
            return null;
        }
        TextFont font = asked != null ? asked : RenderEngine.host().font();
        return font == TextFont.MINECRAFT ? null : orStandard(font);
    }

    private static MsdfFont orStandard(TextFont font) {
        MsdfFont glyphs = font == null ? null : font.glyphs();
        return glyphs == null ? msdfFont : glyphs;
    }

    /** Whether text in the font of the host is drawn with the game's. */
    static boolean isVanilla() {
        return glyphs() == null;
    }

    /** Whether the font of the host has that letter, other than the game's. */
    static boolean has(char letter) {
        MsdfFont font = glyphs();
        return font != null && font.hasGlyph(letter);
    }

    /** The atlas font for text in the world, or null when it could not be loaded. @param font null for that of the host */
    public static MsdfFont getWorldFont(TextFont font) {
        return isUsingMsdf() && getWorldShader().isValid() ? orStandard(font != null ? font : RenderEngine.host().font()) : null;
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
        MsdfFont font = glyphs();
        if (font != null) {
            font.add(RenderEngine.host().text(text), x, y, size, color);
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
        MsdfFont font = glyphs();
        if (font != null) {
            text = RenderEngine.host().text(text);
            float offset = Math.max(0.5F, size * 0.075F);
            font.add(text, x + offset, y + offset, size, at -> shadow(colors.at(at - offset)));
            font.add(text, x, y, size, colors);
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
    public static void bindForBatch(MsdfFont font, int backdropUnit) {
        (font == null ? msdfFont : font).bind(msdfShader);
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
        MsdfFont font = glyphs();
        if (font != null) {
            return font.getStringWidth(RenderEngine.host().text(text), size);
        }
        FontRenderer fr = Minecraft.getMinecraft().fontRendererObj;
        if (fr == null) {
            return 0.0F;
        }
        return fr.getStringWidth(text) * (size / VANILLA_BASE_SIZE);
    }

    /** From the top of a text to the line its letters stand on. */
    public static float getAscent(float size) {
        MsdfFont font = glyphs();
        return font != null ? font.getAscent(size) : size * 0.875F;
    }

    public static float getHeight(float size) {
        MsdfFont font = glyphs();
        return font != null ? font.getHeight(size) : size;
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
        boolean batched = Batch2D.isActive();
        if (batched) {
            FormattedText.beginVanilla();
            GlStateManager.enableTexture2D();
        }
        float scale = size / VANILLA_BASE_SIZE;
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0.0F);
        GlStateManager.scale(scale, scale, 1.0F);
        fr.drawString(text, 0.0F, 0.0F, color, shadow);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.popMatrix();
        if (batched) {
            FormattedText.endVanilla();
        }
    }
}
