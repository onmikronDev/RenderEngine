package dev.onmikron.renderEngine.screen;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Puts the screen back in order after an error in the middle of drawing on it, so that whoever is next does not notice. As
 * asking OpenGL takes long, nothing is asked while all goes well: only the first time, and always after an error.
 */
public final class ScreenState {
    private static final int UNKNOWN = -1;

    /** How many matrices there are where the screen begins to be drawn on, without that of {@link UiScale}. */
    private static int matrices = UNKNOWN;
    /** The same where what is above everything is drawn. */
    private static int matricesOnTop = UNKNOWN;
    private static boolean onTop;
    private static boolean careful;

    private ScreenState() {
    }

    /** Before the first one draws and before {@link UiScale#begin}. */
    public static void begin(boolean top) {
        onTop = top;
        if (careful || (top ? matricesOnTop : matrices) == UNKNOWN) {
            int now = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
            if (top) {
                matricesOnTop = now;
            } else {
                matrices = now;
            }
        }
    }

    /**
     * @param collected {@link Batch2D#mark} from before it: what was collected since is not drawn
     * @param scaled    whether it began in interface units
     */
    public static void recover(int collected, boolean scaled) {
        careful = true;
        GL11.glEnd();
        // It is an error where no shape was open, which nobody should be told about.
        GL11.glGetError();
        GL20.glUseProgram(0);
        Batch2D.rollBack(collected);
        Batch2D.setOpacity(1.0F);
        Screen.endAnimated();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        for (int now = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH); now > (onTop ? matricesOnTop : matrices); now--) {
            GlStateManager.popMatrix();
        }
        if (scaled) {
            // Anew, as the one in use may have been changed.
            UiScale.begin();
        } else {
            UiScale.leave();
        }
        ScissorStack.clear();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        GlStateManager.disableLighting();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
