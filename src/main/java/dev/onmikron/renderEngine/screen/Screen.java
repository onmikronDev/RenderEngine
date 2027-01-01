package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.post.EffectCanvas;
import dev.onmikron.renderEngine.post.Fade;
import dev.onmikron.renderEngine.scene.Group;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.scene.model.Tint;
import dev.onmikron.renderEngine.scene.shape.ShaderShape;
import dev.onmikron.renderEngine.style.Corner;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.style.Theme;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.text.Text;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

import java.nio.FloatBuffer;
import java.util.List;
import java.util.function.Consumer;

/**
 * Draws on the screen, below the HUD windows. Everything is in interface units, from the top left:
 *
 * <pre>
 * screen.panel(10, 10, 90, 20);
 * screen.text("Combo 5", 16, 15);
 * Screen.Spot head = screen.at(x, y, z);
 * if (head != null) { screen.centered("here", head.x(), head.y(), 10, 0xFFFFFFFF); }
 * </pre>
 *
 * Without a color it takes the one of the {@link RenderStyle} or the theme.
 */
public final class Screen {
    private static final float TEXT = 10.0F;
    private static final int ENTITY_SIZE = 30;
    private static final float PANEL_ALPHA = 0.92F;
    /** How solid a panel is over the blur, compared to one without. */
    private static final float BLUR_TINT = 0.75F;

    /** A place on the screen. */
    public static final class Spot {
        private final float x;
        private final float y;

        public Spot(float x, float y) {
            this.x = x;
            this.y = y;
        }

        public float x() {
            return this.x;
        }

        public float y() {
            return this.y;
        }
    }

    /** Draws something from that place on. */
    public interface Placed {
        void draw(float x, float y);
    }

    private static final Screen INSTANCE = new Screen();
    /** While {@link #entity} draws one. */
    private static boolean drawsEntity;
    /** Of the {@link #animated} around what is drawn now, for what does not take that of {@link Batch2D}. */
    private static float shown = 1.0F;

    private Screen() {
    }

    /**
     * There is only one. Effects and HUD windows are given it; menus and helpers keep it in a field, as they do with {@code mc}.
     * Draws where the interface is drawn, not at any time.
     */
    public static Screen get() {
        return INSTANCE;
    }

    /** Loads the shaders, so that nothing has to wait for them later. */
    public static void init() {
        ScreenShapes.init();
    }

    /** Whether a model on the screen is being drawn, which has no name above it. */
    public static boolean drawsEntity() {
        return drawsEntity;
    }

    /** How far the game is between two ticks, from 0 to 1. */
    public float partialTicks() {
        return RenderEngine.getFrame().partialTicks();
    }

    public float width() {
        return UiScale.width();
    }

    public float height() {
        return UiScale.height();
    }

    /** Where the mouse is, such as for a menu with a {@link dev.onmikron.renderEngine.screen.picker.Picker Picker}. */
    public float mouseX() {
        return Mouse.getX() / UiScale.pixels();
    }

    public float mouseY() {
        return (Minecraft.getMinecraft().displayHeight - Mouse.getY()) / UiScale.pixels();
    }

    public Theme theme() {
        return RenderEngine.host().theme();
    }

    /** Where a place in the world is on the screen, or null behind the viewer.  */
    public Spot at(double x, double y, double z) {
        WorldProjection.ProjectedPoint point = WorldProjection.project(x, y, z);
        if (!point.visible()) {
            return null;
        }
        return new Spot(point.x() / UiScale.get(), point.y() / UiScale.get());
    }

    public void rect(float x, float y, float w, float h, int argb) {
        ScreenShapes.drawRect(x, y, w, h, argb);
    }

    /** A window like those of the HUD, with the game blurred behind it if the user wants that. See {@link Panel} for what it can do. */
    public Panel panel(float x, float y, float w, float h) {
        int before = Batch2D.mark();
        drawPanel(x, y, w, h);
        return new Panel(this, x, y, w, h, before);
    }

    /** One that is as large as what is in it, which is said in there, from the top down. */
    public Panel panel(float x, float y, Consumer<Content> content) {
        Batch2D.settle();
        return new Panel(this, x, y, Content.of(content));
    }

    /**
     * One in that corner of the screen, at any size of the window.
     *
     * @param awayX how far from the edge, or to the right of the middle
     * @param awayY the same down
     */
    public Panel panel(Corner corner, float awayX, float awayY, Consumer<Content> content) {
        Batch2D.settle();
        Content all = Content.of(content);
        Spot spot = at(corner, awayX, awayY, all.width(), all.height());
        return new Panel(this, spot.x(), spot.y(), all);
    }

    public Panel panel(Corner corner, float awayX, float awayY, float w, float h) {
        Spot spot = at(corner, awayX, awayY, w, h);
        return panel(spot.x(), spot.y(), w, h);
    }

    /**
     * Where something of that size begins that is in that corner of the screen.
     *
     * @param awayX how far from the edge, or to the right of the middle
     * @param awayY the same down
     */
    public Spot at(Corner corner, float awayX, float awayY, float w, float h) {
        return new Spot(UiScale.snap((width() - w) * corner.across() + (corner.across() > 0.5F ? -awayX : awayX)),
                UiScale.snap((height() - h) * corner.down() + (corner.down() > 0.5F ? -awayY : awayY)));
    }

    /** How much of what is behind a panel it covers, from 0 to 1. */
    static float solid(boolean blurs) {
        return Math.min(1.0F, PANEL_ALPHA * RenderEngine.host().panelOpacity()) * (blurs ? BLUR_TINT : 1.0F);
    }

    void drawPanel(float x, float y, float w, float h) {
        Theme theme = theme();
        float opacity = RenderEngine.host().panelOpacity();
        float solid = Math.min(1.0F, PANEL_ALPHA * opacity);
        int border = Theme.fade(theme.border, Math.min(1.0F, opacity));
        if (RenderEngine.host().blursPanels() && Backdrop.prepare()) {
            // The blur goes too when the user wants next to no background.
            int color = Theme.withAlpha(theme.panel, Math.round(255.0F * Math.min(1.0F, opacity * 3.0F)));
            blurred(x, y, w, h, 0.0F, color, solid * BLUR_TINT, 1.0F, border);
        } else {
            frame(x, y, w, h, 0.0F, Theme.withAlpha(theme.panel, Math.round(255.0F * solid)), 1.0F, border);
        }
    }

    /** @param color ARGB, as everywhere here */
    public void frame(float x, float y, float w, float h, int color, int border) {
        frame(x, y, w, h, 0.0F, color, 1.0F, border);
    }

    /** @param radius of round corners, which only the round radar has */
    public void frame(float x, float y, float w, float h, float radius, int color, float borderWidth, int border) {
        ScreenShapes.drawRoundedPanel(x, y, w, h, radius, color, borderWidth, border);
    }

    /**
     * Shows the game blurred behind it; only after {@link dev.onmikron.renderEngine.screen.Backdrop#prepare} said that this works. {@link #panel} does all of that.
     *
     * @param color its alpha is that of the panel with everything in it
     * @param tint  from 0 to 1, how much the color covers of the picture
     */
    public void blurred(float x, float y, float w, float h, float radius, int color, float tint, float borderWidth, int border) {
        ScreenShapes.drawBlurredPanel(x, y, w, h, radius, color, tint, borderWidth, border);
    }

    /** The colors are those of the corners. */
    public void gradient(float x, float y, float w, float h, int topLeft, int topRight, int bottomRight, int bottomLeft) {
        ScreenShapes.drawRoundedGradient(x, y, w, h, 0.0F, topLeft, topRight, bottomRight, bottomLeft);
    }

    /**
     * The bar along the top of a panel: equally thick wherever it is, while a rectangle can come out a pixel thicker.
     *
     * @param inset width of the panel's border, inside of which the given bounds are
     */
    public void strip(float x, float y, float w, float h, float inset, int left, int right) {
        ScreenShapes.drawBar(x, y, w, h, inset, left, right);
    }

    public void triangle(float x1, float y1, float x2, float y2, float x3, float y3, int argb) {
        ScreenShapes.drawTriangle(x1, y1, x2, y2, x3, y3, argb);
    }

    /** Turned around its middle, clockwise. */
    public void turned(float centerX, float centerY, float w, float h, float degrees, int argb) {
        ScreenShapes.drawTurnedRect(centerX, centerY, w, h, degrees, argb);
    }

    /** An arrowhead that points away from a center. @param distance from there to its back. @param degrees clockwise from up */
    public void arrow(float centerX, float centerY, float distance, float degrees, float size, int argb, int outline) {
        ScreenShapes.drawArrow(centerX, centerY, distance, degrees, size, guiScale(), argb, outline);
    }

    /** A thin line through all of the points: x and y in turns. */
    public void line(int argb, float... points) {
        ScreenShapes.drawLines(GL11.GL_LINE_STRIP, guiScale(), argb, points);
    }

    /** The same, back to where it began. */
    public void loop(int argb, float... points) {
        ScreenShapes.drawLines(GL11.GL_LINE_LOOP, guiScale(), argb, points);
    }

    /** A picture, GIF or video from a file or link, as large as fits in there and in its middle. Say what it does right after, as for a {@link #group}. */
    public Group picture(Media media, float x, float y, float w, float h) {
        return group(x, y, w, h, false, () -> {
            Batch2D.flush();
            media.draw(x, y, w, h, shown);
        });
    }

    /** A picture of the game or a resource pack. */
    public void picture(ResourceLocation texture, float x, float y, float w, float h, float alpha) {
        picture(texture, x, y, w, h, 0.0F, 0.0F, 1.0F, 1.0F, alpha);
    }

    /** The part of it from {@code u0, v0} to {@code u1, v1}, where 1 is all of it. */
    public void picture(ResourceLocation texture, float x, float y, float w, float h, float u0, float v0, float u1, float v1, float alpha) {
        ScreenShapes.beginPictures();
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        ScreenShapes.drawPicture(x, y, w, h, u0, v0, u1, v1, alpha * shown);
        ScreenShapes.endPictures();
    }

    /** The model of a player or mob, looking at the viewer. @param feet where it stands. @param size of one block */
    public void entity(EntityLivingBase entity, float x, float feet, float size) {
        entity(entity, x, feet, size, 0.0F, 0.0F);
    }

    /** @param lookX how far to the left of it that is what it looks at, and {@code lookY} how far above it */
    public void entity(EntityLivingBase entity, float x, float feet, float size, float lookX, float lookY) {
        custom(() -> {
            drawsEntity = true;
            GlStateManager.pushMatrix();
            try {
                GlStateManager.translate(x, feet, 0.0F);
                GlStateManager.scale(size / ENTITY_SIZE, size / ENTITY_SIZE, size / ENTITY_SIZE);
                GlStateManager.enableTexture2D();
                GlStateManager.enableAlpha();
                GlStateManager.enableDepth();
                GlStateManager.depthMask(true);
                GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
                GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
                GuiInventory.drawEntityOnScreen(0, 0, ENTITY_SIZE, lookX, lookY, entity);
                // What is drawn next goes over it.
                GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
            } finally {
                GlStateManager.popMatrix();
                drawsEntity = false;
            }
        });
    }

    private static int guiScale() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
    }

    /** @param part how full it is, from 0 to 1 */
    public void bar(float x, float y, float w, float h, float part) {
        rect(x, y, w, h, theme().track);
        rect(x, y, w * Numbers.clamp(part, 0.0F, 1.0F), h, RenderStyle.color());
    }

    /** In a color of its own. */
    public void bar(float x, float y, float w, float h, float part, int argb) {
        rect(x, y, w, h, theme().track);
        rect(x, y, w * Numbers.clamp(part, 0.0F, 1.0F), h, argb);
    }

    /** A filled circle around that place. */
    public void circle(float centerX, float centerY, float radius, int argb) {
        // As thick as the whole circle, so it has no hole.
        ScreenShapes.drawArc(centerX, centerY, radius, radius * 2.0F, 0.0F, 360.0F, argb);
    }

    /**
     * A part of a ring, with round ends.
     *
     * @param radius  to its outer edge
     * @param width   of the line, inwards from there
     * @param degrees where it begins, clockwise from the top
     * @param sweep   how far it goes on from there, 360 for a whole ring; backwards below 0
     */
    public void arc(float centerX, float centerY, float radius, float width, float degrees, float sweep, int argb) {
        ScreenShapes.drawArc(centerX, centerY, radius, Math.min(width, radius), degrees, sweep, argb);
    }

    /** A {@link #bar} that goes around, from the top on and clockwise. @param part how full it is, from 0 to 1 */
    public void ring(float centerX, float centerY, float radius, float width, float part) {
        ring(centerX, centerY, radius, width, part, RenderStyle.color());
    }

    public void ring(float centerX, float centerY, float radius, float width, float part, int argb) {
        arc(centerX, centerY, radius, width, 0.0F, 360.0F, theme().track);
        arc(centerX, centerY, radius, width, 0.0F, 360.0F * Numbers.clamp(part, 0.0F, 1.0F), argb);
    }

    public void text(String text, float x, float y) {
        text(text, x, y, TEXT, theme().text);
    }

    public void text(String text, float x, float y, float size, int argb) {
        FontManager.drawStringWithShadow(text, x, y, size, argb);
    }

    /** Text that fits into its room, in one line or several, or in a font of its own. */
    public void text(Text text, float x, float y) {
        text.draw(x, y);
    }

    public void centered(String text, float x, float y, float size, int argb) {
        text(text, x - textWidth(text, size) * 0.5F, y, size, argb);
    }

    public float textWidth(String text, float size) {
        return FontManager.getStringWidth(text, size);
    }

    /** In the size it has in the inventory. */
    public void item(ItemStack stack, float x, float y) {
        item(stack, x, y, 16.0F);
    }

    public void item(ItemStack stack, float x, float y, float size) {
        if (shown >= 1.0F) {
            ScreenShapes.drawItem(stack, x, y, size);
        } else {
            within(x, y, size, size, () -> faded(() -> ScreenShapes.drawItem(stack, x, y, size)));
        }
    }

    /**
     * One of several things that an effect draws, such as a window of the HUD: it has costs of its own, and an error in it
     * neither ends the others nor is left on the screen.
     *
     * @param owner whose costs and errors they are
     * @return whether it went well
     */
    public boolean part(Object owner, Runnable drawing) {
        return RenderEngine.drawPart(owner, drawing);
    }

    /**
     * What is drawn in there comes and goes, all of it as one: draw it as if it stood still and were all there. Can be within
     * another.
     *
     * @param show whether it should be there; call this also while not, or it cannot go
     */
    public void animated(Animations animation, boolean show, float x, float y, float w, float h, Runnable drawing) {
        animation.show(show);
        if (animation.isVisible()) {
            animated(animation.look(), x, y, w, h, drawing);
        }
    }

    /**
     * The same for what shows something.
     *
     * @param what    null for nothing. On the way out {@code drawing} is given the last one, so keep in it what must not change then
     */
    public <T> void animated(Animations animation, T what, float x, float y, float w, float h, Consumer<T> drawing) {
        T last = animation.show(what);
        if (last != null) {
            animated(animation.look(), x, y, w, h, () -> drawing.accept(last));
        }
    }

    /**
     * What {@link Animations#play} has begun, each until it is gone.
     *
     * @param drawing is given what was played
     */
    public <T> void animated(Animations animation, float x, float y, float w, float h, Consumer<T> drawing) {
        for (Animations.Shown<T> each : animation.<T>played()) {
            animated(each.look(), x, y, w, h, () -> drawing.accept(each.what()));
        }
    }

    /**
     * Rows below each other that come and go one by one, and glide to their new place when others do. They are told apart by
     * {@code equals}. Call it also while there are none.
     *
     * @param drawing draws a row as if it were alone and at 0, 0
     * @return how high all of them are now, which changes as smoothly, such as for a panel around them in the next picture
     */
    public <T> float animatedList(Animations animation, List<T> rows, float x, float y, float w, float rowHeight, Consumer<T> drawing) {
        float high = 0.0F;
        for (Animations.Shown<T> each : animation.rows(rows)) {
            high += Numbers.clamp(each.value(), 0.0F, 1.0F) * rowHeight;
            moved(UiScale.snap(x), UiScale.snap(y + each.place() * rowHeight),
                    () -> animated(each.look(), 0.0F, 0.0F, w, rowHeight, () -> drawing.accept(each.what())));
        }
        return high;
    }

    /**
     * What is drawn in there moves and looks like one thing, see {@link Group}: say so right after this, as for a panel.
     *
     * @param x where all of it is, as the others; what an effect is for and is far outside of that is cut off
     */
    public Group group(float x, float y, float w, float h, Runnable drawing) {
        return group(x, y, w, h, true, drawing);
    }

    /** One in that corner of the screen, see {@link #at(Corner, float, float, float, float)}. {@code drawing} is told where it begins. */
    public Group group(Corner corner, float awayX, float awayY, float w, float h, Placed drawing) {
        Spot spot = at(corner, awayX, awayY, w, h);
        return group(spot.x(), spot.y(), w, h, () -> drawing.draw(spot.x(), spot.y()));
    }

    /** @param several whether what is in it may cover each other, which is not to be seen when it is see-through */
    private Group group(float x, float y, float w, float h, boolean several, Runnable drawing) {
        Group group = new Group();
        Batch2D.waitFor(() -> group.draw((pose, surface) -> {
            Surface look = surface == null && several && pose.opacity() < 1.0F ? Effects.of().surface(1.0F) : surface;
            animated(pose, x, y, w, h, look == null ? drawing : () -> affected(look, x, y, w, h, drawing));
        }));
        return group;
    }

    void animated(Pose look, float x, float y, float w, float h, Runnable drawing) {
        Batch2D.settle();
        if (look.isGone()) {
            return;
        }
        float shownBefore = shown;
        float opacityBefore = Batch2D.getOpacity();
        shown *= look.opacity();
        Batch2D.setOpacity(opacityBefore * look.opacity());
        try {
            Runnable all = () -> {
                drawing.run();
                // The last one may still wait, and belongs in here.
                Batch2D.settle();
            };
            Runnable unfolded = look.unfolded() >= 1.0F ? all : () -> within(x, y, w, h * look.unfolded(), all);
            if (!look.isStraight()) {
                turned(look, x, y, w, h, unfolded);
                return;
            }
            float size = look.size();
            // Whole pixels, or what belongs together moves against each other.
            float right = UiScale.snap(look.x()) + (x + w * 0.5F) * (1.0F - size);
            float down = UiScale.snap(look.y()) + (y + h * 0.5F) * (1.0F - size);
            if (size == 1.0F && right == 0.0F && down == 0.0F) {
                unfolded.run();
            } else {
                moved(right, down, 0.0F, () -> scaled(size, unfolded));
            }
        } finally {
            shown = shownBefore;
            Batch2D.setOpacity(opacityBefore);
        }
    }

    private static void turned(Pose pose, float x, float y, float w, float h, Runnable drawing) {
        Batch2D.flush();
        GlStateManager.pushMatrix();
        GL11.glMultMatrix(Pose.buffer(pose.onScreen(x + w * 0.5F, y + h * 0.5F, Math.max(w, h))));
        try {
            drawing.run();
            Batch2D.flush();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    /** What is drawn in there looks like that, all of it as one. The bounds are for a gradient. */
    void affected(Surface surface, float x, float y, float w, float h, Runnable drawing) {
        if (surface.isPlain() && shown >= 1.0F || !EffectCanvas.isPossible()) {
            drawing.run();
            return;
        }
        Batch2D.flush();
        if (RenderEngine.host().blursPanels()) {
            // Or it would be made in the middle, from what is not the screen.
            Backdrop.prepare();
        }
        float shownBefore = shown;
        float opacityBefore = Batch2D.getOpacity();
        surface.opacity(shownBefore);
        shown = 1.0F;
        Batch2D.setOpacity(1.0F);
        try {
            EffectCanvas.draw(surface, Place.ask(), new float[]{x, y, 0.0F, x + w, y + h, 0.0F}, false, () -> {
                drawing.run();
                Batch2D.flush();
            });
        } finally {
            shown = shownBefore;
            Batch2D.setOpacity(opacityBefore);
        }
    }

    /** After an error. */
    static void endAnimated() {
        shown = 1.0F;
    }

    /** What is drawn in there is that many times as large, away from the top left. */
    public void scaled(float scale, Runnable drawing) {
        Batch2D.flush();
        GlStateManager.pushMatrix();
        GlStateManager.scale(scale, scale, 1.0F);
        try {
            ScissorStack.moved(scale, 0.0F, 0.0F, drawing);
            Batch2D.flush();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    /** What is drawn in there has its top left at that place. */
    public void moved(float x, float y, Runnable drawing) {
        moved(x, y, 0.0F, drawing);
    }

    /** What is drawn in there is in front of what has depth, such as items, or floats before a panel {@link #inSpace}. */
    public void raised(float distance, Runnable drawing) {
        moved(0.0F, 0.0F, distance, drawing);
    }

    private static void moved(float x, float y, float z, Runnable drawing) {
        Batch2D.flush();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        try {
            ScissorStack.moved(1.0F, x, y, drawing);
            Batch2D.flush();
        } finally {
            GlStateManager.popMatrix();
        }
    }

    /** What is drawn in there stands in the world instead of lying on the screen. @param toCamera from its units to the camera, which looks along -z */
    public void inSpace(FloatBuffer toCamera, Runnable drawing) {
        Batch2D.flush();
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluPerspective((float) Math.toDegrees(2.0D * Math.atan(1.0D / WorldProjection.getZoom())),
                (float) mc.displayWidth / mc.displayHeight, 1.0F, 10000.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        try {
            GlStateManager.loadIdentity();
            GlStateManager.multMatrix(toCamera);
            drawing.run();
            Batch2D.flush();
        } finally {
            // Also after an error: the engine only puts the other matrix back.
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
        }
    }

    // ---------------------------------------------------------------- in between the game's own drawing

    /** For what takes the place of something in the game's HUD, which finds OpenGL as after its own drawing. */
    public void overGame(Runnable drawing) {
        blend();
        try {
            drawing.run();
        } finally {
            GlStateManager.enableTexture2D();
            blend();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            // The bars after the crosshair are drawn from it.
            Minecraft.getMinecraft().getTextureManager().bindTexture(Gui.icons);
        }
    }

    /** Within a menu of the game: over what is there, whatever depth it has, and without light and fog. */
    public void flat(Runnable drawing) {
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        withoutDepth(drawing);
    }

    /** Over what is there, whatever depth it has. */
    public void withoutDepth(Runnable drawing) {
        boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        GlStateManager.disableDepth();
        drawing.run();
        if (depth) {
            GlStateManager.enableDepth();
        }
    }

    /** A plain area in the game's units. With the depth test as it is, which some of the game's own drawing relies on. */
    public void gameRect(int x, int y, int w, int h, int argb) {
        Gui.drawRect(x, y, x + w, y + h, Tint.of(argb, shown));
    }

    /** Text in the game's font and units. */
    public void gameText(String text, int x, int y, int argb) {
        // The game takes a color that is all but invisible for one without alpha.
        if (shown < 1.0F && Tint.of(argb, shown) >>> 24 < 4) {
            return;
        }
        beginGame(1.0F);
        Minecraft.getMinecraft().fontRendererObj.drawStringWithShadow(text, x, y, Tint.of(argb, shown));
    }

    /** A part of the game's icons, in its units. */
    public void gameIcon(int x, int y, int u, int v, int w, int h, float alpha) {
        beginGame(alpha * shown);
        Minecraft.getMinecraft().getTextureManager().bindTexture(Gui.icons);
        Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, w, h, 256.0F, 256.0F);
    }

    private static void beginGame(float alpha) {
        GlStateManager.enableTexture2D();
        blend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
    }

    private static void blend() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** What is drawn in there is in the units of the game's own menus, as {@link WorldProjection} and ScaledResolution have them. */
    public void inGameUnits(Runnable drawing) {
        Batch2D.flush();
        if (ScissorStack.isMoved()) {
            ScissorStack.inGameUnits(() -> UiScale.without(() -> {
                drawing.run();
                Batch2D.flush();
            }));
            return;
        }
        UiScale.end();
        try {
            drawing.run();
            Batch2D.flush();
        } finally {
            UiScale.begin();
        }
    }

    /** What is drawn in there only shows within that rectangle. */
    public void within(float x, float y, float w, float h, Runnable drawing) {
        ScissorStack.push(x, y, w, h);
        try {
            drawing.run();
        } finally {
            ScissorStack.pop();
        }
    }

    /**
     * A rectangle with a shader of your own.
     *
     * @param shader a file in assets/renderengine/shaders, see {@link ShaderShape}
     * @param values what it needs besides the color and the time
     */
    public void shader(String shader, float x, float y, float w, float h, Consumer<ShaderShape> values) {
        ShaderShape shape = ShaderShape.between(shader, new float[]{x, y, 0.0F, x + w, y, 0.0F, x + w, y + h, 0.0F, x, y + h, 0.0F}, w / h).throughWalls();
        values.accept(shape);
        custom(shape::draw);
    }

    /** Fills a rectangle with a shader of one's own that reads {@code vUv}. {@code uniforms} runs while it is in use. */
    public void shaded(ShaderProgram shader, float x, float y, float w, float h, Runnable uniforms) {
        faded(() -> ScreenShapes.drawShaded(shader, x, y, w, h, uniforms));
    }

    /** Draws with OpenGL itself, in order with the rest, and may leave everything as it likes. */
    public void custom(Runnable drawing) {
        Batch2D.flush();
        faded(() -> GlState.guard(drawing));
    }

    /** For what does not take the opacity of {@link Batch2D}. */
    private static void faded(Runnable drawing) {
        if (shown >= 1.0F) {
            drawing.run();
            return;
        }
        Batch2D.flush();
        Minecraft mc = Minecraft.getMinecraft();
        float shownBefore = shown;
        float opacityBefore = Batch2D.getOpacity();
        Place place = new Place(0, new int[]{0, 0, mc.displayWidth, mc.displayHeight}, false, ScissorStack.isClipping());
        // What is drawn in there with the rest of this class would fade twice.
        shown = 1.0F;
        Batch2D.setOpacity(1.0F);
        try {
            Fade.draw(shownBefore, place, ScissorStack.part(), () -> {
                drawing.run();
                Batch2D.flush();
            });
        } finally {
            shown = shownBefore;
            Batch2D.setOpacity(opacityBefore);
        }
    }
}
