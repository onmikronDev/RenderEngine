package dev.onmikron.renderEngine.anim;

import dev.onmikron.renderEngine.util.Numbers;
import org.lwjgl.BufferUtils;

import java.nio.FloatBuffer;

/**
 * Where something is, which way round, how large and how see-through, compared to how it was designed. {@link Animations#apply} changes
 * it; what is said later comes on top of what was said before. Distances are to the right and down in interface units on the
 * screen, and east, up and south in blocks in the world. It turns and grows around its middle, unless {@link #around} says otherwise.
 */
public final class Pose {
    /** On the screen the viewer is that many times as far away as the thing is large. */
    private static final float VIEWER = 3.0F;
    /** What is tilted on the screen is this flat, or items in it, which the game puts far before the rest, would swing around. */
    private static final float FLAT = 0.01F;
    private static final FloatBuffer BUFFER = BufferUtils.createFloatBuffer(16);

    private float opacity = 1.0F;
    private float x;
    private float y;
    private float z;
    private float sizeX = 1.0F;
    private float sizeY = 1.0F;
    private float sizeZ = 1.0F;
    private float unfolded = 1.0F;
    /** Row after row, or null if it is not turned. */
    private float[] turned;
    private boolean tilted;
    /** See {@link #turn}: which axis that is depends on where it is drawn. */
    private float turn;
    private float pivotX;
    private float pivotY;
    private float pivotZ;

    public Pose() {
    }

    Pose(float opacity, float x, float y, float z, float size, float unfolded) {
        this.opacity = opacity;
        this.x = x;
        this.y = y;
        this.z = z;
        this.sizeX = size;
        this.sizeY = size;
        this.sizeZ = size;
        this.unfolded = unfolded;
    }

    // ---------------------------------------------------------------- for an animation of one's own

    public Pose move(float x, float y) {
        return move(x, y, 0.0F);
    }

    public Pose move(float x, float y, float z) {
        this.x += x;
        this.y += y;
        this.z += z;
        return this;
    }

    /** In degrees the way that suits where it is: clockwise on the screen, like a carousel in the world. */
    public Pose turn(float degrees) {
        this.turn += degrees;
        return this;
    }

    /** In degrees around the axis to the right; on the screen it tilts backwards. */
    public Pose turnX(float degrees) {
        this.tilted = true;
        return turned(degrees, 1, 2);
    }

    /** In degrees around the upright axis; on the screen it turns like a door in its middle. */
    public Pose turnY(float degrees) {
        this.tilted = true;
        return turned(degrees, 2, 0);
    }

    /** In degrees around the axis towards the viewer, or the south. */
    public Pose turnZ(float degrees) {
        return turned(degrees, 0, 1);
    }

    /** That many times as large. */
    public Pose size(float times) {
        return size(times, times, times);
    }

    public Pose size(float x, float y, float z) {
        this.sizeX *= x;
        this.sizeY *= y;
        this.sizeZ *= z;
        return this;
    }

    /** Lets through more: 0.5 is half of what it was. */
    public Pose opacity(float times) {
        this.opacity = Numbers.clamp(this.opacity * times, 0.0F, 1.0F);
        return this;
    }

    /** Turns and grows around the place that far from its middle, such as the grip of a sword. */
    public Pose around(float x, float y, float z) {
        this.pivotX = x;
        this.pivotY = y;
        this.pivotZ = z;
        return this;
    }

    private Pose turned(float degrees, int from, int to) {
        float sin = (float) Math.sin(Math.toRadians(degrees));
        float cos = (float) Math.cos(Math.toRadians(degrees));
        float[] now = this.turned == null ? new float[]{1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F, 1.0F} : this.turned;
        for (int row = 0; row < 9; row += 3) {
            float a = now[row + from];
            float b = now[row + to];
            now[row + from] = a * cos + b * sin;
            now[row + to] = b * cos - a * sin;
        }
        this.turned = now;
        return this;
    }

    /** That one on top of this one. */
    Pose and(Pose other) {
        move(other.x, other.y, other.z).size(other.sizeX, other.sizeY, other.sizeZ).opacity(other.opacity).turn(other.turn);
        this.unfolded *= other.unfolded;
        this.tilted |= other.tilted;
        if (other.turned != null) {
            this.turned = this.turned == null ? other.turned.clone() : times(this.turned, other.turned);
        }
        if (other.pivotX != 0.0F || other.pivotY != 0.0F || other.pivotZ != 0.0F) {
            around(other.pivotX, other.pivotY, other.pivotZ);
        }
        return this;
    }

    // ---------------------------------------------------------------- what came out

    /** From 0 to 1. */
    public float opacity() {
        return this.opacity;
    }

    public float x() {
        return this.x;
    }

    public float y() {
        return this.y;
    }

    public float z() {
        return this.z;
    }

    /** 1 as designed. */
    public float size() {
        return this.sizeX;
    }

    /** The part of its height that shows, for what opens from its top edge on the screen. */
    public float unfolded() {
        return this.unfolded;
    }

    /** Whether nothing but its place and size, the same in all directions, is changed. */
    public boolean isStraight() {
        return this.turned == null && this.turn == 0.0F && this.sizeX == this.sizeY && this.sizeY == this.sizeZ
                && this.pivotX == 0.0F && this.pivotY == 0.0F && this.pivotZ == 0.0F;
    }

    public boolean isGone() {
        return this.opacity <= 0.0F || this.sizeX == 0.0F || this.sizeY == 0.0F || this.unfolded <= 0.0F;
    }

    /** In the world: from where a thing around that middle was designed to where it is. Column after column. */
    public float[] inWorld(float middleX, float middleY, float middleZ) {
        return matrix(middleX, middleY, middleZ, 2, 0, 1.0F, 0.0F);
    }

    /** The same on the screen. @param large its longer side */
    public float[] onScreen(float middleX, float middleY, float large) {
        return matrix(middleX, middleY, 0.0F, 0, 1, this.tilted ? FLAT : 1.0F, this.tilted ? 1.0F / (VIEWER * Math.max(1.0F, large)) : 0.0F);
    }

    /** For {@code multMatrix}; the same buffer each time. */
    public static FloatBuffer buffer(float[] matrix) {
        BUFFER.clear();
        BUFFER.put(matrix).flip();
        return BUFFER;
    }

    private static float[] times(float[] a, float[] b) {
        float[] both = new float[9];
        for (int i = 0; i < 9; i++) {
            int row = i / 3 * 3;
            both[i] = a[row] * b[i % 3] + a[row + 1] * b[i % 3 + 3] + a[row + 2] * b[i % 3 + 6];
        }
        return both;
    }

    private float[] matrix(float cx, float cy, float cz, int from, int to, float deep, float nearer) {
        float[] r = new Pose().turned(this.turn, from, to).turned;
        if (this.turned != null) {
            r = times(r, this.turned);
        }
        float[] size = {this.sizeX, this.sizeY, this.sizeZ * deep};
        float[] pivot = {this.pivotX, this.pivotY, this.pivotZ};
        float[] middle = {cx, cy, cz};
        float[] moved = {this.x, this.y, this.z};
        float[] m = new float[16];
        m[15] = 1.0F;
        for (int row = 0; row < 3; row++) {
            float at = pivot[row];
            for (int column = 0; column < 3; column++) {
                float value = r[row * 3 + column] * size[column];
                m[column * 4 + row] = value;
                at -= value * (middle[column] + pivot[column]);
            }
            m[12 + row] = at;
        }
        if (nearer != 0.0F) {
            // What comes towards the viewer gets larger.
            for (int column = 0; column < 4; column++) {
                m[column * 4 + 3] = (column == 3 ? 1.0F : 0.0F) - m[column * 4 + 2] * nearer;
            }
        }
        // Back to its place, which has to come after that.
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 3; row++) {
                m[column * 4 + row] += (middle[row] + moved[row]) * m[column * 4 + 3];
            }
        }
        return m;
    }
}
