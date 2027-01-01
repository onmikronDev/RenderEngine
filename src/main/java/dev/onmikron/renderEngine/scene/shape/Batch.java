package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.model.Tint;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.Arrays;

/** Corners of shapes that look the same way and are drawn in one go. */
public final class Batch {
    private static final int VALUES = 3;

    private final Material material;
    private final boolean throughWalls;
    /** 0 for sides. */
    private final float width;
    private float[] places = new float[VALUES * 64];
    private int[] colors = new int[64];
    private int size;
    private int color;

    private final boolean solid;
    /** See {@link Shape#cut}. */
    private final double cut;
    private final boolean below;
    private final double originY;

    public Batch(Shape like, Frame frame, float width) {
        this.material = like.material;
        this.throughWalls = like.throughWalls;
        this.solid = like.solid;
        this.cut = like.cut;
        this.below = like.below;
        this.originY = frame.originY();
        this.width = width;
    }

    public boolean fits(Shape shape, float width) {
        return this.material == shape.material && this.throughWalls == shape.throughWalls && this.solid == shape.solid
                && Double.compare(this.cut, shape.cut) == 0 && this.below == shape.below && this.width == width;
    }

    public void color(int argb) {
        this.color = argb;
    }

    public void corner(double x, double y, double z) {
        if (this.size == this.colors.length) {
            this.places = Arrays.copyOf(this.places, this.places.length * 2);
            this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
        }
        int at = this.size * VALUES;
        this.places[at] = (float) x;
        this.places[at + 1] = (float) y;
        this.places[at + 2] = (float) z;
        this.colors[this.size++] = this.color;
    }

    /** Puts what is in it where an {@link dev.onmikron.renderEngine.scene.Scene#animated Scene#animated} has it now. The place is the one that it grows around. */
    public void animate(Pose pose, float x, float y, float z) {
        float[] to = pose.inWorld(x, y, z);
        for (int i = 0; i < this.size; i++) {
            int at = i * VALUES;
            float cornerX = this.places[at];
            float cornerY = this.places[at + 1];
            float cornerZ = this.places[at + 2];
            for (int row = 0; row < VALUES; row++) {
                this.places[at + row] = to[row] * cornerX + to[row + 4] * cornerY + to[row + 8] * cornerZ + to[row + 12];
            }
            this.colors[i] = Tint.of(this.colors[i], pose.opacity());
        }
    }

    /** The corners of a box around all that is in it, the lower one first, or null if there is nothing. */
    public float[] bounds() {
        if (this.size == 0) {
            return null;
        }
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < this.size * VALUES; i++) {
            box[i % VALUES] = Math.min(box[i % VALUES], this.places[i]);
            box[i % VALUES + VALUES] = Math.max(box[i % VALUES + VALUES], this.places[i]);
        }
        return box;
    }

    public Material material() {
        return this.material;
    }

    /** What {@link #draw} needs. */
    public static void setUp() {
        GL20.glUseProgram(0);
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        // Or what is almost gone would vanish at once.
        GlStateManager.disableAlpha();
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        GlStateManager.depthMask(false);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
    }

    public void draw(Material as) {
        as.apply();
        if (this.throughWalls) {
            GlStateManager.disableDepth();
        } else {
            GlStateManager.enableDepth();
        }
        if (this.width > 0.0F) {
            GL11.glLineWidth(this.width);
        }
        boolean cuts = !Double.isNaN(this.cut);
        if (cuts) {
            double height = this.cut - this.originY;
            // Reflections use the first plane.
            GL11.glEnable(GL11.GL_CLIP_PLANE1);
            GlArrays.clipPlane(GL11.GL_CLIP_PLANE1, 0.0D, this.below ? -1.0D : 1.0D, 0.0D, this.below ? height : -height);
        }
        if (this.solid) {
            GlStateManager.depthMask(true);
        }
        GL11.glBegin(this.width > 0.0F ? GL11.GL_LINES : GL11.GL_QUADS);
        for (int i = 0; i < this.size; i++) {
            int argb = this.colors[i];
            GL11.glColor4f((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F);
            GL11.glVertex3f(this.places[i * VALUES], this.places[i * VALUES + 1], this.places[i * VALUES + 2]);
        }
        GL11.glEnd();
        if (this.solid) {
            GlStateManager.depthMask(false);
        }
        if (cuts) {
            GL11.glDisable(GL11.GL_CLIP_PLANE1);
        }
    }
}
