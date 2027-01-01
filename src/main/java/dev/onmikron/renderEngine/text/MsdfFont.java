package dev.onmikron.renderEngine.text;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.scene.WorldState;
import dev.onmikron.renderEngine.screen.Batch2D;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

public final class MsdfFont {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/MsdfFont");

    private static final int COMMON = 128;

    private final int textureId;
    private final float unitRangeX;
    private final float unitRangeY;
    /** Size of an em in the atlas, whose width is 1. */
    private final float atlasEm;
    private final float lineHeight;
    private final float ascender;
    private final boolean yOriginBottom;
    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    /** For those that the font lacks. */
    private final Map<Integer, Glyph> instead = new HashMap<>();
    private final Map<Long, Float> kerning = new HashMap<>();
    /** The characters below {@link #COMMON} again, without the cost of a map. */
    private final Glyph[] commonGlyphs = new Glyph[COMMON];
    private final float[] commonKerning = new float[COMMON * COMMON];

    private MsdfFont(int textureId, float unitRangeX, float unitRangeY, float atlasEm, float lineHeight, float ascender, boolean yOriginBottom) {
        this.textureId = textureId;
        this.unitRangeX = unitRangeX;
        this.unitRangeY = unitRangeY;
        this.atlasEm = atlasEm;
        this.lineHeight = lineHeight;
        this.ascender = Math.abs(ascender);
        this.yOriginBottom = yOriginBottom;
    }

    public static MsdfFont load(String pngResource, String jsonResource) {
        try (InputStream pngStream = MsdfFont.class.getResourceAsStream(pngResource);
             InputStream jsonStream = MsdfFont.class.getResourceAsStream(jsonResource)) {
            if (pngStream == null || jsonStream == null) {
                return null;
            }

            BufferedImage image = ImageIO.read(pngStream);
            if (image == null) {
                LOGGER.warn("Failed to decode MSDF atlas image: {}", pngResource);
                return null;
            }

            JsonObject root = new JsonParser().parse(new InputStreamReader(jsonStream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonObject atlas = root.getAsJsonObject("atlas");
            float atlasWidth = atlas.get("width").getAsFloat();
            float atlasHeight = atlas.get("height").getAsFloat();
            float distanceRange = number(atlas, "distanceRange", 4.0F);
            boolean yOriginBottom = !atlas.has("yOrigin") || "bottom".equalsIgnoreCase(atlas.get("yOrigin").getAsString());

            JsonObject metrics = root.getAsJsonObject("metrics");
            MsdfFont font = new MsdfFont(uploadTexture(image), distanceRange / atlasWidth, distanceRange / atlasHeight,
                    atlas.get("size").getAsFloat() / atlasWidth, number(metrics, "lineHeight", 1.2F),
                    number(metrics, "ascender", 0.9F), yOriginBottom);

            if (root.has("glyphs")) {
                for (JsonElement element : root.getAsJsonArray("glyphs")) {
                    JsonObject glyph = element.getAsJsonObject();
                    font.addGlyph(glyph.get("unicode").getAsInt(), readGlyph(glyph, atlasWidth, atlasHeight, yOriginBottom));
                }
            }
            if (root.has("kerning") && root.get("kerning").isJsonArray()) {
                for (JsonElement element : root.getAsJsonArray("kerning")) {
                    JsonObject pair = element.getAsJsonObject();
                    font.addKerning(pair.get("unicode1").getAsInt(), pair.get("unicode2").getAsInt(),
                            pair.get("advance").getAsFloat());
                }
            }
            return font;
        } catch (Exception e) {
            LOGGER.warn("Failed to load MSDF font ({}, {}): {}", pngResource, jsonResource, e.getMessage());
            return null;
        }
    }

    private static float number(JsonObject object, String name, float otherwise) {
        return object.has(name) ? object.get(name).getAsFloat() : otherwise;
    }

    private static Glyph readGlyph(JsonObject json, float atlasWidth, float atlasHeight, boolean yOriginBottom) {
        float advance = number(json, "advance", 0.0F);
        if (!json.has("planeBounds") || !json.has("atlasBounds")) {
            return new Glyph(advance, false, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        JsonObject plane = json.getAsJsonObject("planeBounds");
        JsonObject atlas = json.getAsJsonObject("atlasBounds");
        float top = atlas.get("top").getAsFloat() / atlasHeight;
        float bottom = atlas.get("bottom").getAsFloat() / atlasHeight;
        return new Glyph(advance, true, plane.get("left").getAsFloat(), plane.get("top").getAsFloat(),
                plane.get("right").getAsFloat(), plane.get("bottom").getAsFloat(),
                atlas.get("left").getAsFloat() / atlasWidth, yOriginBottom ? 1.0F - top : top,
                atlas.get("right").getAsFloat() / atlasWidth, yOriginBottom ? 1.0F - bottom : bottom);
    }

    private void addGlyph(int codePoint, Glyph glyph) {
        this.glyphs.put(codePoint, glyph);
        if (codePoint >= 0 && codePoint < COMMON) {
            this.commonGlyphs[codePoint] = glyph;
        }
    }

    private void addKerning(int first, int second, float advance) {
        this.kerning.put(kerningKey(first, second), advance);
        if (first >= 0 && first < COMMON && second >= 0 && second < COMMON) {
            this.commonKerning[first * COMMON + second] = advance;
        }
    }

    private static int uploadTexture(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        int[] pixels = new int[width * height];
        image.getRGB(0, 0, width, height, pixels, 0, width);

        ByteBuffer buffer = BufferUtils.createByteBuffer(width * height * 4);
        for (int argb : pixels) {
            buffer.put((byte) (argb >>> 16)).put((byte) (argb >>> 8)).put((byte) argb).put((byte) (argb >>> 24));
        }
        buffer.flip();

        int texId = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texId);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        return texId;
    }

    /** Prepares {@link #bind}; once per shader. */
    void setUniforms(ShaderProgram shader) {
        shader.bind();
        shader.setUniform1i("uAtlas", 0);
        shader.setUniform2f("uUnitRange", this.unitRangeX, this.unitRangeY);
        ShaderProgram.unbind();
    }

    void bind(ShaderProgram shader) {
        GlStateManager.bindTexture(this.textureId);
        shader.bind();
        Minecraft mc = Minecraft.getMinecraft();
        shader.setUniform2f("uScreen", mc.displayWidth, mc.displayHeight);
    }

    /** Adds the text to {@link Batch2D}, without drawing it yet. */
    void add(String text, float x, float y, float size, int color) {
        add(text, x, y, size, at -> color);
    }

    /** @param colors asked once for each glyph, with the place where it starts */
    void add(String text, float x, float y, float size, TextColor colors) {
        float cursorX = x;
        float baselineY = y + this.ascender * size;
        int prevChar = -1;
        for (int i = 0; i < text.length(); i++) {
            int ch = text.charAt(i);
            if (prevChar != -1) {
                cursorX += kerning(prevChar, ch) * size;
            }
            prevChar = ch;
            Glyph glyph = glyph(ch);
            if (glyph == null) {
                continue;
            }
            if (glyph.drawable) {
                float x0 = cursorX + glyph.planeLeft * size;
                float x1 = cursorX + glyph.planeRight * size;
                float y0 = this.yOriginBottom ? (baselineY - glyph.planeTop * size) : (baselineY + glyph.planeTop * size);
                float y1 = this.yOriginBottom ? (baselineY - glyph.planeBottom * size) : (baselineY + glyph.planeBottom * size);
                Batch2D.glyph(x0, y0, x1, y1, glyph.u0, glyph.vTop, glyph.u1, glyph.vBottom,
                        colors.at(cursorX), baselineY, size, this.atlasEm);
            }
            cursorX += glyph.advance * size;
        }
    }

    /** The glyph, or for one the font lacks the letter without its accent, or else a question mark; null when it has none of them. */
    private Glyph glyph(int ch) {
        Glyph glyph = find(ch);
        return glyph != null ? glyph : this.instead.computeIfAbsent(ch, lacking -> {
            Glyph plain = find(Normalizer.normalize(new String(Character.toChars(lacking)), Normalizer.Form.NFD).codePointAt(0));
            return plain != null ? plain : this.commonGlyphs['?'];
        });
    }

    private Glyph find(int codePoint) {
        return codePoint < COMMON ? this.commonGlyphs[codePoint] : this.glyphs.get(codePoint);
    }

    private float kerning(int first, int second) {
        if (first < COMMON && second < COMMON) {
            return this.commonKerning[first * COMMON + second];
        }
        return this.kerning.getOrDefault(kerningKey(first, second), 0.0F);
    }

    public boolean hasGlyph(int codePoint) {
        return find(codePoint) != null;
    }

    /** Advance in em; 0 for a missing glyph. */
    public float getAdvance(int codePoint) {
        Glyph glyph = find(codePoint);
        return glyph == null ? 0.0F : glyph.advance;
    }

    /** Starts a batch of {@link #worldGlyph} calls in the current 3D view; depth-tested, visible from both sides. */
    public void beginWorld(ShaderProgram shader) {
        WorldState.begin();
        GlStateManager.enableTexture2D();
        GlStateManager.disableAlpha();
        GlStateManager.bindTexture(this.textureId);
        shader.bind();
        shader.setUniform1i("uAtlas", 0);
        shader.setUniform2f("uUnitRange", this.unitRangeX, this.unitRangeY);
        GL11.glBegin(GL11.GL_QUADS);
    }

    /**
     * Adds one glyph lying in {@code plane}, vertically centered on its origin.
     *
     * @param penEm   left edge of the glyph's advance, in em from the origin
     * @param emX     width of one em in blocks
     * @param emY     height of one em in blocks
     * @param offsetX shift along the plane in blocks, as are {@code offsetY} and {@code offsetZ}
     */
    public void worldGlyph(int codePoint, WorldPlane plane, float penEm, float emX, float emY,
                           float offsetX, float offsetY, float offsetZ, int color) {
        Glyph glyph = find(codePoint);
        if (glyph == null || !glyph.drawable) {
            return;
        }
        float sign = this.yOriginBottom ? 1.0F : -1.0F;
        float middle = this.ascender - this.lineHeight * 0.5F;
        float left = (penEm + glyph.planeLeft) * emX + offsetX;
        float right = (penEm + glyph.planeRight) * emX + offsetX;
        float top = (sign * glyph.planeTop - middle) * emY + offsetY;
        float bottom = (sign * glyph.planeBottom - middle) * emY + offsetY;

        GL11.glColor4f(((color >>> 16) & 0xFF) / 255.0F, ((color >>> 8) & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F, ((color >>> 24) & 0xFF) / 255.0F);
        GL11.glTexCoord2f(glyph.u0, glyph.vTop);
        plane.vertex(left, top, offsetZ);
        GL11.glTexCoord2f(glyph.u0, glyph.vBottom);
        plane.vertex(left, bottom, offsetZ);
        GL11.glTexCoord2f(glyph.u1, glyph.vBottom);
        plane.vertex(right, bottom, offsetZ);
        GL11.glTexCoord2f(glyph.u1, glyph.vTop);
        plane.vertex(right, top, offsetZ);
    }

    public void endWorld() {
        GL11.glEnd();
        ShaderProgram.unbind();
        GlStateManager.resetColor();
        GlStateManager.enableAlpha();
        WorldState.end();
    }

    public float getStringWidth(String text, float size) {
        float width = 0.0F;
        int prevChar = -1;
        for (int i = 0; i < text.length(); i++) {
            int ch = text.charAt(i);
            if (prevChar != -1) {
                width += kerning(prevChar, ch) * size;
            }
            Glyph glyph = glyph(ch);
            if (glyph != null) {
                width += glyph.advance * size;
            }
            prevChar = ch;
        }
        return width;
    }

    float getAscent(float size) {
        return this.ascender * size;
    }

    public float getHeight(float size) {
        return this.lineHeight * size;
    }

    private static long kerningKey(int u1, int u2) {
        return (((long) u1) << 32) | (u2 & 0xFFFFFFFFL);
    }

    private static final class Glyph {
        private final float advance;
        private final boolean drawable;
        private final float planeLeft;
        private final float planeTop;
        private final float planeRight;
        private final float planeBottom;
        private final float u0;
        private final float vTop;
        private final float u1;
        private final float vBottom;

        private Glyph(float advance, boolean drawable, float planeLeft, float planeTop, float planeRight, float planeBottom, float u0, float vTop, float u1, float vBottom) {
            this.advance = advance;
            this.drawable = drawable;
            this.planeLeft = planeLeft;
            this.planeTop = planeTop;
            this.planeRight = planeRight;
            this.planeBottom = planeBottom;
            this.u0 = u0;
            this.vTop = vTop;
            this.u1 = u1;
            this.vBottom = vBottom;
        }
    }
}
