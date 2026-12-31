package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

public final class LavaPart extends VisualPart {
    public final BooleanSetting on = toggle("Molten lava", true, "Molten lava", "Dark crust with glowing cracks that flows, instead of the game's own");
    public final NumberSetting glow = percent("Lava glow", 100, 200, "Lava glow", "How bright it is");
    public final NumberSetting reflections = percent("Lava reflections", 100, 100, "Lava reflections", "What is around shows on it, with raytracing");
    public final NumberSetting heat = percent("Lava heat", 50, 100, "Heat haze", "The air above it trembles");

    public LavaPart() {
        super("Lava", Needs.GRAPHICS);
        when(this.on::get, "Molten lava is off", this.glow, this.heat);
        when(() -> this.on.get() && Visuals.RAYS.get(), "Molten lava or raytracing is off", this.reflections);
    }

    @Override
    public void reflect(Reflections to) {
        to.strength("uLavaMirror", to.hasLava ? share(this.reflections) : 0.0F).set("uLava", this.on.get()).set("uLavaGlow", share(this.glow));
    }
}
