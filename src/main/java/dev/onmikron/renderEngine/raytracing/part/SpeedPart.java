package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** What makes raytracing cheaper. All of it is off until someone wants it. */
public final class SpeedPart extends VisualPart {
    public final BooleanSetting auto = toggle("Automatic resolution", false, "Automatic resolution", "Traces fewer pixels while there are less pictures a second than you want. With one graphics card");
    public final NumberSetting target = number("Wanted FPS", 60, 30, 165, 5, " FPS", "Wanted FPS", "What it tries to reach");
    public final BooleanSetting light = toggle("Cheaper light", false, "Cheaper light", "Half the rays for bounced light, and more use of the last pictures. It follows changes more slowly");
    public final BooleanSetting puddles = toggle("Cheaper puddles", false, "Cheaper puddles", "Wet ground shows only the sky, and puddles leave out fine shadows");

    public SpeedPart() {
        super("Speed", Needs.RAYS);
        when(this.auto::get, "Automatic resolution is off", this.target);
    }

    @Override
    public void reflect(dev.onmikron.renderEngine.raytracing.pass.Reflections to) {
        to.set("uThrifty", this.puddles.get());
    }
}
