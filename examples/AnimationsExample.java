package dev.onmikron.example;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Easing;
import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import java.util.List;

/** The ways to come and go side by side, each shown and hidden again and again. */
public final class AnimationsExample extends RenderEffect {
    private static final float WIDTH = 112.0F;
    private static final float HEIGHT = 40.0F;
    private static final int ROUND = 45; // ticks
    private static final int SHOWN = 28; // ticks of those

    /** One animation with the code that makes it. */
    private static final class Sample {
        private final String code;
        private final Animations animation;
        private final Smooth bar;

        private Sample(String code, Animations animation, Smooth bar) {
            this.code = code;
            this.animation = animation;
            this.bar = bar;
        }

        private Sample(String code, Animations animation) {
            this(code, animation, new Smooth(5.0F));
        }
    }

    private final List<Sample> samples = ImmutableList.of(
            new Sample("fade()", Animations.of(0.35F).fade()),
            new Sample("slide(0, 20)", Animations.of(0.35F).fade().slide(0.0F, 20.0F)),
            new Sample("slide(-30, 0)", Animations.of(0.35F).fade().slide(-30.0F, 0.0F)),
            new Sample("grow()", Animations.of(0.35F).grow()),
            new Sample("ease(OUT_BACK)", Animations.of(0.35F).fade().grow(0.5F).ease(Easing.OUT_BACK)),
            new Sample("unfold()", Animations.of(0.35F).unfold()));
    private int ticks;

    @Override
    public void tick() {
        this.ticks++;
    }

    @Override
    public void draw2D(Screen screen) {
        float left = screen.width() * 0.5F - WIDTH * 1.5F - 16.0F;
        float top = screen.height() * 0.5F - HEIGHT - 28.0F;
        for (int i = 0; i < this.samples.size(); i++) {
            Sample sample = this.samples.get(i);
            float x = left + i % 3 * (WIDTH + 16.0F);
            float y = top + i / 3 * (HEIGHT + 36.0F);
            int time = this.ticks - i * 2; // one after another
            boolean shown = time >= 0 && time % ROUND < SHOWN;

            screen.centered(sample.code, x + WIDTH * 0.5F, y + HEIGHT + 5.0F, 9.0F, 0xFFFFFFFF);
            float filled = sample.bar.to(shown ? 0.85F : 0.0F);
            screen.animated(sample.animation, shown, x, y, WIDTH, HEIGHT, () -> {
                screen.panel(x, y, WIDTH, HEIGHT);
                screen.text("RenderEngine", x + 8.0F, y + 8.0F);
                screen.bar(x + 8.0F, y + 27.0F, WIDTH - 16.0F, 4.0F, filled);
            });
        }
    }

    @Override
    public void clear() {
        this.ticks = 0;
    }
}
