package dev.onmikron.renderEngine.text;

import java.awt.Font;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.PathIterator;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;

/** Makes the pictures of the letters of any font for the atlas of a {@link MsdfFont}: each pixel says how far it is from the outline. */
final class Outlines {
    /** Of an em, in pixels. */
    static final int EM = 48;
    /** From fully outside to fully inside, in pixels. */
    static final float RANGE = 4.0F;
    /** So that the outermost pixels are fully outside. */
    private static final int AROUND = 3;
    private static final double SMOOTHNESS = 0.05D;
    private static final FontRenderContext CONTEXT = new FontRenderContext(null, true, true);

    /** @param left where the picture begins from the pen, and {@code top} from the baseline down, in pixels @param distances 128 on the outline, or null for nothing to see */
    static final class Picture {
        final int letter;
        final float advance;
        final int left;
        final int top;
        final int w;
        final int h;
        final byte[] distances;

        Picture(int letter, float advance, int left, int top, int w, int h, byte[] distances) {
            this.letter = letter;
            this.advance = advance;
            this.left = left;
            this.top = top;
            this.w = w;
            this.h = h;
            this.distances = distances;
        }
    }

    private final Font font;

    Outlines(Font font) {
        this.font = font.deriveFont((float) EM);
    }

    /** How far a letter goes up, in em; 0 for one that the font lacks. */
    float height(char letter) {
        return !this.font.canDisplay(letter) ? 0.0F
                : (float) Math.max(0.0D, -this.font.createGlyphVector(CONTEXT, new char[]{letter}).getOutline().getBounds2D().getMinY() / EM);
    }

    /** Null for a letter that the font lacks. */
    Picture draw(int letter) {
        if (!this.font.canDisplay(letter)) {
            return null;
        }
        GlyphVector glyph = this.font.createGlyphVector(CONTEXT, Character.toChars(letter));
        float advance = (float) glyph.getGlyphPosition(glyph.getNumGlyphs()).getX() / EM;
        // As one shape: letters may be made of parts that overlap.
        Shape shape = new Area(glyph.getOutline());
        Rectangle2D bounds = shape.getBounds2D();
        if (bounds.isEmpty()) {
            return new Picture(letter, advance, 0, 0, 0, 0, null);
        }
        int left = (int) Math.floor(bounds.getMinX()) - AROUND;
        int top = (int) Math.floor(bounds.getMinY()) - AROUND;
        int w = (int) Math.ceil(bounds.getMaxX()) + AROUND - left;
        int h = (int) Math.ceil(bounds.getMaxY()) + AROUND - top;
        float[] lines = lines(shape);
        byte[] distances = new byte[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float distance = distance(lines, left + x + 0.5F, top + y + 0.5F);
                distances[y * w + x] = (byte) Math.round(Math.max(0.0F, Math.min(1.0F, 0.5F + distance / RANGE)) * 255.0F);
            }
        }
        return new Picture(letter, advance, left, top, w, h, distances);
    }

    /** Its outline as straight lines, four numbers for each. */
    private static float[] lines(Shape shape) {
        float[] lines = new float[256];
        int size = 0;
        float[] point = new float[6];
        float startX = 0.0F;
        float startY = 0.0F;
        float lastX = 0.0F;
        float lastY = 0.0F;
        for (PathIterator path = shape.getPathIterator(new AffineTransform(), SMOOTHNESS); !path.isDone(); path.next()) {
            int kind = path.currentSegment(point);
            if (kind == PathIterator.SEG_MOVETO) {
                startX = point[0];
                startY = point[1];
            } else {
                float toX = kind == PathIterator.SEG_CLOSE ? startX : point[0];
                float toY = kind == PathIterator.SEG_CLOSE ? startY : point[1];
                if (size == lines.length) {
                    lines = Arrays.copyOf(lines, size * 2);
                }
                lines[size++] = lastX;
                lines[size++] = lastY;
                lines[size++] = toX;
                lines[size++] = toY;
                point[0] = toX;
                point[1] = toY;
            }
            lastX = point[0];
            lastY = point[1];
        }
        return Arrays.copyOf(lines, size);
    }

    /** To the nearest line, below 0 outside. */
    private static float distance(float[] lines, float x, float y) {
        float nearest = Float.MAX_VALUE;
        boolean inside = false;
        for (int i = 0; i < lines.length; i += 4) {
            float fromX = lines[i] - x;
            float fromY = lines[i + 1] - y;
            float alongX = lines[i + 2] - lines[i];
            float alongY = lines[i + 3] - lines[i + 1];
            float length = alongX * alongX + alongY * alongY;
            float part = length == 0.0F ? 0.0F : Math.max(0.0F, Math.min(1.0F, -(fromX * alongX + fromY * alongY) / length));
            float awayX = fromX + alongX * part;
            float awayY = fromY + alongY * part;
            nearest = Math.min(nearest, awayX * awayX + awayY * awayY);
            if (fromY > 0.0F != fromY + alongY > 0.0F && fromX - alongX * fromY / alongY > 0.0F) {
                inside = !inside;
            }
        }
        float distance = (float) Math.sqrt(nearest);
        return inside ? distance : -distance;
    }
}
