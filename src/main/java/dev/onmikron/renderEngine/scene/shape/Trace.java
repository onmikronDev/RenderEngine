package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.scene.Frame;

import java.util.Arrays;

/**
 * A line in a {@link dev.onmikron.renderEngine.scene.Scene Scene} whose color may change on the way, such as one that fades:
 *
 * <pre>scene.trace(3.0F).to(x1, y1, z1, 0x00FFFFFF).to(x2, y2, z2, 0xFFFFFFFF).throughWalls();</pre>
 */
public final class Trace extends Shape {
    private final Frame frame;
    /** Relative to the viewer, x, y and z in turn. */
    private float[] places = new float[3 * 32];
    private int[] colors = new int[32];
    /** Whether the line goes on from the one before. */
    private boolean[] joined = new boolean[32];
    private int size;
    private boolean lifted = true;

    public Trace(Frame frame, float width) {
        this.frame = frame;
        // Each place has its own color, but without any the line would be left out.
        outline(0xFFFFFFFF, width);
    }

    public Trace to(double x, double y, double z, int argb) {
        if (this.size == this.colors.length) {
            this.places = Arrays.copyOf(this.places, this.places.length * 2);
            this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
            this.joined = Arrays.copyOf(this.joined, this.joined.length * 2);
        }
        this.places[this.size * 3] = (float) (x - this.frame.originX());
        this.places[this.size * 3 + 1] = (float) (y - this.frame.originY());
        this.places[this.size * 3 + 2] = (float) (z - this.frame.originZ());
        this.colors[this.size] = argb;
        this.joined[this.size++] = !this.lifted;
        this.lifted = false;
        return this;
    }

    /** The next place begins a new line. */
    public Trace gap() {
        this.lifted = true;
        return this;
    }

    @Override
    public void addLines(Batch to) {
        for (int i = 1; i < this.size; i++) {
            if (this.joined[i]) {
                corner(to, i - 1);
                corner(to, i);
            }
        }
    }

    @Override
    public void addSides(Batch to) {
    }

    private void corner(Batch to, int i) {
        to.color(this.colors[i]);
        to.corner(this.places[i * 3], this.places[i * 3 + 1], this.places[i * 3 + 2]);
    }
}
