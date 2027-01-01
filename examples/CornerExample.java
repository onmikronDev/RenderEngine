package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.style.Corner;

/** The example of docs/SCREEN.md: a panel in each corner, at each edge and in the middle. */
public final class CornerExample extends RenderEffect {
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
}
