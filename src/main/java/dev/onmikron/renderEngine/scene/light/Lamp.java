package dev.onmikron.renderEngine.scene.light;

import net.minecraft.util.Vec3;

/** Lights up what is around it for one picture, see {@link dev.onmikron.renderEngine.scene.Scene#lamp Scene#lamp}. {@code strength} is about 0.2 for a small one. */
public final class Lamp {
    private final Vec3 middle;
    private final float radius;
    private final int color;
    private final float strength;

    public Lamp(Vec3 middle, float radius, int color, float strength) {
        this.middle = middle;
        this.radius = radius;
        this.color = color;
        this.strength = strength;
    }

    public Vec3 middle() {
        return this.middle;
    }

    public float radius() {
        return this.radius;
    }

    public int color() {
        return this.color;
    }

    public float strength() {
        return this.strength;
    }
}
