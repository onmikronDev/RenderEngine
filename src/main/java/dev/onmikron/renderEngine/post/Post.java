package dev.onmikron.renderEngine.post;

import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.EXTBlendColor;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.nio.FloatBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Changes the whole picture with shaders, from {@link dev.onmikron.renderEngine.effect.RenderEffect#post RenderEffect#post}. Each pass gets what the one before has made, also
 * that of another effect:
 *
 * <pre>
 * post.pass("grey.fsh").set("uStrength", 0.5F).draw();
 * </pre>
 *
 * The shader is in assets/renderengine/shaders, has the picture as {@code uPicture} and its place from 0 to 1 as {@code vUv}. Who
 * asks for no pass costs nothing.
 */
public final class Post {
    /** Where shader packs have the depth of the world too, so nothing of theirs is replaced. */
    private static final int DEPTH_UNIT = 6;
    private static final String COPY = "post/post_copy.fsh";
    private static final long KEPT_NANOS = 10_000_000_000L;

    private static final Map<String, ShaderProgram> SHADERS = new HashMap<>();
    /** The other picture, as a shader cannot read the one that it draws on. */
    private static final Picture OTHER = Picture.fine();
    private static final Picture DEPTH = Picture.depth();
    private static long used;

    private final Framebuffer screen = Minecraft.getMinecraft().getFramebuffer();
    private final boolean shaderPack;
    /** Null until the first pass. */
    private GlState state;
    private boolean hasDepth;
    /** Whether the picture is in {@link #OTHER} now and not on the screen. */
    private boolean away;

    public Post(boolean shaderPack) {
        this.shaderPack = shaderPack;
    }

    public static boolean isPossible() {
        return OpenGlHelper.isFramebufferEnabled();
    }

    public int width() {
        return this.screen.framebufferTextureWidth;
    }

    public int height() {
        return this.screen.framebufferTextureHeight;
    }

    /** Whether it is the picture of a shader pack, which already has the hand in it. */
    public boolean hasShaderPack() {
        return this.shaderPack;
    }

    /** Can be drawn more than once, with other values. Ask for the next one only when this one is drawn. */
    public Pass pass(String shader) {
        ShaderProgram program = SHADERS.computeIfAbsent(shader, name -> new ShaderProgram("entity/chams_picture.vsh", name));
        if (program.isValid()) {
            begin();
            program.bind();
            program.setUniform1i("uPicture", 0);
        }
        return new Pass(program);
    }

    /**
     * Mixes the picture into one that the effect keeps, which is what is shown then.
     *
     * @param kept  of all pictures before, best {@link Picture#exact}
     * @param share how much of this one is in it afterwards, from 0 to 1
     */
    public void mix(Picture kept, float share) {
        ShaderProgram copy = SHADERS.computeIfAbsent(COPY, name -> new ShaderProgram("entity/chams_picture.vsh", name));
        if (!copy.isValid()) {
            return;
        }
        begin();
        if (kept.fit(width(), height())) {
            share = 1.0F;
        }
        copy.bind();
        copy.setUniform1i("uPicture", 0);
        kept.target();
        if (this.away) {
            OTHER.bind();
        } else {
            GlStateManager.bindTexture(this.screen.framebufferTexture);
        }
        GL11.glEnable(GL11.GL_BLEND);
        GL14.glBlendColor(0.0F, 0.0F, 0.0F, share);
        GL11.glBlendFunc(EXTBlendColor.GL_CONSTANT_ALPHA_EXT, EXTBlendColor.GL_ONE_MINUS_CONSTANT_ALPHA_EXT);
        Picture.fill();
        GL11.glDisable(GL11.GL_BLEND);
        if (share < 1.0F) {
            if (this.away) {
                OTHER.target();
            } else {
                this.screen.bindFramebuffer(true);
            }
            kept.bind();
            Picture.fill();
        }
    }

    private void begin() {
        if (this.state != null) {
            return;
        }
        this.state = GlState.light();
        used = System.nanoTime();
        OTHER.fit(width(), height());
        // Not with GlStateManager, which would not notice that all of it is put back at the end.
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(false);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glColorMask(true, true, true, false);
    }

    private void bindDepth() {
        if (this.hasDepth) {
            return;
        }
        this.hasDepth = true;
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + DEPTH_UNIT);
        if (this.shaderPack) {
            GlStateManager.bindTexture(PackBridge.depth());
        } else {
            this.screen.bindFramebuffer(true);
            DEPTH.fit(width(), height());
            DEPTH.copy(0, 0);
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    /** After an error: the next effect goes on with the picture as it is. */
    public void recover() {
        if (this.state != null) {
            this.state.endShape();
        }
    }

    /** Brings the picture back to the screen and OpenGL to how it was. */
    public void end() {
        if (this.state != null) {
            if (this.away) {
                pass(COPY).draw();
            }
            ShaderProgram.unbind();
            GlStateManager.bindTexture(0);
            if (this.hasDepth && !this.shaderPack) {
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + DEPTH_UNIT);
                GlStateManager.bindTexture(0);
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            }
            this.state.close();
            this.screen.bindFramebuffer(true);
        } else if (used != 0L && System.nanoTime() - used > KEPT_NANOS) {
            used = 0L;
            OTHER.delete();
            DEPTH.delete();
        }
    }

    /** One shader over the whole picture. */
    public final class Pass {
        private final ShaderProgram shader;

        private Pass(ShaderProgram shader) {
            this.shader = shader;
        }

        /** Gives the shader how far away everything is, as OpenGL has it: 0 to 1. */
        public Pass depth(String name) {
            if (this.shader.isValid()) {
                bindDepth();
                this.shader.setUniform1i(name, DEPTH_UNIT);
            }
            return this;
        }

        public Pass set(String name, float value) {
            this.shader.setUniform1f(name, value);
            return this;
        }

        public Pass set(String name, float x, float y) {
            this.shader.setUniform2f(name, x, y);
            return this;
        }

        public Pass set(String name, float x, float y, float z) {
            this.shader.setUniform3f(name, x, y, z);
            return this;
        }

        public Pass color(String name, int argb) {
            this.shader.color(name, argb);
            return this;
        }

        /** @param matrix 16 values, column after column */
        public Pass matrix(String name, FloatBuffer matrix) {
            this.shader.setUniformMatrix4(name, matrix);
            return this;
        }

        /** Nothing happens if the shader does not work here, which is in the log then. */
        public void draw() {
            if (!this.shader.isValid()) {
                return;
            }
            Framebuffer screen = Post.this.screen;
            if (Post.this.away) {
                screen.bindFramebuffer(true);
                OTHER.bind();
                Picture.fill();
            } else {
                OTHER.target();
                GlStateManager.bindTexture(screen.framebufferTexture);
                // For shaders that look between two pixels.
                Picture.filter(true);
                Picture.fill();
                Picture.filter(screen.framebufferFilter == GL11.GL_LINEAR);
            }
            Post.this.away = !Post.this.away;
        }
    }
}
