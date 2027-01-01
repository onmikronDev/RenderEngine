package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.style.RenderStyle;

/**
 * One thing in a {@link dev.onmikron.renderEngine.scene.Scene Scene}. Say how it looks right after asking for it:
 *
 * <pre>scene.box(box).fill(0x40FFFFFF).outline(0xFFFFFFFF, 1.5F).throughWalls();</pre>
 *
 * Without {@code fill} and {@code outline} nothing is drawn. Colors are ARGB; without one it is that of the {@link RenderStyle}.
 */
public abstract class Shape extends Drawn<Shape> {
    public int fill;
    public int line;
    public float width = 1.0F;
    boolean throughWalls;
    public float glow;
    boolean solid;
    /** Only what is above that height is drawn, or below if {@link #below}. NaN for all of it. */
    double cut = Double.NaN;
    boolean below;
    Material material = Material.PAINT;

    /** Colors the inside. */
    public Shape fill(int argb) {
        this.fill = argb;
        return this;
    }

    /** In the color of the {@link RenderStyle}, a quarter solid. */
    public Shape fill() {
        return fill(RenderStyle.color() & 0xFFFFFF | 0x40000000);
    }

    /** In the color of the {@link RenderStyle}. */
    public Shape outline(float width) {
        return outline(RenderStyle.color(), width);
    }

    /** Colors the edges, or the line itself; the width is in pixels. */
    public Shape outline(int argb, float width) {
        this.line = argb;
        this.width = width;
        return this;
    }

    /** Also shows behind blocks. */
    public Shape throughWalls() {
        this.throughWalls = true;
        return this;
    }

    /** Puts light around it, as far as that many pixels; how bright is up to the {@link RenderStyle}. */
    public Shape glow(float size) {
        this.glow = size;
        return this;
    }

    /** Shines instead of covering what is behind it. */
    public Shape light() {
        this.material = Material.LIGHT;
        return this;
    }

    /** Hides what is behind it, also its own far side, so that a body can be made of many sides. */
    public Shape solid() {
        this.solid = true;
        return this;
    }

    /** Draws only what is above that height, such as the water. */
    public Shape above(double y) {
        this.cut = y;
        this.below = false;
        return this;
    }

    public Shape below(double y) {
        this.cut = y;
        this.below = true;
        return this;
    }

    /** For the scene: what it has of its own. */
    public final boolean isAlone() {
        return !isPlain();
    }

    /** What it looks like now. What it can do itself is done here, as that costs less. Null if there is nothing left to do. */
    public final Surface look() {
        Surface surface = surface();
        if (surface == null) {
            return null;
        }
        if (this.fill >>> 24 == 0 && this.line >>> 24 == 0) {
            fill();
        }
        if (surface.outline() > 0.0F && this.line >>> 24 == 0) {
            outline(surface.outlineColor(), surface.outline());
            surface.withoutOutline();
        }
        if (surface.glow() > 0.0F && surface.glowColor() == 0 && this.glow <= 0.0F) {
            glow(surface.glow());
            surface.withoutGlow();
        }
        return surface.isPlain() ? null : surface;
    }

    /** Null while it is gone. */
    public final Pose now() {
        return pose();
    }

    /** Adds the corners, two for each line. */
    public abstract void addLines(Batch to);

    /** Adds the corners, four for each side. Nothing for what has no inside. */
    public abstract void addSides(Batch to);
}
