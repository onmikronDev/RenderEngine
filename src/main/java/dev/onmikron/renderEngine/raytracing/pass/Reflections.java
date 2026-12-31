package dev.onmikron.renderEngine.raytracing.pass;

/** What the parts tell the shader for reflections, and what they need to know for that. */
public final class Reflections {
    /** How wet the ground is and how much water stands on it, from 0 to 1. */
    public final float wet;
    public final float pool;
    /** Whether any water or glass, and any lava, is around. */
    public final boolean hasGlass;
    public final boolean hasLava;
    public final Uniforms values = new Uniforms();
    private float all;

    public Reflections(float wet, float pool, boolean hasGlass, boolean hasLava) {
        this.wet = wet;
        this.pool = pool;
        this.hasGlass = hasGlass;
        this.hasLava = hasLava;
    }

    /** Something that reflects. If all of it is 0, nothing is drawn. */
    public Reflections strength(String name, float strength) {
        this.all += strength;
        return set(name, strength);
    }

    /** Anything else. */
    public Reflections set(String name, Object value) {
        this.values.set(name, value);
        return this;
    }

    public boolean isWanted() {
        return this.all > 0.0F;
    }
}
