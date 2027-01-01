package dev.onmikron.renderEngine.raytracing.world;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Torches and the like that players hold. The shader for light shows what they shine on, with shadows. */
final class HeldLights {
    /** As in soften.fsh. */
    private static final int MAX = 4;
    private static final double REACH = 48.0D;

    /** Two vectors for each: where from the block of the viewer and how far it reaches, and its color. */
    final float[] values = new float[MAX * 8];
    int count;

    /** @param level from 0 to 1. @param color of its light */
    private static final class Shine {
        private final float level;
        private final int color;

        private Shine(float level, int color) {
            this.level = level;
            this.color = color;
        }
    }

    void find(World world, double[] viewer, float partialTicks, float strength) {
        this.count = 0;
        if (strength <= 0.0F) {
            return;
        }
        Vec3 from = new Vec3(viewer[0], viewer[1], viewer[2]);
        List<EntityPlayer> near = world.playerEntities.stream()
                .filter(player -> !player.isSpectator() && shineOf(player.getHeldItem()) != null && player.getDistanceSq(from.x, from.y, from.z) < REACH * REACH)
                .sorted(Comparator.comparingDouble(player -> player.getDistanceSq(from.x, from.y, from.z))).limit(MAX).collect(Collectors.toList());
        for (EntityPlayer player : near) {
            add(world, player, shineOf(player.getHeldItem()), viewer, partialTicks, strength);
        }
    }

    private void add(World world, EntityPlayer player, Shine shine, double[] viewer, float partialTicks, float strength) {
        Vec3 eye = player.getPositionEyes(partialTicks);
        double yaw = Math.toRadians(player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks);
        boolean isOwn = player == Minecraft.getMinecraft().getRenderViewEntity() && Minecraft.getMinecraft().gameSettings.thirdPersonView == 0;
        double right = 0.34D;
        double ahead = 0.42D;
        Vec3 hand = new Vec3(eye.x - Math.cos(yaw) * right - Math.sin(yaw) * ahead, eye.y - (isOwn ? 0.22D : 0.5D),
                eye.z - Math.sin(yaw) * right + Math.cos(yaw) * ahead);
        // Beside a wall the hand may be in it.
        Vec3 at = world.getBlockState(new BlockPos(hand)).getBlock().isFullCube() ? eye : hand;
        int out = this.count++ * 8;
        this.values[out] = (float) (at.x - Math.floor(viewer[0]));
        this.values[out + 1] = (float) (at.y - Math.floor(viewer[1]));
        this.values[out + 2] = (float) (at.z - Math.floor(viewer[2]));
        this.values[out + 3] = 16.0F * shine.level * (float) Math.sqrt(strength);
        for (int i = 0; i < 3; i++) {
            this.values[out + 4 + i] = (float) Math.pow((shine.color >> 16 - i * 8 & 255) / 255.0D, 2.2D) * shine.level * strength;
        }
    }

    private static Shine shineOf(ItemStack stack) {
        if (stack == null) {
            return null;
        }
        Item item = stack.getItem();
        if (item == Items.lava_bucket) {
            return new Shine(1.0F, 0xFFA060);
        }
        if (item == Items.blaze_rod || item == Items.blaze_powder || item == Items.fire_charge) {
            return new Shine(0.65F, 0xFFC070);
        }
        if (item == Items.glowstone_dust) {
            return new Shine(0.5F, 0xFFDC9C);
        }
        if (item == Items.nether_star) {
            return new Shine(0.8F, 0xEAF4FF);
        }
        if (!(item instanceof ItemBlock)) {
            return null;
        }
        Block block = Block.getBlockFromItem(item);
        if (block == Blocks.redstone_torch || block == Blocks.redstone_block) {
            return new Shine(0.5F, 0xFF5A48);
        }
        if (block == Blocks.redstone_lamp) {
            return new Shine(0.95F, 0xFFD494);
        }
        if (block.getLightValue() < 4) {
            return null;
        }
        boolean isCold = block == Blocks.sea_lantern || block == Blocks.beacon;
        boolean isPurple = block == Blocks.portal || block == Blocks.ender_chest;
        return new Shine(block.getLightValue() / 15.0F, isCold ? 0xDDF6FF : isPurple ? 0xD0A0FF : 0xFFD29A);
    }
}
