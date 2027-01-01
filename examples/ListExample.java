package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;

import java.util.ArrayList;
import java.util.List;

/** The example of docs/ANIMATIONS.md: rows that slide in, and close up when one of them goes. */
public final class ListExample extends RenderEffect {
    private static final float ROW = 14.0F;

    public final List<String> names = new ArrayList<>();
    private final Animations rows = Animations.of(0.2F).fade().slide(20.0F, 0.0F);

    @Override
    public void draw2D(Screen screen) {
        screen.animatedList(this.rows, this.names, 10.0F, 200.0F, 90.0F, ROW, name -> {
            screen.panel(0.0F, 0.0F, 90.0F, ROW);
            screen.text(name, 4.0F, 2.0F);
        });
    }
}
