package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Easing;
import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.entity.EntityLivingBase;

import java.util.Locale;

/** A panel about whom you fight: model, name, health, distance, armor and what they hold. It stays a moment after you look away. */
public final class TargetHudExample extends RenderEffect {
    private static final float WIDTH = 96.0F; // of the bar
    private static final int STAYS = 40; // ticks

    private final Animations panel = Animations.of(0.25F).fade().grow(0.85F).ease(Easing.OUT_BACK).out(0.2F).fade();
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
        EntityLivingBase shown = this.panel.show(this.target);
        if (shown == null) {
            return;
        }
        screen.panel(screen.width() * 0.5F + 30.0F, screen.height() * 0.5F + 30.0F, panel -> panel.row(row -> {
            row.entity(shown, 42.0F);
            row.column(column -> {
                column.text(shown.getName());
                column.text(String.format(Locale.ROOT, "%.1f HP  %.1f m", shown.getHealth(), mc.thePlayer.getDistanceToEntity(shown)), 8.0F, screen.theme().textOff);
                column.row(items -> {
                    for (int slot = 0; slot < 5; slot++) {
                        items.item(shown.getEquipmentInSlot(slot == 0 ? 0 : 5 - slot), 12.0F); // held, then helmet to boots
                    }
                });
                column.custom(WIDTH, 4.0F, (on, x, y, w, h) -> {
                    on.bar(x, y, w, h, this.lost.to(part(shown)), 0x80FFFFFF);
                    on.rect(x, y, w * this.health.to(part(shown)), h, on.theme().accent | 0xFF000000);
                });
            });
        })).movable("target").animation(this.panel);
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
