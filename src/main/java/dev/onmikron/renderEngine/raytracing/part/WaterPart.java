package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

public final class WaterPart extends VisualPart {
    public final BooleanSetting on = toggle("Reflective water", true, "Water", "Lakes and rivers with small waves");
    public final NumberSetting strength = percent("Water strength", 100, 200, "Water strength", "How much of what is around them they show");

    public WaterPart() {
        super("Raytracing", Needs.RAYS);
        when(this.on::get, "Water reflections are off", this.strength);
    }

    @Override
    public void reflect(Reflections to) {
        to.strength("uWater", to.hasGlass && this.on.get() ? share(this.strength) : 0.0F);
    }
}
