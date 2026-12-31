package dev.onmikron.renderEngine.raytracing.world;

import com.google.common.collect.ImmutableMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

import java.util.Map;

/** Which blocks are polished enough to show what is around them, and how much, from 0 to 1. All others stay dull. What they show takes on their color. */
final class Shine {
    private static final Map<Block, Float> BLOCKS = ImmutableMap.<Block, Float>builder()
            .put(Blocks.iron_block, 0.60F)
            .put(Blocks.gold_block, 0.60F)
            .put(Blocks.diamond_block, 0.70F)
            .put(Blocks.emerald_block, 0.65F)
            .put(Blocks.packed_ice, 0.50F)
            .put(Blocks.obsidian, 0.45F)
            .put(Blocks.lapis_block, 0.35F)
            .put(Blocks.quartz_block, 0.35F)
            .put(Blocks.quartz_stairs, 0.35F)
            .put(Blocks.redstone_block, 0.30F)
            .put(Blocks.coal_block, 0.20F)
            .put(Blocks.prismarine, 0.20F).build();
    private static final float POLISHED_STONE = 0.25F;

    private Shine() {
    }

    static float of(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.stone) {
            switch (state.getValue(BlockStone.VARIANT)) {
                case GRANITE_SMOOTH:
                case DIORITE_SMOOTH:
                case ANDESITE_SMOOTH:
                    return POLISHED_STONE;
                default:
                    return 0.0F;
            }
        }
        return BLOCKS.getOrDefault(block, 0.0F);
    }
}
