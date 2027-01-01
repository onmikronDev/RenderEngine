package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.raytracing.pass.Shot;
import net.minecraft.block.Block;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockModelShapes;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL45C;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;

/** The blocks around the viewer as rays see them: average color, rough shape and the light that is there. */
final class RayBlocks extends BlockGrid {
    // As in trace.glsl
    private static final int FULL = 1;
    private static final int BOTTOM = 2;
    private static final int TOP = 3;
    private static final int POST = 4;
    private static final int TORCH = 5;
    /** As thin as a carpet. */
    private static final int THIN = 7;
    private static final int GLOWS = 8;
    private static final int WATER = 1 + 5 + 16;
    /** Where it has run so far that it is no higher than half a block. */
    private static final int LOW_WATER = BOTTOM + 16;
    private static final int LAVA = 1 + 5 + GLOWS;
    private static final int LOW_LAVA = BOTTOM + GLOWS;
    private static final int GLASS = 33;
    private static final int PANE = 34;
    /** What is in a cube of 4 blocks. */
    private static final int HAS_BLOCKS = 1;
    private static final int HAS_GLASS = 2;
    private static final int HAS_WATER = 4;
    /** Above those: the same of the whole section, and whether the cube of 8 blocks has anything. */
    private static final int SECTION_SHIFT = 3;
    private static final int OCTANT = 64;

    private final int[] looks = new int[65536];
    private final boolean[] known = new boolean[65536];
    /** Of each part of the grid. */
    private final boolean[] glass = new boolean[COLUMNS * 16];
    private int glassCount;
    /** The same without water. */
    private final boolean[] panes = new boolean[COLUMNS * 16];
    private int paneCount;
    private boolean filledPanes;
    private ByteBuffer atlas;
    /** One of its pictures. A resource pack makes them all anew, even if the atlas keeps its texture and size. */
    private TextureAtlasSprite atlasSample;
    private int atlasWidth;
    private int atlasHeight;
    private boolean atlasSent;
    /** Where the blocks go. Only during {@link #collect}. */
    private Shot shot;

    RayBlocks() {
        super(true);
    }

    /** Whether there is any glass or water. */
    boolean hasGlass() {
        return this.glassCount > 0;
    }

    /** Whether there is any glass. */
    boolean hasPanes() {
        return this.paneCount > 0;
    }

    /** For a tracer that has nothing yet. */
    void sendAll() {
        Arrays.fill(this.known, false);
        this.atlasSent = false;
        markAll();
    }

    /** Puts blocks that have changed into the shot, as many as there is time for. */
    void collect(Shot shot) {
        shot.clearBlocks();
        this.shot = shot;
        readAtlas();
        if (!this.atlasSent && this.atlas != null) {
            shot.atlas = new Shot.Atlas(this.atlas, this.atlasWidth, this.atlasHeight);
            this.atlasSent = true;
        }
        update(shot.viewer[0], shot.viewer[2]);
        this.shot = null;
    }

    @Override
    boolean isFull() {
        return this.shot.filledCount == Shot.MAX_SECTIONS;
    }

    @Override
    void read(int slot, ExtendedBlockStorage storage) {
        boolean hasGlass = storage != null && fill(storage, this.shot.filledCount * Shot.SECTION_BYTES);
        if (this.glass[slot] != hasGlass) {
            this.glass[slot] = hasGlass;
            this.glassCount += hasGlass ? 1 : -1;
        }
        boolean hasPanes = storage != null && this.filledPanes;
        if (this.panes[slot] != hasPanes) {
            this.panes[slot] = hasPanes;
            this.paneCount += hasPanes ? 1 : -1;
        }
        if (storage == null) {
            this.shot.emptied[this.shot.emptiedCount++] = slot;
        } else {
            this.shot.filled[this.shot.filledCount++] = slot;
        }
    }

    /** @return whether there is glass or water in it */
    private boolean fill(ExtendedBlockStorage storage, int from) {
        ByteBuffer out = this.shot.blocks;
        int ids = from + Shot.COLORS;
        int light = ids + Shot.IDS;
        int bricks = light + Shot.LIGHT;
        for (int i = 0; i < Shot.BRICKS; i++) {
            out.put(bricks + i, (byte) 0);
        }
        char[] data = storage.getData();
        NibbleArray lamps = storage.getBlocklightArray();
        NibbleArray sky = storage.getSkylightArray();
        boolean hasGlass = false;
        this.filledPanes = false;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int id = data[y << 8 | z << 4 | x];
                    int look = 0;
                    if (id != 0) {
                        if (!this.known[id]) {
                            learn(id);
                        }
                        look = this.looks[id];
                    }
                    // The picture has its rows along x, and its layers along z.
                    int at = z << 8 | y << 4 | x;
                    out.putInt(from + at * 4, look);
                    out.putShort(ids + at * 2, (short) id);
                    out.put(light + at, (byte) ((sky == null ? 0 : sky.get(x, y, z)) << 4 | lamps.get(x, y, z)));
                    if (look != 0) {
                        int kind = look >>> 24;
                        int has = kind >= GLASS ? HAS_GLASS : kind == WATER || kind == LOW_WATER ? HAS_WATER : HAS_BLOCKS;
                        hasGlass |= has != HAS_BLOCKS;
                        this.filledPanes |= has == HAS_GLASS;
                        int brick = bricks + (z >> 2 << 4 | y >> 2 << 2 | x >> 2);
                        out.put(brick, (byte) (out.get(brick) | has));
                    }
                }
            }
        }
        tellBricks(out, bricks);
        return hasGlass;
    }

    /** Lets rays know how far they can jump. */
    private static void tellBricks(ByteBuffer out, int bricks) {
        int section = 0;
        int octants = 0;
        for (int i = 0; i < Shot.BRICKS; i++) {
            int has = out.get(bricks + i);
            section |= has;
            octants |= has != 0 ? 1 << octant(i) : 0;
        }
        for (int i = 0; i < Shot.BRICKS; i++) {
            int octant = (octants >> octant(i) & 1) != 0 ? OCTANT : 0;
            out.put(bricks + i, (byte) (out.get(bricks + i) | section << SECTION_SHIFT | octant));
        }
    }

    /** Which eighth of the section a brick is in. */
    private static int octant(int brick) {
        return (brick >> 1 & 1) | (brick >> 3 & 1) << 1 | (brick >> 5 & 1) << 2;
    }

    private void learn(int id) {
        IBlockState state = Block.BLOCK_STATE_IDS.getByValue(id);
        this.looks[id] = look(state);
        this.known[id] = true;
        if (this.looks[id] != 0) {
            this.shot.skins.add(new Shot.Skin(id, skin(state)));
        }
    }

    /** For each side four floats: the corners of its picture in the atlas, the first below 0 if it is tinted. Then the tint and the {@link Shine}. */
    private static float[] skin(IBlockState state) {
        float[] skin = new float[Shot.SKIN_TEXELS * 4];
        BlockModelShapes models = Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes();
        IBakedModel model = models.getModelForState(state);
        // Water, lava and chests have none.
        boolean hasModel = model != models.getModelManager().getMissingModel();
        for (EnumFacing side : EnumFacing.values()) {
            List<BakedQuad> quads = model.getFaceQuads(side);
            BakedQuad quad = !hasModel ? null : !quads.isEmpty() ? quads.getFirst()
                    : model.getGeneralQuads().stream().filter(other -> other.getFace() == side).findFirst().orElse(null);
            TextureAtlasSprite sprite = quad != null ? quad.getSprite() : models.getTexture(state);
            if (sprite == null) {
                continue;
            }
            int at = side.getIndex() * 4;
            skin[at] = quad != null && quad.hasTintIndex() ? -1.0F - sprite.getMinU() : sprite.getMinU();
            skin[at + 1] = sprite.getMinV();
            skin[at + 2] = sprite.getMaxU();
            skin[at + 3] = sprite.getMaxV();
        }
        int tint = state.getBlock().getRenderColor(state);
        for (int i = 0; i < 3; i++) {
            skin[24 + i] = (tint >> 16 - i * 8 & 255) / 255.0F;
        }
        skin[27] = Shine.of(state);
        return skin;
    }

    // ---------------------------------------------------------------- what blocks look like

    /** Red in the lowest byte, what it is in the highest. */
    private int look(IBlockState state) {
        if (state == null) {
            return 0;
        }
        Block block = state.getBlock();
        Material material = block.getMaterial();
        int kind = kind(state, block, material);
        if (kind == 0) {
            return 0;
        }
        return color(state, block, material) | kind << 24;
    }

    private static int kind(IBlockState state, Block block, Material material) {
        if (block.getRenderType() == -1) {
            return 0;
        }
        if (material == Material.water) {
            return isLow(state) ? LOW_WATER : WATER;
        }
        boolean glows = block.getLightValue() >= 7;
        if (material == Material.lava) {
            return isLow(state) ? LOW_LAVA : LAVA;
        }
        if (block instanceof BlockPane && material == Material.glass) {
            return PANE;
        }
        if (block instanceof BlockGlass || block instanceof BlockStainedGlass || block == Blocks.ice) {
            return GLASS;
        }
        if (material == Material.carpet || block == Blocks.snow_layer) {
            return THIN;
        }
        if (material == Material.portal) {
            return 0;
        }
        if (block instanceof BlockSlab slab && !slab.isDouble()) {
            return state.getValue(BlockSlab.HALF) == BlockSlab.EnumBlockHalf.TOP ? TOP : BOTTOM;
        }
        if (block instanceof BlockStairs) {
            return state.getValue(BlockStairs.HALF) == BlockStairs.EnumHalf.TOP ? TOP : BOTTOM;
        }
        if (block.isFullCube()) {
            return material == Material.plants || material == Material.vine ? 0 : FULL + (glows ? GLOWS : 0);
        }
        if (glows) {
            return TORCH + GLOWS;
        }
        if (!material.blocksMovement()) {
            return 0;
        }
        if (block == Blocks.chest || block == Blocks.ender_chest || block == Blocks.trapped_chest || block == Blocks.cactus) {
            return FULL;
        }
        if (block == Blocks.bed || block == Blocks.enchanting_table) {
            return BOTTOM;
        }
        return material == Material.cloth || block.getLightOpacity() == 0 && block.getRenderType() == 3 ? POST : 0;
    }

    private static boolean isLow(IBlockState state) {
        int level = state.getValue(BlockLiquid.LEVEL);
        return level >= 4 && level < 8;
    }

    private int color(IBlockState state, Block block, Material material) {
        if (material == Material.lava) {
            return 0x1E6EFF;
        }
        if (material == Material.water) {
            return 0xC06030;
        }
        TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
        TextureAtlasSprite sprite = block == Blocks.grass ? map.getAtlasSprite("minecraft:blocks/grass_top")
                : Minecraft.getMinecraft().getBlockRendererDispatcher().getBlockModelShapes().getTexture(state);
        float[] rgb = average(sprite);
        int tint = block == Blocks.grass || material == Material.leaves ? block.getRenderColor(state) : 0xFFFFFF;
        int r = Math.round(rgb[0] * (tint >> 16 & 255) / 255.0F);
        int g = Math.round(rgb[1] * (tint >> 8 & 255) / 255.0F);
        int b = Math.round(rgb[2] * (tint & 255) / 255.0F);
        return r | g << 8 | b << 16;
    }

    private float[] average(TextureAtlasSprite sprite) {
        long r = 0L;
        long g = 0L;
        long b = 0L;
        int count = 0;
        if (sprite != null && this.atlas != null) {
            for (int y = sprite.getOriginY(); y < sprite.getOriginY() + sprite.getIconHeight(); y++) {
                for (int x = sprite.getOriginX(); x < sprite.getOriginX() + sprite.getIconWidth(); x++) {
                    int at = (y * this.atlasWidth + x) * 4;
                    if (at + 3 < this.atlas.capacity() && (this.atlas.get(at + 3) & 255) > 100) {
                        r += this.atlas.get(at) & 255;
                        g += this.atlas.get(at + 1) & 255;
                        b += this.atlas.get(at + 2) & 255;
                        count++;
                    }
                }
            }
        }
        return count == 0 ? new float[]{128.0F, 128.0F, 128.0F}
                : new float[]{(float) r / count, (float) g / count, (float) b / count};
    }

    /** Again when a resource pack has made another one. */
    private void readAtlas() {
        TextureMap map = Minecraft.getMinecraft().getTextureMapBlocks();
        TextureAtlasSprite sample = map.getAtlasSprite("minecraft:blocks/stone");
        if (this.atlas != null && sample == this.atlasSample) {
            return;
        }
        int texture = map.getGlTextureId();
        int width = GL45C.glGetTextureLevelParameteri(texture, 0, GL11C.GL_TEXTURE_WIDTH);
        int height = GL45C.glGetTextureLevelParameteri(texture, 0, GL11C.GL_TEXTURE_HEIGHT);
        if (width <= 0 || height <= 0) {
            return;
        }
        this.atlasSample = sample;
        this.atlasWidth = width;
        this.atlasHeight = height;
        this.atlas = BufferUtils.createByteBuffer(width * height * 4);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, 0);
        GL45C.glGetTextureImage(texture, 0, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, this.atlas);
        sendAll();
    }
}
