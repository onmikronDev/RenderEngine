package dev.onmikron.renderEngine.entity;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Bodies in plain colors, drawn over the world as one picture, so that parts which cover each other do not add up:
 *
 * <pre>
 * Figures chams = scene.figures().armor().item().fill(0.5F).outline();
 * chams.player(player).hidden(0xFFFF5050).visible(0xFF50FF50);
 * </pre>
 *
 * {@link #halo} shows a line with light around them instead, and {@link #shader} whatever a shader of your own makes of them.
 *
 * An animation, effect or opacity is for all of them as one. One that moves them makes them leave their players.
 */
public final class Figures extends Drawn<Figures> {
    private static final FigureCanvas CANVAS = new FigureCanvas();
    private static final int[] BOX = {0, 1, 3, 2, 4, 5, 7, 6, 0, 1, 5, 4, 2, 3, 7, 6, 0, 2, 6, 4, 1, 3, 7, 5};
    private static boolean drawing;

    /** One of them. Without a color it has that of the client and only shows where it can be seen. */
    public static final class Figure {
        private final Runnable model;
        /** Its middle, relative to the viewer. */
        private final Vec3 middle;
        private boolean colored;
        private int hidden;
        private int visible;
        private boolean seen = true;

        private Figure(Vec3 middle, Runnable model) {
            this.middle = middle;
            this.model = model;
        }

        /** Everywhere, also behind walls. */
        public Figure color(int argb) {
            return hidden(argb).visible(argb);
        }

        /** Where something is before it; 0 for nothing. */
        public Figure hidden(int argb) {
            this.hidden = argb;
            this.colored = true;
            return this;
        }

        /** Where it can be seen; 0 for nothing. */
        public Figure visible(int argb) {
            this.visible = argb;
            this.colored = true;
            return this;
        }

        /** Whether it can be seen as a whole. With a shader pack that decides, as it cannot be told for every pixel. */
        public Figure seen(boolean seen) {
            this.seen = seen;
            return this;
        }
    }

    private final Frame frame;
    private final List<Figure> all = new ArrayList<>();
    private final List<Consumer<ShaderProgram>> values = new ArrayList<>();
    private boolean armor;
    private boolean item;
    private boolean flat;
    private float fill = 1.0F;
    private boolean outline;
    private float width;
    private float size;
    private float strength;
    private String shader;

    public Figures(Frame frame) {
        this.frame = frame;
    }

    /** The body of a player in the pose it has now, without the outer layer of its skin. One in bed is left out. */
    public Figure player(EntityPlayer player) {
        PlayerPose pose = PlayerPose.of(player, this.frame.partialTicks());
        Figure figure = new Figure(pose == null ? null : new Vec3(pose.x(), pose.y() + player.height * 0.5D, pose.z()), () -> {
            CANVAS.reach(pose.x(), pose.y(), pose.z(), pose.player().height);
            GlStateManager.pushMatrix();
            GlStateManager.translate(pose.x(), pose.y(), pose.z());
            PlayerBody.plain(pose.renderer(), pose.player(), pose.yaw(), pose.headYaw(), pose.pitch(), this.frame.partialTicks());
            if (this.armor || this.item) {
                CANVAS.textured(true);
                PlayerBody.worn(pose.renderer(), pose.player(), pose.headYaw(), pose.pitch(), this.frame.partialTicks(), this.armor, this.item);
                CANVAS.textured(false);
            }
            GlStateManager.popMatrix();
        });
        if (pose != null) {
            this.all.add(figure);
        }
        return figure;
    }

    public Figure box(AxisAlignedBB box) {
        AxisAlignedBB seen = box.offset(-this.frame.originX(), -this.frame.originY(), -this.frame.originZ());
        Figure figure = new Figure(new Vec3((seen.minX + seen.maxX) * 0.5D, (seen.minY + seen.maxY) * 0.5D, (seen.minZ + seen.maxZ) * 0.5D), () -> {
            CANVAS.reach(seen.minX, seen.minY, seen.minZ, seen.maxY - seen.minY);
            drawBox(seen);
        });
        this.all.add(figure);
        return figure;
    }

    /** Players with what they wear, also a block or head on theirs. */
    public Figures armor() {
        return armor(true);
    }

    public Figures armor(boolean shown) {
        this.armor = shown;
        return this;
    }

    /** Players with what they hold. */
    public Figures item() {
        return item(true);
    }

    public Figures item(boolean shown) {
        this.item = shown;
        return this;
    }

    /** One even color, without light and shade. */
    public Figures flat() {
        this.flat = true;
        return this;
    }

    /** How much they cover what is behind them, from 0 to 1. */
    public Figures fill(float part) {
        this.fill = part;
        return this;
    }

    /** With a thin line along the edge, which {@link #fill} does not change. */
    public Figures outline() {
        return outline(true);
    }

    public Figures outline(boolean shown) {
        this.outline = shown;
        return this;
    }

    /**
     * Only a line around them, with light around that.
     *
     * @param width    of the line, in pixels
     * @param size     of the light, in pixels
     * @param strength of the light, 0 for none
     */
    public Figures halo(float width, float size, float strength) {
        this.width = width;
        this.size = size;
        this.strength = strength;
        return flat();
    }

    /** The picture of them goes over the world with that shader. It gets {@code uPicture}, {@code uPixel}, {@code uTime} and {@code vUv}; alpha is the height, see chams_gradient.fsh. */
    public Figures shader(String name) {
        this.shader = name;
        return this;
    }

    /** For the shader. */
    public Figures set(String name, float value) {
        this.values.add(program -> program.setUniform1f(name, value));
        return this;
    }

    public Figures set(String name, float x, float y) {
        this.values.add(program -> program.setUniform2f(name, x, y));
        return this;
    }

    public Figures color(String name, int argb) {
        this.values.add(program -> program.color(name, argb));
        return this;
    }

    /** Whether models are drawn for this now, which have no shimmer of enchantments then. */
    public static boolean isDrawing() {
        return drawing;
    }

    /** Once a picture: gives the memory back when nobody has used it for a while. */
    public static void rest() {
        CANVAS.rest();
    }

    public void draw() {
        if (this.all.isEmpty()) {
            return;
        }
        if (isPlain()) {
            drawPlain();
            return;
        }
        float[] middle = new float[3];
        for (Figure figure : this.all) {
            middle[0] += (float) figure.middle.x / this.all.size();
            middle[1] += (float) figure.middle.y / this.all.size();
            middle[2] += (float) figure.middle.z / this.all.size();
        }
        draw(middle[0], middle[1], middle[2], 0.0F, this::drawPlain);
    }

    private void drawPlain() {
        if (!CANVAS.begin(this.flat, this.shader != null)) {
            return;
        }
        drawing = true;
        try {
            int own = RenderStyle.color();
            for (Figure figure : this.all) {
                CANVAS.color(figure.hidden, figure.colored ? figure.visible : own, figure.seen);
                figure.model.run();
            }
        } finally {
            drawing = false;
            CANVAS.leave();
        }
        if (this.shader != null) {
            CANVAS.end(this.shader, this.values);
        } else if (this.width > 0.0F) {
            CANVAS.endGlow(this.width, this.size, this.strength);
        } else {
            CANVAS.end(this.fill, this.outline);
        }
    }

    private static void drawBox(AxisAlignedBB box) {
        double[] x = {box.minX, box.maxX};
        double[] y = {box.minY, box.maxY};
        double[] z = {box.minZ, box.maxZ};
        GL11.glBegin(GL11.GL_QUADS);
        for (int corner : BOX) {
            GL11.glVertex3d(x[corner & 1], y[corner >> 1 & 1], z[corner >> 2]);
        }
        GL11.glEnd();
    }
}
