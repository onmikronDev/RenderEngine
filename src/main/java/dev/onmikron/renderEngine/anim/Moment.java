package dev.onmikron.renderEngine.anim;

/**
 * When something of one's own is asked how it looks, see {@link Animations#apply}.
 *
 * @param value   from 0, gone, to 1, all there; some {@link Easing}s go a little further in between
 * @param seconds since it came, as fast as the {@link dev.onmikron.renderEngine.style.RenderStyle RenderStyle} says
 */
public final class Moment {
    private final float value;
    private final float seconds;

    public Moment(float value, float seconds) {
        this.value = value;
        this.seconds = seconds;
    }

    public float value() {
        return this.value;
    }

    public float seconds() {
        return this.seconds;
    }
}
