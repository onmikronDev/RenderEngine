package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.ModeSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Fog that lies on the ground, see {@link dev.onmikron.renderEngine.raytracing.world.Mist Mist}. */
public final class FogPart extends VisualPart {
    public static final String MORNING = "Morning";
    public static final String MORNING_AND_RAIN = "Morning and rain";

    public final BooleanSetting on = toggle("Volumetric fog", false, "Volumetric fog", "Drifts over the ground and glows around lamps. Not in houses and caves");
    public final ModeSetting when = choice("Fog time", "When", "At which time it is there", "Always", MORNING, MORNING_AND_RAIN);
    public final NumberSetting density = percent("Fog density", 35, 100, "Density", "How thick it is");
    public final NumberSetting top = number("Fog top", 75, 10, 200, 1, "", "Top", "Up to which height it reaches, in blocks");
    public final NumberSetting patches = percent("Fog patches", 60, 100, "Patches", "How uneven it is, 0 for the same everywhere");
    public final NumberSetting speed = percent("Fog speed", 50, 200, "Speed", "How fast it drifts");
    public final NumberSetting sun = percent("Fog sunlight", 60, 200, "Sunlight", "How much the sun shines in it");
    public final NumberSetting lamps = percent("Fog lamps", 60, 200, "Lamps", "How much it glows around lamps");

    public FogPart() {
        super("Fog", Needs.RAYS);
        when(this.on::get, "Volumetric fog is off", this.when, this.density, this.top, this.patches, this.speed, this.sun, this.lamps);
    }
}
