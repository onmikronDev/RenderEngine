package dev.onmikron.renderEngine.camera;

import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.util.Buffers;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.entity.Entity;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * The matrices of the world's camera. The game asks OpenGL for them where it begins to draw the world, and they are the same until it
 * is done, so whoever needs them later gets them from here: asking again waits until the graphics card's driver has caught up.
 */
public final class CameraMatrices {
    private static final float[] MODEL_VIEW = new float[16];
    private static final float[] PROJECTION = new float[16];
    private static final FloatBuffer BUFFER = GLAllocation.createDirectFloatBuffer(16);
    /** Whether OpenGL has these right now. */
    private static boolean set;

    private CameraMatrices() {
    }

    /** What leads from there back to here. For those that only move, turn and size. */
    public static void invert(float[] m, FloatBuffer to) {
        double a = m[0], b = m[4], c = m[8], d = m[1], e = m[5], f = m[9], g = m[2], h = m[6], i = m[10];
        double all = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g);
        double[] r = {(e * i - f * h) / all, (f * g - d * i) / all, (d * h - e * g) / all,
                (c * h - b * i) / all, (a * i - c * g) / all, (b * g - a * h) / all,
                (b * f - c * e) / all, (c * d - a * f) / all, (a * e - b * d) / all};
        for (int column = 0; column < 3; column++) {
            for (int row = 0; row < 3; row++) {
                to.put(column * 4 + row, (float) r[column * 3 + row]);
            }
            to.put(column * 4 + 3, 0.0F);
        }
        for (int row = 0; row < 3; row++) {
            to.put(12 + row, (float) -(r[row] * m[12] + r[3 + row] * m[13] + r[6 + row] * m[14]));
        }
        to.put(15, 1.0F);
    }

    /** ActiveRenderInfo#updateRenderInfo, which has just asked for them. Shader packs change them in between. */
    public static void remember(FloatBuffer modelView, FloatBuffer projection) {
        Buffers.read(modelView, MODEL_VIEW);
        Buffers.read(projection, PROJECTION);
        set = !PackBridge.isOn();
    }

    /** The exact point that everything is seen from. ActiveRenderInfo#projectViewFromEntity is slightly in front of it. */
    public static Vec3 eye(Entity viewer, double partialTicks) {
        float[] m = MODEL_VIEW;
        // Solves modelview * camera = 0.
        double c0 = m[5] * m[10] - m[9] * m[6];
        double c1 = m[9] * m[2] - m[1] * m[10];
        double c2 = m[1] * m[6] - m[5] * m[2];
        double all = m[0] * c0 + m[4] * c1 + m[8] * c2;
        double tx = -m[12];
        double ty = -m[13];
        double tz = -m[14];
        double x = (tx * c0 + ty * (m[8] * m[6] - m[4] * m[10]) + tz * (m[4] * m[9] - m[8] * m[5])) / all;
        double y = (tx * c1 + ty * (m[0] * m[10] - m[8] * m[2]) + tz * (m[8] * m[1] - m[0] * m[9])) / all;
        double z = (tx * c2 + ty * (m[4] * m[2] - m[0] * m[6]) + tz * (m[0] * m[5] - m[4] * m[1])) / all;
        return new Vec3(viewer.prevPosX + (viewer.posX - viewer.prevPosX) * partialTicks + x,
                viewer.prevPosY + (viewer.posY - viewer.prevPosY) * partialTicks + y,
                viewer.prevPosZ + (viewer.posZ - viewer.prevPosZ) * partialTicks + z);
    }

    /** The world is done. */
    public static void forget() {
        set = false;
    }

    /** While OpenGL has others, such as for a reflection. */
    public static void without(Runnable drawing) {
        boolean before = set;
        set = false;
        try {
            drawing.run();
        } finally {
            set = before;
        }
    }

    /** Those that are set right now. */
    public static void read(float[] modelView, float[] projection) {
        if (set) {
            System.arraycopy(MODEL_VIEW, 0, modelView, 0, 16);
            System.arraycopy(PROJECTION, 0, projection, 0, 16);
        } else {
            ask(modelView, projection);
        }
    }

    /** The one of the model that is set right now. */
    public static void readModelView(FloatBuffer to) {
        if (set) {
            Buffers.write(to, MODEL_VIEW);
        } else {
            GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, to);
        }
    }

    /** Asks OpenGL. */
    static void ask(float[] modelView, float[] projection) {
        GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, BUFFER);
        Buffers.read(BUFFER, modelView);
        GL11.glGetFloatv(GL11.GL_PROJECTION_MATRIX, BUFFER);
        Buffers.read(BUFFER, projection);
    }
}
