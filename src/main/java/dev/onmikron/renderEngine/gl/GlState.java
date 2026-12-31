package dev.onmikron.renderEngine.gl;

import dev.onmikron.renderEngine.shaderpack.PackBridge;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;

/**
 * Remembers how OpenGL is set up and puts it back when closed, whatever was changed or went wrong in between:
 *
 * <pre>try (GlState state = GlState.save()) { ... }</pre>
 *
 * Covers what drawing in the world changes: switches, blending, depth, color, line width, the matrix of the model, the shader
 * and the textures. Not framebuffers.
 *
 * <p>Asking OpenGL anything waits until the graphics card's driver has caught up, which cost a fifth of the pictures a second. So
 * it is only asked now and then to be sure, and always once something has gone wrong.
 */
public final class GlState implements AutoCloseable {
    private static final int SAVED = GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_CURRENT_BIT
            | GL11.GL_LINE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_POLYGON_BIT | GL11.GL_FOG_BIT;
    /** One picture in so many is checked. OpenGL has room for 32 matrices, so not much less often. */
    private static final int CHECKED = 16;
    private static final int UNKNOWN = -1;

    private static int count;
    /** How many matrices there are where the world begins to be drawn over. */
    private static int usual = UNKNOWN;
    /** Whether something has left matrices behind since the game started. */
    private static boolean careful;

    private final int depth;
    /** Of the shader pack, or null. */
    private final Object program;

    private GlState(int saved) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        // A program may hold the alpha test and blending, which are ours now.
        this.program = PackBridge.take();
        GL11.glPushAttrib(saved);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        this.depth = careful ? GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH) : UNKNOWN;
        GlStateManager.pushMatrix();
    }

    /** Once a picture, before anything is drawn in the world: takes away matrices that something has left behind. */
    public static void check() {
        if (!careful && ++count % CHECKED != 0) {
            return;
        }
        int now = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        if (usual == UNKNOWN || now < usual) {
            usual = now;
        }
        if (now == usual) {
            return;
        }
        if (!careful) {
            careful = true;
            LogManager.getLogger().warn("Something that draws leaves matrices behind");
        }
        // The one in use lies on top of them.
        FloatBuffer used = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, used);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        for (; now > usual; now--) {
            GlStateManager.popMatrix();
        }
        GL11.glLoadMatrixf(used);
    }

    public static GlState save() {
        return new GlState(SAVED | GL11.GL_TEXTURE_BIT);
    }

    /** All but the textures, for one who sets those that it has used to 0 itself. */
    public static GlState light() {
        return new GlState(SAVED);
    }

    /**
     * Runs that and puts OpenGL back, also after an error, which goes on to the caller. All but the textures: to save them takes
     * long, so that is done once around everything, and whoever needs one binds it.
     */
    public static void guard(Runnable drawing) {
        try (GlState state = new GlState(SAVED)) {
            try {
                drawing.run();
            } catch (RuntimeException | LinkageError e) {
                // Or OpenGL would not take the state back.
                state.endShape();
                throw e;
            }
        }
    }

    /** After an error in the middle of drawing: ends the shape that was being drawn, if there was one. */
    public void endShape() {
        careful = true;
        GL11.glEnd();
        // It is an error where no shape was open, which nobody should be told about.
        GL11.glGetError();
    }

    @Override
    public void close() {
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        if (this.depth == UNKNOWN) {
            GlStateManager.popMatrix();
        } else {
            for (int now = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH); now > this.depth; now--) {
                GlStateManager.popMatrix();
            }
        }
        // Everybody else turns their shader off again.
        GL20.glUseProgram(0);
        GL11.glPopAttrib();
        PackBridge.giveBack(this.program);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
    }
}
