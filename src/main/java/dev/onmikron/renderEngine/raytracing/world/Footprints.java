package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Notices where players and mobs step. compose.fsh draws what they leave. */
public final class Footprints {
    /** As in compose.fsh. */
    private static final int MAX = 64;
    private static final double REACH = 28.0D;
    private static final float STRIDE = 0.62F;
    /** How long feet stay wet, and the prints of those. */
    private static final int WET_TICKS = 120;
    private static final float WET_SECONDS = 9.0F;

    private static final class Print {
        private final double x;
        private final double y;
        private final double z;
        private final float wayX;
        private final float wayZ;
        private final float size;
        private final boolean wet;
        private final long born;

        private Print(double x, double y, double z, float wayX, float wayZ, float size, boolean wet, long born) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.wayX = wayX;
            this.wayZ = wayZ;
            this.size = size;
            this.wet = wet;
            this.born = born;
        }

        float size() {
            return this.size;
        }
    }

    private static final class Walker {
        int tick;
        double x;
        double z;
        double walked;
        boolean left;
        int wet;
    }

    private final Deque<Print> prints = new ArrayDeque<>();
    private Map<Integer, Walker> walkers = new HashMap<>();
    private World world;
    private final float[] values = new float[MAX * 8];
    private final float[] box = new float[4];
    private int count;

    /** @param pool how much water stands on the ground. @param wet how wet the ground is */
    public void update(World world, double[] viewer, float pool, float wet) {
        boolean wanted = Visuals.FOOTPRINTS.on.get();
        if (world != this.world || !wanted) {
            this.world = world;
            this.prints.clear();
            this.walkers.clear();
        }
        if (wanted) {
            Map<Integer, Walker> near = new HashMap<>();
            for (Entity entity : world.loadedEntityList) {
                if (entity instanceof EntityLivingBase && !(entity instanceof EntityBat || entity instanceof EntitySquid) && !entity.isInvisible()
                        && !(entity instanceof EntityPlayer && ((EntityPlayer) entity).isSpectator()) && entity.getDistanceSq(viewer[0], viewer[1], viewer[2]) < REACH * REACH) {
                    near.put(entity.getEntityId(), watch(entity, this.walkers.get(entity.getEntityId()), pool, wet));
                }
            }
            this.walkers = near;
        }
        describe(viewer);
    }

    private Walker watch(Entity entity, Walker walker, float pool, float wet) {
        if (walker == null) {
            walker = new Walker();
            walker.x = entity.posX;
            walker.z = entity.posZ;
            walker.tick = entity.ticksExisted;
            return walker;
        }
        if (walker.tick == entity.ticksExisted) {
            return walker;
        }
        walker.tick = entity.ticksExisted;
        double dx = entity.posX - walker.x;
        double dz = entity.posZ - walker.z;
        double moved = Math.sqrt(dx * dx + dz * dz);
        walker.x = entity.posX;
        walker.z = entity.posZ;
        walker.wet = entity.isInWater() ? WET_TICKS : Math.max(0, walker.wet - 1);
        if (!entity.onGround || entity.isRiding() || moved > 4.0D || moved < 0.001D) {
            return walker;
        }
        walker.walked += moved;
        float size = Numbers.clamp(entity.width / 0.6F, 0.55F, 1.7F);
        if (walker.walked >= STRIDE * size) {
            walker.walked = 0.0D;
            walker.left = !walker.left;
            step(entity, walker, (float) (dx / moved), (float) (dz / moved), size, pool, wet);
        }
        return walker;
    }

    private void step(Entity entity, Walker walker, float wayX, float wayZ, float size, float pool, float wet) {
        double side = (walker.left ? 0.13D : -0.13D) * size;
        double x = entity.posX + wayZ * side;
        double z = entity.posZ - wayX * side;
        BlockPos at = new BlockPos(MathHelper.floor_double(x), MathHelper.floor_double(entity.posY + 0.01D), MathHelper.floor_double(z));
        IBlockState here = this.world.getBlockState(at);
        double y = entity.posY;
        boolean isSoft;
        if (here.getBlock() == Blocks.snow_layer) {
            y = at.getY() + here.getValue(BlockSnow.LAYERS) * 0.125D;
            isSoft = true;
        } else {
            BlockPos below = entity.posY - Math.floor(entity.posY) > 0.05D ? at : at.down();
            Block block = this.world.getBlockState(below).getBlock();
            Material material = block.getMaterial();
            if (!material.blocksMovement()) {
                return;
            }
            boolean isMud = material == Material.grass && wet > 0.3F;
            isSoft = material == Material.sand || material == Material.ground || material == Material.craftedSnow || material == Material.clay || isMud;
            if (pool > 0.15F && !isSoft) {
                // Puddles are everywhere then, and wet stone shows nothing.
                walker.wet = WET_TICKS / 2;
                return;
            }
        }
        if (!isSoft && walker.wet == 0) {
            return;
        }
        if (this.prints.size() == MAX) {
            this.prints.removeFirst();
        }
        this.prints.add(new Print(x, y, z, wayX, wayZ, size, !isSoft, System.nanoTime()));
    }

    // ---------------------------------------------------------------- for the shader

    private void describe(double[] viewer) {
        long now = System.nanoTime();
        float longest = Visuals.FOOTPRINTS.seconds.getFloat();
        this.prints.removeIf(print -> (now - print.born) / 1.0E9F > (print.wet ? Math.min(WET_SECONDS, longest) : longest));
        this.count = 0;
        this.box[0] = this.box[1] = 1.0E6F;
        this.box[2] = this.box[3] = -1.0E6F;
        for (Print print : this.prints) {
            float whole = print.wet ? Math.min(WET_SECONDS, longest) : longest;
            float age = (now - print.born) / 1.0E9F / whole;
            int at = this.count++ * 8;
            this.values[at] = (float) (print.x - Math.floor(viewer[0]));
            this.values[at + 1] = (float) (print.y - Math.floor(viewer[1]));
            this.values[at + 2] = (float) (print.z - Math.floor(viewer[2]));
            // Wet ones dry all the time, others stay and go at the end.
            this.values[at + 3] = print.wet ? 1.0F - age : Math.min(1.0F, (1.0F - age) * 3.0F);
            this.values[at + 4] = print.wayX;
            this.values[at + 5] = print.wayZ;
            this.values[at + 6] = print.size;
            this.values[at + 7] = print.wet ? 1.0F : 0.0F;
            this.box[0] = Math.min(this.box[0], this.values[at] - 0.5F);
            this.box[1] = Math.min(this.box[1], this.values[at + 2] - 0.5F);
            this.box[2] = Math.max(this.box[2], this.values[at] + 0.5F);
            this.box[3] = Math.max(this.box[3], this.values[at + 2] + 0.5F);
        }
    }

    public int count() {
        return this.count;
    }

    /** Two vectors for each: where from the block of the viewer and how much is left of it, then which way, how large, and 1 if it is wet. */
    public float[] values() {
        return this.values;
    }

    /** All of them are in there: from x and z to x and z. */
    public float[] box() {
        return this.box;
    }
}
