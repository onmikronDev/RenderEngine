package dev.onmikron.renderEngine.scene.shape;

/**
 * Where a {@link dev.onmikron.renderEngine.scene.Scene#ribbon Scene#ribbon} passes and how it looks there; in between it runs from one to the next.
 *
 * @param width from its middle to its side
 * @param alpha from 0 to 1
 */
public record RibbonPoint(double x, double y, double z, double width, int rgb, float alpha) {
}
