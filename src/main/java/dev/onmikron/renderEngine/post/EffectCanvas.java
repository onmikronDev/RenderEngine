package dev.onmikron.renderEngine.post;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.effect.Surface;
import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.screen.ScissorStack;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws something with {@link dev.onmikron.renderEngine.effect.Effects Effects}: it is drawn as ever, but on a picture of its own, and that one goes over the rest with light,
 * shadow and whatever else there is. Nothing that draws has to know about it, so it is the same for panels, shapes and models.
 */
public final class EffectCanvas {
    private static final long REST_NANOS = 5_000_000_000L;
    private static final int SHADOW_UNIT = 2;
    private static final int GLOW_UNIT = 3;
    private static final int BEHIND_UNIT = 4;
    private static final int[] UNITS = {SHADOW_UNIT, GLOW_UNIT, BEHIND_UNIT};
    /** One for each of those that are within each other. */
    private static final List<EffectCanvas> CANVASES = new ArrayList<>();
    private static final Map<String, ShaderProgram> SHADERS = new HashMap<>();
    /** What is behind, blurred, by how much: one for all that is drawn until {@link #expire}. */
    private static final Map<Integer, Behind> BEHIND = new HashMap<>();
    /** What is drawn may reach that much farther than its bounds, as a part of its size. */
    private static final float LOOSE = 0.25F;
    private static ShaderProgram shader;
    private static int depth;
    private static long stage;
    private static long usedAt;

    private static final class Behind {
        private final Picture sharp = Picture.color(true);
        private final Blur blur = new Blur();
        private Picture soft;
        private long stage = -1L;

        private void delete() {
            this.sharp.delete();
            this.blur.delete();
        }
    }

    private final Picture drawn = Picture.color(false);
    private final Picture shaded = Picture.color(false);
    private final Picture solid = Picture.depth();
    private final Blur shadow = new Blur();
    private final Blur glow = new Blur();
    /** Whether anything may be left on the pictures. */
    private boolean dirty = true;

    private EffectCanvas() {
    }

    /** What is behind things is something else now. */
    public static void expire() {
        stage++;
    }

    public static boolean isPossible() {
        if (!OpenGlHelper.isFramebufferEnabled() || PackBridge.isOn() || !Blur.isPossible()) {
            return false;
        }
        if (shader == null) {
            shader = new ShaderProgram("entity/chams_picture.vsh", "post/effects.fsh");
        }
        return shader.isValid();
    }

    /**
     * @param place   where drawing goes
     * @param bounds  the corners of a box around it in the units it is drawn in, or null if nobody knows; what is far outside is cut off
     * @param world   whether what stands before it hides it
     * @param drawing may leave OpenGL as it likes
     */
    public static void draw(Surface surface, Place place, float[] bounds, boolean world, Runnable drawing) {
        if (surface.opacity() <= 0.0F) {
            return;
        }
        if (surface.isPlain() || !isPossible()) {
            drawing.run();
            return;
        }
        usedAt = System.nanoTime();
        if (depth == CANVASES.size()) {
            CANVASES.add(new EffectCanvas());
        }
        CANVASES.get(depth).paint(surface, place, bounds, world, drawing);
    }

    private void paint(Surface surface, Place place, float[] bounds, boolean world, Runnable drawing) {
        int[] view = place.view();
        float[] reach = bounds == null ? null : reach(bounds);
        int[] part = part(reach, view, surface);
        if (part[2] <= 0 || part[3] <= 0) {
            return;
        }
        float[] heights = reach == null ? new float[]{0.0F, 1.0F} : new float[]{reach[1], Math.max(reach[3], reach[1] + 1.0E-4F)};
        // What is behind something in a reflection is not there yet, and within another one there is nothing.
        Picture behind = surface.blur() > 0.0F && !place.clipped() && depth == 0 ? behind(surface.blur(), view) : null;
        GlState.guard(() -> {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            this.dirty |= this.drawn.fit(view[2], view[3]);
            if (world) {
                this.solid.fit(view[2], view[3]);
                this.solid.copy(part[0], part[1], view[0] + part[0], view[1] + part[1], part[2], part[3]);
            }
            GlStateManager.bindTexture(0);
            this.drawn.target();
            this.drawn.useDepth(world ? this.solid : null);
            if (this.dirty) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                clear();
            }
        });
        // Until it is empty again at the end. Everything else may then look at no more than its own part.
        this.dirty = true;
        Place own = new Place(this.drawn.framebuffer(), new int[]{0, 0, view[2], view[3]}, place.clipped(), true);
        depth++;
        ScissorStack.pushPixels(part[0], part[1], part[2], part[3]);
        try {
            RenderEngine.drawOn(own, drawing);
        } finally {
            ScissorStack.pop();
            depth--;
            back(place);
        }
        GlState.guard(() -> {
            GL11.glDisable(GL11.GL_CLIP_PLANE0);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(part[0], part[1], part[2], part[3]);
            GlStateManager.disableDepth();
            GlStateManager.depthMask(false);
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableTexture2D();
            Picture drawn = surface.shader() == null ? this.drawn : shaded(surface);
            Picture shadow = surface.shadow() > 0.0F ? soft(this.shadow, drawn, surface.shadow(), part) : null;
            Picture glow = surface.glow() > 0.0F ? soft(this.glow, drawn, surface.glow(), part) : null;
            back(place);
            GL11.glScissor(view[0] + part[0], view[1] + part[1], part[2], part[3]);
            cover(surface, view, heights, drawn, shadow, glow, behind);
            GL11.glScissor(part[0], part[1], part[2], part[3]);
            this.drawn.target();
            clear();
            GL11.glScissor(part[0] / 2, part[1] / 2, part[2] / 2 + 1, part[3] / 2 + 1);
            if (shadow != null) {
                this.shadow.clear();
            }
            if (glow != null) {
                this.glow.clear();
            }
            back(place);
        });
        this.dirty = false;
    }

    private void clear() {
        GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GlStateManager.colorMask(true, true, true, true);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);
    }

    private static void cover(Surface surface, int[] view, float[] heights, Picture drawn, Picture shadow, Picture glow, Picture behind) {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        drawn.bind();
        bind(SHADOW_UNIT, shadow);
        bind(GLOW_UNIT, glow);
        bind(BEHIND_UNIT, behind);
        shader.bind();
        shader.setUniform1i("uPicture", 0);
        shader.setUniform1i("uShadow", SHADOW_UNIT);
        shader.setUniform1i("uGlow", GLOW_UNIT);
        shader.setUniform1i("uBehind", BEHIND_UNIT);
        shader.setUniform2f("uPixel", 1.0F / view[2], 1.0F / view[3]);
        shader.color("uShadowColor", shadow == null ? 0 : surface.shadowColor());
        shader.color("uGlowColor", glow == null ? 0 : surface.glowColor() != 0 ? surface.glowColor() : RenderStyle.color() | 0xFF000000);
        shader.setUniform1f("uLight", RenderStyle.light());
        shader.setUniform1f("uBlurred", behind == null ? 0.0F : 1.0F);
        shader.color("uOutlineColor", surface.outlineColor());
        shader.setUniform1f("uOutline", surface.outline());
        shader.color("uTint", surface.tint());
        shader.color("uTop", surface.hasGradient() ? surface.top() : 0);
        shader.color("uBottom", surface.hasGradient() ? surface.bottom() : 0);
        shader.setUniform2f("uHeights", heights[0], heights[1]);
        shader.setUniform1f("uOpacity", surface.opacity());
        Picture.fill();
        ShaderProgram.unbind();
        for (int unit : UNITS) {
            bind(unit, null);
        }
        GlStateManager.bindTexture(0);
    }

    /** What can change at most, which is all that is worked on: left, bottom, width and height in pixels. */
    private static int[] part(float[] reach, int[] view, Surface surface) {
        int left = 0;
        int bottom = 0;
        int right = view[2];
        int top = view[3];
        if (reach != null) {
            // Light reaches about twice as far as it is large, and models may stand out a little.
            float more = 4.0F + 2.0F * Math.max(surface.glow(), surface.shadow()) + surface.outline();
            float wide = (reach[2] - reach[0]) * view[2] * LOOSE + more;
            float high = (reach[3] - reach[1]) * view[3] * LOOSE + more;
            left = Numbers.clamp((int) Math.floor(reach[0] * view[2] - wide), 0, view[2]);
            bottom = Numbers.clamp((int) Math.floor(reach[1] * view[3] - high), 0, view[3]);
            right = Numbers.clamp((int) Math.ceil(reach[2] * view[2] + wide), 0, view[2]);
            top = Numbers.clamp((int) Math.ceil(reach[3] * view[3] + high), 0, view[3]);
        }
        int[] outer = ScissorStack.part();
        if (outer != null) {
            left = Math.max(left, outer[0] - view[0]);
            bottom = Math.max(bottom, outer[1] - view[1]);
            right = Math.min(right, outer[0] - view[0] + outer[2]);
            top = Math.min(top, outer[1] - view[1] + outer[3]);
        }
        return new int[]{left, bottom, right - left, top - bottom};
    }

    private static void back(Place place) {
        int[] view = place.view();
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, place.framebuffer());
        GlStateManager.viewport(view[0], view[1], view[2], view[3]);
    }

    private static void bind(int unit, Picture picture) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + unit);
        if (picture == null) {
            GlStateManager.bindTexture(0);
        } else {
            picture.bind();
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    /** Twice, as a wide blur alone would leave stripes next to thin lines. @param part of the picture, or null for all of it */
    private static Picture soft(Blur blur, Picture of, float size, int[] part) {
        if (part != null) {
            if (blur.fit(of)) {
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                blur.clear();
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
            GL11.glScissor(part[0] / 2, part[1] / 2, part[2] / 2 + 1, part[3] / 2 + 1);
        }
        blur.blur(of, size / 3.0F);
        Picture soft = blur.further(size);
        if (part != null) {
            GL11.glScissor(part[0], part[1], part[2], part[3]);
        }
        return soft;
    }

    private Picture shaded(Surface surface) {
        ShaderProgram own = SHADERS.computeIfAbsent(surface.shader(), name -> new ShaderProgram("entity/chams_picture.vsh", name));
        if (!own.isValid()) {
            return this.drawn;
        }
        this.shaded.fit(this.drawn.width(), this.drawn.height());
        this.shaded.target();
        this.drawn.bind();
        own.bind();
        own.setUniform1i("uPicture", 0);
        own.setUniform2f("uPixel", 1.0F / this.drawn.width(), 1.0F / this.drawn.height());
        own.setUniform1f("uTime", RenderStyle.seconds());
        own.color("uColor", RenderStyle.color() | 0xFF000000);
        surface.sendTo(own);
        Picture.fill();
        return this.shaded;
    }

    private static Picture behind(float size, int[] view) {
        Behind behind = BEHIND.computeIfAbsent(Math.round(size), key -> new Behind());
        if (behind.stage != stage || behind.sharp.width() != view[2] || behind.sharp.height() != view[3]) {
            behind.stage = stage;
            GlState.guard(() -> {
                Place now = new Place(RenderEngine.getPlace().framebuffer(), view, false, false);
                behind.sharp.fit(view[2], view[3]);
                behind.sharp.copy(view[0], view[1]);
                GL11.glDisable(GL11.GL_SCISSOR_TEST);
                GL11.glDisable(GL11.GL_CLIP_PLANE0);
                GlStateManager.disableDepth();
                GlStateManager.depthMask(false);
                GlStateManager.disableBlend();
                GlStateManager.disableAlpha();
                GlStateManager.disableCull();
                GlStateManager.enableTexture2D();
                behind.soft = soft(behind.blur, behind.sharp, Math.max(1.0F, size), null);
                back(now);
                ShaderProgram.unbind();
                GlStateManager.bindTexture(0);
            });
        }
        return behind.soft;
    }

    /** Where it is on the picture, from 0 to 1: left, bottom, right and top, far outside if it is behind the viewer, or null if nobody can tell. Asks OpenGL, as only it knows the matrices. */
    private static float[] reach(float[] box) {
        float[] model = new float[16];
        float[] view = new float[16];
        GlArrays.getFloats(GL11.GL_MODELVIEW_MATRIX, model);
        GlArrays.getFloats(GL11.GL_PROJECTION_MATRIX, view);
        float[] reach = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        int behind = 0;
        for (int corner = 0; corner < 8; corner++) {
            float[] at = times(view, times(model, new float[]{box[(corner & 1) * 3], box[(corner >> 1 & 1) * 3 + 1], box[(corner >> 2) * 3 + 2], 1.0F}));
            if (at[3] <= 0.01F) {
                behind++;
                continue;
            }
            for (int i = 0; i < 2; i++) {
                float place = at[i] / at[3] * 0.5F + 0.5F;
                reach[i] = Math.min(reach[i], place);
                reach[i + 2] = Math.max(reach[i + 2], place);
            }
        }
        // All of it behind the viewer is nowhere on the picture, and a part of it may be anywhere.
        return behind == 0 ? reach : behind == 8 ? new float[]{-9.0F, -9.0F, -9.0F, -9.0F} : null;
    }

    private static float[] times(float[] matrix, float[] place) {
        float[] to = new float[4];
        for (int i = 0; i < 16; i++) {
            to[i % 4] += matrix[i] * place[i / 4];
        }
        return to;
    }

    /** Once a picture: gives the memory back when there was nothing to do for a while. */
    public static void rest() {
        if (CANVASES.isEmpty() || System.nanoTime() - usedAt <= REST_NANOS) {
            return;
        }
        for (EffectCanvas canvas : CANVASES) {
            canvas.drawn.delete();
            canvas.shaded.delete();
            canvas.solid.delete();
            canvas.shadow.delete();
            canvas.glow.delete();
        }
        CANVASES.clear();
        BEHIND.values().forEach(Behind::delete);
        BEHIND.clear();
    }
}
