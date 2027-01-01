package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.post.EffectCanvas;
import dev.onmikron.renderEngine.post.Fade;
import dev.onmikron.renderEngine.util.Numbers;
import org.lwjgl.opengl.GL11;

/**
 * What a {@link Scene} gives back: a shape, a light, a text or a model. All of them can move and look in ways of one's own.
 *
 * @param <T> the class itself
 */
public abstract class Drawn<T extends Drawn<T>> {
    private Animations animation;
    private Effects effect;
    private float opacity = 1.0F;

    /**
     * Moves it around its middle. The same one has to be used in each picture, or its class. It comes when it is drawn for the first
     * time, unless {@link Animations#show(boolean)} says when.
     */
    public T animation(Animations animation) {
        this.animation = animation;
        return self();
    }

    public T effect(Effects effect) {
        this.effect = effect;
        return self();
    }

    /** Lets through what is behind it, all of it as one. @param opacity from 0 to 1 */
    public T opacity(float opacity) {
        this.opacity = Numbers.clamp(opacity, 0.0F, 1.0F);
        return self();
    }

    @SuppressWarnings("unchecked")
    private T self() {
        return (T) this;
    }

    /** Whether it is drawn as it is, so that it can be drawn together with others. */
    protected final boolean isPlain() {
        return this.animation == null && this.effect == null && this.opacity >= 1.0F;
    }

    /** What it looks like now, or null without an effect. */
    protected final Surface surface() {
        return this.effect == null ? null : this.effect.surface(this.animation == null ? 1.0F : this.animation.value());
    }

    /** Where and how it is now. Null while it is gone. */
    protected final Pose pose() {
        Pose pose = this.animation == null ? new Pose() : this.animation.drawn();
        return pose == null ? null : pose.opacity(this.opacity);
    }

    /**
     * Draws it where and how it is now.
     *
     * @param x       its middle, as {@code y} and {@code z} relative to {@link Frame#originX}
     * @param reach   from there to its farthest side, or 0 if nobody knows
     * @param drawing as if it stood still; may leave OpenGL as it likes
     */
    protected final void draw(float x, float y, float z, float reach, Runnable drawing) {
        Pose pose = pose();
        if (pose == null || pose.isGone()) {
            return;
        }
        Surface surface = surface();
        posed(pose, x, y, z, surface == null ? drawing
                : () -> EffectCanvas.draw(surface, RenderEngine.getPlace(),
                        reach <= 0.0F ? null : new float[]{x - reach, y - reach, z - reach, x + reach, y + reach, z + reach}, true, drawing));
    }

    static void posed(Pose pose, float x, float y, float z, Runnable drawing) {
        GlState.guard(() -> Fade.draw(pose.opacity(), RenderEngine.getPlace(), null, () -> {
            GL11.glMultMatrix(Pose.buffer(pose.inWorld(x, y, z)));
            drawing.run();
        }));
    }
}
