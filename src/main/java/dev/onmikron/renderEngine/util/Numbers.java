package dev.onmikron.renderEngine.util;

/** What {@code Math} only has in newer versions of Java. */
public final class Numbers {
    private Numbers() {
    }

    /** The number, or the end that it is beyond. */
    public static int clamp(int value, int min, int max) {
        return Math.min(max, Math.max(value, min));
    }

    public static int clamp(long value, int min, int max) {
        return (int) Math.min(max, Math.max(value, min));
    }

    public static float clamp(float value, float min, float max) {
        return Math.min(max, Math.max(value, min));
    }

    public static double clamp(double value, double min, double max) {
        return Math.min(max, Math.max(value, min));
    }
}
