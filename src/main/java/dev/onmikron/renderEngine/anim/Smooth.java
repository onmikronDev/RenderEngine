package dev.onmikron.renderEngine.anim;

import dev.onmikron.renderEngine.style.RenderStyle;

/**
 * A number that glides to where it should be, such as a health bar. Keeps its own time, as fast as the {@link RenderStyle} says:
 *
 * <pre>screen.bar(x, y, w, h, this.health.to(health / maxHealth));</pre>
 *
 * One that rests takes no time: it always sets off from where it is.
 */
public final class Smooth {
    /** After a picture that took long it goes on as smoothly instead of being there at once. */
    private static final float LONGEST = 0.05F;

    private final float speed;
    private final boolean real;
    private float back;
    private float value;
    private float goal;
    private long last;
    private boolean started;

    /** Where it is told to go first, it is at once. @param speed about 5 is slow, 14 is as fast as most of the HUD */
    public Smooth(float speed) {
        this(speed, false);
    }

    /** Begins there. */
    public Smooth(float speed, float value) {
        this(speed, false);
        jump(value);
    }

    private Smooth(float speed, boolean real) {
        this.speed = speed;
        this.back = speed;
        this.real = real;
    }

    /** For what follows the game and is no animation: always as fast. */
    public static Smooth real(float speed, float value) {
        Smooth smooth = new Smooth(speed, true);
        smooth.jump(value);
        return smooth;
    }

    /** At that speed where the number gets smaller. */
    public Smooth back(float speed) {
        this.back = speed;
        return this;
    }

    /** Glides on towards that and tells where it is. Once a picture. */
    public float to(float goal) {
        aim(goal);
        return next();
    }

    /** Where it goes from now on, for those who call {@link #next} elsewhere. */
    public void aim(float goal) {
        if (!this.started) {
            jump(goal);
        } else if (this.value == this.goal) {
            this.last = now();
        }
        this.goal = goal;
    }

    /** Glides on and tells where it is. Once a picture. */
    public float next() {
        long now = now();
        this.value = Anim.smooth(this.value, this.goal, this.goal < this.value ? this.back : this.speed, Math.min(LONGEST, (now - this.last) / 1.0E9F));
        this.last = now;
        return this.value;
    }

    /** Where it was last, without moving it. */
    public float get() {
        return this.value;
    }

    public float goal() {
        return this.goal;
    }

    /** There at once. */
    public void jump(float value) {
        this.value = value;
        this.goal = value;
        this.last = now();
        this.started = true;
    }

    private long now() {
        return this.real ? System.nanoTime() : RenderStyle.nanos();
    }
}
