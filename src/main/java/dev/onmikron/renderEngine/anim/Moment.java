package dev.onmikron.renderEngine.anim;

/**
 * When something of one's own is asked how it looks, see {@link Animations#apply}.
 *
 * @param value   from 0, gone, to 1, all there; some {@link Easing}s go a little further in between
 * @param seconds since it came, as fast as the {@link dev.onmikron.renderEngine.style.RenderStyle RenderStyle} says
 */
public record Moment(float value, float seconds) {
}
