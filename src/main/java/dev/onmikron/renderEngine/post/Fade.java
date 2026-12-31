package dev.onmikron.renderEngine.post;

import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.EXTBlendColor;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes whatever is drawn see-through as a whole, also light, shaders and what the game draws: it is drawn as ever, and then what
 * was there before goes over it, as much as is missing. Nothing that draws has to know about it.
 */
public final class Fade {
    private static final long REST_NANOS = 5_000_000_000L;
    /** From before each of those that are within each other. */
    private static final List<Picture> PICTURES = new ArrayList<>();
    private static final int COLORS = GL30.GL_COLOR_ATTACHMENT0;
    /** Every graphics card has as many. */
    private static final int DRAWN_AT_ONCE = 8;
    private static boolean forShaderPack;
    private static ShaderProgram shader;
    private static int depth;
    private static long usedAt;

    private Fade() {
    }

    /**
     * @param place where drawing goes
     * @param part  what can change at most: left, bottom, width and height in pixels, or null for all of it
     */
    public static void draw(float opacity, Place place, int[] part, Runnable drawing) {
        if (opacity >= 1.0F) {
            drawing.run();
            return;
        }
        if (opacity <= 0.0F) {
            return;
        }
        if (shader == null) {
            shader = new ShaderProgram("entity/chams_picture.vsh", "post/before.fsh");
        }
        if (!shader.isValid()) {
            drawing.run();
            return;
        }
        int[] view = place.view();
        int left = part == null ? 0 : Numbers.clamp(part[0] - view[0], 0, view[2]);
        int bottom = part == null ? 0 : Numbers.clamp(part[1] - view[1], 0, view[3]);
        int width = part == null ? view[2] : Math.min(part[2], view[2] - left);
        int height = part == null ? view[3] : Math.min(part[3], view[3] - bottom);
        if (width <= 0 || height <= 0) {
            return;
        }
        boolean shaderPack = PackBridge.isOn();
        if (depth == 0 && forShaderPack != shaderPack) {
            forShaderPack = shaderPack;
            delete();
        }
        if (depth == PICTURES.size()) {
            // Shader packs may go on with colors brighter than white.
            PICTURES.add(shaderPack ? Picture.exact() : Picture.color(false));
        }
        Picture before = PICTURES.get(depth);
        usedAt = System.nanoTime();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        before.fit(view[2], view[3]);
        // Shader packs draw on several pictures at once, of which the first has the colors, and set none to read from.
        int reads = shaderPack && place.framebuffer() != 0 ? GL11.glGetInteger(GL11.GL_READ_BUFFER) : 0;
        if (shaderPack && place.framebuffer() != 0) {
            GL11.glReadBuffer(COLORS);
        }
        before.copy(left, bottom, view[0] + left, view[1] + bottom, width, height);
        if (shaderPack && place.framebuffer() != 0) {
            GL11.glReadBuffer(reads);
        }
        GlStateManager.bindTexture(0);
        depth++;
        try {
            drawing.run();
        } finally {
            depth--;
        }
        if (shaderPack && place.framebuffer() != 0) {
            int[] draws = new int[DRAWN_AT_ONCE];
            for (int i = 0; i < DRAWN_AT_ONCE; i++) {
                draws[i] = GL11.glGetInteger(GL20.GL_DRAW_BUFFER0 + i);
            }
            GL20.glDrawBuffers(COLORS);
            GlState.guard(() -> cover(before, 1.0F - opacity, place));
            GL20.glDrawBuffers(GlArrays.ints(draws));
        } else {
            GlState.guard(() -> cover(before, 1.0F - opacity, place));
        }
        GlStateManager.bindTexture(0);
    }

    private static void cover(Picture before, float strength, Place place) {
        if (place.clipped()) {
            GL11.glDisable(GL11.GL_CLIP_PLANE0);
        }
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GL14.glBlendColor(0.0F, 0.0F, 0.0F, strength);
        // The alpha of the picture stays as it is.
        GlStateManager.tryBlendFuncSeparate(EXTBlendColor.GL_CONSTANT_ALPHA_EXT, EXTBlendColor.GL_ONE_MINUS_CONSTANT_ALPHA_EXT, GL11.GL_ZERO, GL11.GL_ONE);
        before.bind();
        shader.bind();
        shader.setUniform1i("uPicture", 0);
        Picture.fill();
        ShaderProgram.unbind();
        if (place.clipped()) {
            GL11.glEnable(GL11.GL_CLIP_PLANE0);
        }
    }

    /** Once a picture: gives the memory back when nothing has faded for a while. */
    public static void rest() {
        if (!PICTURES.isEmpty() && System.nanoTime() - usedAt > REST_NANOS) {
            delete();
        }
    }

    private static void delete() {
        PICTURES.forEach(Picture::delete);
        PICTURES.clear();
    }
}
