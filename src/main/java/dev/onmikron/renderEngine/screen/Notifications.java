package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Layer;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.style.RenderStyle;

import dev.onmikron.renderEngine.util.Numbers;
import java.util.ArrayList;
import java.util.List;

/**
 * Short messages at the bottom right, which go by themselves. The newest is at the bottom and the others make room for it:
 *
 * <pre>
 * private final Notifications notes = new Notifications();
 *
 * RenderEngine.add(notes);              // once
 * notes.show("Fly", "enabled");         // whenever something happens
 * </pre>
 *
 * Client thread.
 */
public final class Notifications extends RenderEffect {
    private static final float SECONDS = 3.0F;
    private static final int MOST = 6;
    private static final float HIGH = 28.0F;
    private static final float ROW = HIGH + 4.0F;
    private static final float NARROWEST = 110.0F;
    private static final float AROUND = 7.0F;
    private static final float EDGE = 8.0F;
    private static final float TITLE = 10.0F;
    private static final float TEXT = 8.0F;

    /** One of them; not a record, as two that say the same are still two. */
    private static final class Note {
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

        /** From 1 to 0. */
        private float left() {
            return Numbers.clamp(1.0F - (RenderStyle.nanos() - this.begun) / 1.0E9F / this.seconds, 0.0F, 1.0F);
        }
    }

    /** The newest first. */
    private final List<Note> notes = new ArrayList<>();
    private Animations animation = Animations.of(0.25F).fade().slide(30.0F, 0.0F);
    private Effects effect;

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
            float w = Math.max(NARROWEST, Math.max(screen.textWidth(note.title, TITLE), screen.textWidth(note.text, TEXT)) + AROUND * 2.0F);
            float x = UiScale.snap(screen.width() - EDGE - w);
            float y = UiScale.snap(screen.height() - EDGE - HIGH - each.place() * ROW);
            screen.animated(each.look(), x, y, w, HIGH, () -> draw(screen, note, x, y, w));
        }
    }

    private void draw(Screen screen, Note note, float x, float y, float w) {
        int color = note.color == 0 ? RenderStyle.color() : note.color;
        Panel panel = screen.panel(x, y, w, HIGH);
        if (this.effect != null) {
            panel.effect(this.effect);
        }
        screen.rect(x + 1.0F, y + 1.0F, 2.0F, HIGH - 2.0F, color);
        screen.text(note.title, x + AROUND, y + 3.0F, TITLE, screen.theme().text);
        screen.text(note.text, x + AROUND, y + 14.5F, TEXT, screen.theme().textOff);
        screen.rect(x + 3.0F, y + HIGH - 2.0F, (w - 4.0F) * note.left(), 1.0F, color);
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
