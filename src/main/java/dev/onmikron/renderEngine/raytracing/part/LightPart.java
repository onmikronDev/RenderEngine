package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.NumberSetting;

/** Light from around and in the air. */
public final class LightPart extends VisualPart {
    public final NumberSetting bounce = percent("Bounced light", 80, 100, "Bounced light", "Between blocks, with their color, and from lamps");
    public final NumberSetting beams = percent("Sun beams", 25, 100, "Sun beams", "Light in the air");

    public LightPart() {
        super("Raytracing", Needs.RAYS);
    }
}
