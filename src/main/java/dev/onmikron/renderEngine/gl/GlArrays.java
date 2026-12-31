package dev.onmikron.renderEngine.gl;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL45;

import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/** OpenGL with arrays, which LWJGL 2 only takes as buffers. */
public final class GlArrays {
    private GlArrays() {
    }

    public static FloatBuffer floats(float... values) {
        FloatBuffer buffer = BufferUtils.createFloatBuffer(values.length);
        buffer.put(values);
        buffer.flip();
        return buffer;
    }

    public static IntBuffer ints(int... values) {
        IntBuffer buffer = BufferUtils.createIntBuffer(values.length);
        buffer.put(values);
        buffer.flip();
        return buffer;
    }

    /** Fills the array. */
    public static void getFloats(int name, float[] to) {
        FloatBuffer buffer = BufferUtils.createFloatBuffer(16); // LWJGL wants room for the largest answer
        GL11.glGetFloat(name, buffer);
        buffer.get(to);
    }

    /** Fills the array. */
    public static void getInts(int name, int[] to) {
        IntBuffer buffer = BufferUtils.createIntBuffer(16);
        GL11.glGetInteger(name, buffer);
        buffer.get(to);
    }

    public static void clipPlane(int plane, double... equation) {
        DoubleBuffer buffer = BufferUtils.createDoubleBuffer(4);
        buffer.put(equation);
        buffer.flip();
        GL11.glClipPlane(plane, buffer);
    }

    public static void light(int light, int name, float... values) {
        GL11.glLight(light, name, floats(values));
    }

    public static void uniformMatrix4(int place, float[] matrix) {
        GL20.glUniformMatrix4(place, false, floats(matrix));
    }

    public static void uniform4(int place, float[] values) {
        GL20.glUniform4(place, floats(values));
    }

    public static void clearFramebuffer(int framebuffer, int what, float... value) {
        GL45.glClearNamedFramebuffer(framebuffer, what, 0, floats(value));
    }

    public static void deleteTextures(int... textures) {
        GL11.glDeleteTextures(ints(textures));
    }
}
