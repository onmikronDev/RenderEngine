package dev.onmikron.renderEngine.raytracing.world;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.world.IWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Follows the blocks around the viewer for the shaders: 16 x 16 chunks, in a grid that wraps around, so that only the
 * chunks at the edge are new when the viewer moves.
 */
public abstract class BlockGrid implements IWorldAccess {
    public static final int SIZE = 256;
    static final int SIDE = 16;
    static final int COLUMNS = SIDE * SIDE;
    /** Nanoseconds a frame may spend on blocks that have changed. The rest waits for the next one. */
    private static final long BUDGET = 1_000_000L;

    private final boolean needsLight;
    private final boolean[] dirty = new boolean[COLUMNS * 16];
    private final long[] columns = new long[COLUMNS];
    private final int[] order = nearestFirst();
    private int dirtyCount;
    private World world;

    /** @param needsLight whether a change of light alone is one too */
    public BlockGrid(boolean needsLight) {
        this.needsLight = needsLight;
    }

    /**
     * @param slot    where it is in the grid: x, z and y, four bits each from the lowest
     * @param storage null if there is nothing in it
     */
    abstract void read(int slot, ExtendedBlockStorage storage);

    /** Whether nothing more can be read in this frame. */
    boolean isFull() {
        return false;
    }

    private static int[] nearestFirst() {
        return IntStream.range(0, COLUMNS).boxed().sorted(Comparator.comparingInt(i -> {
            int x = i % SIDE - SIDE / 2;
            int z = i / SIDE - SIDE / 2;
            return x * x + z * z;
        })).mapToInt(Integer::intValue).toArray();
    }

    public final void setWorld(World world) {
        if (this.world == world) {
            return;
        }
        if (this.world != null) {
            this.world.removeWorldAccess(this);
        }
        this.world = world;
        if (world != null) {
            world.addWorldAccess(this);
        }
        markAll();
    }

    final void markAll() {
        Arrays.fill(this.dirty, true);
        this.dirtyCount = this.dirty.length;
    }

    private void mark(int slot) {
        if (!this.dirty[slot]) {
            this.dirty[slot] = true;
            this.dirtyCount++;
        }
    }

    private static int column(int chunkX, int chunkZ) {
        return (chunkX & 15) | (chunkZ & 15) << 4;
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    /** Reads blocks that have changed, as many as there is time for. */
    public final void update(double viewerX, double viewerZ) {
        int middleX = (int) Math.floor(viewerX / 16.0D + 0.5D);
        int middleZ = (int) Math.floor(viewerZ / 16.0D + 0.5D);
        for (int i = 0; i < COLUMNS; i++) {
            int chunkX = middleX + i % SIDE - SIDE / 2;
            int chunkZ = middleZ + i / SIDE - SIDE / 2;
            int column = column(chunkX, chunkZ);
            if (this.columns[column] != key(chunkX, chunkZ)) {
                this.columns[column] = key(chunkX, chunkZ);
                for (int y = 0; y < 16; y++) {
                    mark(column | y << 8);
                }
            }
        }
        if (this.dirtyCount == 0 || this.world == null) {
            return;
        }
        long end = System.nanoTime() + BUDGET;
        for (int i : this.order) {
            int chunkX = middleX + i % SIDE - SIDE / 2;
            int chunkZ = middleZ + i / SIDE - SIDE / 2;
            int column = column(chunkX, chunkZ);
            Chunk chunk = null;
            for (int y = 0; y < 16; y++) {
                int slot = column | y << 8;
                if (!this.dirty[slot]) {
                    continue;
                }
                if (System.nanoTime() > end || isFull()) {
                    return;
                }
                if (chunk == null) {
                    chunk = this.world.getChunkFromChunkCoords(chunkX, chunkZ);
                }
                ExtendedBlockStorage storage = chunk.isEmpty() ? null : chunk.getBlockStorageArray()[y];
                read(slot, storage == null || storage.isEmpty() ? null : storage);
                this.dirty[slot] = false;
                this.dirtyCount--;
            }
        }
    }

    // ---------------------------------------------------------------- changes in the world

    @Override
    public void markBlockForUpdate(BlockPos pos) {
        markBlockRangeForRenderUpdate(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = x1 >> 4; x <= x2 >> 4; x++) {
            for (int z = z1 >> 4; z <= z2 >> 4; z++) {
                int column = column(x, z);
                if (this.columns[column] == key(x, z)) {
                    for (int y = Math.max(0, y1 >> 4); y <= Math.min(15, y2 >> 4); y++) {
                        mark(column | y << 8);
                    }
                }
            }
        }
    }

    @Override
    public void notifyLightSet(BlockPos pos) {
        if (this.needsLight) {
            markBlockForUpdate(pos);
        }
    }

    @Override
    public void playSound(String soundName, double x, double y, double z, float volume, float pitch) {
    }

    @Override
    public void playSoundToNearExcept(EntityPlayer except, String soundName, double x, double y, double z, float volume, float pitch) {
    }

    @Override
    public void spawnParticle(int particleID, boolean ignoreRange, double x, double y, double z, double xOffset, double yOffset,
                              double zOffset, int... parameters) {
    }

    @Override
    public void onEntityAdded(Entity entity) {
    }

    @Override
    public void onEntityRemoved(Entity entity) {
    }

    @Override
    public void playRecord(String recordName, BlockPos pos) {
    }

    @Override
    public void broadcastSound(int soundID, BlockPos pos, int data) {
    }

    @Override
    public void playAuxSFX(EntityPlayer player, int sfxType, BlockPos pos, int data) {
    }

    @Override
    public void sendBlockBreakProgress(int breakerId, BlockPos pos, int progress) {
    }
}
