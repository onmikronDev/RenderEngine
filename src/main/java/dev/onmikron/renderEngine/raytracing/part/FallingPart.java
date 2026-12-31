package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Rain on its way down, which {@link dev.onmikron.renderEngine.raytracing.world.Rain Rain} draws. */
public final class FallingPart extends VisualPart {
    public final BooleanSetting on = toggle("Falling rain", true, "Rain drops", "Single drops with the light around them, instead of the game's own rain");
    public final NumberSetting amount = percent("Rain amount", 100, 200, "Amount", "How many there are");
    public final BooleanSetting splashes = toggle("Rain splashes", true, "Splashes", "Where drops land, also on players and mobs, and what drips from roofs");
    final BooleanSetting streams = toggle("Water on walls", true, "Water on walls", "Runs down outside, with raytracing");
    public final BooleanSetting lens = toggle("Drops on the camera", false, "Drops on the camera", "Only where rain reaches you");

    public FallingPart() {
        super("Falling rain", Needs.GRAPHICS);
        when(() -> this.on.get() || this.splashes.get(), "Drops and splashes are off", this.amount);
        when(() -> Visuals.RAYS.get() && Visuals.WEATHER.rain.get(), "Raytracing or its rain is off", this.streams);
    }

    @Override
    public void reflect(Reflections to) {
        to.set("uStreams", this.streams.get());
    }
}
