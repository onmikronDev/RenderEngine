package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.style.Corner;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** The example of docs/SCREEN.md: what there is for the screen, side by side with its name below. */
public final class ScreenExample extends RenderEffect {
    private static final float W = 80.0F;
    private static final float H = 54.0F;
    private static final int COLUMNS = 5;
    private static final int BLUE = 0xFF7AA2F7;
    private static final int VIOLET = 0xFFB070FF;
    private static final int DARK = 0xE0161820;

    private final ItemStack sword = new ItemStack(Items.diamond_sword);

    @Override
    public void draw2D(Screen screen) {
        screen.group(Corner.CENTER, 0.0F, 0.0F, W * COLUMNS, H * 3.0F, (left, top) -> {
            screen.panel(left - 6.0F, top - 4.0F, W * COLUMNS + 12.0F, H * 3.0F + 8.0F);
            // Each has its middle there.
            this.name(screen, left, top, "rect", "frame", "gradient", "strip", "bar",
                    "ring", "arc", "circle", "line", "triangle", "text", "item", "entity", "arrow", "turned");
            float a = top + 20.0F;
            float b = a + H;
            float c = b + H;
            screen.rect(x(left, 0) - 20.0F, a - 10.0F, 40.0F, 20.0F, BLUE);
            screen.frame(x(left, 1) - 20.0F, a - 10.0F, 40.0F, 20.0F, 6.0F, DARK, 1.0F, BLUE);
            screen.gradient(x(left, 2) - 20.0F, a - 10.0F, 40.0F, 20.0F, BLUE, VIOLET, VIOLET, BLUE);
            screen.strip(x(left, 3) - 20.0F, a - 1.0F, 40.0F, 2.0F, 0.0F, BLUE, VIOLET);
            screen.bar(x(left, 4) - 20.0F, a - 2.5F, 40.0F, 5.0F, 0.7F);

            screen.ring(x(left, 0), b, 13.0F, 3.0F, 0.7F);
            screen.arc(x(left, 1), b, 13.0F, 3.0F, -60.0F, 120.0F, BLUE);
            screen.circle(x(left, 2), b, 12.0F, BLUE);
            screen.line(BLUE, x(left, 3) - 20.0F, b + 8.0F, x(left, 3) - 6.0F, b - 8.0F, x(left, 3) + 6.0F, b + 8.0F, x(left, 3) + 20.0F, b - 8.0F);
            screen.triangle(x(left, 4), b - 11.0F, x(left, 4) - 13.0F, b + 10.0F, x(left, 4) + 13.0F, b + 10.0F, BLUE);

            screen.centered("Hello", x(left, 0), c - 7.0F, 14.0F, 0xFFFFFFFF);
            screen.item(this.sword, x(left, 1) - 12.0F, c - 12.0F, 24.0F);
            screen.entity(mc.thePlayer, x(left, 2), c + 16.0F, 16.0F);
            screen.arrow(x(left, 3), c, 0.0F, 45.0F, 12.0F, BLUE, 0xFFFFFFFF);
            screen.turned(x(left, 4), c, 20.0F, 20.0F, 45.0F, BLUE);
        });
    }

    private static float x(float left, int column) {
        return left + (column + 0.5F) * W;
    }

    private void name(Screen screen, float left, float top, String... names) {
        for (int i = 0; i < names.length; i++) {
            screen.centered(names[i], x(left, i % COLUMNS), top + i / COLUMNS * H + 38.0F, 8.0F, 0xFFC8CCD6);
        }
    }
}
