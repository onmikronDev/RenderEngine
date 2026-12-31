package dev.onmikron.renderEngine.scene.shape;

/**
 * Where a {@link dev.onmikron.renderEngine.scene.Scene#ribbon Scene#ribbon} passes and how it looks there; in between it runs from one to the next.
 *
 * @param width from its middle to its side
 * @param alpha from 0 to 1
 */
public final class RibbonPoint {
    private final double x;
    private final double y;
    private final double z;
    private final double width;
    private final int rgb;
    private final float alpha;

    public RibbonPoint(double x, double y, double z, double width, int rgb, float alpha) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.width = width;
        this.rgb = rgb;
        this.alpha = alpha;
    }

    public double x() {
        return this.x;
    }

    public double y() {
        return this.y;
    }

    public double z() {
        return this.z;
    }

    public double width() {
        return this.width;
    }

    public int rgb() {
        return this.rgb;
    }

    public float alpha() {
        return this.alpha;
    }
}
