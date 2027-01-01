package dev.onmikron.renderEngine.scene;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.effect.EffectList;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.entity.Figures;
import dev.onmikron.renderEngine.entity.PlayerBody;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.post.EffectCanvas;
import dev.onmikron.renderEngine.scene.light.AuraMesh;
import dev.onmikron.renderEngine.scene.light.Glow;
import dev.onmikron.renderEngine.scene.light.Lamp;
import dev.onmikron.renderEngine.scene.light.Light;
import dev.onmikron.renderEngine.scene.model.WorldModel;
import dev.onmikron.renderEngine.scene.shape.Band;
import dev.onmikron.renderEngine.scene.shape.Batch;
import dev.onmikron.renderEngine.scene.shape.Material;
import dev.onmikron.renderEngine.scene.shape.Mesh;
import dev.onmikron.renderEngine.scene.shape.RibbonPoint;
import dev.onmikron.renderEngine.scene.shape.ShaderShape;
import dev.onmikron.renderEngine.scene.shape.Shape;
import dev.onmikron.renderEngine.scene.shape.TexturedMesh;
import dev.onmikron.renderEngine.scene.shape.Trace;
import dev.onmikron.renderEngine.scene.shape.WorldPicture;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.text.MsdfFont;
import dev.onmikron.renderEngine.text.WorldText;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Draws in the world, see {@link dev.onmikron.renderEngine.effect.RenderEffect#draw3D RenderEffect#draw3D}. All places are those of the world. Ask for shapes and say how
 * they look; how OpenGL has to be set up for it is not the caller's business:
 *
 * <pre>
 * scene.ring(x, y, z, 2.2D).outline(color, 3.0F);
 * scene.path(points).outline(0xFFFFFFFF, 2.0F).throughWalls();
 * scene.shader("example/portal.fsh", x, y, z, 1.5D).flat();
 * scene.custom(() -> { ... own OpenGL ... });
 * </pre>
 *
 * Shapes appear in the order they were asked for, once the one who asked is done.
 */
public final class Scene {
    /** The corners of a box; bit 0 is x, bit 1 y and bit 2 z. */
    private static final int[] BOX_SIDES = {0, 1, 5, 4, 2, 6, 7, 3, 0, 2, 3, 1, 4, 5, 7, 6, 0, 4, 6, 2, 1, 3, 7, 5};
    private static final int[] BOX_LINES = {0, 1, 1, 5, 5, 4, 4, 0, 2, 3, 3, 7, 7, 6, 6, 2, 0, 2, 1, 3, 5, 7, 4, 6};
    private static final double SEGMENT = 0.3D;

    private final Frame frame;
    private final boolean reflection;
    /** Batches and what callers draw themselves, in order. */
    private final List<Runnable> steps = new ArrayList<>();
    private Batch batch;
    /** Lights in a row that the same shader draws. */
    private List<Glow> lights;
    /** What has light around it, once more, by how far that reaches. */
    private Map<Float, List<Batch>> glowing = new HashMap<>();
    /** For raytracing. */
    private final List<Lamp> lamps = new ArrayList<>();
    /** Texts in a row. */
    private List<WorldText> texts;
    /** Items and blocks in a row. */
    private List<WorldModel> models;
    private List<TexturedMesh> meshes;
    /** The last one asked for: how it looks is only known when the next one comes. */
    private Shape open;
    /** The same for a group, and how to draw it. */
    private Runnable openGroup;

    public Scene(Frame frame, boolean reflection) {
        this.frame = frame;
        this.reflection = reflection;
    }

    public Frame getFrame() {
        return this.frame;
    }

    /** Whether this is what water shows. What is flat on the screen or begins at the viewer has no place there, but the player does. */
    public boolean isReflection() {
        return this.reflection;
    }

    public Shape box(AxisAlignedBB box) {
        return add(new Shape() {
            @Override
            public void addLines(Batch to) {
                corners(to, box, BOX_LINES);
            }

            @Override
            public void addSides(Batch to) {
                corners(to, box, BOX_SIDES);
            }
        });
    }

    /** A cube around its middle. */
    public Shape cube(double x, double y, double z, double size) {
        double half = size / 2.0D;
        return box(new AxisAlignedBB(x - half, y - half, z - half, x + half, y + half, z + half));
    }

    public Shape line(double x1, double y1, double z1, double x2, double y2, double z2) {
        return path(ImmutableList.of(new Vec3(x1, y1, z1), new Vec3(x2, y2, z2)));
    }

    /** A line through all of the points. */
    public Shape path(List<Vec3> points) {
        return add(new Shape() {
            @Override
            public void addLines(Batch to) {
                for (int i = 1; i < points.size(); i++) {
                    corner(to, points.get(i - 1));
                    corner(to, points.get(i));
                }
            }

            @Override
            public void addSides(Batch to) {
            }
        });
    }

    /** A line that may change its color on the way; tell it the places one by one. */
    public Trace trace(float width) {
        Trace trace = new Trace(this.frame, width);
        add(trace);
        return trace;
    }

    /** A circle that lies flat, filled or only its line. */
    public Shape ring(double x, double y, double z, double radius) {
        int parts = Numbers.clamp(Math.round(2.0D * Math.PI * radius / SEGMENT), 16, 96);
        double[] sin = new double[parts + 1];
        double[] cos = new double[parts + 1];
        for (int i = 0; i <= parts; i++) {
            double angle = 2.0D * Math.PI * (i % parts) / parts;
            sin[i] = Math.sin(angle) * radius;
            cos[i] = Math.cos(angle) * radius;
        }
        return add(new Shape() {
            @Override
            public void addLines(Batch to) {
                for (int i = 0; i < parts; i++) {
                    corner(to, x + cos[i], y, z + sin[i]);
                    corner(to, x + cos[i + 1], y, z + sin[i + 1]);
                }
            }

            @Override
            public void addSides(Batch to) {
                for (int i = 0; i < parts; i++) {
                    corner(to, x, y, z);
                    corner(to, x, y, z);
                    corner(to, x + cos[i], y, z + sin[i]);
                    corner(to, x + cos[i + 1], y, z + sin[i + 1]);
                }
            }
        });
    }

    /** A flat piece with these four corners, one after the other around it. */
    public Shape quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        Vec3[] corners = {a, b, c, d};
        return add(new Shape() {
            @Override
            public void addLines(Batch to) {
                for (int i = 0; i < 4; i++) {
                    corner(to, corners[i]);
                    corner(to, corners[(i + 1) % 4]);
                }
            }

            @Override
            public void addSides(Batch to) {
                for (Vec3 each : corners) {
                    corner(to, each);
                }
            }
        });
    }

    /** A rectangle on a plane, whose origin is as {@link Frame#toView} gives it. */
    public Shape rect(WorldPlane on, float left, float bottom, float right, float top) {
        WorldPlane[] corners = {on.moved(left, bottom, 0.0F), on.moved(right, bottom, 0.0F), on.moved(right, top, 0.0F), on.moved(left, top, 0.0F)};
        return add(new Shape() {
            @Override
            public void addLines(Batch to) {
                for (int i = 0; i < 4; i++) {
                    corner(to, corners[i]);
                    corner(to, corners[(i + 1) % 4]);
                }
            }

            @Override
            public void addSides(Batch to) {
                for (WorldPlane each : corners) {
                    corner(to, each);
                }
            }

            private void corner(Batch to, WorldPlane place) {
                to.corner(place.x(), place.y(), place.z());
            }
        });
    }

    /** A square that always faces the viewer, such as a particle. */
    public Shape square(double x, double y, double z, double size) {
        WorldPlane view = WorldProjection.camera();
        double half = size / 2.0D;
        Vec3 right = new Vec3(view.rightX() * half, view.rightY() * half, view.rightZ() * half);
        Vec3 up = new Vec3(view.upX() * half, view.upY() * half, view.upZ() * half);
        Vec3 middle = new Vec3(x, y, z);
        return quad(middle.subtract(right).subtract(up), middle.add(right).subtract(up), middle.add(right).add(up), middle.subtract(right).add(up));
    }

    /** Sides with a color for each corner. */
    public Mesh sides() {
        return add(new Mesh(this.frame, 0.0F));
    }

    /** Lines with a color for each end; the width is in pixels. */
    public Mesh lines(float width) {
        return add(new Mesh(this.frame, width));
    }

    /** The model of a player in one color, which may be see-through. */
    public Group player(AbstractClientPlayer player, double x, double y, double z, float yaw, float pitch, int argb) {
        return group(x, y + player.height * 0.5D, z, player.height, () -> drawPlayer(player, x, y, z, yaw, pitch, argb));
    }

    private void drawPlayer(AbstractClientPlayer player, double x, double y, double z, float yaw, float pitch, int argb) {
        Render<?> render = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(player);
        if (!(render instanceof RenderPlayer)) {
            return;
        }
        RenderPlayer renderer = (RenderPlayer) render;
        custom(() -> {
            Batch.setUp();
            Material.PAINT.apply();
            GlStateManager.enableDepth();
            // The model hides its own far side, so overlapping parts do not add up.
            GlStateManager.depthMask(true);
            GlStateManager.enableTexture2D();
            GlStateManager.translate(x - this.frame.originX(), y - this.frame.originY(), z - this.frame.originZ());
            GlStateManager.color((argb >> 16 & 0xFF) / 255.0F, (argb >> 8 & 0xFF) / 255.0F, (argb & 0xFF) / 255.0F, (argb >>> 24) / 255.0F);
            PlayerBody.ghost(renderer, player, yaw, pitch, this.frame.partialTicks());
        });
    }

    /** Something that glows, up to {@code reach} from its middle. */
    public Glow light(Light light, double x, double y, double z, double reach) {
        return add(new Glow(light, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) reach));
    }

    /** One between these corners, one after the other around it. It runs from the side of {@code a} and {@code d} to the other. */
    public Glow light(Light light, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        float[] corners = new float[12];
        place(corners, 0, a.x, a.y, a.z);
        place(corners, 1, b.x, b.y, b.z);
        place(corners, 2, c.x, c.y, c.z);
        place(corners, 3, d.x, d.y, d.z);
        return add(new Glow(light, corners));
    }

    /**
     * A light that runs from one place to another, its side to the viewer, such as a spark.
     *
     * @param width from its middle to its side
     */
    public Glow streak(Light light, double x1, double y1, double z1, double x2, double y2, double z2, double width) {
        WorldPlane camera = WorldProjection.camera();
        double toX = camera.x() - (x1 - this.frame.originX());
        double toY = camera.y() - (y1 - this.frame.originY());
        double toZ = camera.z() - (z1 - this.frame.originZ());
        double sideX = (y2 - y1) * toZ - (z2 - z1) * toY;
        double sideY = (z2 - z1) * toX - (x2 - x1) * toZ;
        double sideZ = (x2 - x1) * toY - (y2 - y1) * toX;
        double by = width / Math.max(1.0E-6D, Math.sqrt(sideX * sideX + sideY * sideY + sideZ * sideZ));
        sideX *= by;
        sideY *= by;
        sideZ *= by;
        float[] corners = new float[12];
        place(corners, 0, x1 - sideX, y1 - sideY, z1 - sideZ);
        // The shader draws a pillar upwards and all others to the right.
        boolean up = light == Light.PILLAR;
        place(corners, up ? 3 : 1, x2 - sideX, y2 - sideY, z2 - sideZ);
        place(corners, 2, x2 + sideX, y2 + sideY, z2 + sideZ);
        place(corners, up ? 1 : 3, x1 + sideX, y1 + sideY, z1 + sideZ);
        return add(new Glow(light, corners));
    }

    /**
     * A light along all of the points, its side to the viewer, without gaps where it bends.
     *
     * @param light one of those a {@link #streak} can have
     * @param age   as in {@link Glow#age}
     */
    public Group ribbon(Light light, List<RibbonPoint> points, float age) {
        if (points.isEmpty()) {
            return new Group();
        }
        // It is drawn later, when the list may have changed.
        List<RibbonPoint> all = ImmutableList.copyOf(points);
        AxisAlignedBB box = null;
        for (RibbonPoint point : all) {
            AxisAlignedBB one = new AxisAlignedBB(point.x(), point.y(), point.z(), point.x(), point.y(), point.z()).expand(point.width(), point.width(), point.width());
            box = box == null ? one : box.union(one);
        }
        double reach = Math.max(box.maxX - box.minX, Math.max(box.maxY - box.minY, box.maxZ - box.minZ)) * 0.5D;
        return group((box.minX + box.maxX) * 0.5D, (box.minY + box.maxY) * 0.5D, (box.minZ + box.maxZ) * 0.5D, reach, () -> drawRibbon(light, all, age));
    }

    private void drawRibbon(Light light, List<RibbonPoint> points, float age) {
        WorldPlane camera = WorldProjection.camera();
        Vec3 eye = new Vec3(camera.x() + this.frame.originX(), camera.y() + this.frame.originY(), camera.z() + this.frame.originZ());
        RibbonPoint last = null;
        Vec3 lastSide = null;
        for (int i = 0; i < points.size(); i++) {
            RibbonPoint point = points.get(i);
            RibbonPoint before = points.get(Math.max(0, i - 1));
            RibbonPoint after = points.get(Math.min(points.size() - 1, i + 1));
            // Both pieces that meet here share this edge, so they neither leave a gap nor overlap.
            Vec3 way = new Vec3(after.x() - before.x(), after.y() - before.y(), after.z() - before.z());
            Vec3 side = way.crossProduct(new Vec3(eye.x - point.x(), eye.y - point.y(), eye.z - point.z())).normalize();
            side = new Vec3(side.x * point.width(), side.y * point.width(), side.z * point.width());
            if (last != null) {
                Vec3 from = new Vec3(last.x(), last.y(), last.z());
                Vec3 to = new Vec3(point.x(), point.y(), point.z());
                light(light, from.subtract(lastSide), to.subtract(side), to.add(side), from.add(lastSide))
                        .ends(last.rgb(), last.alpha(), point.rgb(), point.alpha()).age(age);
            }
            last = point;
            lastSide = side;
        }
    }

    /**
     * Text that faces the viewer, around that place.
     *
     * @param size of its letters, in blocks
     */
    public WorldText text(String text, double x, double y, double z, double size) {
        close();
        this.batch = null;
        this.lights = null;
        this.models = null;
        this.meshes = null;
        if (this.texts == null) {
            List<WorldText> next = new ArrayList<>();
            this.texts = next;
            this.steps.add(() -> drawTexts(next));
        }
        WorldText added = new WorldText(text, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) size);
        this.texts.add(added);
        return added;
    }

    /** An item, around that place. @param size as many times as large as one on the ground */
    public WorldModel item(ItemStack stack, double x, double y, double z, double size) {
        return add(WorldModel.item(stack, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) size));
    }

    /**
     * A block of the game as it looks in the world, around its middle, also where there is none. Not water and lava, nor blocks that
     * are drawn in ways of their own, such as signs.
     */
    public WorldModel block(IBlockState state, double x, double y, double z, double size) {
        return add(WorldModel.block(state, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) size));
    }

    /**
     * Another model of the game, such as one of a mob or chest. They hang upside down: that place is where it hangs from, and its
     * front is towards the south.
     *
     * @param model draws it, as with {@code renderAll}, once its parts are where they should be
     */
    public WorldModel model(ResourceLocation texture, double x, double y, double z, double size, Runnable model) {
        return add(WorldModel.model(texture, model, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) size));
    }

    /** A picture, GIF or video from a file or link. Faces the viewer unless told otherwise. @param high in blocks; it is as wide as it has to be */
    public WorldPicture picture(Media media, double x, double y, double z, double high) {
        close();
        endRow();
        WorldPicture picture = new WorldPicture(media, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) high);
        this.steps.add(picture::draw);
        return picture;
    }

    /** One in the place of that block. */
    public WorldModel block(IBlockState state, BlockPos pos) {
        return block(state, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 1.0D);
    }

    /**
     * A menu of the game that stands in the world, in front of everything.
     *
     * @param yaw     where someone looks who stands in front of it, as {@code pitch}
     * @param pixel   one of the menu's in blocks
     * @param drawing runs later, when it is drawn
     */
    public Group board(double x, double y, double z, float yaw, float pitch, float pixel, Consumer<Board> drawing) {
        return group(x, y, z, 0.0D, () -> custom(() -> Board.draw((float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()),
                yaw, pitch, pixel, drawing)));
    }

    /** Sides with pictures on them, thousands if need be. */
    public TexturedMesh textured() {
        close();
        if (this.meshes == null) {
            endRow();
            List<TexturedMesh> next = new ArrayList<>();
            this.meshes = next;
            this.steps.add(() -> GlState.guard(() -> next.forEach(TexturedMesh::draw)));
        }
        TexturedMesh mesh = new TexturedMesh(this.frame);
        this.meshes.add(mesh);
        return mesh;
    }

    /** Players and boxes in plain colors, also through walls: chams, or a line with light around them. */
    public Figures figures() {
        close();
        endRow();
        Figures figures = new Figures(this.frame);
        this.steps.add(() -> GlState.guard(figures::draw));
        return figures;
    }

    /** One of the glowing shapes in aura.fsh, on sides that may bend. @param shape its number there */
    public AuraMesh aura(int shape) {
        close();
        endRow();
        AuraMesh mesh = new AuraMesh(shape);
        this.steps.add(() -> GlState.guard(mesh::draw));
        return mesh;
    }

    /** A band that glows, through all the places it is told. */
    public Band band() {
        close();
        endRow();
        Band band = new Band(this.frame);
        this.steps.add(band::draw);
        return band;
    }

    /**
     * Lights up blocks around it where raytracing is on, and is not seen itself.
     *
     * It can be in a {@link #group}, whose animation and opacity count for it too.
     *
     * @param strength about 0.2 for a small one
     */
    public void lamp(double x, double y, double z, int rgb, float strength) {
        lamp(x, y, z, 0.2F, rgb, strength);
    }

    /** @param radius how large what shines is, in blocks; not how far it reaches */
    public void lamp(double x, double y, double z, float radius, int rgb, float strength) {
        // The light of the picture is there already when reflections are drawn.
        if (strength > 0.0F && !this.reflection) {
            this.lamps.add(new Lamp(new Vec3(x, y, z), radius, rgb, strength));
        }
    }

    /**
     * For what shapes cannot do: draws with OpenGL itself, in order with the shapes. It may leave everything as it likes; 0 is
     * {@link Frame#originX} and so on.
     */
    public void custom(Runnable drawing) {
        close();
        endRow();
        this.steps.add(() -> GlState.guard(drawing));
    }

    /**
     * A square with a shader of your own, up to {@code reach} from its middle. It faces the viewer unless told otherwise.
     *
     * @param shader a file in assets/renderengine/shaders, see {@link ShaderShape}
     */
    public ShaderShape shader(String shader, double x, double y, double z, double reach) {
        return add(ShaderShape.around(shader, (float) (x - this.frame.originX()), (float) (y - this.frame.originY()), (float) (z - this.frame.originZ()), (float) reach));
    }

    /** One between these corners, from the lower left on, one after the other around it. */
    public ShaderShape shader(String shader, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
        float[] corners = new float[12];
        Vec3[] all = {a, b, c, d};
        for (int i = 0; i < 4; i++) {
            place(corners, i, all[i].x, all[i].y, all[i].z);
        }
        return add(ShaderShape.between(shader, corners, (float) (a.distanceTo(b) / Math.max(1.0E-6D, a.distanceTo(d)))));
    }

    /**
     * One of several things that an effect draws, as {@link dev.onmikron.renderEngine.screen.Screen#part Screen#part}: it has costs of its own, and an error in it, also one
     * while it is drawn, takes away nothing else.
     *
     * @param owner whose costs and errors they are
     * @return whether it went well so far; it is drawn later
     */
    public boolean part(Object owner, Runnable drawing) {
        close();
        endRow();
        List<Runnable> before = ImmutableList.copyOf(this.steps);
        int lampsBefore = this.lamps.size();
        Map<Float, List<Batch>> glowingBefore = this.glowing;
        this.steps.clear();
        this.glowing = new HashMap<>();
        boolean done = EffectList.measured(owner, false, each -> {
            drawing.run();
            close();
        });
        List<Runnable> own = ImmutableList.copyOf(this.steps);
        Map<Float, List<Batch>> glowingOwn = this.glowing;
        clear();
        this.steps.addAll(before);
        this.glowing = glowingBefore;
        if (!done) {
            this.lamps.subList(lampsBefore, this.lamps.size()).clear();
            return false;
        }
        glowingOwn.forEach((size, batches) -> this.glowing.computeIfAbsent(size, key -> new ArrayList<>()).addAll(batches));
        if (!own.isEmpty()) {
            this.steps.add(() -> EffectList.measured(owner, true, each -> GlState.guard(() -> own.forEach(Runnable::run))));
        }
        return true;
    }

    /**
     * What is drawn in there comes and goes, all of it as one: draw it as if it stood still and were all there. Can be within
     * another. What moves {@link #figures} makes them leave their players.
     *
     * @param show whether it should be there; call this also while not, or it cannot go
     * @param x    the place that it grows around, also y and z
     */
    public void animated(Animations animation, boolean show, double x, double y, double z, Runnable drawing) {
        animation.show(show);
        if (animation.isVisible()) {
            animated(animation.look(), new Vec3(x, y, z), drawing);
        }
    }

    /**
     * The same for what shows something.
     *
     * @param what null for nothing. On the way out the others are given the last one, so keep in it what must not change then
     * @param at   the place that it grows around
     */
    public <T> void animated(Animations animation, T what, Function<T, Vec3> at, Consumer<T> drawing) {
        T last = animation.show(what);
        if (last != null) {
            animated(animation.look(), at.apply(last), () -> drawing.accept(last));
        }
    }

    /** What {@link Animations#play} has begun, each until it is gone. */
    public <T> void animated(Animations animation, Function<T, Vec3> at, Consumer<T> drawing) {
        for (Animations.Shown<T> each : animation.<T>played()) {
            animated(each.look(), at.apply(each.what()), () -> drawing.accept(each.what()));
        }
    }

    /** The same if places were played. */
    public void animated(Animations animation, Consumer<Vec3> drawing) {
        animated(animation, (Vec3 at) -> at, drawing);
    }

    /**
     * What is drawn in there moves and looks like one thing, see {@link Group}: say so right after this, as for a shape.
     *
     * @param x     its middle, which it turns and grows around, also y and z
     * @param reach from there to its farthest side; what an effect is for and is far outside of that is cut off. 0 if you do not
     *              know, which costs an effect more
     */
    public Group group(double x, double y, double z, double reach, Runnable drawing) {
        close();
        Group group = new Group();
        this.openGroup = () -> {
            if (group.isAsItIs()) {
                drawing.run();
                close();
            } else {
                group.draw((pose, surface) -> animated(pose, surface, new Vec3(x, y, z), (float) reach, drawing));
            }
        };
        return group;
    }

    private void animated(Pose pose, Vec3 around, Runnable drawing) {
        animated(pose, null, around, 0.0F, drawing);
    }

    private void animated(Pose pose, Surface surface, Vec3 around, float reach, Runnable drawing) {
        if (pose.isGone()) {
            return;
        }
        float x = (float) (around.x - this.frame.originX());
        float y = (float) (around.y - this.frame.originY());
        float z = (float) (around.z - this.frame.originZ());
        int lampsBefore = this.lamps.size();
        float[] box = reach <= 0.0F ? null : new float[]{x - reach, y - reach, z - reach, x + reach, y + reach, z + reach};
        alone(pose, x, y, z, drawing, own -> Drawn.posed(pose, x, y, z, surface == null ? own
                : () -> EffectCanvas.draw(surface, RenderEngine.getPlace(), box, true, own)));
        float[] to = pose.inWorld(x, y, z);
        this.lamps.subList(lampsBefore, this.lamps.size()).replaceAll(lamp -> {
            double fromX = lamp.middle().x - this.frame.originX();
            double fromY = lamp.middle().y - this.frame.originY();
            double fromZ = lamp.middle().z - this.frame.originZ();
            return new Lamp(new Vec3(this.frame.originX() + to[0] * fromX + to[4] * fromY + to[8] * fromZ + to[12],
                    this.frame.originY() + to[1] * fromX + to[5] * fromY + to[9] * fromZ + to[13],
                    this.frame.originZ() + to[2] * fromX + to[6] * fromY + to[10] * fromZ + to[14]),
                    lamp.radius() * pose.size(), lamp.color(), lamp.strength() * pose.opacity());
        });
    }

    /**
     * Keeps what {@code drawing} asks for apart from the rest.
     *
     * @param pose   where the light around shapes goes, which is drawn later
     * @param around draws all of it, and is given how
     */
    private void alone(Pose pose, float x, float y, float z, Runnable drawing, Consumer<Runnable> around) {
        close();
        endRow();
        List<Runnable> before = ImmutableList.copyOf(this.steps);
        Map<Float, List<Batch>> glowingBefore = this.glowing;
        this.steps.clear();
        this.glowing = new HashMap<>();
        List<Runnable> own;
        Map<Float, List<Batch>> glowingOwn = this.glowing;
        try {
            drawing.run();
            close();
            own = ImmutableList.copyOf(this.steps);
        } finally {
            clear();
            this.steps.addAll(before);
            this.glowing = glowingBefore;
        }
        glowingOwn.forEach((reach, batches) -> {
            batches.forEach(batch -> batch.animate(pose, x, y, z));
            this.glowing.computeIfAbsent(reach, key -> new ArrayList<>()).addAll(batches);
        });
        if (!own.isEmpty()) {
            this.steps.add(() -> around.accept(() -> own.forEach(Runnable::run)));
        }
    }

    /** A shape that moves or looks in a way of its own. */
    private void closeAlone(Shape shape) {
        Pose pose = shape.now();
        if (pose == null || pose.isGone()) {
            return;
        }
        Surface surface = shape.look();
        Batch all = new Batch(shape, this.frame, 0.0F);
        shape.addSides(all);
        shape.addLines(all);
        float[] box = all.bounds();
        if (box == null) {
            return;
        }
        float x = (box[0] + box[3]) * 0.5F;
        float y = (box[1] + box[4]) * 0.5F;
        float z = (box[2] + box[5]) * 0.5F;
        alone(pose, x, y, z, () -> addTo(shape), own -> Drawn.posed(pose, x, y, z, surface == null ? own
                : () -> EffectCanvas.draw(surface, RenderEngine.getPlace(), box, true, own)));
    }

    // ---------------------------------------------------------------- for the engine

    /** Draws what was asked for. */
    public void draw() {
        close();
        endRow();
        if (this.steps.isEmpty()) {
            return;
        }
        List<Runnable> now = ImmutableList.copyOf(this.steps);
        this.steps.clear();
        GlState.guard(() -> now.forEach(Runnable::run));
    }

    /** What {@link dev.onmikron.renderEngine.scene.light.Halo Halo} draws when everything else is there. */
    public Map<Float, List<Batch>> glowing() {
        return this.glowing;
    }

    public List<Lamp> lamps() {
        return this.lamps;
    }

    /** Forgets it, as something went wrong. */
    public void clear() {
        this.steps.clear();
        endRow();
        this.open = null;
        this.openGroup = null;
    }

    /** What comes next is not drawn together with what came before. */
    private void endRow() {
        this.batch = null;
        this.lights = null;
        this.texts = null;
        this.models = null;
        this.meshes = null;
    }

    private <S extends Shape> S add(S shape) {
        close();
        this.open = shape;
        return shape;
    }

    private ShaderShape add(ShaderShape shape) {
        close();
        endRow();
        this.steps.add(shape::draw);
        return shape;
    }

    private WorldModel add(WorldModel model) {
        close();
        this.batch = null;
        this.lights = null;
        this.texts = null;
        this.meshes = null;
        if (this.models == null) {
            List<WorldModel> next = new ArrayList<>();
            this.models = next;
            this.steps.add(() -> GlState.guard(() -> WorldModel.draw(next)));
        }
        this.models.add(model);
        return model;
    }

    private Glow add(Glow glow) {
        close();
        this.batch = null;
        this.texts = null;
        this.models = null;
        this.meshes = null;
        if (this.lights == null || this.lights.get(0).light.aura != glow.light.aura) {
            List<Glow> next = new ArrayList<>();
            this.lights = next;
            this.steps.add(() -> Glow.draw(next));
        }
        this.lights.add(glow);
        return glow;
    }

    private void place(float[] corners, int which, double x, double y, double z) {
        corners[which * 3] = (float) (x - this.frame.originX());
        corners[which * 3 + 1] = (float) (y - this.frame.originY());
        corners[which * 3 + 2] = (float) (z - this.frame.originZ());
    }

    private void close() {
        Runnable group = this.openGroup;
        this.openGroup = null;
        if (group != null) {
            group.run();
        }
        Shape shape = this.open;
        this.open = null;
        if (shape == null) {
            return;
        }
        if (shape.isAlone()) {
            closeAlone(shape);
        } else {
            addTo(shape);
        }
    }

    private void addTo(Shape shape) {
        if (shape.fill >>> 24 != 0) {
            Batch to = batch(shape, 0.0F);
            to.color(shape.fill);
            shape.addSides(to);
        }
        if (shape.line >>> 24 != 0 && shape.width > 0.0F) {
            Batch to = batch(shape, shape.width);
            to.color(shape.line);
            shape.addLines(to);
            glow(shape, shape.width, shape.line);
        } else if (shape.fill >>> 24 != 0) {
            glow(shape, 0.0F, shape.fill);
        }
    }

    private void glow(Shape shape, float width, int color) {
        if (shape.glow <= 0.0F) {
            return;
        }
        List<Batch> same = this.glowing.computeIfAbsent(shape.glow, size -> new ArrayList<>());
        if (same.isEmpty() || !same.get(same.size() - 1).fits(shape, width)) {
            same.add(new Batch(shape, this.frame, width));
        }
        Batch to = same.get(same.size() - 1);
        to.color(color);
        if (width > 0.0F) {
            shape.addLines(to);
        } else {
            shape.addSides(to);
        }
    }

    private Batch batch(Shape shape, float width) {
        if (this.batch == null || !this.batch.fits(shape, width)) {
            Batch next = new Batch(shape, this.frame, width);
            this.batch = next;
            this.lights = null;
            this.texts = null;
            this.models = null;
            this.meshes = null;
            this.steps.add(() -> {
                Batch.setUp();
                next.draw(next.material());
            });
        }
        return this.batch;
    }

    private static void drawTexts(List<WorldText> texts) {
        MsdfFont font = FontManager.getWorldFont();
        if (font == null) {
            return;
        }
        WorldText.draw(texts, font);
    }

    private void corners(Batch to, AxisAlignedBB box, int[] which) {
        for (int i : which) {
            corner(to, (i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ);
        }
    }

    private void corner(Batch to, Vec3 place) {
        corner(to, place.x, place.y, place.z);
    }

    private void corner(Batch to, double x, double y, double z) {
        to.corner(x - this.frame.originX(), y - this.frame.originY(), z - this.frame.originZ());
    }
}
