package dev.onmikron.renderEngine;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.camera.CameraMatrices;
import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.effect.EffectList;
import dev.onmikron.renderEngine.effect.Layer;
import dev.onmikron.renderEngine.effect.PreviewStage;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.entity.Figures;
import dev.onmikron.renderEngine.fog.FogRenderer;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.measure.Costs;
import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.post.EffectCanvas;
import dev.onmikron.renderEngine.post.Fade;
import dev.onmikron.renderEngine.post.Post;
import dev.onmikron.renderEngine.post.PostStage;
import dev.onmikron.renderEngine.raytracing.Rays;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.VisualsBridge;
import dev.onmikron.renderEngine.raytracing.VisualsFile;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.scene.light.Halo;
import dev.onmikron.renderEngine.scene.light.Lamp;
import dev.onmikron.renderEngine.screen.Backdrop;
import dev.onmikron.renderEngine.screen.Batch2D;
import dev.onmikron.renderEngine.screen.PanelPlaces;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.screen.ScreenState;
import dev.onmikron.renderEngine.screen.UiScale;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.world.BlockStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RenderManager;

import java.util.List;
import java.util.Objects;

/**
 * What the client draws goes through here, once a picture. It calls the {@link RenderEffect}s that are on
 * ({@link EffectList}). An error in one ends only that one: OpenGL is put back to how it was before the first.
 */
public final class RenderEngine {
    private static final Halo HALO = new Halo();
    private static final FogRenderer FOG = new FogRenderer(Minecraft.getMinecraft());
    private static Host host = new Host() {
    };
    private static boolean started;
    private static VisualsBridge visuals = VisualsBridge.NONE;
    private static Frame frame = new Frame(0.0D, 0.0D, 0.0D, 1.0F, 0.0F);
    /** Null while nothing is drawn in the world. */
    private static Turn turn;
    /** Null where only OpenGL knows it. */
    private static Place place;

    private RenderEngine() {
    }

    /**
     * Once, when OpenGL is there and before the first picture: loads shaders and the font, turns raytracing on as far as
     * the user has it on, and reads its options.
     */
    public static void start(Host client) {
        host = Objects.requireNonNull(client, "client");
        if (started) {
            return;
        }
        started = true;
        Screen.init();
        FontManager.init();
        // First of all, as others ask it where things are on the screen.
        add(WorldProjection.effect());
        connect(Visuals.bridge());
        VisualsFile.load();
    }

    /** What the engine asks the client. */
    public static Host host() {
        return host;
    }

    /** The fog of the world, for a game that lets the engine draw it, see the README. */
    public static FogRenderer fog() {
        return FOG;
    }

    /** Minecraft#runTick, at its end: every game tick. */
    public static void tick() {
        if (EffectList.refresh()) {
            EffectList.each(effect -> EffectList.call(effect, RenderEffect::tick));
        }
    }

    /** What does raytracing and reflections from now on. */
    public static void connect(VisualsBridge bridge) {
        visuals = bridge;
    }

    /** From now on it is called.  */
    public static void add(RenderEffect effect) {
        EffectList.add(effect);
    }

    public static void remove(RenderEffect effect) {
        EffectList.remove(effect);
    }

    /** The picture that is being drawn, or the last one. */
    public static Frame getFrame() {
        return frame;
    }

    /** EntityRenderer#renderWorldPass, while the matrices of the world are set and before the hand. */
    public static void drawWorld(float partialTicks) {
        frame = Frame.next(partialTicks);
        Animations.nextPicture();
        Costs.nextPicture();
        GlState.check();
        prepare();
        boolean shaderPack = PackBridge.isOn();
        if (!shaderPack) {
            Rays rays = collectRays();
            Costs.begin(Visuals.COSTS, true);
            visuals.beforeEffects(frame, rays);
            Costs.end();
            post(false, PostStage.BEFORE_EFFECTS);
        }
        draw(partialTicks, false, Minecraft.getMinecraft().getFramebuffer().framebufferObject,
                () -> {
                    drawEffects(false, false);
                    finish();
                });
        if (!shaderPack) {
            post(false, PostStage.AFTER_EFFECTS);
        }
        CameraMatrices.forget();
    }

    /** EntityRenderer#renderWorldPass, when a shader pack has finished its picture. */
    public static void drawShaderPack() {
        post(true, PostStage.BEFORE_EFFECTS, PostStage.AFTER_EFFECTS);
    }

    /** EntityRenderer#updateCameraAndRender, when the world is drawn and nothing of the HUD or a menu yet. */
    public static void drawFinished() {
        post(PackBridge.isOn(), PostStage.AFTER_HAND);
    }

    private static void post(boolean shaderPack, PostStage... stages) {
        if (!Post.isPossible() || !EffectList.refresh()) {
            return;
        }
        Post post = new Post(shaderPack);
        try {
            for (PostStage stage : stages) {
                EffectList.each(effect -> {
                    if (effect.postStage() == stage && !EffectList.measured(effect, true, each -> each.post(post))) {
                        post.recover();
                    }
                });
            }
        } finally {
            post.end();
        }
    }

    private static void prepare() {
        Visuals.prepareShadows();
        Figures.rest();
        Fade.rest();
        EffectCanvas.rest();
        Media.rest();
        EffectCanvas.expire();
        if (!EffectList.refresh()) {
            return;
        }
        EffectList.each(effect -> EffectList.measured(effect, false, each -> each.prepare(frame)));
    }

    private static Rays collectRays() {
        Rays rays = new Rays();
        if (EffectList.refresh()) {
            EffectList.each(effect -> {
                int before = rays.all().size();
                if (!EffectList.measured(effect, false, each -> each.rays(rays))) {
                    rays.keep(before);
                }
            });
        }
        return rays;
    }

    /** What the new graphics need of the effects, when all of them are done. */
    private static void finish() {
        Costs.begin(Visuals.COSTS, true);
        List<Lamp> lamps = ImmutableList.copyOf(turn.scene.lamps());
        BlockStyle.next(lamps, Visuals.isTracing());
        boolean done = EffectList.call(visuals, bridge -> bridge.afterEffects(frame, lamps));
        turn.end(visuals, !done);
        Costs.end();
    }

    /** Everything but the solid effects once more, for water and glass to show. The matrices mirror the world. */
    public static void drawReflection(float partialTicks, int framebuffer) {
        draw(partialTicks, true, framebuffer, () -> drawEffects(true, false));
    }

    /** The same for the solid ones, see {@link RenderEffect#isSolid}. */
    public static void drawSolidReflection(float partialTicks, int framebuffer) {
        draw(partialTicks, true, framebuffer, () -> drawEffects(true, true));
    }

    public static boolean hasSolid() {
        return EffectList.any(effect -> effect.isSolid() && EffectList.isShown(effect)) && EffectList.refresh();
    }

    /** What is being drawn on right now. */
    public static Place getPlace() {
        return place != null ? place : Place.ask();
    }

    /** What is drawn in there goes to that place, such as a picture in between. */
    public static void drawOn(Place other, Runnable drawing) {
        Place before = place;
        place = other;
        try {
            drawing.run();
        } finally {
            place = before;
        }
    }

    /** One effect in the menu, within {@link PreviewStage#draw}. */
    public static void drawPreview(RenderEffect effect, PreviewStage stage) {
        Frame before = frame;
        RenderManager view = Minecraft.getMinecraft().getRenderManager();
        frame = new Frame(view.viewerPosX, view.viewerPosY, view.viewerPosZ, 1.0F, (float) stage.seconds());
        try {
            effect.preview(stage);
            Scene scene = new Scene(frame, false);
            effect.draw3D(scene);
            try (GlState state = GlState.save()) {
                scene.draw();
            }
            HALO.draw(scene.glowing());
        } finally {
            frame = before;
        }
    }

    private static void draw(float partialTicks, boolean reflection, int framebuffer, Runnable all) {
        Turn before = turn;
        Place placeBefore = place;
        Minecraft mc = Minecraft.getMinecraft();
        // Shader packs draw the world elsewhere.
        place = PackBridge.isOn() || !OpenGlHelper.isFramebufferEnabled() ? null
                : new Place(framebuffer, new int[]{0, 0, mc.displayWidth, mc.displayHeight}, reflection, false);
        // The state is saved once for all of them: an effect may not end what the others need.
        Turn now = new Turn(new Scene(frame, reflection));
        turn = now;
        try {
            all.run();
        } finally {
            now.state.close();
            turn = before;
            Costs.begin("Glow of effects", true);
            HALO.draw(now.scene.glowing());
            Costs.end();
            place = placeBefore;
        }
    }

    /** See {@link Screen#part}. */
    public static boolean drawPart(Object owner, Runnable drawing) {
        int collected = Batch2D.mark();
        boolean scaled = UiScale.isActive();
        Costs.begin(owner, true);
        boolean done = EffectList.call(owner, each -> {
            drawing.run();
            Batch2D.settle();
        });
        if (!done) {
            ScreenState.recover(collected, scaled);
        } else if (Costs.isOn()) {
            // Or it would be drawn in the next one's time.
            Batch2D.flush();
        }
        Costs.end();
        return done;
    }

    /** GuiIngame#renderGameOverlay, below the chat: all of them, with the windows of the HUD in between. */
    public static void drawScreen() {
        Backdrop.expire();
        EffectCanvas.expire();
        if (!EffectList.isEmpty() && EffectList.refresh()) {
            drawLayers(false);
        }
    }

    /** Minecraft#runGameLoop, when everything of the game is drawn: what is over menus too. There may be no world then. */
    public static void drawTop() {
        EffectList.refresh();
        if (EffectList.any(effect -> effect.layer() == Layer.TOP)) {
            Backdrop.expire();
            EffectCanvas.expire();
            drawLayers(true);
        }
        EffectList.each(effect -> {
            if (effect.layer() == Layer.FINISHED) {
                EffectList.measured(effect, true, each -> each.draw2D(Screen.get()));
            }
        });
        Animations.nextPicture();
    }

    private static void drawLayers(boolean top) {
        Screen screen = Screen.get();
        ScreenState.begin(top);
        Batch2D.begin();
        UiScale.begin();
        try {
            if (!top) {
                PanelPlaces.move(screen);
            }
            for (Layer layer : Layer.values()) {
                if (layer == Layer.FINISHED || (layer == Layer.TOP) != top) {
                    continue;
                }
                EffectList.each(effect -> {
                    if (effect.layer() == layer) {
                        drawPart(effect, () -> effect.draw2D(screen));
                    }
                });
            }
        } finally {
            Batch2D.end();
            UiScale.end();
        }
    }

    /** @param solid which of them a reflection is to have */
    private static void drawEffects(boolean reflection, boolean solid) {
        if (!EffectList.refresh()) {
            return;
        }
        Turn now = turn;
        EffectList.each(effect -> {
            if (reflection && effect.isSolid() != solid) {
                return;
            }
            Costs.begin(effect, true);
            boolean done = EffectList.call(effect, each -> {
                if (!reflection) {
                    each.move(frame.seconds());
                }
                each.draw3D(now.scene);
            });
            now.end(effect, !done);
            Costs.end();
        });
    }

    /** Once through everything that draws in the world. */
    private static final class Turn {
        private final Scene scene;
        private GlState state = GlState.save();

        Turn(Scene scene) {
            this.scene = scene;
        }

        private void end(Object owner, boolean failed) {
            // What was asked for is only drawn here, so this may go wrong too.
            failed = failed || !EffectList.call(owner, each -> this.scene.draw());
            this.scene.clear();
            if (failed) {
                this.state.endShape();
                this.state.close();
                this.state = GlState.save();
            }
        }
    }
}
