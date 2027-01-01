package dev.onmikron.renderEngine.anim;

import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;

/**
 * Something that is there for a while and then gone, such as a ring on the ground: how much of its time has passed, as fast as the
 * {@link RenderStyle} says. For what looks different all the time; what comes, stays and goes is an {@link Animations}.
 *
 * <pre>
 * final class Ring { final double x, y, z; final Life life; ... }
 *
 * rings.add(new Ring(x, y, z, Life.of(0.7D)));
 * rings.removeIf(ring -> ring.life.isOver());
 * scene.light(Light.RING, ring.x, ring.y, ring.z, Easing.OUT_CUBIC.apply(ring.life.age())).alpha(ring.life.left());
 * </pre>
 *
 * @param begun as {@link RenderStyle#nanos}
 */
public final class Life {
    private final long begun;
    private final double seconds;

    public Life(long begun, double seconds) {
        this.begun = begun;
        this.seconds = seconds;
    }

    public long begun() {
        return this.begun;
    }

    public double seconds() {
        return this.seconds;
    }

    /** From now on. */
    public static Life of(double seconds) {
        return new Life(RenderStyle.nanos(), seconds);
    }

    /** From so many seconds after now, for parts that follow one another. */
    public static Life after(double delay, double seconds) {
        return new Life(RenderStyle.nanos() + Math.round(delay * 1.0E9D), seconds);
    }

    /** In seconds; below 0 before it begins. */
    public double passed() {
        return (RenderStyle.nanos() - this.begun) / 1.0E9D;
    }

    public boolean hasBegun() {
        return passed() >= 0.0D;
    }

    /** From 0 to 1 when it is gone. */
    public float age() {
        return (float) Numbers.clamp(passed() / this.seconds, 0.0D, 1.0D);
    }

    /** From 1 to 0 when it is gone. */
    public float left() {
        return 1.0F - age();
    }

    public boolean isOver() {
        return passed() >= this.seconds;
    }
}
