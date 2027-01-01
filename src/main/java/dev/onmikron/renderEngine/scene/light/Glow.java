package dev.onmikron.renderEngine.scene.light;

import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.style.RenderStyle;
import org.lwjgl.opengl.GL11;

import java.util.List;

/** One light in a {@link dev.onmikron.renderEngine.scene.Scene Scene}. Faces the viewer and has the colors of the {@link RenderStyle} unless it is told otherwise. */
public final class Glow extends Drawn<Glow> {
    private static final WorldPlane GROUND = WorldPlane.fromRotation(0.0F, 90.0F);

    public final Light light;
    private final float x;
    private final float y;
    private final float z;
    private final float reach;
    /** Three numbers for each of the four, or null for a square that {@link #facing} turns. */
    private final float[] corners;
    private WorldPlane facing;
    private int color = RenderStyle.color();
    private int second = RenderStyle.second();
    private float alpha = 1.0F;
    /** Whether the right end has the second color and an alpha of its own. */
    private boolean ends;
    private float endAlpha;
    private int seed;
    private float age;
    private float seconds = AuraLight.time();

    public Glow(Light light, float x, float y, float z, float reach) {
        this.light = light;
        this.x = x;
        this.y = y;
        this.z = z;
        this.reach = reach;
        this.corners = null;
        this.facing = WorldProjection.camera();
    }

    /** Between these corners: left and right below, right and left above. */
    public Glow(Light light, float[] corners) {
        this.light = light;
        this.x = 0.0F;
        this.y = 0.0F;
        this.z = 0.0F;
        this.reach = 0.0F;
        this.corners = corners;
    }

    /** Lies on the ground. */
    public Glow flat() {
        this.facing = GROUND;
        return this;
    }

    /** Lies in a plane that is turned like that one instead of facing the viewer. */
    public Glow facing(WorldPlane plane) {
        this.facing = plane;
        return this;
    }

    /** Turned within its plane, in degrees. Like {@link #flat} and {@link #facing} not for one with corners, such as a streak. */
    public Glow turned(float degrees) {
        if (this.corners == null) {
            this.facing = this.facing.rolled(degrees);
        }
        return this;
    }

    public Glow color(int rgb) {
        return colors(rgb, rgb);
    }

    /** Most of them run from one to the other. */
    public Glow colors(int rgb, int second) {
        this.color = rgb;
        this.second = second;
        return this;
    }

    /** From 0 to 1. */
    public Glow alpha(float alpha) {
        this.alpha = alpha;
        return this;
    }

    /** From 0 when it begins to 1 when it ends. */
    public Glow age(float age) {
        this.age = age;
        return this;
    }

    /** From 0 to 31; another look for each. For {@link Light#FLASH} and {@link Light#WAVE}. */
    public Glow seed(int seed) {
        this.seed = seed;
        return this;
    }

    /** Its left end looks like this and its right end like that. Not for bubbles, circles and rings. */
    public Glow ends(int rgb, float alpha, int endRgb, float endAlpha) {
        this.ends = true;
        this.endAlpha = endAlpha;
        return colors(rgb, endRgb).alpha(alpha);
    }

    /** For what moves in it; the same clock for all unless given. */
    public Glow seconds(float seconds) {
        this.seconds = seconds;
        return this;
    }

    /** All of them in order, which have the same shader. */
    public static void draw(List<Glow> lights) {
        boolean open = false;
        for (Glow light : lights) {
            if (light.isPlain()) {
                if (!open && !light.begin()) {
                    return;
                }
                open = true;
                light.draw();
                continue;
            }
            if (open) {
                light.end();
                open = false;
            }
            float[] middle = light.middle();
            light.draw(middle[0], middle[1], middle[2], middle[3], () -> {
                if (light.begin()) {
                    light.draw();
                    light.end();
                }
            });
        }
        if (open) {
            lights.getFirst().end();
        }
    }

    private boolean begin() {
        return this.light.aura ? AuraLight.begin() : HitLight.begin();
    }

    private void end() {
        if (this.light.aura) {
            AuraLight.end();
        } else {
            HitLight.end();
        }
    }

    /** And how far it reaches from there. */
    private float[] middle() {
        if (this.corners == null) {
            return new float[]{this.x, this.y, this.z, this.reach};
        }
        float[] middle = new float[4];
        for (int i = 0; i < 12; i++) {
            middle[i % 3] += this.corners[i] / 4.0F;
        }
        for (int i = 0; i < 12; i++) {
            middle[3] = Math.max(middle[3], Math.abs(this.corners[i] - middle[i % 3]));
        }
        return middle;
    }

    /** With the shader of its light in use. */
    private void draw() {
        WorldPlane plane = this.corners == null ? this.facing.at(this.x, this.y, this.z) : null;
        float shape = this.light.shape + 8.0F * this.seed;
        if (this.light.aura) {
            AuraLight.colors(this.color, this.second, this.alpha, this.seconds);
        } else {
            HitLight.color(this.color, this.alpha);
        }
        for (int corner = 0; corner < 4; corner++) {
            // OpenGL cuts it in two from the first corner on; in a ribbon that shows where it bends.
            int i = this.ends ? (corner + 3) % 4 : corner;
            float right = i == 0 || i == 3 ? -1.0F : 1.0F;
            float up = i < 2 ? -1.0F : 1.0F;
            if (this.ends) {
                HitLight.color(right < 0.0F ? this.color : this.second, right < 0.0F ? this.alpha : this.endAlpha);
            }
            GL11.glTexCoord4f(right, up, shape, this.age);
            if (plane == null) {
                GL11.glVertex3f(this.corners[i * 3], this.corners[i * 3 + 1], this.corners[i * 3 + 2]);
            } else {
                plane.vertex(right * this.reach, up * this.reach, 0.0F);
            }
        }
    }
}
