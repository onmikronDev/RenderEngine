package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Layer;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.util.Numbers;

import java.util.ArrayList;
import java.util.List;

/**
 * Short messages in a corner of the screen, which go by themselves. The newest is the nearest to the corner and the others make room for it:
 *
 * <pre>
 * private final Notifications notes = new Notifications();
 *
 * RenderEngine.add(notes);              // once
 * notes.show("Fly", "enabled");         // whenever something happens
 * </pre>
 *
 * How they look can be your own, with everything that the {@link Screen} has; the rest stays as it is:
 *
 * <pre>
 * notes.size(140.0F, 30.0F).look((screen, note, x, y, w, h) -&gt; {
 *     screen.frame(x, y, w, h, 8.0F, 0xC0101218, 1.0F, note.color());
 *     screen.text(note.title(), x + 8.0F, y + 4.0F);
 * });
 * </pre>
 *
 * Client thread.
 */
public final class Notifications extends RenderEffect {
    private static final float SECONDS = 3.0F;
    private static final int MOST = 6;
    private static final float HIGH = 28.0F;
    private static final float BETWEEN = 4.0F;
    private static final float NARROWEST = 110.0F;
    private static final float AROUND = 7.0F;
    private static final float EDGE = 8.0F;
    private static final float SLIDE = 30.0F;
    private static final float TITLE = 10.0F;
    private static final float TEXT = 8.0F;

    /** Where they are. */
    public enum Corner {
        TOP_LEFT(false, false),
        TOP_RIGHT(true, false),
        BOTTOM_LEFT(false, true),
        BOTTOM_RIGHT(true, true);

        private final boolean right;
        private final boolean bottom;

        Corner(boolean right, boolean bottom) {
            this.right = right;
            this.bottom = bottom;
        }
    }

    /** Draws one of them in the room that it is given. */
    public interface Look {
        void draw(Screen screen, Note note, float x, float y, float w, float h);
    }

    /** One of them. */
    public static final class Note {
        private final String title;
        private final String text;
        private final int color;
        private final float seconds;
        private final long begun = RenderStyle.nanos();

        private Note(String title, String text, int color, float seconds) {
            this.title = title;
            this.text = text;
            this.color = color;
            this.seconds = seconds;
        }

        public String title() {
            return this.title;
        }

        public String text() {
            return this.text;
        }

        /** ARGB; that of the client if it has none of its own. */
        public int color() {
            return this.color == 0 ? RenderStyle.color() : this.color;
        }

        /** How much of its time is left, from 1 to 0. */
        public float left() {
            return Numbers.clamp(1.0F - (RenderStyle.nanos() - this.begun) / 1.0E9F / this.seconds, 0.0F, 1.0F);
        }
    }

    /** The newest first. */
    private final List<Note> notes = new ArrayList<>();
    private Corner corner = Corner.BOTTOM_RIGHT;
    private Animations animation = coming(this.corner);
    private boolean hasOwnAnimation;
    private Effects effect;
    /** Null for the usual one. */
    private Look look;
    /** 0 for as wide as the text. */
    private float width;
    private float height = HIGH;

    private static Animations coming(Corner corner) {
        return Animations.of(0.25F).fade().slide(corner.right ? SLIDE : -SLIDE, 0.0F);
    }

    /** In the color of the client, for 3 seconds. */
    public void show(String title, String text) {
        show(title, text, 0, SECONDS);
    }

    /** @param argb of its line, or 0 for that of the client @param seconds how long it stays */
    public void show(String title, String text, int argb, float seconds) {
        this.notes.add(0, new Note(title, text, argb, Math.max(0.1F, seconds)));
        if (this.notes.size() > MOST) {
            this.notes.remove(this.notes.size() - 1);
        }
    }

    /** How each of them comes and goes. */
    public Notifications animation(Animations animation) {
        this.animation = animation;
        this.hasOwnAnimation = true;
        return this;
    }

    /** At the bottom right unless told otherwise. */
    public Notifications corner(Corner corner) {
        this.corner = corner;
        if (!this.hasOwnAnimation) {
            this.animation = coming(corner);
        }
        return this;
    }

    /** How large each of them is. @param w 0 for as wide as its text needs */
    public Notifications size(float w, float h) {
        this.width = w;
        this.height = h;
        return this;
    }

    /** Draws each of them in a way of your own; null for the usual one. */
    public Notifications look(Look look) {
        this.look = look;
        return this;
    }

    /** What each of them looks like. */
    public Notifications effect(Effects effect) {
        this.effect = effect;
        return this;
    }

    @Override
    public void draw2D(Screen screen) {
        this.notes.removeIf(note -> note.left() <= 0.0F);
        for (Animations.Shown<Note> each : this.animation.<Note>rows(this.notes)) {
            Note note = each.what();
            float w = this.width > 0.0F ? this.width : Math.max(NARROWEST, Math.max(screen.textWidth(note.title, TITLE), screen.textWidth(note.text, TEXT)) + AROUND * 2.0F);
            float h = this.height;
            float away = EDGE + each.place() * (h + BETWEEN);
            float x = UiScale.snap(this.corner.right ? screen.width() - EDGE - w : EDGE);
            float y = UiScale.snap(this.corner.bottom ? screen.height() - h - away : away);
            screen.animated(each.look(), x, y, w, h, () -> {
                if (this.look == null) {
                    draw(screen, note, x, y, w, h);
                } else if (this.effect == null) {
                    this.look.draw(screen, note, x, y, w, h);
                } else {
                    screen.group(x, y, w, h, () -> this.look.draw(screen, note, x, y, w, h)).effect(this.effect);
                }
            });
        }
    }

    private void draw(Screen screen, Note note, float x, float y, float w, float h) {
        int color = note.color();
        float top = y + (h - HIGH) * 0.5F;
        Panel panel = screen.panel(x, y, w, h);
        if (this.effect != null) {
            panel.effect(this.effect);
        }
        screen.rect(x + 1.0F, y + 1.0F, 2.0F, h - 2.0F, color);
        screen.text(cut(note.title, w, TITLE), x + AROUND, top + 3.0F, TITLE, screen.theme().text);
        screen.text(cut(note.text, w, TEXT), x + AROUND, top + 14.5F, TEXT, screen.theme().textOff);
        screen.rect(x + 3.0F, y + h - 2.0F, (w - 4.0F) * note.left(), 1.0F, color);
    }

    /** As much of it as there is room for. */
    private static String cut(String text, float w, float size) {
        // A bit more, as it is exactly as wide where the text says how wide it is.
        return FontManager.truncate(text, w - AROUND * 2.0F + 0.5F, size, "...");
    }

    @Override
    public Layer layer() {
        return Layer.HUD;
    }

    @Override
    public void clear() {
        this.notes.clear();
    }
}
