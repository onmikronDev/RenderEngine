package dev.onmikron.renderEngine.text;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.util.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Draws the name tags that are not sneaking. Each text is put into a display list once, so that a tag costs one call
 * instead of laying out its letters twice and sending them three times every frame. Client thread only.
 */
public final class NameTagCache {
    private static final int LIMIT = 1024;
    private static final int FADED = 0x20FFFFFF;
    /** Before the text of a badge, as wide as its picture. */
    private static final String ROOM = "   ";
    private static final float LINE = 10.0F;

    private static FontRenderer font;
    private static int shaders;
    private static final Map<String, Integer> LISTS = new LinkedHashMap<String, Integer>(256, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Integer> eldest) {
            if (size() <= LIMIT) {
                return false;
            }
            GL11.glDeleteLists(eldest.getValue(), 1);
            return true;
        }
    };

    private NameTagCache() {
    }

    /** After the fonts or their widths changed. */
    public static void clear() {
        LISTS.values().forEach(list -> GL11.glDeleteLists(list, 1));
        LISTS.clear();
    }

    /**
     * Expects blending on, lighting and the depth test off and nothing written to the depth buffer. Leaves the depth
     * test on and writing.
     */
    public static void draw(FontRenderer renderer, String text) {
        // Scrambled letters change every frame.
        if (text.contains("\u00A7k") || text.contains("\u00A7K")) {
            emit(renderer, text);
            return;
        }
        if (renderer != font || shaders != PackBridge.version()) {
            clear();
            font = renderer;
            shaders = PackBridge.version();
        }
        // Keyed by what is drawn, so that a changed nickname gets its own.
        String key = RenderEngine.host().text(text);
        key = PackBridge.drawing() + key;
        Integer list = LISTS.get(key);
        if (list == null) {
            list = compile(renderer, text);
            LISTS.put(key, list);
        }
        GlStateManager.enableAlpha();
        GL11.glCallList(list);
        // The list changed these behind GlStateManager.
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GlStateManager.bindTexture(0);
        GlStateManager.resetColor();
    }

    /**
     * One line above a name that was just drawn with {@link #draw}, and as that one leaves things.
     *
     * @param picture null for none, else it is before the text
     */
    public static void badge(FontRenderer renderer, String text, ResourceLocation picture) {
        if (text.isEmpty() && picture == null) {
            return;
        }
        String line = (picture == null ? "" : text.isEmpty() ? "  " : ROOM) + text;
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.translate(0.0F, -LINE, 0.0F);
        draw(renderer, line);
        if (picture != null) {
            float left = -(renderer.getStringWidth(line) / 2);
            GlStateManager.enableTexture2D();
            Minecraft.getMinecraft().getTextureManager().bindTexture(picture);
            WorldRenderer buffer = Tessellator.getInstance().getWorldRenderer();
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            buffer.pos(left, -0.5D, 0.0D).tex(0.0D, 0.0D).endVertex();
            buffer.pos(left, 7.5D, 0.0D).tex(0.0D, 1.0D).endVertex();
            buffer.pos(left + 8.0D, 7.5D, 0.0D).tex(1.0D, 1.0D).endVertex();
            buffer.pos(left + 8.0D, -0.5D, 0.0D).tex(1.0D, 0.0D).endVertex();
            Tessellator.getInstance().draw();
        }
    }

    private static int compile(FontRenderer renderer, String text) {
        // A font page is loaded when first drawn, and inside a list that would be recorded instead of done.
        GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT);
        GL11.glColorMask(false, false, false, false);
        renderer.drawString(text, 0, 0, -1);
        GL11.glPopAttrib();
        int list = GL11.glGenLists(1);
        // GlStateManager leaves out what it thinks is set already, which the list must not rely on.
        GlStateManager.enableAlpha();
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(0);
        GlStateManager.resetColor();
        GL11.glNewList(list, GL11.GL_COMPILE);
        try {
            emit(renderer, text);
        } finally {
            GL11.glEndList();
        }
        // Nothing was executed: bring GL and GlStateManager together again.
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.bindTexture(0);
        GlStateManager.resetColor();
        return list;
    }

    private static void emit(FontRenderer renderer, String text) {
        int width = renderer.getStringWidth(text);
        int half = width / 2;
        Tessellator tessellator = Tessellator.getInstance();
        WorldRenderer buffer = tessellator.getWorldRenderer();
        GlStateManager.disableTexture2D();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        buffer.pos(-half - 1, -1, 0).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        buffer.pos(-half - 1, 8, 0).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        buffer.pos(half + 1, 8, 0).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        buffer.pos(half + 1, -1, 0).color(0.0F, 0.0F, 0.0F, 0.25F).endVertex();
        tessellator.draw();
        GlStateManager.enableTexture2D();
        renderer.drawString(text, -half, 0, FADED);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        renderer.drawString(text, -half, 0, -1);
    }
}
