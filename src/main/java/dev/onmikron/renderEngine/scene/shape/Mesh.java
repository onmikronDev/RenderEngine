package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.style.RenderStyle;

import java.util.Arrays;

/**
 * Sides or lines whose corners have a color each, which run into each other. Many small things fit into one:
 *
 * <pre>
 * scene.lines(2.0F).color(0xFFFFFFFF).corner(x, y, z).color(0x00FFFFFF).corner(x, y + 1.0D, z);
 * </pre>
 */
public final class Mesh extends Shape {
    private final Frame origin;
    private double[] places = new double[3 * 32];
    private int[] colors = new int[32];
    private int size;
    private int color = RenderStyle.color();

    /** @param width of lines, or 0 for sides */
    public Mesh(Frame origin, float width) {
        this.origin = origin;
        if (width > 0.0F) {
            outline(0xFFFFFFFF, width);
        } else {
            fill(0xFFFFFFFF);
        }
    }

    /** Of the corners from now on. */
    public Mesh color(int argb) {
        this.color = argb;
        return this;
    }

    /** Every two make a line, every four a side. */
    public Mesh corner(double x, double y, double z) {
        if (this.size == this.colors.length) {
            this.places = Arrays.copyOf(this.places, this.places.length * 2);
            this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
        }
        int at = this.size * 3;
        this.places[at] = x;
        this.places[at + 1] = y;
        this.places[at + 2] = z;
        this.colors[this.size++] = this.color;
        return this;
    }

    /** On a plane whose place is that of {@link Frame#toView}. */
    public Mesh corner(WorldPlane on, float right, float up, float out) {
        return corner(this.origin.originX() + on.pointX(right, up, out), this.origin.originY() + on.pointY(right, up, out),
                this.origin.originZ() + on.pointZ(right, up, out));
    }

    public Mesh line(double x1, double y1, double z1, double x2, double y2, double z2) {
        return corner(x1, y1, z1).corner(x2, y2, z2);
    }

    @Override
    public Mesh throughWalls() {
        super.throughWalls();
        return this;
    }

    @Override
    public Mesh light() {
        super.light();
        return this;
    }

    @Override
    public Mesh solid() {
        super.solid();
        return this;
    }

    @Override
    public Mesh above(double y) {
        super.above(y);
        return this;
    }

    @Override
    public Mesh below(double y) {
        super.below(y);
        return this;
    }

    @Override
    public void addLines(Batch to) {
        add(to);
    }

    @Override
    public void addSides(Batch to) {
        add(to);
    }

    private void add(Batch to) {
        double x = this.origin.originX();
        double y = this.origin.originY();
        double z = this.origin.originZ();
        for (int i = 0; i < this.size; i++) {
            to.color(this.colors[i]);
            to.corner(this.places[i * 3] - x, this.places[i * 3 + 1] - y, this.places[i * 3 + 2] - z);
        }
    }
}
