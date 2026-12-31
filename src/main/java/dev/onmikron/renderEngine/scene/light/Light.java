package dev.onmikron.renderEngine.scene.light;

/** What {@link dev.onmikron.renderEngine.scene.Scene#light Scene#light} can draw; shaders make the shapes. */
public enum Light {
    BUBBLE(true, AuraLight.BUBBLE),
    CIRCLE(true, AuraLight.CIRCLE),
    RING(true, AuraLight.RING),
    /** With rays, which {@link Glow#seed} changes. */
    FLASH(false, HitLight.FLASH),
    /** Bright at the end of a {@link dev.onmikron.renderEngine.scene.Scene#streak Scene#streak}, gone at its start. */
    SPARK(false, HitLight.SPARK),
    /** A ring that thins out and tears. */
    WAVE(false, HitLight.WAVE),
    /** A curved cut, drawn from one end to the other. */
    CUT(false, HitLight.CUT),
    /** Rises along a {@link dev.onmikron.renderEngine.scene.Scene#streak Scene#streak} and fades towards its end. */
    PILLAR(false, HitLight.PILLAR),
    STAR(false, HitLight.STAR),
    /** For streaks and ribbons: bright in the middle. With an age of 1 only the glow around that. */
    BAND(false, HitLight.BAND);

    /** Drawn by aura.fsh, else by impact.fsh. */
    public final boolean aura;
    /** Its number there. */
    final float shape;

    Light(boolean aura, float shape) {
        this.aura = aura;
        this.shape = shape;
    }
}
