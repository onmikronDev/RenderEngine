package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;

/** The example of docs/SCREEN.md: health, food and experience as rings on a panel that can be moved, and time that runs around the crosshair. */
public final class RingExample extends RenderEffect {
    private static final float SIZE = 24.0F;
    private static final float SECONDS = 2.0F;

    private final Smooth health = new Smooth(8.0F);

    @Override
    public void draw2D(Screen screen) {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        float shown = this.health.to(player.getHealth() / player.getMaxHealth());
        screen.panel(10.0F, 260.0F, panel -> panel.row(row -> {
            row.ring(shown, SIZE, 0xFFFF5060);
            row.ring(player.getFoodStats().getFoodLevel() / 20.0F, SIZE, 0xFFFFB040);
            row.ring(player.experience, SIZE, 0xFF70E060);
        })).movable("example.rings");

        float part = System.nanoTime() / 1.0E9F % SECONDS / SECONDS;
        float x = screen.width() * 0.5F;
        float y = screen.height() * 0.5F;
        screen.ring(x, y, 14.0F, 2.0F, part);
        screen.arc(x, y, 18.0F, 1.0F, part * 360.0F, 90.0F, 0x80FFFFFF);
        screen.circle(x, y - 24.0F, 2.5F, 0xFFFFFFFF);
    }
}
