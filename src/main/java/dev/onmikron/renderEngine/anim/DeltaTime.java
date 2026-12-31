package dev.onmikron.renderEngine.anim;

import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;

/** Seconds from picture to picture, as fast as the {@link RenderStyle} wants. For many parts that move together, such as particles. */
public final class DeltaTime {
    private static final float MAX_DELTA = 0.05F;

    private long lastNanos = -1L;
    private float deltaSeconds;

    public float update() {
        long now = RenderStyle.nanos();
        if (this.lastNanos < 0L) {
            this.lastNanos = now;
            this.deltaSeconds = 0.0F;
            return 0.0F;
        }
        float dt = (now - this.lastNanos) / 1_000_000_000.0F;
        this.lastNanos = now;
        this.deltaSeconds = Numbers.clamp(dt, 0.0F, MAX_DELTA);
        return this.deltaSeconds;
    }

    public float get() {
        return this.deltaSeconds;
    }

    public void reset() {
        this.lastNanos = -1L;
        this.deltaSeconds = 0.0F;
    }
}
