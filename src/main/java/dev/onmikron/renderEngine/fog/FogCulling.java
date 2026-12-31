package dev.onmikron.renderEngine.fog;

import dev.onmikron.renderEngine.camera.CameraMatrices;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.entity.Entity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;

/**
 * Finds what lies completely in the fog. The list of visible sections only follows the camera when the view changes, so it
 * keeps some more of them around, which also gives them time to be built before they come out of the fog.
 */
public final class FogCulling {
    private static final double SECTION = 16.0D;
    /** How much farther the list goes than the fog. */
    private static final double SPARE = 18.0D;

    private double reach = Double.POSITIVE_INFINITY;
    private double entityReach = Double.POSITIVE_INFINITY;
    private double fadeStart = Double.POSITIVE_INFINITY;
    private double x;
    private double y;
    private double z;

    private double listReach = Double.POSITIVE_INFINITY;
    private double listX;
    private double listY;
    private double listZ;

    /**
     * @param reach from where on blocks need not be drawn
     * @param entityReach the same for entities, which would float where the ground has faded
     * @param fadeStart from where on blocks fade
     */
    void setReach(double reach, double entityReach, double fadeStart) {
        this.reach = reach;
        this.entityReach = entityReach;
        this.fadeStart = fadeStart;
    }

    public boolean isActive() {
        return this.reach != Double.POSITIVE_INFINITY;
    }

    /**
     * Before the visible sections are looked for.
     *
     * @return whether the list of them is too short or much too long by now
     */
    public boolean begin(Entity viewer, double partialTicks) {
        Vec3 camera = CameraMatrices.eye(viewer, partialTicks);
        this.x = camera.x;
        this.y = camera.y;
        this.z = camera.z;
        if (!isActive()) {
            return this.listReach != Double.POSITIVE_INFINITY;
        }
        double moved = Math.sqrt(squared(this.x - this.listX, this.y - this.listY, this.z - this.listZ));
        return this.reach + moved > this.listReach || this.reach + SPARE * 2.0D < this.listReach;
    }

    /** The list is about to be made for the place of the camera. */
    public void beginList() {
        this.listReach = this.reach + SPARE;
        this.listX = this.x;
        this.listY = this.y;
        this.listZ = this.z;
    }

    /** Whether the section with this corner is out of reach for the list. */
    public boolean isBeyondList(int cornerX, int cornerY, int cornerZ) {
        return this.listReach != Double.POSITIVE_INFINITY
                && isBeyond(cornerX, cornerY, cornerZ, cornerX + SECTION, cornerY + SECTION, cornerZ + SECTION, this.listReach);
    }

    public boolean hides(RenderChunk section) {
        if (!isActive()) {
            return false;
        }
        BlockPos corner = section.getPosition();
        return isBeyond(corner.getX(), corner.getY(), corner.getZ(), corner.getX() + SECTION, corner.getY() + SECTION,
                corner.getZ() + SECTION, this.reach);
    }

    /** Whether some of the section is far enough away to fade. */
    public boolean isFading(RenderChunk section) {
        BlockPos corner = section.getPosition();
        double half = SECTION / 2.0D;
        // To the corner that is the farthest away.
        double dx = Math.abs(corner.getX() + half - this.x) + half;
        double dy = Math.abs(corner.getY() + half - this.y) + half;
        double dz = Math.abs(corner.getZ() + half - this.z) + half;
        return squared(dx, dy, dz) > this.fadeStart * this.fadeStart;
    }

    public boolean hides(Entity entity) {
        if (this.entityReach == Double.POSITIVE_INFINITY) {
            return false;
        }
        AxisAlignedBB box = entity.getEntityBoundingBox();
        // Room for what is drawn beyond the box, and for the way it goes until the next tick.
        return isBeyond(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, this.entityReach + 3.0D);
    }

    /** Compares with the nearest point of the box. One that is not a number, which entities can have, is never beyond. */
    private boolean isBeyond(double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double distance) {
        return squared(this.x - nearest(this.x, minX, maxX), this.y - nearest(this.y, minY, maxY),
                this.z - nearest(this.z, minZ, maxZ)) > distance * distance;
    }

    /** Unlike Math.clamp, this throws nothing. */
    private static double nearest(double value, double min, double max) {
        return Math.max(min, Math.min(value, max));
    }

    private static double squared(double x, double y, double z) {
        return x * x + y * y + z * z;
    }
}
