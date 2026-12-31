package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Wet and icy ground. */
public final class WeatherPart extends VisualPart {
    final BooleanSetting rain = toggle("Rain reflections", true, "Wet ground", "Wet ground with puddles where it rains");
    final NumberSetting depth = percent("Puddle depth", 100, 200, "Puddle depth", "How high the water stands on the ground, 0 for flat");
    final BooleanSetting drops = toggle("Water drops", true, "Water drops", "Rings where rain falls, and drops that run down glass");
    final BooleanSetting snow = toggle("Snow reflections", true, "Icy ground", "Icy ground that glitters where it snows");
    public final BooleanSetting thunder = toggle("Thunder reflections", true, "Thunder", "Lightning flashes in all reflections");
    public final NumberSetting strength = percent("Weather strength", 100, 200, "Weather strength", "How much wet and icy ground shows");

    public WeatherPart() {
        super("Raytracing", Needs.RAYS);
        when(this.rain::get, "Wet ground is off", this.depth, this.drops);
        when(() -> this.rain.get() || this.snow.get(), "Rain and snow are off", this.strength);
    }

    @Override
    public void reflect(Reflections to) {
        float share = share(this.strength);
        to.strength("uRain", this.rain.get() ? to.wet * share : 0.0F).strength("uPool", puddles(to.pool))
                .strength("uSnow", this.snow.get() ? to.wet * share : 0.0F).set("uDeep", share(this.depth)).set("uDrops", this.drops.get());
    }

    /** How much of the water on the ground reflections show. */
    public float puddles(float pool) {
        return this.rain.get() ? pool * Math.min(1.0F, share(this.strength)) : 0.0F;
    }

    /** Whether the ground has rings where drops land. */
    public boolean hasRings() {
        return this.rain.get() && this.strength.getInt() > 0 && this.drops.get();
    }
}
