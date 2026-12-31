package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

public final class GlassPart extends VisualPart {
    public final BooleanSetting on = toggle("Glass reflections", true, "Glass", "Glass, panes and ice show what is around them");
    public final NumberSetting strength = percent("Glass strength", 100, 200, "Glass strength", "How much of it they show, most of it from the side");

    public GlassPart() {
        super("Raytracing", Needs.RAYS);
        when(this.on::get, "Glass reflections are off", this.strength);
    }

    @Override
    public void reflect(Reflections to) {
        to.strength("uGlass", to.hasGlass && this.on.get() ? share(this.strength) : 0.0F);
    }
}
