package dev.onmikron.renderEngine.entity;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import dev.onmikron.renderEngine.post.Blur;
import dev.onmikron.renderEngine.scene.Place;
import dev.onmikron.renderEngine.scene.light.AuraLight;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A picture as large as the window that models are drawn on, which then goes over the world as a whole. That way parts of
 * a model that cover each other do not add up. What is hidden is decided for every pixel, by comparing with a copy of the
 * depth of the world. A little behind is not hidden, as the body always is behind armor.
 */
final class FigureCanvas {
    private static final int SOFT_UNIT = 2;
    /** Lights that the game does not use. */
    private static final int FEET = GL11.GL_LIGHT6;
    private static final int TOP = GL11.GL_LIGHT7;
    /** Not the first one, which has the textures of the models. */
    private static final int DEPTH_UNIT = 3;
    private static final long REST_NANOS = 5_000_000_000L;
    private static final Map<String, ShaderProgram> SHADERS = new HashMap<>();
    private static ShaderProgram modelShader;
    private static ShaderProgram pictureShader;
    private static ShaderProgram glowShader;

    private final Picture picture = Picture.color(false);
    private final Picture depth = Picture.depth();
    private final Picture worldDepth = Picture.depth();
    private final Blur blur = new Blur();
    private int width;
    private int height;
    /** To go back to. */
    private Place place;
    private boolean compareDepth;
    private boolean used;
    private long usedAt;

    /** @return false if it does not work on this computer; then nothing has changed */
    boolean begin(boolean flat, boolean heights) {
        if (!OpenGlHelper.isFramebufferEnabled() || !loadShaders()) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        this.place = RenderEngine.getPlace();
        this.used = true;
        this.usedAt = RenderStyle.nanos();
        // A shader pack may draw the world at another size.
        this.compareDepth = !PackBridge.isOn() || this.place.view()[2] == mc.displayWidth && this.place.view()[3] == mc.displayHeight;
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        this.width = Math.max(1, mc.displayWidth);
        this.height = Math.max(1, mc.displayHeight);
        this.picture.fit(this.width, this.height);
        this.depth.fit(this.width, this.height);
        this.worldDepth.fit(this.width, this.height);
        this.picture.target();
        this.picture.useDepth(this.depth);
        if (this.compareDepth) {
            OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, this.place.framebuffer());
            this.worldDepth.copy(0, 0);
            this.picture.target();
        }
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(true);
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.clearColor(0.0F, 0.0F, 0.0F, 0.0F);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + DEPTH_UNIT);
        this.worldDepth.bind();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        modelShader.bind();
        modelShader.setUniform1i("uWorldDepth", DEPTH_UNIT);
        modelShader.setUniform1i("uTexture", 0);
        modelShader.setUniform1f("uTextured", 0.0F);
        modelShader.setUniform2f("uSize", this.width, this.height);
        modelShader.setUniform1f("uFlat", flat ? 1.0F : 0.0F);
        modelShader.setUniform1f("uHeights", heights ? 1.0F : 0.0F);
        return true;
    }

    /**
     * For the models drawn from now on.
     *
     * @param visible   0 to leave out what can be seen
     * @param canBeSeen whether the player as a whole can be, for when it cannot be told for every pixel
     */
    void color(int hidden, int visible, boolean canBeSeen) {
        modelShader.color("uHidden", !this.compareDepth && canBeSeen ? visible : hidden);
        modelShader.color("uVisible", !this.compareDepth && !canBeSeen ? hidden : visible);
    }

    /** Where the next model begins and ends, for its heights. OpenGL turns the places of lights the way the models are, also in a reflection. */
    void reach(double x, double y, double z, double tall) {
        GlArrays.light(FEET, GL11.GL_POSITION, (float) x, (float) y, (float) z, 1.0F);
        GlArrays.light(TOP, GL11.GL_POSITION, (float) x, (float) (y + tall), (float) z, 1.0F);
    }

    /** Whether models drawn from now on have holes where their texture is see-through, as armor and items do. */
    void textured(boolean textured) {
        modelShader.bind();
        modelShader.setUniform1f("uTextured", textured ? 1.0F : 0.0F);
        if (!textured) {
            // Armor and items leave these as they like.
            GlStateManager.disableCull();
            GlStateManager.disableBlend();
            GlStateManager.disableAlpha();
            GlStateManager.depthMask(true);
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
        }
    }

    /** All models are drawn; one of the {@code end} comes next. */
    void leave() {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + DEPTH_UNIT);
        GlStateManager.bindTexture(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    /** Puts the picture over the world. */
    void end(float fill, boolean outline) {
        beginPicture();
        pictureShader.bind();
        pictureShader.setUniform1i("uPicture", 0);
        pictureShader.setUniform2f("uPixel", 1.0F / this.width, 1.0F / this.height);
        pictureShader.setUniform1f("uFill", fill);
        pictureShader.setUniform1f("uOutline", outline ? 1.0F : 0.0F);
        Picture.fill();
        endPicture();
    }

    /** The same with a shader of the caller. */
    void end(String name, List<Consumer<ShaderProgram>> values) {
        ShaderProgram shader = SHADERS.computeIfAbsent(name, file -> new ShaderProgram("entity/chams_picture.vsh", file));
        beginPicture();
        if (shader.isValid()) {
            shader.bind();
            shader.setUniform1i("uPicture", 0);
            shader.setUniform2f("uPixel", 1.0F / this.width, 1.0F / this.height);
            shader.setUniform1f("uTime", AuraLight.time());
            values.forEach(value -> value.accept(shader));
            Picture.fill();
        }
        endPicture();
    }

    /**
     * Puts only a line around the models over the world, with light around it.
     *
     * @param width    of the line, in pixels
     * @param size     of the light, in pixels
     * @param strength of the light, 0 for none
     */
    void endGlow(float width, float size, float strength) {
        stopClipping();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        Picture soft = this.blur.blur(this.picture, size);
        this.picture.bind();
        Picture.filter(false);
        beginPicture();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + SOFT_UNIT);
        soft.bind();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        glowShader.bind();
        glowShader.setUniform1i("uPicture", 0);
        glowShader.setUniform1i("uSoft", SOFT_UNIT);
        glowShader.setUniform2f("uPixel", 1.0F / this.width, 1.0F / this.height);
        glowShader.setUniform1f("uWidth", width);
        glowShader.setUniform1f("uStrength", strength);
        Picture.fill();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + SOFT_UNIT);
        GlStateManager.bindTexture(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        endPicture();
    }

    private void beginPicture() {
        stopClipping();
        OpenGlHelper.glBindFramebuffer(OpenGlHelper.GL_FRAMEBUFFER, this.place.framebuffer());
        int[] view = this.place.view();
        GlStateManager.viewport(view[0], view[1], view[2], view[3]);
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        this.picture.bind();
    }

    /** In a reflection what is below the water is cut off, which only makes sense for models. */
    private void stopClipping() {
        GL11.glDisable(GL11.GL_CLIP_PLANE0);
    }

    private void endPicture() {
        if (this.place.clipped()) {
            GL11.glEnable(GL11.GL_CLIP_PLANE0);
        }
        ShaderProgram.unbind();
        GlStateManager.bindTexture(0);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.enableAlpha();
        GlStateManager.enableCull();
    }

    private static boolean loadShaders() {
        if (modelShader == null) {
            modelShader = new ShaderProgram("entity/chams_model.vsh", "entity/chams_model.fsh");
            pictureShader = new ShaderProgram("entity/chams_picture.vsh", "entity/chams_picture.fsh");
            glowShader = new ShaderProgram("entity/chams_picture.vsh", "scene/glow.fsh");
        }
        return modelShader.isValid() && pictureShader.isValid() && Blur.isPossible() && glowShader.isValid();
    }

    void rest() {
        if (this.used && RenderStyle.nanos() - this.usedAt > REST_NANOS) {
            this.used = false;
            delete();
        }
    }

    private void delete() {
        this.picture.delete();
        this.depth.delete();
        this.worldDepth.delete();
        this.blur.delete();
    }
}
