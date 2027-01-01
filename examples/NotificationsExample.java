package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Layer;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Notifications;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;

/** The example of docs/SCREEN.md: says when the player takes another item into the hand or is hurt. */
public final class NotificationsExample extends RenderEffect {
    private static final int RED = 0xFFFF5060;

    private final Notifications notes = new Notifications().effect(Effects.of().shadow(6.0F));
    private int slot = -1;
    private float health;

    @Override
    public void tick() {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (player == null) {
            return;
        }
        if (player.inventory.currentItem != this.slot) {
            this.slot = player.inventory.currentItem;
            this.notes.show("Slot " + (this.slot + 1), player.getHeldItem() == null ? "empty" : player.getHeldItem().getDisplayName());
        }
        if (player.getHealth() < this.health) {
            this.notes.show("Hurt", String.format("%.1f HP left", player.getHealth()), RED, 2.0F);
        }
        this.health = player.getHealth();
    }

    @Override
    public void draw2D(Screen screen) {
        this.notes.draw2D(screen);
    }

    @Override
    public Layer layer() {
        return Layer.HUD;
    }
}
