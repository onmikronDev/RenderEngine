package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;

/** The example of docs/START.md: a ring on the ground that grows from where the player lands. */
public final class LandingExample extends RenderEffect {
    private static final float SECONDS = 0.7F;
    private static final double REACH = 2.0D;

    private boolean wasOnGround = true;
    private double x;
    private double y;
    private double z;
    /** 0 as it begins, 1 when it is over. */
    private float age = 1.0F;

    @Override
    public void tick() {
        boolean onGround = mc.thePlayer.onGround;
        if (onGround && !this.wasOnGround) {
            this.x = mc.thePlayer.posX;
            this.y = mc.thePlayer.posY;
            this.z = mc.thePlayer.posZ;
            this.age = 0.0F;
        }
        this.wasOnGround = onGround;
    }

    @Override
    public void move(float seconds) {
        this.age = Math.min(1.0F, this.age + seconds / SECONDS);
    }

    @Override
    public void draw3D(Scene scene) {
        if (this.age < 1.0F) {
            // A little above the ground, as two things in the same place flicker.
            scene.ring(this.x, this.y + 0.03D, this.z, REACH * this.age).outline(3.0F).glow(12.0F).opacity(1.0F - this.age);
        }
    }

    @Override
    public void clear() {
        this.age = 1.0F;
        this.wasOnGround = true;
    }
}
