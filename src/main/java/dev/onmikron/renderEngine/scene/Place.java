package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.gl.GlArrays;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Where drawing goes, for those who draw on a {@link dev.onmikron.renderEngine.picture.Picture Picture} in between and have to go back.
 *
 * @param view    the part of it: left, bottom, width, height
 * @param clipped whether what is below the water is cut off, as in a reflection
 * @param within  whether only a part of the screen is drawn on, as in the menu
 */
public final class Place {
    private final int framebuffer;
    private final int[] view;
    private final boolean clipped;
    private final boolean within;

    public Place(int framebuffer, int[] view, boolean clipped, boolean within) {
        this.framebuffer = framebuffer;
        this.view = view;
        this.clipped = clipped;
        this.within = within;
    }

    public int framebuffer() {
        return this.framebuffer;
    }

    public int[] view() {
        return this.view;
    }

    public boolean clipped() {
        return this.clipped;
    }

    public boolean within() {
        return this.within;
    }

    /** Asks OpenGL, which waits for the graphics card's driver; {@link dev.onmikron.renderEngine.RenderEngine#getPlace RenderEngine#getPlace} mostly knows it. */
    public static Place ask() {
        int[] view = new int[4];
        GlArrays.getInts(GL11.GL_VIEWPORT, view);
        return new Place(GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING), view, GL11.glIsEnabled(GL11.GL_CLIP_PLANE0), GL11.glIsEnabled(GL11.GL_SCISSOR_TEST));
    }
}
