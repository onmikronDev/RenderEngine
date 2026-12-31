package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.entity.DrawnPosition;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;

/**
 * What an effect may want to know about the picture that is being drawn.
 *
 * @param originX      the place in the world that is at 0 in OpenGL, also originY and originZ
 * @param partialTicks how far the game is between two ticks, from 0 to 1
 * @param seconds      since the last picture, never more than a tenth; as fast as the {@link RenderStyle} wants
 */
public record Frame(double originX, double originY, double originZ, float partialTicks, float seconds) {
    private static final float LONGEST = 0.1F;
    private static long last;

    public static Frame next(float partialTicks) {
        long now = RenderStyle.nanos();
        float seconds = last == 0L ? 0.0F : Math.min(LONGEST, (now - last) / 1.0E9F);
        last = now;
        RenderManager view = Minecraft.getMinecraft().getRenderManager();
        return new Frame(view.viewerPosX, view.viewerPosY, view.viewerPosZ, partialTicks, seconds);
    }

    /** Where the feet of that are drawn in it, in the world. */
    public Vec3 at(Entity entity) {
        return DrawnPosition.at(entity, this.partialTicks);
    }

    /** The hitbox there. */
    public AxisAlignedBB box(Entity entity) {
        return DrawnPosition.box(entity, this.partialTicks);
    }

    /** From a place in the world to where it is for OpenGL. */
    public Vec3 toView(double x, double y, double z) {
        return new Vec3(x - this.originX, y - this.originY, z - this.originZ);
    }
}
