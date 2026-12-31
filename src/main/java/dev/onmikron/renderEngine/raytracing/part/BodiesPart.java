package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Players, mobs and what modules draw, in reflections. {@link dev.onmikron.renderEngine.raytracing.world.Mirror Mirror} draws most of it. */
public final class BodiesPart extends VisualPart {
    public final BooleanSetting on = toggle("Reflect entities", true, "Players and mobs", "In water, glass and puddles, you too");
    public final BooleanSetting visuals = toggle("Reflect my visuals", true, "My visuals", "Pets, halo, wings, ESP and the rest show in water, glass and puddles too");
    public final NumberSetting strength = percent("Reflected visuals", 80, 100, "Strength of my visuals", "How bright they are there");

    public BodiesPart() {
        super("Raytracing", Needs.RAYS);
        when(this.visuals::get, "They are not reflected", this.strength);
    }

    @Override
    public void reflect(Reflections to) {
        to.set("uEntities", this.on.get());
    }
}
