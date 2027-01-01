package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Easing;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

/** Panels as large as what is in them. The player can move them while the chat is open, and the right button puts them back. */
public final class PanelsExample extends RenderEffect {
    private static final float LEFT = 10.0F;

    private final Animations coming = Animations.of(0.6F).fade().slide(0.0F, 20.0F).ease(Easing.SPRING);
    private final Animations pulse = Animations.of(0.3F).fade().pulse(0.04F, 1.5F);
    private final Effects glass = Effects.of().blur(12.0F).glow(10.0F);
    private final Effects gradient = Effects.of().gradient(0xFFFF4080, 0xFF4080FF).outline(0xFFFFFFFF, 1.0F).shadow(12.0F);
    private final Effects hologram = new Hologram();
    private final ItemStack sword = new ItemStack(Items.diamond_sword);

    @Override
    public void draw2D(Screen screen) {
        EntityPlayer player = mc.thePlayer;
        float top = screen.height() * 0.5F - 50.0F;

        screen.panel(LEFT, top, panel -> panel.row(row -> {
            row.entity(player, 42.0F);
            row.column(column -> {
                column.text(player.getName());
                column.text(String.format(Locale.ROOT, "%.0f HP", player.getHealth()), 8.0F, screen.theme().textOff);
                column.bar(player.getHealth() / player.getMaxHealth());
            });
        })).movable("example.player").animation(this.coming).effect(this.glass);

        screen.panel(LEFT, top + 64.0F, panel -> panel.row(row -> row.item(this.sword).text("Hologram")))
                .movable("example.hologram").animation(this.pulse).effect(this.hologram);

        screen.panel(LEFT, top + 100.0F, panel -> {
            panel.text("Gradient");
            panel.text(Minecraft.getDebugFPS() + " FPS", 8.0F, 0xFFFFFFFF);
        }).movable("example.gradient").effect(this.gradient).opacity(0.8F);

        screen.panel(LEFT, top + 144.0F, panel -> panel.text("opacity(0.5F)")).movable("example.opacity").opacity(0.5F);
    }
}
