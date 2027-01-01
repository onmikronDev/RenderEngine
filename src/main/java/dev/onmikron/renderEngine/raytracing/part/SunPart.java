package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Shadows of the sun and the moon. */
public final class SunPart extends VisualPart {
    public final BooleanSetting on = toggle("Sun shadows", true, "Shadows", "Blocks, players and mobs keep the sun and the moon away");
    public final NumberSetting strength = percent("Shadow strength", 85, 100, "Shadow strength", "How dark they are, and how bright it is beside them");

    public final BooleanSetting leaves = toggle("Light through leaves", true, "Light through leaves", "The sun shines through the holes in them, instead of full blocks of shadow");

    public SunPart() {
        super("Raytracing", Needs.RAYS);
        when(this.on::get, "Shadows are off", this.strength, this.leaves);
    }
}
