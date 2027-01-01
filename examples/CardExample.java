package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

/** The example of docs/ANIMATIONS.md: a card about whom you look at, which comes and goes. The player can move it while the chat is open. */
public final class CardExample extends RenderEffect {
    private final Animations card = Animations.of(0.25F).fade().slide(0.0F, 8.0F);
    private final Smooth health = new Smooth(10.0F);

    @Override
    public void draw2D(Screen screen) {
        Entity pointed = Minecraft.getMinecraft().pointedEntity;
        EntityLivingBase target = this.card.show(pointed instanceof EntityLivingBase ? (EntityLivingBase) pointed : null);
        if (target == null) {
            return;
        }
        screen.panel(screen.width() * 0.5F + 20.0F, screen.height() * 0.5F + 20.0F, panel -> panel.row(row -> {
            row.column(column -> {
                column.text(target.getName());
                column.bar(this.health.to(target.getHealth() / target.getMaxHealth()));
            });
            row.item(target.getHeldItem());
        })).movable("card").animation(this.card);
    }
}
