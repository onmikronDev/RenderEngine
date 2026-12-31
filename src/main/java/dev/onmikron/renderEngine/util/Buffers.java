package dev.onmikron.renderEngine.util;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

/** What buffers only have in newer versions of Java. The position of the one that is given stays where it is. */
public final class Buffers {
    private Buffers() {
    }

    /** A part of it, which shares its memory. */
    public static ByteBuffer slice(ByteBuffer buffer, int from, int length) {
        ByteBuffer part = buffer.duplicate();
        part.clear();
        part.position(from);
        part.limit(from + length);
        return part.slice();
    }

    /** Fills the array from the start of the buffer. */
    public static void read(FloatBuffer buffer, float[] to) {
        FloatBuffer whole = buffer.duplicate();
        whole.clear();
        whole.get(to);
    }

    /** Puts the array at the start of the buffer. */
    public static void write(FloatBuffer buffer, float[] from) {
        FloatBuffer whole = buffer.duplicate();
        whole.clear();
        whole.put(from);
    }

    /** Puts the array at the start of the buffer. */
    public static void write(ByteBuffer buffer, byte[] from) {
        ByteBuffer whole = buffer.duplicate();
        whole.clear();
        whole.put(from);
    }
}
