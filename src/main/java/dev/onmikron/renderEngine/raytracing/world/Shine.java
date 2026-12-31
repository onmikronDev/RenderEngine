package dev.onmikron.renderEngine.raytracing.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockStone;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;

import java.util.Map;

/** Which blocks are polished enough to show what is around them, and how much, from 0 to 1. All others stay dull. What they show takes on their color. */
final class Shine {
    private static final Map<Block, Float> BLOCKS = Map.ofEntries(
            Map.entry(Blocks.iron_block, 0.60F),
            Map.entry(Blocks.gold_block, 0.60F),
            Map.entry(Blocks.diamond_block, 0.70F),
            Map.entry(Blocks.emerald_block, 0.65F),
            Map.entry(Blocks.packed_ice, 0.50F),
            Map.entry(Blocks.obsidian, 0.45F),
            Map.entry(Blocks.lapis_block, 0.35F),
            Map.entry(Blocks.quartz_block, 0.35F),
            Map.entry(Blocks.quartz_stairs, 0.35F),
            Map.entry(Blocks.redstone_block, 0.30F),
            Map.entry(Blocks.coal_block, 0.20F),
            Map.entry(Blocks.prismarine, 0.20F));
    private static final float POLISHED_STONE = 0.25F;

    private Shine() {
    }

    static float of(IBlockState state) {
        Block block = state.getBlock();
        if (block == Blocks.stone) {
            return switch (state.getValue(BlockStone.VARIANT)) {
                case GRANITE_SMOOTH, DIORITE_SMOOTH, ANDESITE_SMOOTH -> POLISHED_STONE;
                default -> 0.0F;
            };
        }
        return BLOCKS.getOrDefault(block, 0.0F);
    }
}
