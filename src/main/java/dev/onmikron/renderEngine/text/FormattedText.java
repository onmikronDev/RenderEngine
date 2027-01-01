package dev.onmikron.renderEngine.text;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.screen.Batch2D;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.screen.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * One line of a server's text with its colors and styles. Symbols that the client's font lacks come from
 * Minecraft's; a line in letters the font lacks is all in Minecraft's, as words of two fonts are hard to read.
 */
public final class FormattedText {
    private static final Screen screen = Screen.get();
    private static final char SECTION = '\u00A7';
    private static final int NO_COLOR = -1;
    /** Height of Minecraft's letters with the space below, in its own pixels. */
    private static final float VANILLA_SIZE = 9.0F;
    private static final float BOLD_SHIFT = 0.045F;

    /** Laid out from 0; {@code color} is RGB or {@link #NO_COLOR}. */
    private static final class Run {
        private final String text;
        private final float x;
        private final float width;
        private final int color;
        private final boolean vanilla;
        private final boolean bold;
        private final boolean underlined;
        private final boolean struck;

        private Run(String text, float x, float width, int color, boolean vanilla, boolean bold, boolean underlined, boolean struck) {
            this.text = text;
            this.x = x;
            this.width = width;
            this.color = color;
            this.vanilla = vanilla;
            this.bold = bold;
            this.underlined = underlined;
            this.struck = struck;
        }
    }

    private final List<Run> runs = new ArrayList<>();
    private final float size;
    /** Of one of Minecraft's font pixels: a whole number of the screen's, or they would come out uneven. */
    private final float vanillaScale;
    private float width;
    private boolean blank = true;

    public FormattedText(String text, float size) {
        this.size = size;
        float pixels = pixels();
        this.vanillaScale = Math.max(1, Math.round(size / VANILLA_SIZE * pixels)) / pixels;
        parse(RenderEngine.host().text(text));
    }

    /** Cut off with dots where it would be wider than {@code maxWidth}. */
    public static FormattedText fit(String text, float size, float maxWidth) {
        FormattedText whole = new FormattedText(text, size);
        if (whole.width <= maxWidth) {
            return whole;
        }
        int fits = 0;
        int tooLong = text.length();
        while (tooLong - fits > 1) {
            int middle = (fits + tooLong) >>> 1;
            if (new FormattedText(withoutEnd(text.substring(0, middle)) + "...", size).width <= maxWidth) {
                fits = middle;
            } else {
                tooLong = middle;
            }
        }
        return new FormattedText(withoutEnd(text.substring(0, fits)) + "...", size);
    }

    private static String withoutEnd(String text) {
        int end = text.length();
        while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }

    private static float pixels() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor() * UiScale.get();
    }

    private void parse(String text) {
        FontRenderer vanilla = Minecraft.getMinecraft().fontRendererObj;
        boolean foreign = FontManager.isVanilla();
        for (int i = 0; i < text.length() && !foreign; i++) {
            char c = text.charAt(i);
            foreign = !isOwn(c) && Character.isLetter(c) && vanilla.getCharWidth(c) > 0;
        }

        StringBuilder run = new StringBuilder();
        boolean runVanilla = foreign;
        int color = NO_COLOR;
        boolean bold = false;
        boolean underlined = false;
        boolean struck = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == SECTION) {
                if (++i == text.length()) {
                    break;
                }
                add(run, color, runVanilla, bold, underlined, struck);
                char code = Character.toLowerCase(text.charAt(i));
                if (Character.digit(code, 16) >= 0 || code == 'r') {
                    color = code == 'r' ? NO_COLOR : vanilla.getColorCode(code) & 0xFFFFFF;
                    bold = false;
                    underlined = false;
                    struck = false;
                } else if (code == 'l') {
                    bold = true;
                } else if (code == 'n') {
                    underlined = true;
                } else if (code == 'm') {
                    struck = true;
                }
                continue;
            }
            // Servers tell lines apart with characters that show nothing.
            if (!isOwn(c) && vanilla.getCharWidth(c) <= 0) {
                continue;
            }
            boolean other = foreign || !isOwn(c);
            if (other != runVanilla) {
                add(run, color, runVanilla, bold, underlined, struck);
                runVanilla = other;
            }
            run.append(c);
            this.blank &= c == ' ' && !struck && !underlined;
        }
        add(run, color, runVanilla, bold, underlined, struck);
    }

    private static boolean isOwn(char c) {
        return c >= ' ' && c <= '~' || FontManager.has(c);
    }

    private void add(StringBuilder text, int color, boolean vanilla, boolean bold, boolean underlined, boolean struck) {
        if (text.length() == 0) {
            return;
        }
        String string = text.toString();
        text.setLength(0);
        float runWidth;
        if (vanilla) {
            string = bold ? SECTION + "l" + string : string;
            runWidth = Minecraft.getMinecraft().fontRendererObj.getStringWidth(string) * this.vanillaScale;
        } else {
            runWidth = FontManager.getStringWidth(string, this.size) + (bold ? this.size * BOLD_SHIFT : 0.0F);
        }
        this.runs.add(new Run(string, this.width, runWidth, color, vanilla, bold, underlined, struck));
        this.width += runWidth;
    }

    public float getWidth() {
        return this.width;
    }

    /** Whether there is nothing to see in it. */
    public boolean isBlank() {
        return this.blank;
    }

    /** The parts in the client's font, and lines. {@code standard} is for text without a color, and has the alpha. */
    public void draw(float x, float y, int standard, boolean shadow) {
        for (Run run : this.runs) {
            int color = color(run, standard);
            float left = x + run.x;
            if (!run.vanilla) {
                // The shadow first, or that of the second copy would be over the first.
                if (shadow) {
                    FontManager.drawStringWithShadow(run.text, left, y, this.size, color);
                } else {
                    FontManager.drawString(run.text, left, y, this.size, color);
                }
                if (run.bold) {
                    FontManager.drawString(run.text, left + this.size * BOLD_SHIFT, y, this.size, color);
                }
            }
            if (run.struck) {
                screen.rect(left, y + this.size * 0.68F, run.width, 0.7F, color);
            }
            if (run.underlined) {
                screen.rect(left, y + this.size * 1.08F, run.width, 0.7F, color);
            }
        }
    }

    /** The parts in Minecraft's font, between {@link #beginVanilla} and {@link #endVanilla}. */
    public void drawVanilla(float x, float y, int standard) {
        FontRenderer vanilla = Minecraft.getMinecraft().fontRendererObj;
        for (Run run : this.runs) {
            if (!run.vanilla) {
                continue;
            }
            float pixels = pixels();
            // Its letters are 7 pixels high and stand on the same line as the others.
            float top = y + this.size * 0.966F - 7.0F * this.vanillaScale;
            GlStateManager.pushMatrix();
            GlStateManager.translate(Math.round((x + run.x) * pixels) / pixels, Math.round(top * pixels) / pixels, 0.0F);
            GlStateManager.scale(this.vanillaScale, this.vanillaScale, 1.0F);
            vanilla.drawString(run.text, 0.0F, 0.0F, color(run, standard), true);
            GlStateManager.popMatrix();
        }
    }

    public static void beginVanilla() {
        Batch2D.flush();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    public static void endVanilla() {
        GlStateManager.disableBlend();
        GlStateManager.enableDepth();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static int color(Run run, int standard) {
        return run.color == NO_COLOR ? standard : standard & 0xFF000000 | run.color;
    }
}
