package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.style.Corner;

/** The example of docs/SCREEN.md: a panel in each corner, and a text that stands on the ground. */
public final class CornerExample extends RenderEffect {
    private final double x;
    private final double y;
    private final double z;

    /** @param x where the text stands, also y and z */
    public CornerExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw2D(Screen screen) {
        for (Corner corner : Corner.values()) {
            // In the middle there is no edge to keep away from.
            float awayX = corner.across() == 0.5F ? 0.0F : 8.0F;
            float awayY = corner.down() == 0.5F ? 0.0F : 8.0F;
            screen.panel(corner, awayX, awayY, panel -> panel.text(corner.name()));
        }
        screen.group(Corner.CENTER, 0.0F, 30.0F, 24.0F, 24.0F, (left, top) -> screen.ring(left + 12.0F, top + 12.0F, 12.0F, 3.0F, 0.7F));
    }

    @Override
    public void draw3D(Scene scene) {
        scene.text("BOTTOM", this.x, this.y, this.z, 0.5D).corner(Corner.BOTTOM);
    }
}
