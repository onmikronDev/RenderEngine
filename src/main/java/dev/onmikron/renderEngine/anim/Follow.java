package dev.onmikron.renderEngine.anim;

import net.minecraft.util.Vec3;

/** A place in the world that glides to where it should be, as {@link Smooth} does for a number. Follows the game, so it is always as fast. */
public final class Follow {
    private final float speed;
    private final double jump;
    private Vec3 at;
    private long last;

    /** @param speed as in {@link Smooth} @param jump further than so many blocks it is there at once */
    public Follow(float speed, double jump) {
        this.speed = speed;
        this.jump = jump;
    }

    /** Glides on towards that and tells where it is. Once a picture. */
    public Vec3 to(Vec3 goal) {
        long now = System.nanoTime();
        double part = this.at == null || goal.squareDistanceTo(this.at) > this.jump * this.jump ? 1.0D
                : 1.0D - Math.exp(-this.speed * (now - this.last) / 1.0E9D);
        this.at = part == 1.0D ? goal : new Vec3(this.at.x + (goal.x - this.at.x) * part, this.at.y + (goal.y - this.at.y) * part,
                this.at.z + (goal.z - this.at.z) * part);
        this.last = now;
        return this.at;
    }

    /** Where it was last, or null before it was told to go anywhere. */
    public Vec3 get() {
        return this.at;
    }

    /** Is there at once the next time. */
    public void reset() {
        this.at = null;
    }
}
