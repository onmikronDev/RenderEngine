package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Layer;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Notifications;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.style.Corner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;

/** The example of docs/SCREEN.md: notifications with a look of one's own, in another corner. */
public final class NotificationLookExample extends RenderEffect {
    private final Notifications notes = new Notifications()
            .corner(Corner.BOTTOM_LEFT)
            .size(130.0F, 30.0F)
            .animation(Animations.of(0.3F).fade().grow())
            .effect(Effects.of().glow(0xFF8060FF, 10.0F))
            .look(NotificationLookExample::draw);
    private int slot = -1;

    private static void draw(Screen screen, Notifications.Note note, float x, float y, float w, float h) {
        screen.frame(x, y, w, h, h * 0.5F, 0xE0141020, 1.0F, note.color());
        screen.ring(x + h * 0.5F, y + h * 0.5F, 9.0F, 2.0F, note.left(), note.color());
        screen.text(note.title(), x + h, y + 4.0F);
        screen.text(note.text(), x + h, y + 16.0F, 8.0F, 0xFFB8BCC8);
    }

    @Override
    public void tick() {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        if (player != null && player.inventory.currentItem != this.slot) {
            this.slot = player.inventory.currentItem;
            this.notes.show("Slot " + (this.slot + 1), player.getHeldItem() == null ? "empty" : player.getHeldItem().getDisplayName(), 0xFFA080FF, 3.0F);
        }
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
