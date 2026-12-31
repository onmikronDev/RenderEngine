package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.scene.light.HitLight;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * A band of light in a {@link dev.onmikron.renderEngine.scene.Scene Scene}, bright in its middle. Turns to the viewer unless it is {@link #upright}:
 *
 * <pre>scene.band().to(x1, y1, z1, 0.1D, 0xFFFFFF, 0.0F).to(x2, y2, z2, 0.2D, 0xFFFFFF, 1.0F);</pre>
 */
public final class Band {
    private static final class Place {
        private final float x;
        private final float y;
        private final float z;
        private final double reach;
        private final int rgb;
        private final float alpha;
        private final boolean joined;

        private Place(float x, float y, float z, double reach, int rgb, float alpha, boolean joined) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.reach = reach;
            this.rgb = rgb;
            this.alpha = alpha;
            this.joined = joined;
        }
    }

    private final Frame frame;
    private final List<Place> places = new ArrayList<>();
    private boolean upright;
    private boolean lifted = true;

    public Band(Frame frame) {
        this.frame = frame;
    }

    /** @param reach from its middle to an edge @param alpha from 0 to 1 */
    public Band to(double x, double y, double z, double reach, int rgb, float alpha) {
        this.places.add(new Place((float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()),
                reach, rgb, alpha, !this.lifted));
        this.lifted = false;
        return this;
    }

    /** The next place begins a new band. */
    public Band gap() {
        this.lifted = true;
        return this;
    }

    /** Stands like a fence. */
    public Band upright() {
        this.upright = true;
        return this;
    }

    public void draw() {
        if (this.places.size() < 2 || !HitLight.begin()) {
            return;
        }
        WorldPlane camera = WorldProjection.camera();
        for (int i = 1; i < this.places.size(); i++) {
            Place to = this.places.get(i);
            if (to.joined) {
                piece(this.places.get(i - 1), to, camera);
            }
        }
        HitLight.end();
    }

    private void piece(Place from, Place to, WorldPlane camera) {
        double sideX = 0.0D;
        double sideY = 1.0D;
        double sideZ = 0.0D;
        if (!this.upright) {
            // Across the way and the look.
            double dx = to.x - from.x;
            double dy = to.y - from.y;
            double dz = to.z - from.z;
            sideX = dy * camera.normalZ() - dz * camera.normalY();
            sideY = dz * camera.normalX() - dx * camera.normalZ();
            sideZ = dx * camera.normalY() - dy * camera.normalX();
            double size = Math.sqrt(sideX * sideX + sideY * sideY + sideZ * sideZ);
            if (size < 1.0E-6D) {
                return;
            }
            sideX /= size;
            sideY /= size;
            sideZ /= size;
        }
        for (int i = 0; i < 4; i++) {
            Place at = i < 2 ? from : to;
            float edge = i == 0 || i == 3 ? -1.0F : 1.0F;
            HitLight.color(at.rgb, at.alpha);
            GL11.glTexCoord4f(0.0F, edge, HitLight.BAND, 0.0F);
            GL11.glVertex3d(at.x + sideX * at.reach * edge, at.y + sideY * at.reach * edge, at.z + sideZ * at.reach * edge);
        }
    }
}
