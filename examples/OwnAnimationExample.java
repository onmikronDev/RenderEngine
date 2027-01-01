package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** An animation of one's own, {@link SwordSpin}, on a model, a shape and a panel. */
public final class OwnAnimationExample extends RenderEffect {
    private static final int BLUE = 0xFF7AA2F7;

    private final ItemStack sword = new ItemStack(Items.diamond_sword);
    private final Effects light = Effects.of().glow(BLUE, 12.0F);
    // In blocks in the world, and in interface units on the screen.
    private final Animations inWorld = new SwordSpin(0.15F);
    private final Animations onScreen = new SwordSpin(4.0F);
    private final double x;
    private final double y;
    private final double z;

    /** @param x the middle between the sword and the cube, also y and z */
    public OwnAnimationExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw3D(Scene scene) {
        scene.item(this.sword, this.x - 1.2D, this.y + 1.7D, this.z, 1.0D).animation(this.inWorld).effect(this.light);
        scene.cube(this.x + 1.2D, this.y + 1.7D, this.z, 0.7D).fill(0xC07AA2F7).outline(0xFFFFFFFF, 2.0F).animation(this.inWorld);
    }

    @Override
    public void draw2D(Screen screen) {
        screen.panel(screen.width() * 0.5F - 45.0F, screen.height() * 0.5F + 40.0F, panel -> panel.row(row -> {
            row.item(this.sword);
            row.text("Diamond Sword");
        })).animation(this.onScreen);
    }
}
