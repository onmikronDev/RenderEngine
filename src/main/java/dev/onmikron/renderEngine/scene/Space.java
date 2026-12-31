package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.util.Buffers;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;

/**
 * Where what the game draws next is, such as the item in the hand: moves, turns and sizes it. What is called first is the
 * outermost. For hooks in the game's models; effects say their place to the {@link Scene} instead.
 */
public final class Space {
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final DoubleBuffer PLANE = BufferUtils.createDoubleBuffer(4);

    private Space() {
    }

    public static void move(double x, double y, double z) {
        GlStateManager.translate(x, y, z);
    }

    public static void turn(float degrees, float x, float y, float z) {
        GlStateManager.rotate(degrees, x, y, z);
    }

    /** Around that place instead of the origin. */
    public static void turnAround(float x, float y, float z, float degrees, float axisX, float axisY, float axisZ) {
        move(x, y, z);
        turn(degrees, axisX, axisY, axisZ);
        move(-x, -y, -z);
    }

    public static void size(float size) {
        size(size, size, size);
    }

    public static void size(float x, float y, float z) {
        GlStateManager.scale(x, y, z);
    }

    /** What is moved in there does not move what comes after. */
    public static void within(Runnable drawing) {
        GlStateManager.pushMatrix();
        try {
            drawing.run();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    /** The same around the origin, as if nothing had been moved before: for working out places with {@link #matrix}. */
    public static void fresh(Runnable drawing) {
        within(() -> {
            GlStateManager.loadIdentity();
            drawing.run();
        });
    }

    /** Only what is on that side of a plane along the x axis: where {@code y * a + z * b + distance} is more than 0. */
    public static void cut(float a, float b, float distance, Runnable drawing) {
        GL11.glEnable(GL11.GL_CLIP_PLANE0);
        try {
            PLANE.clear();
            PLANE.put(0.0D).put(a).put(b).put(distance).flip();
            GL11.glClipPlane(GL11.GL_CLIP_PLANE0, PLANE);
            drawing.run();
        } finally {
            GL11.glDisable(GL11.GL_CLIP_PLANE0);
        }
    }

    /** What the game draws next has the colors of its textures. */
    public static void untinted() {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** What was moved so far, column by column. Waits for the graphics card's driver, so not for every picture. */
    public static float[] matrix() {
        float[] matrix = new float[16];
        MATRIX.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MATRIX);
        Buffers.read(MATRIX, matrix);
        return matrix;
    }
}
