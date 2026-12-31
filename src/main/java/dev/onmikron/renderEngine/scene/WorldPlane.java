package dev.onmikron.renderEngine.scene;

import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * A flat surface in the world. The origin is relative to the render origin ({@code RenderManager.viewerPos}); the axes
 * point right, up and out of the surface.
 */
public final class WorldPlane {
    private final float x;
    private final float y;
    private final float z;
    private final float rightX;
    private final float rightY;
    private final float rightZ;
    private final float upX;
    private final float upY;
    private final float upZ;
    private final float normalX;
    private final float normalY;
    private final float normalZ;

    public WorldPlane(float x, float y, float z, float rightX, float rightY, float rightZ, float upX, float upY, float upZ, float normalX, float normalY, float normalZ) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.rightX = rightX;
        this.rightY = rightY;
        this.rightZ = rightZ;
        this.upX = upX;
        this.upY = upY;
        this.upZ = upZ;
        this.normalX = normalX;
        this.normalY = normalY;
        this.normalZ = normalZ;
    }

    public float x() {
        return this.x;
    }

    public float y() {
        return this.y;
    }

    public float z() {
        return this.z;
    }

    public float rightX() {
        return this.rightX;
    }

    public float rightY() {
        return this.rightY;
    }

    public float rightZ() {
        return this.rightZ;
    }

    public float upX() {
        return this.upX;
    }

    public float upY() {
        return this.upY;
    }

    public float upZ() {
        return this.upZ;
    }

    public float normalX() {
        return this.normalX;
    }

    public float normalY() {
        return this.normalY;
    }

    public float normalZ() {
        return this.normalZ;
    }

    /** Axes of something turned like a head, facing its yaw and pitch in degrees. */
    public static WorldPlane fromRotation(float yaw, float pitch) {
        double a = Math.toRadians(-yaw);
        double p = Math.toRadians(pitch);
        float sinA = (float) Math.sin(a);
        float cosA = (float) Math.cos(a);
        float sinP = (float) Math.sin(p);
        float cosP = (float) Math.cos(p);
        return new WorldPlane(0.0F, 0.0F, 0.0F,
                cosA, 0.0F, -sinA,
                sinP * sinA, cosP, sinP * cosA,
                cosP * sinA, -sinP, cosP * cosA);
    }

    public WorldPlane at(float x, float y, float z) {
        return new WorldPlane(x, y, z, this.rightX, this.rightY, this.rightZ, this.upX, this.upY, this.upZ,
                this.normalX, this.normalY, this.normalZ);
    }

    /** Moves the origin along the plane's own axes. */
    public WorldPlane moved(float right, float up, float out) {
        return at(pointX(right, up, out), pointY(right, up, out), pointZ(right, up, out));
    }

    /** Turned around the up axis, in radians. */
    public WorldPlane yawed(double angle) {
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        return new WorldPlane(this.x, this.y, this.z,
                this.rightX * cos - this.normalX * sin, this.rightY * cos - this.normalY * sin, this.rightZ * cos - this.normalZ * sin,
                this.upX, this.upY, this.upZ,
                this.rightX * sin + this.normalX * cos, this.rightY * sin + this.normalY * cos, this.rightZ * sin + this.normalZ * cos);
    }

    /** Turned around the right axis, in radians: the top goes to the front and the front down. */
    public WorldPlane pitched(double angle) {
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        return new WorldPlane(this.x, this.y, this.z, this.rightX, this.rightY, this.rightZ,
                this.upX * cos + this.normalX * sin, this.upY * cos + this.normalY * sin, this.upZ * cos + this.normalZ * sin,
                this.normalX * cos - this.upX * sin, this.normalY * cos - this.upY * sin, this.normalZ * cos - this.upZ * sin);
    }

    /** Turned counterclockwise within the plane, in degrees. */
    public WorldPlane rolled(float degrees) {
        float sin = (float) Math.sin(Math.toRadians(degrees));
        float cos = (float) Math.cos(Math.toRadians(degrees));
        return new WorldPlane(this.x, this.y, this.z,
                this.rightX * cos + this.upX * sin, this.rightY * cos + this.upY * sin, this.rightZ * cos + this.upZ * sin,
                this.upX * cos - this.rightX * sin, this.upY * cos - this.rightY * sin, this.upZ * cos - this.rightZ * sin,
                this.normalX, this.normalY, this.normalZ);
    }

    /** From the origin to that place on it, as wide as in the world. */
    public Vec3 way(float right, float up, float out) {
        return new Vec3(pointX(right, up, out) - this.x, pointY(right, up, out) - this.y, pointZ(right, up, out) - this.z);
    }

    public void vertex(float right, float up, float out) {
        GL11.glVertex3f(pointX(right, up, out), pointY(right, up, out), pointZ(right, up, out));
    }

    public float pointX(float right, float up, float out) {
        return this.x + this.rightX * right + this.upX * up + this.normalX * out;
    }

    public float pointY(float right, float up, float out) {
        return this.y + this.rightY * right + this.upY * up + this.normalY * out;
    }

    public float pointZ(float right, float up, float out) {
        return this.z + this.rightZ * right + this.upZ * up + this.normalZ * out;
    }
}
