package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.style.Theme;
import dev.onmikron.renderEngine.util.Numbers;

/**
 * A panel on the {@link Screen}. Say what it does right after asking for it:
 *
 * <pre>
 * screen.panel(x, y, panel -> {
 *     panel.text(name);
 *     panel.bar(health);
 * }).movable("target").animation(card).effect(glass);
 * </pre>
 *
 * Only what is within it moves along, not what is drawn over it afterwards. It is drawn when the next thing is, as only then it is
 * known what it does.
 */
public final class Panel {
    private final Screen screen;
    private final float x;
    private final float y;
    private final float w;
    private final float h;
    /** Null for a plain one. */
    private final Content content;
    /** For one that is drawn already: where {@link Batch2D} was before and after. */
    private final int before;
    private final int after;
    private boolean waits;
    private String name;
    private Animations animation;
    private Effects effect;
    private float opacity = 1.0F;

    Panel(Screen screen, float x, float y, float w, float h, int before) {
        this.screen = screen;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.content = null;
        this.before = before;
        this.after = Batch2D.mark();
    }

    Panel(Screen screen, float x, float y, Content content) {
        this.screen = screen;
        this.x = x;
        this.y = y;
        this.content = content;
        this.w = content.width();
        this.h = content.height();
        this.before = 0;
        this.after = 0;
        waitForMore();
    }

    /**
     * The player can move it with the mouse while the chat is open, and it stays there, also after a restart; the right button puts it back. It
     * keeps its distance to the nearest edge or the middle of the screen, so it is right at any size of the window.
     *
     * @param name of its own, under which its place is saved
     */
    public Panel movable(String name) {
        this.name = name;
        return change();
    }

    /**
     * Moves it around its middle. The same one has to be used in each picture, or its class. It comes when it is drawn for the first
     * time, unless {@link Animations#show} says when.
     */
    public Panel animation(Animations animation) {
        this.animation = animation;
        return change();
    }

    /** What it looks like. A gradient and an outline are those of the panel, everything else counts for what is in it too. */
    public Panel effect(Effects effect) {
        this.effect = effect;
        return change();
    }

    /** Lets through what is behind it, with all that is in it as one. @param opacity from 0 to 1 */
    public Panel opacity(float opacity) {
        this.opacity = Numbers.clamp(opacity, 0.0F, 1.0F);
        return change();
    }

    private Panel change() {
        // One that is drawn already is taken back. That only works while it waits to be drawn together with others, as it does in effects.
        if (!this.waits && Batch2D.isActive() && this.after > this.before && Batch2D.mark() == this.after) {
            Batch2D.rollBack(this.before);
            waitForMore();
        }
        return this;
    }

    private void waitForMore() {
        this.waits = true;
        Batch2D.waitFor(this::draw);
    }

    private void draw() {
        float left = this.x;
        float top = this.y;
        if (this.name != null) {
            Screen.Spot place = PanelPlaces.place(this.name, left, top, this.w, this.h);
            left = place.x();
            top = place.y();
        }
        Pose pose = this.animation == null ? new Pose() : this.animation.drawn();
        if (pose == null || pose.opacity(this.opacity).isGone()) {
            return;
        }
        Surface surface = this.effect == null ? null : this.effect.surface(this.animation == null ? 1.0F : this.animation.value());
        float atX = left;
        float atY = top;
        Runnable behind = behind(atX, atY, surface);
        Runnable all = () -> {
            behind.run();
            if (this.content != null) {
                this.content.draw(this.screen, atX, atY, this.w, this.h);
            }
        };
        Runnable drawing = surface == null ? all : () -> this.screen.affected(surface, atX, atY, this.w, this.h, all);
        if (this.animation == null && this.opacity >= 1.0F) {
            drawing.run();
        } else {
            this.screen.animated(pose, atX, atY, this.w, this.h, drawing);
        }
        if (this.name != null) {
            PanelPlaces.drawMark(this.screen, this.name, atX, atY, this.w, this.h);
        }
    }

    /** The panel itself. What of its look is only for that is taken out of the rest, so that the text stays as it is. */
    private Runnable behind(float x, float y, Surface surface) {
        if (surface == null || surface.blur() <= 0.0F && surface.outline() <= 0.0F && !surface.hasGradient()) {
            return () -> this.screen.drawPanel(x, y, this.w, this.h);
        }
        Theme theme = this.screen.theme();
        boolean hasGradient = surface.hasGradient();
        int top = surface.top();
        int bottom = surface.bottom();
        int fill = hasGradient ? 0 : Theme.withAlpha(theme.panel, Math.round(255.0F * Screen.solid(surface.blur() > 0.0F)));
        boolean hasOutline = surface.outline() > 0.0F;
        float border = hasOutline ? surface.outline() : 1.0F;
        int borderColor = hasOutline ? surface.outlineColor() : Theme.fade(theme.border, Math.min(1.0F, RenderEngine.host().panelOpacity()));
        surface.withoutGradient();
        surface.withoutOutline();
        return () -> {
            if (hasGradient) {
                this.screen.gradient(x, y, this.w, this.h, top, top, bottom, bottom);
            }
            this.screen.frame(x, y, this.w, this.h, 0.0F, fill, border, borderColor);
        };
    }
}
