package dev.onmikron.renderEngine.style;

/**
 * A corner, an edge or the middle of the {@link dev.onmikron.renderEngine.screen.Screen Screen}, where something is, such as
 * {@code screen.panel(Corner.TOP_RIGHT, 8, 8, panel -> ...)}.
 */
public enum Corner {
    TOP_LEFT(0.0F, 0.0F),
    TOP(0.5F, 0.0F),
    TOP_RIGHT(1.0F, 0.0F),
    LEFT(0.0F, 0.5F),
    CENTER(0.5F, 0.5F),
    RIGHT(1.0F, 0.5F),
    BOTTOM_LEFT(0.0F, 1.0F),
    BOTTOM(0.5F, 1.0F),
    BOTTOM_RIGHT(1.0F, 1.0F);

    private final float across;
    private final float down;

    Corner(float across, float down) {
        this.across = across;
        this.down = down;
    }

    /** 0 at the left, 0.5 in the middle and 1 at the right. */
    public float across() {
        return this.across;
    }

    /** 0 at the top, 0.5 in the middle and 1 at the bottom. */
    public float down() {
        return this.down;
    }
}
