package dev.onmikron.renderEngine.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

/** Where and which way round the game draws a player in this frame, relative to the render origin. */
public record PlayerPose(AbstractClientPlayer player, RenderPlayer renderer, double x, double y, double z, float yaw, float headYaw,
        float pitch) {
    /** The game draws other players this much lower while they sneak. */
    private static final double SNEAK_DROP = 0.125D;

    /** @return null for whoever has no pose of this kind, such as players in bed */
    public static PlayerPose of(EntityPlayer shown, float partialTicks) {
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        if (!(shown instanceof AbstractClientPlayer player) || player.isPlayerSleeping()
                || !(manager.<AbstractClientPlayer>getEntityRenderObject(player) instanceof RenderPlayer renderer)) {
            return null;
        }
        float yaw = between(player.prevRenderYawOffset, player.renderYawOffset, partialTicks);
        float headYaw = MathHelper.wrapAngleTo180_float(between(player.prevRotationYawHead, player.rotationYawHead, partialTicks) - yaw);
        float pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partialTicks;
        Vec3 at = DrawnPosition.at(player, partialTicks);
        return new PlayerPose(player, renderer, at.x - manager.viewerPosX,
                at.y - manager.viewerPosY - (player.isSneaking() ? SNEAK_DROP : 0.0D),
                at.z - manager.viewerPosZ, yaw, headYaw, pitch);
    }

    private static float between(float before, float now, float partialTicks) {
        return before + MathHelper.wrapAngleTo180_float(now - before) * partialTicks;
    }
}
