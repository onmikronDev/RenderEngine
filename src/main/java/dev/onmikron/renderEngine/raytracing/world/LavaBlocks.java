package dev.onmikron.renderEngine.raytracing.world;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL44;
import org.lwjgl.opengl.GL45;

import java.nio.ByteBuffer;

/** Which blocks around the viewer are lava, as {@code compose.fsh} needs it for every pixel. */
public final class LavaBlocks extends BlockGrid {
    private static final int FLOWING = Block.getIdFromBlock(Blocks.flowing_lava);
    private static final int STILL = Block.getIdFromBlock(Blocks.lava);

    private final int texture = GL45.glCreateTextures(GL12.GL_TEXTURE_3D);
    /** Of each part of the grid, whether there is any, so that all others need no work. */
    private final boolean[] has = new boolean[COLUMNS * 16];
    private int count;
    private final ByteBuffer section = BufferUtils.createByteBuffer(4096);

    public LavaBlocks() {
        super(false);
        GL45.glTextureStorage3D(this.texture, 1, GL30.GL_R8UI, SIZE, SIZE, SIZE);
        GL45.glTextureParameteri(this.texture, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL45.glTextureParameteri(this.texture, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL44.glClearTexImage(this.texture, 0, GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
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
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        GL45.glTextureSubImage3D(this.texture, 0, (slot & 15) * 16, (slot >> 8) * 16, (slot >> 4 & 15) * 16, 16, 16, 16,
                GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, this.section);
        this.count += this.has[slot] ? 0 : 1;
        this.has[slot] = true;
    }

    private void clear(int slot) {
        if (this.has[slot]) {
            this.has[slot] = false;
            this.count--;
            GL44.glClearTexSubImage(this.texture, 0, (slot & 15) * 16, (slot >> 8) * 16, (slot >> 4 & 15) * 16, 16, 16, 16,
                    GL30.GL_RED_INTEGER, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        }
    }

    public void delete() {
        setWorld(null);
        GL11.glDeleteTextures(this.texture);
    }
}
