package dev.onmikron.renderEngine.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

import java.util.ArrayDeque;
import java.util.Deque;

public final class ScissorStack {
    private static final Deque<Rect> STACK = new ArrayDeque<>();

    /** What {@link #moved} does to the places given here. */
    private static float size = 1.0F;
    private static float right;
    private static float down;

    private ScissorStack() {
    }

    public static void push(float x, float y, float width, float height) {
        Batch2D.flush();
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution sr = new ScaledResolution(mc);
        float scale = sr.getScaleFactor() * UiScale.current();
        x = x * size + right;
        y = y * size + down;
        width *= size;
        height *= size;

        int px = Math.round(x * scale);
        int py = mc.displayHeight - Math.round((y + height) * scale);
        int pw = Math.max(0, Math.round((x + width) * scale) - px);
        int ph = Math.max(0, mc.displayHeight - Math.round(y * scale) - py);

        Rect next = new Rect(px, py, pw, ph);
        if (!STACK.isEmpty()) {
            next = intersect(STACK.peek(), next);
        }

        STACK.push(next);
        apply(next);
    }

    /** The same in pixels of what is drawn on, from the lower left. */
    public static void pushPixels(int left, int bottom, int width, int height) {
        Batch2D.flush();
        Rect next = new Rect(left, bottom, width, height);
        if (!STACK.isEmpty()) {
            next = intersect(STACK.peek(), next);
        }
        STACK.push(next);
        apply(next);
    }

    public static void pop() {
        Batch2D.flush();
        STACK.poll();
        if (STACK.isEmpty()) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        } else {
            apply(STACK.peek());
        }
    }

    /** While that runs, places are that many times as far from the top left and then moved, as the matrix does it with what is drawn. */
    public static void moved(float scale, float x, float y, Runnable drawing) {
        float sizeBefore = size;
        float rightBefore = right;
        float downBefore = down;
        right += x * size;
        down += y * size;
        size *= scale;
        try {
            drawing.run();
        } finally {
            size = sizeBefore;
            right = rightBefore;
            down = downBefore;
        }
    }

    /** What is around it was moved in interface units, see {@link UiScale#without}. */
    public static void inGameUnits(Runnable drawing) {
        float rightBefore = right;
        float downBefore = down;
        right *= UiScale.get();
        down *= UiScale.get();
        try {
            drawing.run();
        } finally {
            right = rightBefore;
            down = downBefore;
        }
    }

    /** Whether places are not where they are given now. */
    public static boolean isMoved() {
        return size != 1.0F || right != 0.0F || down != 0.0F;
    }

    /** The part of the screen that is drawn on: left, bottom, width and height in pixels; null for all of it. */
    public static int[] part() {
        Rect rect = STACK.peek();
        return rect == null ? null : new int[]{rect.x, rect.y, rect.width, rect.height};
    }

    /** After an error: nothing is cut off any more. */
    public static void clear() {
        size = 1.0F;
        right = 0.0F;
        down = 0.0F;
        STACK.clear();
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    /** Whether only a part of the screen is drawn on. */
    public static boolean isClipping() {
        return !STACK.isEmpty();
    }

    private static void apply(Rect rect) {
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(rect.x, rect.y, rect.width, rect.height);
    }

    private static Rect intersect(Rect a, Rect b) {
        int x1 = Math.max(a.x, b.x);
        int y1 = Math.max(a.y, b.y);
        int x2 = Math.min(a.x + a.width, b.x + b.width);
        int y2 = Math.min(a.y + a.height, b.y + b.height);
        return new Rect(x1, y1, Math.max(0, x2 - x1), Math.max(0, y2 - y1));
    }

    private static final class Rect {
        private final int x;
        private final int y;
        private final int width;
        private final int height;

        private Rect(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
