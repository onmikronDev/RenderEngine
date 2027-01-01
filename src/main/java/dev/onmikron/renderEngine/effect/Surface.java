package dev.onmikron.renderEngine.effect;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;

import java.util.function.Consumer;

/**
 * What something looks like in this picture, see {@link Effects#apply}. Each call says one thing anew, except {@link #opacity},
 * which adds up. Sizes are in pixels; colors are ARGB.
 */
public final class Surface {
    /** The uniforms of a shader of one's own. */
    public static final class Values {
        private final ShaderProgram program;

        private Values(ShaderProgram program) {
            this.program = program;
        }

        public Values set(String name, float value) {
            this.program.setUniform1f(name, value);
            return this;
        }

        public Values set(String name, float x, float y) {
            this.program.setUniform2f(name, x, y);
            return this;
        }

        public Values set(String name, float x, float y, float z) {
            this.program.setUniform3f(name, x, y, z);
            return this;
        }

        /** As a vec4. */
        public Values color(String name, int argb) {
            this.program.color(name, argb);
            return this;
        }
    }

    private float blur;
    private float glow;
    private int glowColor;
    private float shadow;
    private int shadowColor;
    private float outline;
    private int outlineColor;
    private boolean hasGradient;
    private int top;
    private int bottom;
    private int tint;
    private float opacity = 1.0F;
    private String shader;
    private Consumer<Values> values;

    Surface() {
    }

    /** Shows what is behind it blurred. */
    public Surface blur(float size) {
        this.blur = size;
        return this;
    }

    /** Light around it in the color of the client. */
    public Surface glow(float size) {
        return glow(0, size);
    }

    public Surface glow(int argb, float size) {
        this.glowColor = argb;
        this.glow = size;
        return this;
    }

    public Surface shadow(float size) {
        return shadow(0xB0000000, size);
    }

    public Surface shadow(int argb, float size) {
        this.shadowColor = argb;
        this.shadow = size;
        return this;
    }

    /** In the color of the client. */
    public Surface outline(float width) {
        return outline(RenderStyle.color(), width);
    }

    public Surface outline(int argb, float width) {
        this.outlineColor = argb;
        this.outline = width;
        return this;
    }

    /** Colors it from its top to its bottom. What is dark in it stays darker. */
    public Surface gradient(int top, int bottom) {
        this.hasGradient = true;
        this.top = top;
        this.bottom = bottom;
        return this;
    }

    /** Colors all of it, as much as the alpha says. What is dark in it stays darker. */
    public Surface tint(int argb) {
        this.tint = argb;
        return this;
    }

    /** From 0 to 1. */
    public Surface opacity(float opacity) {
        this.opacity *= Numbers.clamp(opacity, 0.0F, 1.0F);
        return this;
    }

    public Surface shader(String shader) {
        return shader(shader, values -> { });
    }

    /**
     * Draws it with a shader of one's own (GLSL 120), a file in assets/renderengine/shaders. It gets all that was drawn as {@code uniform
     * sampler2D uPicture}, the place in it as {@code varying vec2 vUv}, and if it names them {@code uPixel}, the size of a pixel,
     * {@code uTime} in seconds and {@code uColor}, the color of the client. Colors are multiplied by their alpha already, in the
     * picture as in what it gives back.
     */
    public Surface shader(String shader, Consumer<Values> values) {
        this.shader = shader;
        this.values = values;
        return this;
    }

    // ---------------------------------------------------------------- for the engine

    public float blur() {
        return this.blur;
    }

    public float glow() {
        return this.glow;
    }

    /** 0 for that of the client. */
    public int glowColor() {
        return this.glowColor;
    }

    public float shadow() {
        return this.shadow;
    }

    public int shadowColor() {
        return this.shadowColor;
    }

    public float outline() {
        return this.outline;
    }

    public int outlineColor() {
        return this.outlineColor;
    }

    public boolean hasGradient() {
        return this.hasGradient;
    }

    public int top() {
        return this.top;
    }

    public int bottom() {
        return this.bottom;
    }

    public int tint() {
        return this.tint;
    }

    public float opacity() {
        return this.opacity;
    }

    public String shader() {
        return this.shader;
    }

    public void sendTo(ShaderProgram program) {
        this.values.accept(new Values(program));
    }

    /** What a thing can do itself is left out then. */
    public void withoutOutline() {
        this.outline = 0.0F;
    }

    public void withoutGlow() {
        this.glow = 0.0F;
    }

    public void withoutGradient() {
        this.hasGradient = false;
    }

    /** Whether it looks as it would without. */
    public boolean isPlain() {
        return this.blur <= 0.0F && this.glow <= 0.0F && this.shadow <= 0.0F && this.outline <= 0.0F && !this.hasGradient && this.tint >>> 24 == 0
                && this.opacity >= 1.0F && this.shader == null;
    }
}
