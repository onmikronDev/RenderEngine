package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.text.Text;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What is in a {@link Panel}: each thing below the one before, or beside it in a {@link #row}. Where that is and how large the
 * panel gets comes out by itself.
 *
 * <pre>
 * screen.panel(x, y, panel -> panel.row(row -> {
 *     row.entity(target, 40.0F);
 *     row.column(column -> {
 *         column.text(target.getName());
 *         column.bar(health);
 *     });
 * }));
 * </pre>
 */
public final class Content {
    private static final float AROUND = 6.0F;
    private static final float BETWEEN = 4.0F;
    private static final float TEXT = 10.0F;
    private static final float BAR_WIDTH = 60.0F;
    private static final float BAR_HEIGHT = 4.0F;
    /** As a part of its size. */
    private static final float RING_WIDTH = 0.12F;
    private static final float ITEM = 16.0F;
    /** What {@link Screen#entity} calls its size, for a player as high as 1. */
    private static final float ENTITY_SIZE = 0.48F;

    /** Draws something in the room that it is given. */
    public interface Drawing {
        void draw(Screen screen, float x, float y, float w, float h);
    }

    /** @param widens whether it takes all the width that there is */
    private static final class Piece {
        private final float w;
        private final float h;
        private final boolean widens;
        private final Drawing drawing;

        private Piece(float w, float h, boolean widens, Drawing drawing) {
            this.w = w;
            this.h = h;
            this.widens = widens;
            this.drawing = drawing;
        }

        boolean widens() {
            return this.widens;
        }
    }

    private final boolean across;
    private final List<Piece> pieces = new ArrayList<>();

    private Content(boolean across) {
        this.across = across;
    }

    static Content of(Consumer<Content> filling) {
        Content content = new Content(false);
        filling.accept(content);
        return content;
    }

    /** In the color that text has on the HUD. */
    public Content text(String text) {
        return piece(Screen.get().textWidth(text, TEXT), FontManager.getHeight(TEXT), (screen, x, y, w, h) -> screen.text(text, x, y));
    }

    public Content text(String text, float size, int argb) {
        return piece(Screen.get().textWidth(text, size), FontManager.getHeight(size), (screen, x, y, w, h) -> screen.text(text, x, y, size, argb));
    }

    /** Text that fits into its room, in one line or several, or in a font of its own. */
    public Content text(Text text) {
        return piece(text.width(), text.height(), (screen, x, y, w, h) -> screen.text(text, x, y));
    }

    /** As wide as the panel. @param part how full it is, from 0 to 1 */
    public Content bar(float part) {
        return add(new Piece(BAR_WIDTH, BAR_HEIGHT, true, (screen, x, y, w, h) -> screen.bar(x, y, w, h, part)));
    }

    public Content bar(float part, int argb) {
        return add(new Piece(BAR_WIDTH, BAR_HEIGHT, true, (screen, x, y, w, h) -> screen.bar(x, y, w, h, part, argb)));
    }

    /** A bar that goes around. @param part how full it is, from 0 to 1 @param size how wide and high it is */
    public Content ring(float part, float size) {
        return piece(size, size, (screen, x, y, w, h) -> screen.ring(x + w * 0.5F, y + h * 0.5F, size * 0.5F, size * RING_WIDTH, part));
    }

    public Content ring(float part, float size, int argb) {
        return piece(size, size, (screen, x, y, w, h) -> screen.ring(x + w * 0.5F, y + h * 0.5F, size * 0.5F, size * RING_WIDTH, part, argb));
    }

    /** Nothing for null. */
    public Content item(ItemStack stack) {
        return item(stack, ITEM);
    }

    public Content item(ItemStack stack, float size) {
        return stack == null ? this : piece(size, size, (screen, x, y, w, h) -> screen.item(stack, x, y, size));
    }

    /** A picture, GIF or video. It has its room also before it is there, so the panel does not change. */
    public Content picture(Media media, float w, float h) {
        return piece(w, h, (screen, x, y, wide, high) -> screen.picture(media, x, y, wide, high));
    }

    /** The model of a player or mob. @param high how much room it has */
    public Content entity(EntityLivingBase entity, float high) {
        float size = high * ENTITY_SIZE * Math.min(1.0F, 1.9F / Math.max(0.1F, entity.height));
        return piece(Math.max(high * 0.55F, entity.width * size * 1.3F), high, (screen, x, y, w, h) -> screen.entity(entity, x + w * 0.5F, y + h, size));
    }

    /** Nothing, that wide and high. */
    public Content space(float size) {
        return piece(size, size, (screen, x, y, w, h) -> { });
    }

    /** Anything else. */
    public Content custom(float w, float h, Drawing drawing) {
        return piece(w, h, drawing);
    }

    /** What is said in there is side by side. */
    public Content row(Consumer<Content> filling) {
        return within(true, filling);
    }

    /** What is said in there is below each other, such as beside something in a row. */
    public Content column(Consumer<Content> filling) {
        return within(false, filling);
    }

    private Content within(boolean across, Consumer<Content> filling) {
        Content inner = new Content(across);
        filling.accept(inner);
        return add(new Piece(inner.along(true), inner.along(false), inner.pieces.stream().anyMatch(Piece::widens), inner::drawPieces));
    }

    private Content piece(float w, float h, Drawing drawing) {
        return add(new Piece(w, h, false, drawing));
    }

    private Content add(Piece piece) {
        this.pieces.add(piece);
        return this;
    }

    float width() {
        return along(true) + AROUND * 2.0F;
    }

    float height() {
        return along(false) + AROUND * 2.0F;
    }

    void draw(Screen screen, float x, float y, float w, float h) {
        drawPieces(screen, x + AROUND, y + AROUND, w - AROUND * 2.0F, h - AROUND * 2.0F);
    }

    /** How wide or high all of it is. */
    private float along(boolean wide) {
        float sum = 0.0F;
        float most = 0.0F;
        for (Piece piece : this.pieces) {
            float one = wide ? piece.w : piece.h;
            sum += one;
            most = Math.max(most, one);
        }
        return wide == this.across ? sum + BETWEEN * Math.max(0, this.pieces.size() - 1) : most;
    }

    private void drawPieces(Screen screen, float x, float y, float w, float h) {
        // In a row, those that can share what is left.
        long wide = this.pieces.stream().filter(Piece::widens).count();
        float more = this.across && wide > 0 ? Math.max(0.0F, w - along(true)) / wide : 0.0F;
        for (Piece piece : this.pieces) {
            float width = !piece.widens ? piece.w : this.across ? piece.w + more : w;
            if (this.across) {
                piece.drawing.draw(screen, x, UiScale.snap(y + (h - piece.h) * 0.5F), width, piece.h);
                x += width + BETWEEN;
            } else {
                piece.drawing.draw(screen, x, y, width, piece.h);
                y += piece.h + BETWEEN;
            }
        }
    }
}
