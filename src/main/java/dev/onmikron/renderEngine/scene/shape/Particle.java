package dev.onmikron.renderEngine.scene.shape;

import java.util.List;

/**
 * Something small that flies through the air for a while. An effect keeps a list of them, with what it needs more in a class of its own:
 *
 * <pre>
 * Particle.move(this.sparks, seconds, 1.6D);
 * for (Spark spark : this.sparks) {
 *     scene.light(Light.STAR, spark.x, spark.y, spark.z, spark.size).alpha(1.0F - spark.age());
 * }
 * </pre>
 */
public class Particle {
    public double x;
    public double y;
    public double z;
    /** In blocks per second. */
    public double motionX;
    public double motionY;
    public double motionZ;
    /** What pulls it up, in blocks per second and second; negative down. */
    public double rise;
    /** Since it is there, in seconds, and how long it stays. */
    public double lived;
    public double life;
    public float size;

    /** From 0 to 1 when it is gone. */
    public final float age() {
        return (float) (this.lived / this.life);
    }

    public final void place(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public final void push(double x, double y, double z) {
        this.motionX = x;
        this.motionY = y;
        this.motionZ = z;
    }

    /**
     * Goes on by that; for those that bump into something or drift.
     *
     * @param way its speed times this is how far it gets, less than the seconds as it slows down
     */
    protected void fly(double way, double seconds) {
        this.x += this.motionX * way;
        this.y += this.motionY * way;
        this.z += this.motionZ * way;
    }

    /** Moves all of them on and takes out those that are gone. The same at any frame rate. @param drag how quickly the air stops them; about 2 */
    public static void move(List<? extends Particle> all, double seconds, double drag) {
        double kept = Math.exp(-seconds * drag);
        double way = (1.0D - kept) / drag;
        for (Particle one : all) {
            one.lived += seconds;
            one.fly(way, seconds);
            one.motionX *= kept;
            one.motionY = one.motionY * kept + one.rise * seconds;
            one.motionZ *= kept;
        }
        all.removeIf(one -> one.lived >= one.life);
    }
}
