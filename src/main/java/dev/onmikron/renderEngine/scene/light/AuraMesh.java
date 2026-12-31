package dev.onmikron.renderEngine.scene.light;

import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.style.RenderStyle;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;

/** A shape of aura.fsh on sides that may bend, such as a wing; every four corners make one. Has the colors of the {@link RenderStyle} unless told otherwise. */
public final class AuraMesh {
    private static final int VALUES = 5;

    private final int shape;
    private int color = RenderStyle.color();
    private int second = RenderStyle.second();
    private float alpha = 1.0F;
    private float age;
    private final float seconds = AuraLight.time();
    private float[] corners = new float[VALUES * 128];
    private int size;

    public AuraMesh(int shape) {
        this.shape = shape;
    }

    public AuraMesh colors(int rgb, int second) {
        this.color = rgb;
        this.second = second;
        return this;
    }

    /** From 0 to 1. */
    public AuraMesh alpha(float alpha) {
        this.alpha = alpha;
        return this;
    }

    /** From 0 to 1, how far it has unfolded. */
    public AuraMesh age(float age) {
        this.age = age;
        return this;
    }

    /**
     * @param on     its place is that of {@link dev.onmikron.renderEngine.scene.Frame#toView Frame#toView}
     * @param along  where in the shape this corner is
     * @param across the same upwards
     */
    public AuraMesh corner(WorldPlane on, float right, float up, float out, float along, float across) {
        if (this.size + VALUES > this.corners.length) {
            this.corners = Arrays.copyOf(this.corners, this.corners.length * 2);
        }
        this.corners[this.size++] = on.pointX(right, up, out);
        this.corners[this.size++] = on.pointY(right, up, out);
        this.corners[this.size++] = on.pointZ(right, up, out);
        this.corners[this.size++] = along;
        this.corners[this.size++] = across;
        return this;
    }

    public void draw() {
        if (!AuraLight.begin()) {
            return;
        }
        AuraLight.colors(this.color, this.second, this.alpha, this.seconds);
        for (int at = 0; at < this.size; at += VALUES) {
            GL11.glTexCoord4f(this.corners[at + 3], this.corners[at + 4], this.shape, this.age);
            GL11.glVertex3f(this.corners[at], this.corners[at + 1], this.corners[at + 2]);
        }
        AuraLight.end();
    }
}
