package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animation;
import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

/** The example of docs/RENDER.md: a card about whom you look at, which comes and goes. */
public final class CardExample extends RenderEffect {
    private final Animation card = Animation.of(0.25F).fade().slide(0.0F, 8.0F);
    private final Smooth health = new Smooth(10.0F);

    @Override
    public void draw2D(Screen screen) {
        Entity pointed = Minecraft.getMinecraft().pointedEntity;
        EntityLivingBase target = pointed instanceof EntityLivingBase ? (EntityLivingBase) pointed : null;
        float x = screen.width() * 0.5F + 20.0F;
        float y = screen.height() * 0.5F + 20.0F;
        screen.animated(this.card, target, x, y, 120.0F, 32.0F, shown -> {
            screen.panel(x, y, 120.0F, 32.0F);
            screen.text(shown.getName(), x + 6.0F, y + 6.0F);
            screen.bar(x + 6.0F, y + 22.0F, 88.0F, 4.0F, this.health.to(shown.getHealth() / shown.getMaxHealth()));
            ItemStack held = shown.getHeldItem();
            if (held != null) {
                screen.item(held, x + 98.0F, y + 8.0F);
            }
        });
    }
}
