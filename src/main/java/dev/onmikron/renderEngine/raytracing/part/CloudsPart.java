package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** The sky, see {@link dev.onmikron.renderEngine.raytracing.world.Clouds Clouds}. */
public final class CloudsPart extends VisualPart {
    public final BooleanSetting on = toggle("Volumetric clouds", true, "Volumetric clouds", "Instead of the game's own");
    public final NumberSetting cover = percent("Cloud cover", 50, 100, "Cover", "How much of the sky they fill");
    public final NumberSetting density = percent("Cloud density", 60, 100, "Density", "How thick they are");
    public final NumberSetting height = number("Cloud height", 190, 100, 400, 5, "", "Height", "Where they begin, in blocks");
    public final NumberSetting wind = percent("Wind", 50, 200, "Wind", "How fast they move");
    public final NumberSetting aurora = percent("Northern lights", 60, 100, "Northern lights", "At night, above the clouds");

    public CloudsPart() {
        super("Sky", Needs.GRAPHICS);
        when(this.on::get, "Volumetric clouds are off", this.cover, this.density, this.height, this.wind, this.aurora);
    }
}
