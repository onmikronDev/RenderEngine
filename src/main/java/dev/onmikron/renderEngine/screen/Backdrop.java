package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.picture.Picture;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.text.FontManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;

/**
 * The blurred picture behind HUD windows. It is made once for all of them, when the first one asks for it: shrunk to a
 * quarter, an eighth and a sixteenth of the screen and back up to a quarter, so it costs little and is wide. The windows
 * then only look up their pixels in it, within {@link Batch2D}'s one draw call. Client thread only.
 */
public final class Backdrop {
    /** Shader packs use those below 16. */
    static final int UNIT = 16;
    private static final int LEVELS = 3;

    /** More than eight bits per color, or a clear sky would get stripes. */
    private static final Picture[] PICTURES = {Picture.fine(), Picture.fine(), Picture.fine()};
    private static ShaderProgram down;
    private static ShaderProgram up;
    private static int width;
    private static int height;
    private static boolean expired = true;

    private Backdrop() {
    }

    /** The screen shows something else now: the next window gets a new picture. */
    public static void expire() {
        expired = true;
    }

    /** @return whether there is a picture; false where the game draws without framebuffers */
    public static boolean prepare() {
        if (!OpenGlHelper.isFramebufferEnabled() || !FontManager.isUsingMsdf()) {
            return false;
        }
        if (down == null) {
            down = new ShaderProgram("entity/chams_picture.vsh", "screen/blur_down.fsh");
            up = new ShaderProgram("entity/chams_picture.vsh", "screen/blur_up.fsh");
        }
        if (!down.isValid() || !up.isValid()) {
            return false;
        }
        if (expired) {
            expired = false;
            capture(Minecraft.getMinecraft().getFramebuffer());
        }
        return true;
    }

    /** What {@link Batch2D} has collected stays there, and is not in the picture. */
    private static void capture(Framebuffer screen) {
        width = screen.framebufferTextureWidth;
        height = screen.framebufferTextureHeight;
        for (int level = 0; level < LEVELS; level++) {
            PICTURES[level].fit(size(width, level), size(height, level));
        }
        boolean scissor = ScissorStack.isClipping();
        if (scissor) {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableCull();
        GlStateManager.enableTexture2D();

        down.bind();
        down.setUniform1i("uPicture", 0);
        GlStateManager.bindTexture(screen.framebufferTexture);
        filter(GL11.GL_LINEAR);
        pass(down, 0, width, height);
        filter(screen.framebufferFilter);
        for (int level = 1; level < LEVELS; level++) {
            PICTURES[level - 1].bind();
            pass(down, level, size(width, level - 1), size(height, level - 1));
        }
        up.bind();
        up.setUniform1i("uPicture", 0);
        for (int level = LEVELS - 2; level >= 0; level--) {
            PICTURES[level + 1].bind();
            pass(up, level, size(width, level + 1), size(height, level + 1));
        }

        ShaderProgram.unbind();
        GlStateManager.bindTexture(0);
        screen.bindFramebuffer(true);
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.enableDepth();
        if (scissor) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }
    }

    /** Fills a level from the bound texture, whose size is given. */
    private static void pass(ShaderProgram shader, int level, int fromWidth, int fromHeight) {
        PICTURES[level].target();
        shader.setUniform2f("uTexel", RenderStyle.blur() / fromWidth, RenderStyle.blur() / fromHeight);
        Picture.fill();
    }

    private static int size(int screen, int level) {
        return Math.max(1, screen >> level + 2);
    }

    static void bind() {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + UNIT);
        PICTURES[0].bind();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    static void unbind() {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit + UNIT);
        GlStateManager.bindTexture(0);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }

    private static void filter(int filter) {
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
    }
}
