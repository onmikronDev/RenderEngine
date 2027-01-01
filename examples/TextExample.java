package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.style.Corner;
import dev.onmikron.renderEngine.text.Text;
import dev.onmikron.renderEngine.text.TextFont;

/** The example of docs/TEXT.md: text that fits into its room, and other fonts. */
public final class TextExample extends RenderEffect {
    private static final String LONG = "Ação, coração, pão e maçã: um texto comprido que continua na linha de baixo sem sair do painel.";

    /** Every computer has one of that name; that of any other font, a file or a link does it too. */
    private final TextFont other = TextFont.of("Serif");

    @Override
    public void draw2D(Screen screen) {
        // The box changes its size, and the text with it.
        float w = 110.0F + 30.0F * (float) Math.sin(System.currentTimeMillis() / 900.0D);
        screen.panel(Corner.LEFT, 8.0F, 0.0F, panel -> {
            panel.text(Text.of("wrap").size(7.0F).color(0xFF8A90A0));
            panel.text(Text.of(LONG).wrap(w));
            panel.text(Text.of("resize").size(7.0F).color(0xFF8A90A0));
            panel.text(Text.of("Um nome comprido").resize(w));
            panel.text(Text.of("autoResize").size(7.0F).color(0xFF8A90A0));
            panel.custom(w, 40.0F, (at, x, y, wide, high) -> at.text(Text.of("Vitória épica!").autoResize(wide, high).centered(), x, y));
        });
        screen.panel(Corner.RIGHT, 8.0F, 0.0F, panel -> {
            panel.text(Text.of("Google Sans: ÁÉÍÓÚ ãõç"));
            panel.text(Text.of("Minecraft: ÁÉÍÓÚ ãõç").font(TextFont.MINECRAFT));
            panel.text(Text.of(this.other.name() + ": ÁÉÍÓÚ ãõç").font(this.other));
            panel.text(Text.of(this.other.name() + ": 20").font(this.other).size(20.0F));
        });
    }
}
