package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import java.util.Arrays;
import java.util.List;

/** The example of docs/EFFECTS.md: several things with one effect, whose light and outline go around all of them. */
public final class GroupExample extends RenderEffect {
    private static final int COLOR = 0xFF35C8E8;
    private static final float ROW = 13.0F;

    private final Effects look = Effects.of().blur(10.0F).outline(COLOR, 2.0F).glow(COLOR, 14.0F);
    private final Animations turning = new SwordSpin(0.1F);
    private final List<String> names = Arrays.asList("several things", "with one", "effect");
    private final ItemStack sword = new ItemStack(Items.diamond_sword);
    private final double x;
    private final double y;
    private final double z;

    /** On the ground there. */
    public GroupExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw2D(Screen screen) {
        screen.group(200.0F, 60.0F, 90.0F, ROW * this.names.size(), () -> {
            float top = 60.0F;
            for (String name : this.names) {
                screen.rect(200.0F, top, screen.textWidth(name, 10.0F) + 8.0F, ROW, 0x90101218);
                screen.text(name, 204.0F, top + 1.5F);
                top += ROW;
            }
        }).effect(this.look);
    }

    @Override
    public void draw3D(Scene scene) {
        scene.group(this.x, this.y + 1.2D, this.z, 1.2D, () -> {
            scene.block(Blocks.diamond_block.getDefaultState(), this.x, this.y + 0.7D, this.z, 0.7D);
            scene.item(this.sword, this.x, this.y + 1.6D, this.z, 1.4D);
        }).animation(this.turning).effect(this.look);
    }
}
