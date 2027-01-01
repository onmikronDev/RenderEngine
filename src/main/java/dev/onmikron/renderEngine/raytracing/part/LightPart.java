package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Light from around and in the air. */
public final class LightPart extends VisualPart {
    public final NumberSetting bounce = percent("Bounced light", 80, 100, "Bounced light", "Between blocks, with their color, and from lamps");
    public final NumberSetting corners = percent("Corner shade", 50, 100, "Corner shade", "Darker where little light reaches, as beside walls and below trees");
    public final NumberSetting beams = percent("Sun beams", 25, 100, "Sun beams", "Light in the air");

    public final BooleanSetting held = toggle("Light in the hand", true, "Light in the hand", "Torches, glowstone, lava and the like shine while a player holds them");
    public final NumberSetting heldStrength = percent("Hand light strength", 100, 200, "Hand light", "How far and how bright");

    public LightPart() {
        super("Raytracing", Needs.RAYS);
        when(this.held::get, "Light in the hand is off", this.heldStrength);
        when(() -> this.bounce.getInt() > 0, "Bounced light is off", this.corners);
    }
}
