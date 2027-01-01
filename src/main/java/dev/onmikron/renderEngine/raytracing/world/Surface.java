package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.raytracing.Visuals;
import net.minecraft.block.Block;
import net.minecraft.block.BlockGlass;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockStainedGlass;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.Objects;

/**
 * A flat place that shows a mirrored world, as far as it reaches.
 *
 * @param axis 0 for x, 1 for y, 2 for z
 * @param side 1 if it looks towards larger numbers, else -1
 * @param at   where it is on that axis
 */
final class Surface {
    private final Kind kind;
    private final int axis;
    private final int side;
    private final double at;

    Surface(Kind kind, int axis, int side, double at) {
        this.kind = kind;
        this.axis = axis;
        this.side = side;
        this.at = at;
    }

    public Kind kind() {
        return this.kind;
    }

    public int axis() {
        return this.axis;
    }

    public int side() {
        return this.side;
    }

    public double at() {
        return this.at;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Surface)) {
            return false;
        }
        Surface that = (Surface) other;
        return this.kind == that.kind && this.axis == that.axis && this.side == that.side && Double.compare(this.at, that.at) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.kind, this.axis, this.side, this.at);
    }

    enum Kind {
        WATER, PUDDLE, GLASS, POLISHED
    }

    /** Of still water, within its block. */
    private static final double WATER_TOP = 8.0D / 9.0D;
    private static final double HALF_PANE = 0.0625D;
    /** Blocks to each side of the viewer that are looked at, half of a row in {@link #read}. */
    static final int REACH = 32;
    static final int ROW = REACH * 2;
    /** In {@link #read}: which half of a block has a pane, a puddle may be there. */
    private static final int LOWER = 1;
    private static final int UPPER = 2;
    private static final int OPEN = 4;
    /** The ground is lower there, so water runs down. */
    private static final int LOWER_GROUND = 8;

    /** @return what a look has met, or null if it mirrors nothing. @param pool how much water is on the ground */
    static Surface of(World world, MovingObjectPosition hit, float pool) {
        BlockPos pos = hit.getBlockPos();
        Block block = world.getBlockState(pos).getBlock();
        Material material = block.getMaterial();
        boolean up = hit.sideHit == EnumFacing.UP;
        if (material == Material.water && Visuals.WATER.on.get() || material == Material.lava && Visuals.LAVA.on.get() && Visuals.LAVA.reflections.getInt() > 0) {
            return up ? new Surface(Kind.WATER, 1, 1, pos.getY() + WATER_TOP) : null;
        }
        int axis = hit.sideHit.getAxis().ordinal();
        int side = hit.sideHit.getAxisDirection() == EnumFacing.AxisDirection.POSITIVE ? 1 : -1;
        int[] place = {pos.getX(), pos.getY(), pos.getZ()};
        if (isPane(block)) {
            return Visuals.GLASS.on.get() && axis != 1 && pane(world, pos, axis) != 0 ? new Surface(Kind.GLASS, axis, side, place[axis] + 0.5D + side * HALF_PANE) : null;
        }
        if (isGlass(block)) {
            return Visuals.GLASS.on.get() ? new Surface(Kind.GLASS, axis, side, place[axis] + (side > 0 ? 1 : 0)) : null;
        }
        if (isPolished(world, pos)) {
            return new Surface(Kind.POLISHED, axis, side, place[axis] + (side > 0 ? 1 : 0));
        }
        return up && pool > 0.0F && holdsWater(world, new BlockPos.MutableBlockPos(), pos.getX(), pos.getY() + 1, pos.getZ())
                ? new Surface(Kind.PUDDLE, 1, 1, pos.getY() + 1) : null;
    }

    private static boolean isPolished(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return Visuals.BLOCKS.mirrors() > 0.0F && state.getBlock().isFullCube() && Shine.of(state) > 0.0F;
    }

    /** Also how polished it is, in the upper four bits. */
    private static int polish(World world, BlockPos pos) {
        return isPolished(world, pos) ? LOWER | UPPER | Math.round(Shine.of(world.getBlockState(pos)) * 15.0F) << 4 : 0;
    }

    private static boolean isPane(Block block) {
        return block instanceof BlockPane && block.getMaterial() == Material.glass;
    }

    private static boolean isGlass(Block block) {
        return block instanceof BlockGlass || block instanceof BlockStainedGlass || block == Blocks.ice;
    }

    /** Which halves of the block a pane that looks along this axis fills. */
    private static int pane(World world, BlockPos pos, int axis) {
        BlockPane pane = (BlockPane) world.getBlockState(pos).getBlock();
        EnumFacing up = axis == 0 ? EnumFacing.SOUTH : EnumFacing.EAST;
        EnumFacing across = axis == 0 ? EnumFacing.EAST : EnumFacing.SOUTH;
        int halves = (connects(world, pane, pos, up.getOpposite()) ? LOWER : 0) | (connects(world, pane, pos, up) ? UPPER : 0);
        // One that stands alone is a cross.
        return halves == 0 && !connects(world, pane, pos, across) && !connects(world, pane, pos, across.getOpposite()) ? LOWER | UPPER : halves;
    }

    private static boolean connects(World world, BlockPane pane, BlockPos pos, EnumFacing to) {
        return pane.canPaneConnectToBlock(world.getBlockState(pos.offset(to)).getBlock());
    }

    /** Whether rain reaches a full block whose top is at this height. */
    static boolean holdsWater(World world, BlockPos.MutableBlockPos pos, int x, int y, int z) {
        pos.set(x, 0, z);
        if (world.getPrecipitationHeight(pos).getY() != y || Rain.whatFalls(world, pos, y) != 1) {
            return false;
        }
        pos.set(x, y - 1, z);
        Block block = world.getBlockState(pos).getBlock();
        return block.isFullCube() && block.getMaterial().blocksMovement();
    }

    /** What is where on it: rows of {@link #ROW} along the first of the two other axes. @param from the first block on both of them */
    byte[] read(World world, int fromU, int fromV) {
        byte[] out = new byte[ROW * ROW];
        if (this.kind == Kind.WATER) {
            return out;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int inside = (int) Math.floor(this.at - this.side * 0.01D);
        for (int v = 0; v < ROW; v++) {
            for (int u = 0; u < ROW; u++) {
                int a = fromU + u;
                int b = fromV + v;
                if (this.kind == Kind.PUDDLE) {
                    out[v * ROW + u] = (byte) (holdsWater(world, pos, a, (int) this.at, b) ? OPEN
                            : world.getPrecipitationHeight(pos.set(a, 0, b)).getY() < (int) this.at ? LOWER_GROUND : 0);
                    continue;
                }
                BlockPos here = this.axis == 0 ? pos.set(inside, a, b) : this.axis == 1 ? pos.set(a, inside, b) : pos.set(a, b, inside);
                Block block = world.getBlockState(here).getBlock();
                boolean thin = this.at != Math.rint(this.at);
                if (thin) {
                    out[v * ROW + u] = (byte) (isPane(block) ? pane(world, new BlockPos(here), this.axis) : 0);
                } else {
                    out[v * ROW + u] = (byte) (this.kind == Kind.POLISHED ? polish(world, here) : isGlass(block) ? LOWER | UPPER : 0);
                }
            }
        }
        return out;
    }

    static double part(Vec3 of, int axis) {
        return axis == 0 ? of.x : axis == 1 ? of.y : of.z;
    }

    /** The same place on the other side. */
    Vec3 mirror(Vec3 place) {
        double there = this.at * 2.0D - part(place, this.axis);
        return new Vec3(this.axis == 0 ? there : place.x, this.axis == 1 ? there : place.y, this.axis == 2 ? there : place.z);
    }

    /** How far a place is before it, or behind it if below 0. */
    double before(Vec3 place) {
        return (part(place, this.axis) - this.at) * this.side;
    }
}
