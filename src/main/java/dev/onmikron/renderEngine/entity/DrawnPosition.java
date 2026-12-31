package dev.onmikron.renderEngine.entity;

import dev.onmikron.renderEngine.anim.Follow;
import dev.onmikron.renderEngine.anim.Smooth;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

/**
 * Draws one entity somewhere else than the game has it, with all that is drawn around it. Only looks: its hitbox, and
 * so what can be hit and what is sent, stays. Client thread.
 */
public final class DrawnPosition {
    private static final float FOLLOW_SPEED = 18.0F;
    private static final float BLEND_SPEED = 12.0F;
    /** Further than this it is a jump, not a step. */
    private static final double JUMP = 4.0D;

    private static final Follow PLACE = new Follow(FOLLOW_SPEED, JUMP);
    /** 0 is where the game has it, 1 the other place. */
    private static final Smooth BLEND = Smooth.real(BLEND_SPEED, 0.0F);
    private static Entity moved;

    private DrawnPosition() {
    }

    public static void reset() {
        moved = null;
        BLEND.jump(0.0F);
    }

    /** Every frame, with null for the place to go back to where the game has it. */
    public static void update(Entity entity, Vec3 at) {
        if (entity != moved) {
            BLEND.jump(0.0F);
            moved = entity;
        }
        if (at != null) {
            if (BLEND.get() < 0.01F) {
                PLACE.reset();
            }
            PLACE.to(at);
        }
        BLEND.to(at != null ? 1.0F : 0.0F);
    }

    public static boolean isMoved(Entity entity) {
        return entity == moved && moved != null && BLEND.get() > 0.0F;
    }

    /** Its feet in a picture between two ticks. With a {@link dev.onmikron.renderEngine.scene.Frame}, ask that. */
    public static Vec3 at(Entity entity, float partialTicks) {
        return new Vec3(x(entity, between(entity.lastTickPosX, entity.posX, partialTicks)),
                y(entity, between(entity.lastTickPosY, entity.posY, partialTicks)),
                z(entity, between(entity.lastTickPosZ, entity.posZ, partialTicks)));
    }

    /** Its hitbox there. */
    public static AxisAlignedBB box(Entity entity, float partialTicks) {
        Vec3 at = at(entity, partialTicks);
        return entity.getEntityBoundingBox().offset(at.x - entity.posX, at.y - entity.posY, at.z - entity.posZ);
    }

    private static double between(double before, double now, float partialTicks) {
        return before + (now - before) * partialTicks;
    }

    /** @param own where the game has it */
    public static double x(Entity entity, double own) {
        return isMoved(entity) ? own + (PLACE.get().x - own) * BLEND.get() : own;
    }

    public static double y(Entity entity, double own) {
        return isMoved(entity) ? own + (PLACE.get().y - own) * BLEND.get() : own;
    }

    public static double z(Entity entity, double own) {
        return isMoved(entity) ? own + (PLACE.get().z - own) * BLEND.get() : own;
    }
}
