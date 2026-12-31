package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.world.BlockStyle;

/** What also works without raytracing, for every graphics card. The raytracing has its own of both. */
public final class PlainPart extends VisualPart {
    public PlainPart() {
        super("Without raytracing", Needs.NOTHING);
        show(BlockStyle.LAMPS, "Colored light", "Hits, wings and other effects light up the blocks around them", "");
        show(BlockStyle.LAMP_STRENGTH, "Light strength", "How bright that is", "%");
        show(BlockStyle.WIND, "Wind", "Leaves, plants and water move", "");
        show(BlockStyle.WIND_STRENGTH, "Wind strength", "How far they move", "%");
        when(() -> !Visuals.isTraced(), "Raytracing does this itself", BlockStyle.LAMPS, BlockStyle.WIND);
        when(() -> !Visuals.isTraced() && BlockStyle.LAMPS.get(), "Colored light is off", BlockStyle.LAMP_STRENGTH);
        when(() -> !Visuals.isTraced() && BlockStyle.WIND.get(), "Wind is off", BlockStyle.WIND_STRENGTH);
    }
}
