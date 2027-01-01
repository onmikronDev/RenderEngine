package dev.onmikron.example;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import java.util.List;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** The same animation with one effect after another, each on a model and on a shape: side by side from west to east. */
public final class EffectsExample extends RenderEffect {
    private static final double BETWEEN = 1.9D;

    private static final class Sample {
        private final String name;
        private final Effects effect;

        private Sample(String name, Effects effect) {
            this.name = name;
            this.effect = effect;
        }
    }

    private final List<Sample> samples = ImmutableList.of(
            new Sample("blur + outline", Effects.of().blur(14.0F).outline(0xFFFFFFFF, 2.0F)),
            new Sample("glow", Effects.of().glow(14.0F)),
            new Sample("gradient", Effects.of().gradient(0xFFFF4080, 0xFF4080FF)),
            new Sample("Hologram", new Hologram()),
            new Sample("tint + shadow", Effects.of().tint(0xFFFF3030).shadow(14.0F)),
            new Sample("opacity", Effects.of().opacity(0.4F)));
    private final Animations spin = new SwordSpin(0.1F);
    private final ItemStack sword = new ItemStack(Items.diamond_sword);
    private final double x;
    private final double y;
    private final double z;

    /** In their middle, on the ground. */
    public EffectsExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw3D(Scene scene) {
        for (int i = 0; i < this.samples.size(); i++) {
            Sample sample = this.samples.get(i);
            double at = this.x + (i - (this.samples.size() - 1) * 0.5D) * BETWEEN;
            scene.cube(at, this.y + 0.65D, this.z, 0.8D).fill(0x50FFFFFF).animation(this.spin).effect(sample.effect);
            scene.item(this.sword, at, this.y + 1.95D, this.z, 1.6D).animation(this.spin).effect(sample.effect);
            scene.text(sample.name, at, this.y + 3.05D, this.z, 0.25D);
        }
    }
}
