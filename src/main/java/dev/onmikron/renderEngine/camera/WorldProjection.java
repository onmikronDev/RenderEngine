package dev.onmikron.renderEngine.camera;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.WorldPlane;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.util.ScaledResolution;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.Vec3;


/** The camera of the current frame, for whatever is drawn relative to it. */
public final class WorldProjection {

    private static final float[] MV = new float[16];
    private static final float[] PROJ = new float[16];
    /** Both in one: from the render origin to clip space. */
    private static final float[] CLIP = new float[16];
    private static boolean captured;
    /** Whether it is another camera than that of the world. */
    private static boolean staged;

    private WorldProjection() {
    }

    /** Reads the camera once a picture. {@link dev.onmikron.renderEngine.RenderEngine#start} adds it before all others. */
    public static RenderEffect effect() {
        return new RenderEffect() {
            @Override
            public void prepare(Frame frame) {
                CameraMatrices.read(MV, PROJ);
                combine();
            }

            @Override
            public boolean showsInGhostMode() {
                return true;
            }
        };
    }

    private static void capture() {
        CameraMatrices.ask(MV, PROJ);
        combine();
    }

    private static void combine() {
        for (int column = 0; column < 4; column++) {
            for (int row = 0; row < 4; row++) {
                CLIP[column * 4 + row] = PROJ[row] * MV[column * 4] + PROJ[4 + row] * MV[column * 4 + 1]
                        + PROJ[8 + row] * MV[column * 4 + 2] + PROJ[12 + row] * MV[column * 4 + 3];
            }
        }
        captured = true;
    }

    /** How much the view enlarges: the cotangent of half its height. */
    public static float getZoom() {
        return captured ? PROJ[5] : 1.0F;
    }

    /**
     * Draws something with the camera that is set up in OpenGL right now, such as a small scene in a menu, and goes back
     * to that of the world after it.
     */
    public static void withCamera(Runnable drawing) {
        float[] modelview = MV.clone();
        float[] projection = PROJ.clone();
        float[] clip = CLIP.clone();
        boolean before = captured;
        capture();
        staged = true;
        try {
            drawing.run();
        } finally {
            staged = false;
            captured = before;
            System.arraycopy(modelview, 0, MV, 0, 16);
            System.arraycopy(projection, 0, PROJ, 0, 16);
            System.arraycopy(clip, 0, CLIP, 0, 16);
        }
    }

    /** Where it is seen from, relative to the render origin. */
    public static Vec3 eye() {
        if (!staged) {
            return ActiveRenderInfo.getPosition();
        }
        WorldPlane camera = camera();
        return new Vec3(camera.x(), camera.y(), camera.z());
    }

    /** The camera itself, facing the viewer: in third person it is not at the render origin. */
    public static WorldPlane camera() {
        float x = -(MV[0] * MV[12] + MV[1] * MV[13] + MV[2] * MV[14]);
        float y = -(MV[4] * MV[12] + MV[5] * MV[13] + MV[6] * MV[14]);
        float z = -(MV[8] * MV[12] + MV[9] * MV[13] + MV[10] * MV[14]);
        return new WorldPlane(x, y, z, MV[0], MV[4], MV[8], MV[1], MV[5], MV[9], MV[2], MV[6], MV[10]);
    }

    /**
     * The rectangle around a box on the screen, for many boxes per frame: nothing is allocated.
     *
     * @param out left, top, right and bottom in GUI pixels
     * @return whether any corner is in view depth; {@code out} is only filled then
     */
    public static boolean projectBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                                     ScaledResolution screen, float[] out) {
        if (!captured) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        RenderManager rm = mc.getRenderManager();
        float x = (float) (minX - rm.viewerPosX);
        float y = (float) (minY - rm.viewerPosY);
        float z = (float) (minZ - rm.viewerPosZ);
        float sizeX = (float) (maxX - minX);
        float sizeY = (float) (maxY - minY);
        float sizeZ = (float) (maxZ - minZ);
        float left = Float.MAX_VALUE;
        float low = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            float px = (i & 1) == 0 ? x : x + sizeX;
            float py = (i & 2) == 0 ? y : y + sizeY;
            float pz = (i & 4) == 0 ? z : z + sizeZ;
            float w = CLIP[3] * px + CLIP[7] * py + CLIP[11] * pz + CLIP[15];
            float depth = CLIP[2] * px + CLIP[6] * py + CLIP[10] * pz + CLIP[14];
            // Behind the camera or beyond the view.
            if (w <= 0.0F || depth < -w || depth > w) {
                continue;
            }
            float ndcX = (CLIP[0] * px + CLIP[4] * py + CLIP[8] * pz + CLIP[12]) / w;
            float ndcY = (CLIP[1] * px + CLIP[5] * py + CLIP[9] * pz + CLIP[13]) / w;
            left = Math.min(left, ndcX);
            right = Math.max(right, ndcX);
            low = Math.min(low, ndcY);
            high = Math.max(high, ndcY);
        }
        if (left > right) {
            return false;
        }
        // As in project: the window's size, not the viewport's.
        float width = (float) mc.displayWidth / screen.getScaleFactor();
        float height = (float) mc.displayHeight / screen.getScaleFactor();
        out[0] = (left * 0.5F + 0.5F) * width;
        out[1] = (0.5F - high * 0.5F) * height;
        out[2] = (right * 0.5F + 0.5F) * width;
        out[3] = (0.5F - low * 0.5F) * height;
        return true;
    }

    public static ProjectedPoint project(double worldX, double worldY, double worldZ) {
        if (!captured) {
            return new ProjectedPoint(0.0F, 0.0F, 0.0F, false);
        }

        Minecraft mc = Minecraft.getMinecraft();
        RenderManager rm = mc.getRenderManager();
        float rx = (float) (worldX - rm.viewerPosX);
        float ry = (float) (worldY - rm.viewerPosY);
        float rz = (float) (worldZ - rm.viewerPosZ);

        float cx = CLIP[0] * rx + CLIP[4] * ry + CLIP[8] * rz + CLIP[12];
        float cy = CLIP[1] * rx + CLIP[5] * ry + CLIP[9] * rz + CLIP[13];
        float cz = CLIP[2] * rx + CLIP[6] * ry + CLIP[10] * rz + CLIP[14];
        float cw = CLIP[3] * rx + CLIP[7] * ry + CLIP[11] * rz + CLIP[15];

        // Cull points behind the camera
        if (cw <= 0.0F) {
            return new ProjectedPoint(0.0F, 0.0F, 0.0F, false);
        }

        float ndcX = cx / cw;
        float ndcY = cy / cw;
        float ndcZ = cz / cw;

        boolean visible = ndcZ >= -1.0F && ndcZ <= 1.0F;

        // Not the viewport's size: shaders can draw the world at another resolution than the window's.
        float winX = (ndcX * 0.5F + 0.5F) * mc.displayWidth;
        float winY = (ndcY * 0.5F + 0.5F) * mc.displayHeight;

        ScaledResolution sr = new ScaledResolution(mc);
        float scale = sr.getScaleFactor();
        float sx = winX / scale;
        float sy = (mc.displayHeight - winY) / scale;

        return new ProjectedPoint(sx, sy, ndcZ, visible);
    }

    public static final class ProjectedPoint {
        private final float x;
        private final float y;
        private final float z;
        private final boolean visible;

        public ProjectedPoint(float x, float y, float z, boolean visible) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.visible = visible;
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

        public boolean visible() {
            return this.visible;
        }
    }
}
