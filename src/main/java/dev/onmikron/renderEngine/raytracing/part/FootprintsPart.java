package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** What feet leave, see {@link dev.onmikron.renderEngine.raytracing.world.Footprints Footprints}. */
public final class FootprintsPart extends VisualPart {
    public final BooleanSetting on = toggle("Footprints", true, "Footprints", "In snow, sand and earth, and wet ones from water");
    public final NumberSetting seconds = number("Footprint time", 40, 5, 120, 5, " s", "Time", "How long they stay");
    public final NumberSetting strength = percent("Footprint strength", 70, 100, "Strength", "How deep they look");

    public FootprintsPart() {
        super("Ground", Needs.GRAPHICS);
        when(this.on::get, "Footprints are off", this.seconds, this.strength);
    }
}
