package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Moment;
import dev.onmikron.renderEngine.anim.Pose;

/** An animation of one's own: turns and floats up and down. The same for a model, a shape and a panel. */
public final class SwordSpin extends Animations {
    private final float floats;

    /** @param floats how far up and down, in blocks in the world and in interface units on the screen */
    public SwordSpin(float floats) {
        super(0.3F);
        fade().grow(0.5F);
        this.floats = floats;
    }

    @Override
    protected void apply(Pose pose, Moment now) {
        pose.turnY(now.seconds() * 120.0F);
        pose.move(0.0F, (float) Math.sin(now.seconds() * 2.5F) * this.floats);
    }
}
