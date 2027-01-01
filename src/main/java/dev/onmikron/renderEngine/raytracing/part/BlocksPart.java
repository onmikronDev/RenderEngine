package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.ModeSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** What else blocks do than to show in water, glass and puddles as they are. The first two only on those of {@link dev.onmikron.renderEngine.raytracing.world.Shine Shine}. */
public final class BlocksPart extends VisualPart {
    private static final String OFF = "Off";
    private static final String MIRROR = "Mirror";
    private static final String LIGHTS = "Lights only";
    private static final String IN_WATER = "In water";
    private static final String ALL = "All";

    private final ModeSetting mode = choice("Block reflections", "Blocks",
            "Metal, gems and polished stone shine, or only show lamps. In water: blocks as bright as lamps there", OFF, MIRROR, LIGHTS, IN_WATER, ALL);
    private final NumberSetting strength = percent("Block reflection strength", 50, 100, "Strength of blocks", "How much of it there is");

    public BlocksPart() {
        super("Raytracing", Needs.RAYS);
        when(() -> !this.mode.is(OFF), "Blocks are off", this.strength);
    }

    @Override
    public void reflect(Reflections to) {
        to.strength("uBlocks", in(MIRROR)).strength("uLights", in(LIGHTS)).set("uBright", in(IN_WATER));
    }

    /** How much metal, gems and polished stone shine, and show the visuals of modules. */
    public float mirrors() {
        return in(MIRROR);
    }

    /** How strong that one is, 0 while another is chosen. */
    private float in(String which) {
        return this.mode.is(which) || this.mode.is(ALL) ? share(this.strength) : 0.0F;
    }
}
