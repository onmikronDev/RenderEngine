package dev.onmikron.renderEngine.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;

/** Where and which way round the game draws a player in this frame, relative to the render origin. */
public final class PlayerPose {
    private final AbstractClientPlayer player;
    private final RenderPlayer renderer;
    private final double x;
    private final double y;
    private final double z;
    private final float yaw;
    private final float headYaw;
    private final float pitch;

    public PlayerPose(AbstractClientPlayer player, RenderPlayer renderer, double x, double y, double z, float yaw, float headYaw, float pitch) {
        this.player = player;
        this.renderer = renderer;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.headYaw = headYaw;
        this.pitch = pitch;
    }

    public AbstractClientPlayer player() {
        return this.player;
    }

    public RenderPlayer renderer() {
        return this.renderer;
    }

    public double x() {
        return this.x;
    }

    public double y() {
        return this.y;
    }

    public double z() {
        return this.z;
    }

    public float yaw() {
        return this.yaw;
    }

    public float headYaw() {
        return this.headYaw;
    }

    public float pitch() {
        return this.pitch;
    }

    /** The game draws other players this much lower while they sneak. */
    private static final double SNEAK_DROP = 0.125D;

    /** @return null for whoever has no pose of this kind, such as players in bed */
    public static PlayerPose of(EntityPlayer shown, float partialTicks) {
        RenderManager manager = Minecraft.getMinecraft().getRenderManager();
        if (!(shown instanceof AbstractClientPlayer) || shown.isPlayerSleeping()) {
            return null;
        }
        AbstractClientPlayer player = (AbstractClientPlayer) shown;
        Render<?> render = manager.getEntityRenderObject(player);
        if (!(render instanceof RenderPlayer)) {
            return null;
        }
        RenderPlayer renderer = (RenderPlayer) render;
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
