package dev.onmikron.renderEngine.raytracing.world;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL12C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL44C;
import org.lwjgl.opengl.GL45C;

import java.nio.ByteBuffer;

/** Which blocks around the viewer are lava, as {@code compose.fsh} needs it for every pixel. */
public final class LavaBlocks extends BlockGrid {
    private static final int FLOWING = Block.getIdFromBlock(Blocks.flowing_lava);
    private static final int STILL = Block.getIdFromBlock(Blocks.lava);

    private final int texture = GL45C.glCreateTextures(GL12C.GL_TEXTURE_3D);
    /** Of each part of the grid, whether there is any, so that all others need no work. */
    private final boolean[] has = new boolean[COLUMNS * 16];
    private int count;
    private final ByteBuffer section = BufferUtils.createByteBuffer(4096);

    public LavaBlocks() {
        super(false);
        GL45C.glTextureStorage3D(this.texture, 1, GL30C.GL_R8UI, SIZE, SIZE, SIZE);
        GL45C.glTextureParameteri(this.texture, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
        GL45C.glTextureParameteri(this.texture, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
        GL45C.glClearTexImage(this.texture, 0, GL30C.GL_RED_INTEGER, GL11C.GL_UNSIGNED_BYTE, (ByteBuffer) null);
    }

    /** Whether there is any lava. */
    public boolean hasAny() {
        return this.count > 0;
    }

    public int texture() {
        return this.texture;
    }

    @Override
    void read(int slot, ExtendedBlockStorage storage) {
        if (storage != null && findLava(storage)) {
            upload(slot);
        } else {
            clear(slot);
        }
    }

    /** @return whether there is lava in it */
    private boolean findLava(ExtendedBlockStorage storage) {
        char[] data = storage.getData();
        boolean found = false;
        for (int i = 0; i < 4096; i++) {
            int block = data[i] >> 4;
            boolean lava = block == FLOWING || block == STILL;
            found |= lava;
            // The game has its layers along y, the picture along z.
            this.section.put((i >> 4 & 15) << 8 | (i >> 8) << 4 | i & 15, (byte) (lava ? 1 : 0));
        }
        return found;
    }

    private void upload(int slot) {
        GL15C.glBindBuffer(GL21C.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11C.glPixelStorei(GL11C.GL_UNPACK_ROW_LENGTH, 0);
        GL11C.glPixelStorei(GL12C.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL45C.glTextureSubImage3D(this.texture, 0, (slot & 15) * 16, (slot >> 8) * 16, (slot >> 4 & 15) * 16, 16, 16, 16,
                GL30C.GL_RED_INTEGER, GL11C.GL_UNSIGNED_BYTE, this.section);
        this.count += this.has[slot] ? 0 : 1;
        this.has[slot] = true;
    }

    private void clear(int slot) {
        if (this.has[slot]) {
            this.has[slot] = false;
            this.count--;
            GL44C.glClearTexSubImage(this.texture, 0, (slot & 15) * 16, (slot >> 8) * 16, (slot >> 4 & 15) * 16, 16, 16, 16,
                    GL30C.GL_RED_INTEGER, GL11C.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
    }

    public void delete() {
        setWorld(null);
        GL11C.glDeleteTextures(this.texture);
    }
}
