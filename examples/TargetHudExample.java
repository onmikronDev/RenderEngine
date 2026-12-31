package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animation;
import dev.onmikron.renderEngine.anim.Easing;
import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

import java.util.Locale;

/** A panel about whom you fight: model, name, health, distance, armor and what they hold. It stays a moment after you look away. */
public final class TargetHudExample extends RenderEffect {
    private static final float WIDTH = 150.0F;
    private static final float HEIGHT = 52.0F;
    private static final int STAYS = 40; // ticks

    private final Animation panel = Animation.of(0.25F).fade().grow(0.85F).ease(Easing.OUT_BACK).out(0.2F).fade();
    private final Smooth health = new Smooth(10.0F);
    private final Smooth lost = new Smooth(3.0F); // follows more slowly, so a hit leaves a pale piece
    private EntityLivingBase target;
    private int left;

    @Override
    public void tick() {
        if (mc.pointedEntity instanceof EntityLivingBase && mc.pointedEntity.isEntityAlive()) {
            EntityLivingBase living = (EntityLivingBase) mc.pointedEntity;
            if (living != this.target) {
                this.health.jump(part(living));
                this.lost.jump(part(living));
            }
            this.target = living;
            this.left = STAYS;
        } else if (this.target != null && (--this.left <= 0 || !this.target.isEntityAlive())) {
            this.target = null;
        }
    }

    @Override
    public void draw2D(Screen screen) {
        float x = screen.width() * 0.5F + 30.0F;
        float y = screen.height() * 0.5F + 30.0F;
        screen.animated(this.panel, this.target, x, y, WIDTH, HEIGHT, shown -> {
            screen.panel(x, y, WIDTH, HEIGHT);
            screen.entity(shown, x + 20.0F, y + 47.0F, 21.0F);
            screen.text(shown.getName(), x + 40.0F, y + 6.0F);

            String info = String.format(Locale.ROOT, "%.1f HP  %.1f m", shown.getHealth(), mc.thePlayer.getDistanceToEntity(shown));
            screen.text(info, x + 40.0F, y + 18.0F, 8.0F, screen.theme().textOff);

            for (int slot = 0; slot < 5; slot++) {
                ItemStack stack = shown.getEquipmentInSlot(slot == 0 ? 0 : 5 - slot); // held, then helmet to boots
                if (stack != null) {
                    screen.item(stack, x + 40.0F + slot * 14.0F, y + 28.0F, 12.0F);
                }
            }

            float width = WIDTH - 46.0F;
            screen.bar(x + 40.0F, y + 43.0F, width, 4.0F, this.lost.to(part(shown)), 0x80FFFFFF);
            screen.rect(x + 40.0F, y + 43.0F, width * this.health.to(part(shown)), 4.0F, screen.theme().accent | 0xFF000000);
        });
    }

    @Override
    public void clear() {
        this.target = null;
        this.panel.finish();
    }

    private static float part(EntityLivingBase entity) {
        return Math.max(0.0F, Math.min(1.0F, entity.getHealth() / entity.getMaxHealth()));
    }
}
