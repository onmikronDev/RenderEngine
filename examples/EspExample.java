package dev.onmikron.example;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Boxes in the world around other players, seen through walls, and a frame on the screen with name, health and distance.
 * The game still draws its own name tags; leave those out in {@code Render#renderLivingLabel} if you do not want both.
 */
public final class EspExample extends RenderEffect {
    /** Where a player is on the screen in this picture. */
    private static final class Tag {
        private final EntityPlayer player;
        private final float left;
        private final float top;
        private final float right;
        private final float bottom;

        private Tag(EntityPlayer player, float left, float top, float right, float bottom) {
            this.player = player;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }
    }

    private final List<Tag> tags = new ArrayList<>();

    /** Once a picture, before anything is drawn. */
    @Override
    public void prepare(Frame frame) {
        this.tags.clear();
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            Tag tag = isShown(player) ? tag(player, around(frame, player)) : null;
            if (tag != null) {
                this.tags.add(tag);
            }
        }
    }

    @Override
    public void draw3D(Scene scene) {
        int accent = RenderEngine.host().accent() & 0xFFFFFF;
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (isShown(player)) {
                scene.box(around(scene.getFrame(), player)).fill(0x30000000 | accent).outline(0xFF000000 | accent, 1.5F).throughWalls();
            }
        }
    }

    @Override
    public void draw2D(Screen screen) {
        for (Tag tag : this.tags) {
            float width = tag.right - tag.left;
            float height = tag.bottom - tag.top;
            float health = MathHelper.clamp_float(tag.player.getHealth() / tag.player.getMaxHealth(), 0.0F, 1.0F);
            screen.frame(tag.left, tag.top, width, height, 0, 0xFFFFFFFF);
            screen.rect(tag.left - 5.0F, tag.top, 3.0F, height, 0x90000000);
            screen.rect(tag.left - 5.0F, tag.bottom - height * health, 3.0F, height * health, healthColor(health));
            screen.centered(tag.player.getName(), tag.left + width * 0.5F, tag.top - 13.0F, 9.0F, 0xFFFFFFFF);
            screen.centered(Math.round(mc.thePlayer.getDistanceToEntity(tag.player)) + " m", tag.left + width * 0.5F, tag.bottom + 3.0F, 8.0F, 0xFFC0C6D4);
        }
    }

    @Override
    public void clear() {
        this.tags.clear();
    }

    private static boolean isShown(EntityPlayer player) {
        return player != mc.thePlayer && player.isEntityAlive() && !player.isInvisible();
    }

    /** The hitbox with some room, as the head and arms of the model are outside of it. */
    private static AxisAlignedBB around(Frame frame, EntityPlayer player) {
        return frame.box(player).expand(0.15D, 0.0D, 0.15D).addCoord(0.0D, 0.2D, 0.0D);
    }

    /** The frame around all eight corners of the box, or null if one is behind the camera. */
    private static Tag tag(EntityPlayer player, AxisAlignedBB box) {
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;
        for (int corner = 0; corner < 8; corner++) {
            Screen.Spot spot = Screen.get().at((corner & 1) == 0 ? box.minX : box.maxX, (corner & 2) == 0 ? box.minY : box.maxY,
                    (corner & 4) == 0 ? box.minZ : box.maxZ);
            if (spot == null) {
                return null;
            }
            left = Math.min(left, spot.x());
            top = Math.min(top, spot.y());
            right = Math.max(right, spot.x());
            bottom = Math.max(bottom, spot.y());
        }
        return new Tag(player, left, top, right, bottom);
    }

    /** Green when full, yellow at half, red when low. */
    private static int healthColor(float health) {
        return 0xFF000000 | MathHelper.hsvToRGB(health / 3.0F, 0.75F, 1.0F);
    }
}
