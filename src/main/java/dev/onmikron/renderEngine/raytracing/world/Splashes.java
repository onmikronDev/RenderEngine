package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What players, mobs and broken blocks do to water: waves on lakes and puddles, drops that are thrown up, and puddles
 * that pour into a hole. Only notices it. {@link Rain} draws the drops, reflect.fsh and mirror.fsh the waves.
 */
public final class Splashes {
    /** As in puddle.glsl. */
    private static final int MAX_WAVES = 24;
    private static final float WAVE_SECONDS = 2.2F;
    /** As in rain.vsh. */
    static final int MAX_BURSTS = 12;
    private static final float BURST_SECONDS = 1.0F;
    static final int MAX_SPILLS = 6;
    private static final float SPILL_SECONDS = 5.5F;
    private static final double REACH = 24.0D;
    /** Columns to each side of the viewer where blocks are watched. */
    private static final int WATCHED = 12;
    private static final int ROW = 32;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /** @param power 1 for a jump into a lake */
    private static final class Event {
        private final double x;
        private final double y;
        private final double z;
        private final long born;
        private final float power;
        private final float wide;
        private final float seed;

        private Event(double x, double y, double z, long born, float power, float wide, float seed) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.born = born;
            this.power = power;
            this.wide = wide;
            this.seed = seed;
        }

        float age(long now) {
            return (now - this.born) / 1.0E9F;
        }
    }

    /** @param sides bits of {@link #SIDES} that water comes from. @param own how much stood on the block. @param floor where it lands */
    private static final class Spill {
        private final int x;
        private final int top;
        private final int z;
        private final long born;
        private final int sides;
        private final float own;
        private final float floor;
        private final float seed;

        private Spill(int x, int top, int z, long born, int sides, float own, float floor, float seed) {
            this.x = x;
            this.top = top;
            this.z = z;
            this.born = born;
            this.sides = sides;
            this.own = own;
            this.floor = floor;
            this.seed = seed;
        }
    }

    private static final class Body {
        int tick;
        boolean ground;
        boolean water;
        double x;
        double y;
        double z;
        double highest;
        double walked;
    }

    private final List<Event> waves = new ArrayList<>();
    private final List<Event> bursts = new ArrayList<>();
    private final List<Spill> spills = new ArrayList<>();
    private Map<Integer, Body> bodies = new HashMap<>();
    private World world;
    private final int[] columnX = new int[ROW * ROW];
    private final int[] columnZ = new int[ROW * ROW];
    /** Height of each watched column, below 0 if its top holds no water. */
    private final int[] tops = new int[ROW * ROW];
    private float pool;
    private float seed;

    /** @param pool how much water stands on the ground. @param wanted whether any of it is to be seen */
    public void update(World world, double[] viewer, float pool, boolean wanted) {
        if (world != this.world || !wanted) {
            this.world = world;
            this.waves.clear();
            this.bursts.clear();
            this.spills.clear();
            this.bodies.clear();
            java.util.Arrays.fill(this.columnX, Integer.MIN_VALUE);
        }
        if (!wanted) {
            return;
        }
        this.pool = pool;
        long now = System.nanoTime();
        this.waves.removeIf(wave -> wave.age(now) > WAVE_SECONDS);
        this.bursts.removeIf(burst -> burst.age(now) > BURST_SECONDS);
        this.spills.removeIf(spill -> (now - spill.born) / 1.0E9F > SPILL_SECONDS);
        watchBodies(viewer, now);
        if (pool > 0.02F) {
            watchBlocks(viewer, now);
        }
    }

    // ---------------------------------------------------------------- players and mobs

    private void watchBodies(double[] viewer, long now) {
        Map<Integer, Body> near = new HashMap<>();
        for (Entity entity : this.world.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || entity.isInvisible() || entity.getDistanceSq(viewer[0], viewer[1], viewer[2]) > REACH * REACH) {
                continue;
            }
            Body body = this.bodies.get(entity.getEntityId());
            if (body == null) {
                body = new Body();
                remember(body, entity);
                body.highest = entity.posY;
            } else if (body.tick != entity.ticksExisted) {
                watch(body, entity, now);
                remember(body, entity);
            }
            near.put(entity.getEntityId(), body);
        }
        this.bodies = near;
    }

    private static void remember(Body body, Entity entity) {
        body.tick = entity.ticksExisted;
        body.ground = entity.onGround;
        body.water = entity.isInWater();
        body.x = entity.posX;
        body.y = entity.posY;
        body.z = entity.posZ;
        body.highest = entity.onGround ? entity.posY : Math.max(body.highest, entity.posY);
    }

    private void watch(Body before, Entity entity, long now) {
        double dx = entity.posX - before.x;
        double dz = entity.posZ - before.z;
        double moved = Math.sqrt(dx * dx + dz * dz);
        double down = before.y - entity.posY;
        if (moved > 4.0D || Math.abs(down) > 8.0D) {
            // Was teleported.
            before.highest = entity.posY;
            return;
        }
        before.walked += moved;
        float size = Numbers.clamp(entity.width / 0.6F, 0.5F, 2.0F);
        if (entity.isInWater() || before.water) {
            double surface = surfaceAt(entity, before);
            boolean atTop = surface < entity.posY + entity.height && surface > entity.posY - 0.6D;
            if (Double.isNaN(surface)) {
                return;
            }
            if (!before.water) {
                splash(entity.posX, surface, entity.posZ, now, Numbers.clamp((float) (0.45D + down * 1.6D), 0.45F, 1.8F) * size, entity.width * 0.5F);
            } else if (!entity.isInWater()) {
                splash(entity.posX, surface, entity.posZ, now, 0.35F * size, entity.width * 0.5F);
            } else if (atTop && before.walked > 0.55D) {
                before.walked = 0.0D;
                add(this.waves, MAX_WAVES, new Event(entity.posX, surface, entity.posZ, now, 0.4F * size, 0.0F, 0.0F));
            }
            return;
        }
        if (before.ground && !entity.onGround && down < -0.1D) {
            onPuddle(before.x, before.y, before.z, now, 0.5F * size, entity.width);
        } else if (!before.ground && entity.onGround && before.highest - entity.posY > 0.2D) {
            onPuddle(entity.posX, entity.posY, entity.posZ, now, Numbers.clamp((float) (0.45D + (before.highest - entity.posY) * 0.22D), 0.45F, 1.5F) * size, entity.width);
        } else if (entity.onGround && before.walked > 0.9D) {
            before.walked = 0.0D;
            onPuddle(entity.posX, entity.posY, entity.posZ, now, (entity.isSprinting() ? 0.34F : 0.2F) * size, entity.width);
        }
    }

    /** Top of the water an entity is in or has just left. */
    private double surfaceAt(Entity entity, Body before) {
        int x = MathHelper.floor_double(entity.posX);
        int z = MathHelper.floor_double(entity.posZ);
        int from = MathHelper.floor_double(Math.min(before.y, entity.posY) - 0.1D);
        double top = Double.NaN;
        for (int y = from; y < from + 5; y++) {
            if (isWater(x, y, z)) {
                top = y + 8.0D / 9.0D;
            } else if (!Double.isNaN(top)) {
                break;
            }
        }
        return top;
    }

    private boolean isWater(int x, int y, int z) {
        return this.world.getBlockState(new BlockPos(x, y, z)).getBlock().getMaterial() == Material.water;
    }

    private void onPuddle(double x, double y, double z, long now, float power, float width) {
        int top = (int) Math.floor(y + 0.01D);
        if (this.pool <= 0.02F || Math.abs(y - top) > 0.05D || !Surface.holdsWater(this.world, new BlockPos.MutableBlockPos(), MathHelper.floor_double(x), top, MathHelper.floor_double(z))) {
            return;
        }
        float there = Math.min(1.0F, gathered(x, z)) * Math.min(1.0F, this.pool * 5.0F);
        if (there > 0.1F) {
            splash(x, top + 0.03D, z, now, power * (0.5F + 0.5F * there), width * 0.5F);
        }
    }

    private void splash(double x, double y, double z, long now, float power, float wide) {
        add(this.waves, MAX_WAVES, new Event(x, y, z, now, power, 0.0F, 0.0F));
        add(this.bursts, MAX_BURSTS, new Event(x, y, z, now, power, wide, nextSeed()));
    }

    private float nextSeed() {
        this.seed = (this.seed + 1.0F) % 1024.0F;
        return this.seed;
    }

    private static <T> void add(List<T> to, int most, T one) {
        if (to.size() == most) {
            to.remove(0);
        }
        to.add(one);
    }

    // ---------------------------------------------------------------- broken blocks

    private void watchBlocks(double[] viewer, long now) {
        int middleX = MathHelper.floor_double(viewer[0]);
        int middleZ = MathHelper.floor_double(viewer[2]);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int z = middleZ - WATCHED; z <= middleZ + WATCHED; z++) {
            for (int x = middleX - WATCHED; x <= middleX + WATCHED; x++) {
                int at = (z & ROW - 1) * ROW + (x & ROW - 1);
                int height = this.world.getPrecipitationHeight(pos.set(x, 0, z)).getY();
                boolean known = this.columnX[at] == x && this.columnZ[at] == z;
                int before = this.tops[at];
                if (known && Math.abs(before) == height) {
                    continue;
                }
                this.columnX[at] = x;
                this.columnZ[at] = z;
                this.tops[at] = Surface.holdsWater(this.world, pos, x, height, z) ? height : -height;
                if (known && before > height) {
                    spill(x, before, z, height, now);
                }
            }
        }
    }

    private void spill(int x, int top, int z, int height, long now) {
        int sides = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < SIDES.length; i++) {
            int[] side = SIDES[i];
            if (!Surface.holdsWater(this.world, pos, x + side[0], top, z + side[1])) {
                continue;
            }
            float most = 0.0F;
            for (double along = -0.35D; along < 0.4D; along += 0.35D) {
                most = Math.max(most, gathered(x + 0.5D + side[0] * 0.6D + side[1] * along, z + 0.5D + side[1] * 0.6D + side[0] * along));
            }
            sides |= most > 0.05F ? 1 << i : 0;
        }
        float own = 0.0F;
        for (int i = 0; i < 9; i++) {
            own += Numbers.clamp(gathered(x + 0.2D + i % 3 * 0.3D, z + 0.2D + i / 3 * 0.3D), 0.0F, 1.0F) / 9.0F;
        }
        if (sides == 0 && own < 0.05F) {
            return;
        }
        Block below = this.world.getBlockState(pos.set(x, height - 1, z)).getBlock();
        float floor = height - (below.getMaterial().isLiquid() ? 1.0F / 9.0F : 0.0F);
        add(this.spills, MAX_SPILLS, new Spill(x, top, z, now, sides, own, floor, nextSeed()));
        // When the first of it has come down.
        long falls = (long) (Math.sqrt(Math.max(0.0F, top - floor) / 4.9D) * 1.0E9D);
        for (int i = 0; i < 4; i++) {
            add(this.waves, MAX_WAVES, new Event(x + 0.3D + 0.4D * (i & 1), floor + 0.03D, z + 0.3D + 0.4D * (i >> 1), now + falls + i * 420_000_000L, 0.5F, 0.0F, 0.0F));
        }
    }

    // ---------------------------------------------------------------- the same puddles as in puddle.glsl

    private float gathered(double x, double z) {
        float low = noise(x, z, 7.0D / 20.0D, 0) * 0.65F + noise(x, z, 11.0D / 10.0D, 31) * 0.35F;
        float edge = 0.86F + (0.53F - 0.86F) * Math.min(this.pool, 1.0F);
        return (low - edge) / 0.09F;
    }

    private static float noise(double x, double z, double cells, int other) {
        double px = x * cells;
        double pz = z * cells;
        int cx = MathHelper.floor_double(px) + other;
        int cz = MathHelper.floor_double(pz) + other;
        float fx = (float) (px - Math.floor(px));
        float fz = (float) (pz - Math.floor(pz));
        fx = fx * fx * (3.0F - 2.0F * fx);
        fz = fz * fz * (3.0F - 2.0F * fz);
        float low = hash(cx, cz) + (hash(cx + 1, cz) - hash(cx, cz)) * fx;
        float high = hash(cx, cz + 1) + (hash(cx + 1, cz + 1) - hash(cx, cz + 1)) * fx;
        return low + (high - low) * fz;
    }

    /** As in random.glsl. */
    private static float hash(int x, int z) {
        float a = part((x & 1023) * 0.1031F);
        float b = part((z & 1023) * 0.1030F);
        float c = part((x & 1023) * 0.0973F);
        float all = a * (b + 33.33F) + b * (c + 33.33F) + c * (a + 33.33F);
        return part((a + all + b + all) * (c + all));
    }

    private static float part(float of) {
        return of - (float) Math.floor(of);
    }

    // ---------------------------------------------------------------- for the shaders

    public boolean hasDrops() {
        return !this.bursts.isEmpty() || !this.spills.isEmpty();
    }

    public int waveCount() {
        return this.waves.size();
    }

    /** Two vectors for each: where it is from the block of the viewer and how old, how strong. */
    public float[] waves(double[] viewer) {
        float[] out = new float[MAX_WAVES * 8];
        long now = System.nanoTime();
        for (int i = 0; i < this.waves.size(); i++) {
            put(out, i * 8, this.waves.get(i), viewer, now);
        }
        return out;
    }

    int burstCount() {
        return this.bursts.size();
    }

    float[] bursts(double[] viewer) {
        float[] out = new float[MAX_BURSTS * 8];
        long now = System.nanoTime();
        for (int i = 0; i < this.bursts.size(); i++) {
            put(out, i * 8, this.bursts.get(i), viewer, now);
        }
        return out;
    }

    private static void put(float[] out, int at, Event event, double[] viewer, long now) {
        out[at] = (float) (event.x - Math.floor(viewer[0]));
        out[at + 1] = (float) (event.y - Math.floor(viewer[1]));
        out[at + 2] = (float) (event.z - Math.floor(viewer[2]));
        out[at + 3] = event.age(now);
        out[at + 4] = event.power;
        out[at + 5] = event.wide;
        out[at + 6] = event.seed;
    }

    int spillCount() {
        return this.spills.size();
    }

    /** Two vectors for each: lower corner at the old top and how old, then sides, own water, floor and number. */
    float[] spills(double[] viewer) {
        float[] out = new float[MAX_SPILLS * 8];
        long now = System.nanoTime();
        for (int i = 0; i < this.spills.size(); i++) {
            Spill spill = this.spills.get(i);
            int at = i * 8;
            out[at] = (float) (spill.x - Math.floor(viewer[0]));
            out[at + 1] = (float) (spill.top - Math.floor(viewer[1]));
            out[at + 2] = (float) (spill.z - Math.floor(viewer[2]));
            out[at + 3] = (now - spill.born) / 1.0E9F;
            out[at + 4] = spill.sides;
            out[at + 5] = spill.own;
            out[at + 6] = (float) (spill.floor - Math.floor(viewer[1]));
            out[at + 7] = spill.seed;
        }
        return out;
    }
}
