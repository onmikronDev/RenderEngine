package dev.onmikron.renderEngine.text;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.scene.WorldState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.List;

/** Text in a {@link dev.onmikron.renderEngine.scene.Scene Scene}, around its middle. Faces the viewer unless told otherwise. Letters that the client's font lacks are drawn with the game's. */
public final class WorldText extends Drawn<WorldText> {
    /** So that the text is not in the same place as its shadow. */
    private static final float BEHIND = -0.003F;
    /** The game's font in pixels, for a size of 1. */
    private static final float GAME_PIXELS = 10.0F;
    private static final float GAME_MIDDLE = -4.0F;
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);

    private final String text;
    private final float x;
    private final float y;
    private final float z;
    private final float size;
    private WorldPlane facing = WorldProjection.camera();
    private float wide = 1.0F;
    private float high = 1.0F;
    private int color = 0xFFFFFFFF;
    private int shadow;
    private float shadowAway;
    /** Whether it lies in a plane of its own, which may be seen from behind. */
    private boolean turnedAway;
    private boolean lacking;
    private TextFont font;

    public WorldText(String text, float x, float y, float z, float size) {
        this.text = text;
        this.x = x;
        this.y = y;
        this.z = z;
        this.size = size;
    }

    /** How wide it is with a size of 1, or 0 if this computer cannot draw text in the world. */
    public static float width(String text) {
        return width(FontManager.getWorldFont(null), text);
    }

    private static float width(MsdfFont font, String text) {
        return font == null ? 0.0F : (float) text.codePoints().mapToDouble(letter -> width(font, letter)).sum();
    }

    private static float width(MsdfFont font, int letter) {
        return font.hasGlyph(letter) ? font.getAdvance(letter) : Minecraft.getMinecraft().fontRendererObj.getStringWidth(new String(Character.toChars(letter))) / GAME_PIXELS;
    }

    public WorldText color(int argb) {
        this.color = argb;
        return this;
    }

    /** Or that of the {@link dev.onmikron.renderEngine.Host#font Host}. */
    public WorldText font(TextFont font) {
        this.font = font;
        return this;
    }

    /** @param away how far to the right and down, as a part of the size */
    public WorldText shadow(int argb, float away) {
        this.shadow = argb;
        this.shadowAway = away;
        return this;
    }

    /** Lies in a plane that is turned like that one instead of facing the viewer; seen from behind it is mirrored. */
    public WorldText facing(WorldPlane plane) {
        this.facing = plane;
        this.turnedAway = true;
        return this;
    }

    /** In degrees. */
    public WorldText turned(float degrees) {
        this.facing = this.facing.rolled(degrees);
        return this;
    }

    /** 1 and 1 as it is. */
    public WorldText stretched(float wide, float high) {
        this.wide = wide;
        this.high = high;
        return this;
    }

    /** All of them in order. */
    public static void draw(List<WorldText> texts) {
        if (FontManager.getWorldFont(null) == null) {
            return;
        }
        int from = 0;
        for (int i = 0; i < texts.size(); i++) {
            WorldText text = texts.get(i);
            if (!text.isPlain()) {
                drawPlain(texts.subList(from, i));
                from = i + 1;
                float reach = text.size * Math.max(1.0F, width(FontManager.getWorldFont(text.font), text.text) * text.wide) * 0.5F;
                text.draw(text.x, text.y, text.z, reach, () -> drawPlain(ImmutableList.of(text)));
            }
        }
        drawPlain(texts.subList(from, texts.size()));
    }

    /** Those next to each other in the same font together. */
    private static void drawPlain(List<WorldText> texts) {
        int from = 0;
        for (int i = 1; i <= texts.size(); i++) {
            if (i == texts.size() || texts.get(i).font != texts.get(from).font) {
                drawPlain(texts.subList(from, i), FontManager.getWorldFont(texts.get(from).font));
                from = i;
            }
        }
    }

    private static void drawPlain(List<WorldText> texts, MsdfFont font) {
        // Makes the letters that are not there yet, which cannot be done in the middle of drawing.
        texts.forEach(text -> width(font, text.text));
        font.beginWorld(FontManager.getWorldShader());
        texts.forEach(text -> text.draw(font));
        font.endWorld();
        texts.forEach(text -> text.drawLacking(font));
    }

    private void draw(MsdfFont font) {
        WorldPlane plane = this.facing.at(this.x, this.y, this.z);
        // The whole shadow first, or it would cover the letter before it.
        if (this.shadow >>> 24 != 0) {
            float side = this.turnedAway && isSeenFromBehind(plane) ? -1.0F : 1.0F;
            draw(font, plane, this.shadowAway * side, -this.shadowAway, BEHIND * side, this.shadow);
        }
        draw(font, plane, 0.0F, 0.0F, 0.0F, this.color);
    }

    private static boolean isSeenFromBehind(WorldPlane plane) {
        WorldPlane camera = WorldProjection.camera();
        return plane.normalX() * (plane.x() - camera.x()) + plane.normalY() * (plane.y() - camera.y()) + plane.normalZ() * (plane.z() - camera.z()) > 0.0F;
    }

    private void draw(MsdfFont font, WorldPlane plane, float right, float up, float depth, int argb) {
        float emX = this.size * this.wide;
        float emY = this.size * this.high;
        float pen = -width(font, this.text) * 0.5F;
        for (int letter : this.text.codePoints().toArray()) {
            if (font.hasGlyph(letter)) {
                font.worldGlyph(letter, plane, pen, emX, emY, right * emX, up * emY, depth, argb);
            } else {
                this.lacking = true;
            }
            pen += width(font, letter);
        }
    }

    /** The letters that {@link #draw} left out, after endWorld of the font. */
    private void drawLacking(MsdfFont font) {
        if (!this.lacking) {
            return;
        }
        FontRenderer game = Minecraft.getMinecraft().fontRendererObj;
        GlState.guard(() -> {
            WorldState.begin();
            GlStateManager.enableTexture2D();
            GL11.glMultMatrix(matrix());
            float pen = -width(font, this.text) * 0.5F;
            for (int letter : this.text.codePoints().toArray()) {
                if (!font.hasGlyph(letter)) {
                    game.drawString(new String(Character.toChars(letter)), pen * GAME_PIXELS, GAME_MIDDLE, this.color, false);
                }
                pen += width(font, letter);
            }
            WorldState.end();
        });
    }

    /** From pixels of the game's font, which go down, to its plane. */
    private FloatBuffer matrix() {
        WorldPlane p = this.facing.at(this.x, this.y, this.z);
        float right = this.size * this.wide / GAME_PIXELS;
        float up = this.size * this.high / GAME_PIXELS;
        MATRIX.clear();
        MATRIX.put(new float[]{
                p.rightX() * right, p.rightY() * right, p.rightZ() * right, 0.0F,
                -p.upX() * up, -p.upY() * up, -p.upZ() * up, 0.0F,
                p.normalX() * right, p.normalY() * right, p.normalZ() * right, 0.0F,
                p.x(), p.y(), p.z(), 1.0F
        }).flip();
        return MATRIX;
    }
}
