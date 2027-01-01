package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.anim.Moment;

/** An effect of one's own, with a shader that reads what was drawn: example/hologram.fsh. */
public final class Hologram extends Effects {
    private static final int COLOR = 0xFF40E0FF;

    public Hologram() {
        glow(COLOR, 10.0F);
    }

    @Override
    protected void apply(Surface surface, Moment now) {
        surface.shader("example/hologram.fsh", values -> values.color("uHologram", COLOR));
        surface.opacity(0.85F + 0.15F * (float) Math.sin(now.seconds() * 3.0F));
    }
}
