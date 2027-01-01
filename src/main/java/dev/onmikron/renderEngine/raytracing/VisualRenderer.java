package dev.onmikron.renderEngine.raytracing;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.camera.CameraMatrices;
import dev.onmikron.renderEngine.fog.FogRenderer;
import dev.onmikron.renderEngine.measure.Costs;
import dev.onmikron.renderEngine.raytracing.card.SecondCard;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.pass.Pass;
import dev.onmikron.renderEngine.raytracing.pass.Shot;
import dev.onmikron.renderEngine.raytracing.pass.Target;
import dev.onmikron.renderEngine.raytracing.pass.Tracer;
import dev.onmikron.renderEngine.raytracing.world.Clouds;
import dev.onmikron.renderEngine.raytracing.world.Footprints;
import dev.onmikron.renderEngine.raytracing.world.LavaBlocks;
import dev.onmikron.renderEngine.raytracing.world.Mirror;
import dev.onmikron.renderEngine.raytracing.world.Mist;
import dev.onmikron.renderEngine.raytracing.world.Rain;
import dev.onmikron.renderEngine.raytracing.world.RayWorld;
import dev.onmikron.renderEngine.raytracing.world.Splashes;
import dev.onmikron.renderEngine.scene.light.Lamp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL45C;

import java.util.List;

import java.util.Locale;

/** Puts shadows, reflections, clouds, lava, glow and other colors on the picture of the world. */
final class VisualRenderer {
    private static final int GLOWS = 6;

    private final long started = System.nanoTime();
    private final int vertices = GL45C.glCreateVertexArrays();
    private final Pass shrink = new Pass("small.fsh");
    private final Pass compose = new Pass("lava.glsl", "compose.fsh");
    private final Pass bloom = new Pass("bloom.fsh");
    private final Pass finish = new Pass("finish.fsh");
    /** What pictures of the second card, which are some frames old, have beyond the screen, as a share of it. */
    private static final float BORDER_X = 0.24F;
    private static final float BORDER_Y = 0.10F;

    /** The camera of this frame, and what is to be drawn. */
    private final Shot shot = new Shot();
    /** How large a pixel is one block away. */
    private float pixel;
    /** Of the camera. */
    private final float[] planes = new float[2];
    private final float[] airColor = new float[3];
    /** About how old a picture of the second card gets before the next one is there. */
    private static final float LATE_SECONDS = 0.06F;
    private static final float TURN_SECONDS = 0.03F;
    private final float[] lastView = new float[16];
    private final float[] turning = new float[2];
    private long turnedNanos;
    private final Mirror mirror = new Mirror();
    private final Rain rain = new Rain();
    private final Splashes splashes = new Splashes();
    /** Whose pictures were used last, or null. */
    private Shot shown;
    private final Footprints footprints = new Footprints();
    private final Mist mist = new Mist();
    private final Resolution resolution = new Resolution();
    private final Clouds clouds = new Clouds();
    private final RayWorld rays = new RayWorld();
    /** Null while lava looks as the game has it. */
    private LavaBlocks lava;
    /** On the game's card. Null while the other one does it, or nothing is wanted. */
    private Tracer tracer;
    /** Null if only one card is to be used. */
    private SecondCard second;
    /** Which of the two has the blocks. */
    private Object fed;
    /** Depth and colors in the size of the shot, one for each that is under way or shown. */
    private final Target[] small = new Target[SecondCard.JOBS];
    private int shownSmall;

    private int picture;
    private int depth;
    private Target composed;
    private final Target[] glows = new Target[GLOWS];

    /** @param own raytracing of effects */
    void draw(float partialTicks, List<Rays.Custom> own) {
        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer screen = mc.getFramebuffer();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        try {
            GL30C.glBindVertexArray(this.vertices);
            resize(screen);
            fillView(mc.getRenderManager());
            updateLava(mc.theWorld);
            describe(mc.theWorld, partialTicks, own);
            Shot shown = trace(mc.theWorld);
            this.shown = shown;
            GL30C.glBindVertexArray(this.vertices);
            compose(shown);
            this.rain.draw(mc.theWorld, this.shot, this.composed, this.picture, this.depth, this.pixel, partialTicks,
                    Visuals.RAYS.get() ? this.rays.getPool() : 0.0F, this.rays.getFlash(), this.splashes);
            glow();
            finish(screen);
        } finally {
            // This never runs with a shader pack, so there was nothing before it.
            GL20C.glUseProgram(0);
            GL30C.glBindVertexArray(0);
            screen.bindFramebuffer(true);
            GlStateManager.enableCull();
            GlStateManager.enableAlpha();
            GlStateManager.depthMask(true);
            GlStateManager.enableDepth();
        }
    }

    /** Whether the last picture had shadows of players and mobs. */
    boolean hasShadows() {
        return this.shown != null && this.shown.shadows != null;
    }

    private float time() {
        return (System.nanoTime() - this.started) / 1.0E9F;
    }

    // ---------------------------------------------------------------- what it is made from

    private void resize(Framebuffer screen) {
        int w = screen.framebufferTextureWidth;
        int h = screen.framebufferTextureHeight;
        if (w != this.shot.fullWidth || h != this.shot.fullHeight) {
            deletePictures();
            this.shot.fullWidth = w;
            this.shot.fullHeight = h;
            this.picture = Target.picture(w, h, GL11C.GL_RGBA8, GL11C.GL_LINEAR);
            this.depth = Target.picture(w, h, GL14C.GL_DEPTH_COMPONENT24, GL11C.GL_NEAREST);
            this.composed = new Target(w, h, GL30C.GL_RGBA16F);
            for (int i = 0; i < GLOWS; i++) {
                this.glows[i] = new Target(w >> i + 1, h >> i + 1, GL30C.GL_R11F_G11F_B10F);
            }
        }
        float share = switch (Visuals.QUALITY.getValue()) {
            case "Low" -> 0.5F;
            case "Medium" -> 0.75F;
            default -> 1.0F;
        };
        float skyShare = switch (Visuals.QUALITY.getValue()) {
            case "Low" -> 0.34F;
            case "Medium" -> 0.5F;
            case "High" -> 0.67F;
            default -> 1.0F;
        };
        boolean isLate = this.second != null && this.second.getState() == SecondCard.State.READY;
        // The second card would have nothing to show for some frames after each change.
        float less = this.resolution.update(Visuals.isTraced() && Visuals.SPEED.auto.get() && !isLate, Visuals.SPEED.target.getFloat());
        share *= less;
        skyShare *= less;
        int width = Math.max(16, Math.round(w * share));
        int height = Math.max(16, Math.round(h * share));
        this.shot.borderX = isLate ? Math.round(width * BORDER_X) : 0;
        this.shot.borderY = isLate ? Math.round(height * BORDER_Y) : 0;
        this.shot.width = width + this.shot.borderX;
        this.shot.height = height + this.shot.borderY;
        this.shot.skyWidth = Math.max(16, Math.round(w * skyShare * this.shot.width / width));
        this.shot.skyHeight = Math.max(16, Math.round(h * skyShare * this.shot.height / height));
        if (this.small[0] == null || this.small[0].width != width || this.small[0].height != height) {
            deleteSmall();
            for (int i = 0; i < this.small.length; i++) {
                this.small[i] = new Target(width, height, GL30C.GL_R32F, GL11C.GL_RGBA8);
            }
        }
        screen.bindFramebuffer(false);
        GL45C.glCopyTextureSubImage2D(this.picture, 0, 0, 0, 0, 0, w, h);
        GL45C.glCopyTextureSubImage2D(this.depth, 0, 0, 0, 0, 0, w, h);
    }

    private void deleteSmall() {
        for (int i = 0; i < this.small.length; i++) {
            if (this.small[i] != null) {
                this.small[i].delete();
                this.small[i] = null;
            }
        }
    }

    private void deletePictures() {
        if (this.composed == null) {
            return;
        }
        GL11C.glDeleteTextures(this.picture);
        GL11C.glDeleteTextures(this.depth);
        this.composed.delete();
        this.composed = null;
        for (Target glow : this.glows) {
            glow.delete();
        }
    }

    private void fillView(RenderManager manager) {
        Shot view = this.shot;
        float[] modelView = new float[16];
        float[] projection = new float[16];
        CameraMatrices.read(modelView, projection);
        multiply(projection, modelView, view.view);
        invert(view.view, view.toWorld);
        float[] back = new float[16];
        invert(modelView, back);
        System.arraycopy(back, 12, view.eye, 0, 3);
        view.viewer[0] = manager.viewerPosX;
        view.viewer[1] = manager.viewerPosY;
        view.viewer[2] = manager.viewerPosZ;
        this.planes[0] = projection[14] / (projection[10] - 1.0F);
        this.planes[1] = projection[14] / (projection[10] + 1.0F);
        this.pixel = 2.0F / projection[5] / view.fullHeight;
    }

    private void updateLava(World world) {
        if (!Visuals.LAVA.on.get()) {
            if (this.lava != null) {
                this.lava.delete();
                this.lava = null;
            }
            return;
        }
        if (this.lava == null) {
            this.lava = new LavaBlocks();
        }
        this.lava.setWorld(world);
        this.lava.update(this.shot.viewer[0], this.shot.viewer[2]);
    }

    private void describe(World world, float partialTicks, List<Rays.Custom> own) {
        boolean clouds = Visuals.CLOUDS.on.get() && world.provider.isSurfaceWorld();
        this.shot.clouds = clouds ? this.clouds.describe(world, this.shot.viewer, partialTicks, time()) : null;
        this.rays.update(world, partialTicks);
        this.splashes.update(world, this.shot.viewer, this.rays.getPuddles(), Visuals.RAYS.get() && Visuals.WATER.splashes.get());
        this.footprints.update(world, this.shot.viewer, this.rays.getPool(), this.rays.getWet());
        this.shot.fog = this.mist.describe(world, this.shot.viewer, partialTicks);
        this.shot.world = this.rays.getWorlds();
        this.rays.describe(this.shot, world, this.pixel, partialTicks, time(), this.lava != null && this.lava.hasAny(), own);
        if (this.shot.reflections != null) {
            this.shot.reflections.set("uMirrors", this.mirror.describe(this.shot.viewer)).set("uMirrorCount", this.mirror.count())
                    .set("uWaves", this.splashes.waves(this.shot.viewer)).set("uWaveCount", this.splashes.waveCount());
        }
        float[] air = RayWorld.airColor(world, partialTicks);
        for (int i = 0; i < 3; i++) {
            this.airColor[i] = air[i] * VisualPart.share(Visuals.LIGHT.beams);
        }
    }

    // ---------------------------------------------------------------- what rays do not know

    /** What modules let glow, for the next picture. */
    void setLamps(List<Lamp> lamps) {
        this.rays.setLamps(lamps);
    }

    /** After everything that modules draw. */
    void drawMirrors(float partialTicks) {
        World world = Minecraft.getMinecraft().theWorld;
        boolean wanted = Visuals.BODIES.visuals.get() || Visuals.BODIES.on.get();
        if (world == null || !wanted || this.shown == null || this.shown.reflections == null || this.shot.reflections == null) {
            return;
        }
        float pool = this.rays.getPuddles();
        this.mirror.look(world, this.shot.viewer, this.shot.eye, this.shot.toWorld, pool);
        if (this.mirror.count() > 0 && RenderEngine.hasSolid()) {
            // With the pets in it, which stand before their reflections.
            Minecraft.getMinecraft().getFramebuffer().bindFramebuffer(false);
            GL45C.glCopyTextureSubImage2D(this.depth, 0, 0, 0, 0, 0, this.shot.fullWidth, this.shot.fullHeight);
        }
        this.mirror.draw(new Mirror.View(this.shot, this.shown, texture(Tracer.REFLECTIONS), this.depth, this.small[this.shownSmall].texture(),
                this.planes, partialTicks, time(), pool, this.splashes));
    }

    // ---------------------------------------------------------------- who does it

    /** @return the shot whose pictures are there to be used, or null */
    private Shot trace(World world) {
        boolean mayBeTwo = !Visuals.CARDS.is(Visuals.CARD_ONE);
        if (mayBeTwo && this.second == null) {
            this.second = new SecondCard();
        } else if (!mayBeTwo && this.second != null) {
            this.second.stop();
            this.second = null;
        }
        // Rays need their blocks even while there is nothing for them to draw yet.
        if (!Visuals.RAYS.get() && this.shot.clouds == null) {
            return null;
        }
        if (this.second != null && this.second.getState() == SecondCard.State.READY) {
            if (this.tracer != null) {
                this.tracer.delete();
                this.tracer = null;
            }
            return traceOnSecond(world);
        }
        // Also until the second card has started, so that nothing is missing meanwhile.
        if (this.tracer == null) {
            this.tracer = new Tracer(new Tracer.Clock() {
                @Override
                public void begin(String name) {
                    Costs.begin("Raytracing: " + name, true);
                }

                @Override
                public void end() {
                    Costs.end();
                }
            });
        }
        feed(this.tracer);
        this.rays.collect(this.shot, world);
        this.shownSmall = 0;
        shrink(this.small[0]);
        this.tracer.run(this.shot, this.small[0].texture(), this.picture);
        return this.shot;
    }

    /** Where the picture goes to on the screen as the camera turns: screens a second to the right and up. */
    private void followTurning() {
        long now = System.nanoTime();
        float seconds = (now - this.turnedNanos) / 1.0E9F;
        this.turnedNanos = now;
        float[] middle = new float[4];
        float[] before = new float[4];
        for (int i = 0; i < 4; i++) {
            middle[i] = this.shot.toWorld[8 + i] * 0.9F + this.shot.toWorld[12 + i];
        }
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                before[i] += this.lastView[j * 4 + i] * middle[j];
            }
        }
        System.arraycopy(this.shot.view, 0, this.lastView, 0, 16);
        float share = Math.min(1.0F, seconds / TURN_SECONDS);
        for (int i = 0; i < 2; i++) {
            float speed = before[3] * middle[3] <= 0.0F || seconds <= 0.0F || seconds > 0.25F ? 0.0F : before[i] / before[3] * 0.5F / seconds;
            this.turning[i] += (speed - this.turning[i]) * share;
        }
    }

    /** @return how much of the border is to be on the side the camera turns to, from 0 to 1. Never all, as it may turn back */
    private static float ahead(float speed, float border) {
        return Math.clamp(0.5F + speed * LATE_SECONDS / border * 0.5F, 0.1F, 0.9F);
    }

    private Shot traceOnSecond(World world) {
        followTurning();
        SecondCard card = this.second;
        card.update();
        SecondCard.Job next = card.next(this.shot);
        if (next != null) {
            feed(card);
            next.shot.copyFrame(this.shot);
            next.shot.widen(ahead(this.turning[0], BORDER_X), ahead(this.turning[1], BORDER_Y));
            this.rays.collect(next.shot, world);
            GL30C.glBindVertexArray(this.vertices);
            shrink(this.small[next.index]);
            card.send(next, this.small[next.index]);
        }
        SecondCard.Job shown = card.shown();
        if (shown == null || shown.shot.world != this.shot.world || !shown.shot.hasSizeOf(this.shot)) {
            return null;
        }
        this.shownSmall = shown.index;
        return shown.shot;
    }

    /** One that is new has no blocks yet. */
    private void feed(Object to) {
        if (this.fed != to) {
            this.fed = to;
            this.rays.sendAll();
        }
    }

    private void shrink(Target to) {
        this.shrink.begin().texture("uPicture", this.picture).texture("uDepth", this.depth)
                .set("uSize", new int[]{to.width, to.height, 0}).draw(to);
    }

    /** For the menu. */
    String getStatus() {
        if (this.second == null || this.second.getState() != SecondCard.State.READY) {
            if (this.resolution.share() < 1.0F) {
                return String.format(Locale.ROOT, "One card, at %.0f%% of the resolution", this.resolution.share() * 100.0F);
            }
        }
        if (this.second == null) {
            return "One card does everything";
        }
        return switch (this.second.getState()) {
            case READY -> String.format(Locale.ROOT, "Second card: %s, %.0f pictures a second, %.0f ms old", this.second.getName(),
                    this.second.getPicturesPerSecond(), this.second.getAge());
            case STARTING -> "Looking for a second card";
            case FAILED -> "One card. " + this.second.getName();
        };
    }

    // ---------------------------------------------------------------- the picture

    /** @param shown may be older than this frame, and is moved to where things are now */
    private void compose(Shot shown) {
        Shot now = this.shot;
        boolean clouds = shown != null && shown.clouds != null && now.clouds != null;
        boolean shadows = shown != null && shown.shadows != null && now.shadows != null;
        boolean around = shown != null && shown.light != null && now.light != null;
        boolean reflections = shown != null && shown.reflections != null && now.reflections != null;
        boolean mist = shown != null && shown.fog != null && now.fog != null;
        boolean own = shown != null && !shown.own.isEmpty() && !now.own.isEmpty();
        // All pictures are named even if they are not there: two kinds of them must not share a unit.
        this.compose.begin().texture("uPicture", this.picture).texture("uDepth", this.depth)
                .texture("uClouds", clouds ? texture(Tracer.CLOUDS) : 0).set("uHasClouds", clouds)
                .texture("uShadows", shadows ? texture(Tracer.SHADOWS) : 0).set("uHasShadows", shadows)
                .texture("uReflections", reflections ? texture(Tracer.REFLECTIONS) : 0).set("uHasReflections", reflections)
                .texture("uOwn", own ? texture(Tracer.OWN) : 0).set("uHasOwn", own)
                .texture("uAround", around ? texture(Tracer.LIGHT) : 0).set("uHasAround", around).set("uAirColor", this.airColor)
                .texture("uMist", mist ? texture(Tracer.FOG) : 0).set("uHasMist", mist)
                .vectors("uPrints", this.footprints.values()).set("uPrintCount", this.footprints.count()).vectors("uPrintBox", this.footprints.box())
                .set("uPrintStrength", VisualPart.share(Visuals.FOOTPRINTS.strength))
                .texture("uOldDepth", shown != null ? this.small[this.shownSmall].texture() : 0)
                .texture("uLavaBlocks", this.lava != null ? this.lava.texture() : 0).set("uLava", this.lava != null && this.lava.hasAny())
                .matrix("uToWorld", now.toWorld).set("uEye", now.eye);
        if (shown != null) {
            shown.tellBorder(this.compose).matrix("uOldView", shown.view).matrix("uOldToWorld", shown.toWorld).set("uMoved", now.movedSince(shown)).set("uIsNow", shown == now);
        }
        int[] block = new int[3];
        float[] inBlock = new float[3];
        for (int i = 0; i < 3; i++) {
            block[i] = (int) Math.floor(now.viewer[i]);
            inBlock[i] = (float) (now.viewer[i] - block[i]);
        }
        this.compose.set("uBase", block).set("uInBlock", inBlock);
        if (this.lava != null) {
            composeLava();
        }
        if (clouds) {
            this.compose.set("uCloudHeight", (float) (Visuals.CLOUDS.height.getDouble() - now.viewer[1]), (float) (Clouds.top() - now.viewer[1]));
        }
        this.compose.draw(this.composed);
    }

    private int texture(int which) {
        return this.tracer != null ? this.tracer.texture(which) : this.second.texture(which);
    }

    private void composeLava() {
        FogRenderer fog = dev.onmikron.renderEngine.RenderEngine.fog();
        float[] color = fog.getColor();
        for (int i = 0; i < 3; i++) {
            color[i] = (float) Math.pow(color[i], 2.2D);
        }
        this.compose.set("uTime", time())
                .set("uLavaGlow", VisualPart.share(Visuals.LAVA.glow)).set("uLavaHeat", VisualPart.share(Visuals.LAVA.heat))
                .set("uPixel", this.pixel).vectors("uFog", fog.getRange()).set("uFogColor", color);
    }

    private void glow() {
        if (Visuals.PICTURE.bloom.getInt() == 0) {
            return;
        }
        for (int i = 0; i < GLOWS; i++) {
            this.bloom.begin().texture("uPicture", i == 0 ? this.composed.texture() : this.glows[i - 1].texture())
                    .set("uFirst", i == 0).set("uUp", false).draw(this.glows[i]);
        }
        GlStateManager.enableBlend();
        GL14C.glBlendFuncSeparate(GL11C.GL_ONE, GL11C.GL_ONE, GL11C.GL_ONE, GL11C.GL_ONE);
        for (int i = GLOWS - 1; i > 0; i--) {
            this.bloom.begin().texture("uPicture", this.glows[i].texture()).set("uFirst", false).set("uUp", true).draw(this.glows[i - 1]);
        }
        GlStateManager.disableBlend();
        // The game's own notes on it are wrong now.
        GlStateManager.tryBlendFuncSeparate(1, 0, 1, 0);
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    }

    private void finish(Framebuffer screen) {
        screen.bindFramebuffer(true);
        GlStateManager.colorMask(true, true, true, false);
        this.finish.begin().texture("uPicture", this.composed.texture()).texture("uGlow", this.glows[0].texture())
                .texture("uDepth", this.depth).set("uSmooth", Visuals.PICTURE.edges.get())
                .set("uBloom", VisualPart.share(Visuals.PICTURE.bloom) * 0.35F).set("uExposure", VisualPart.share(Visuals.PICTURE.exposure))
                .set("uFilm", VisualPart.share(Visuals.PICTURE.film)).set("uSaturation", VisualPart.share(Visuals.PICTURE.saturation))
                .set("uContrast", VisualPart.share(Visuals.PICTURE.contrast)).set("uWarmth", VisualPart.share(Visuals.PICTURE.warmth))
                .set("uSharp", VisualPart.share(Visuals.PICTURE.sharpness)).set("uVignette", VisualPart.share(Visuals.PICTURE.vignette))
                .set("uGrain", VisualPart.share(Visuals.PICTURE.grain)).set("uFringe", VisualPart.share(Visuals.PICTURE.fringes)).set("uLens", this.rain.getLens())
                .set("uTime", time()).fill();
        GlStateManager.colorMask(true, true, true, true);
    }

    void delete() {
        if (this.lava != null) {
            this.lava.delete();
        }
        this.mirror.delete();
        this.rain.delete();
        this.rays.delete();
        if (this.second != null) {
            this.second.stop();
        }
        if (this.tracer != null) {
            this.tracer.delete();
        }
        deleteSmall();
        this.shrink.delete();
        deletePictures();
        this.compose.delete();
        this.bloom.delete();
        this.finish.delete();
        GL30C.glDeleteVertexArrays(this.vertices);
    }

    // ---------------------------------------------------------------- numbers

    private static void multiply(float[] a, float[] b, float[] out) {
        for (int column = 0; column < 16; column += 4) {
            for (int row = 0; row < 4; row++) {
                double sum = 0.0D;
                for (int i = 0; i < 4; i++) {
                    sum += (double) a[i * 4 + row] * b[column + i];
                }
                out[column + row] = (float) sum;
            }
        }
    }

    /** By elimination, in doubles: the planes are far apart. */
    private static void invert(float[] matrix, float[] out) {
        double[][] rows = new double[4][8];
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                rows[row][column] = matrix[column * 4 + row];
            }
            rows[row][4 + row] = 1.0D;
        }
        for (int i = 0; i < 4; i++) {
            int best = i;
            for (int row = i + 1; row < 4; row++) {
                if (Math.abs(rows[row][i]) > Math.abs(rows[best][i])) {
                    best = row;
                }
            }
            double[] pivot = rows[best];
            rows[best] = rows[i];
            rows[i] = pivot;
            double by = pivot[i] == 0.0D ? 1.0E-12D : pivot[i];
            for (int column = 0; column < 8; column++) {
                pivot[column] /= by;
            }
            for (int row = 0; row < 4; row++) {
                if (row != i) {
                    double factor = rows[row][i];
                    for (int column = 0; column < 8; column++) {
                        rows[row][column] -= factor * pivot[column];
                    }
                }
            }
        }
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                out[column * 4 + row] = (float) rows[row][4 + column];
            }
        }
    }
}
