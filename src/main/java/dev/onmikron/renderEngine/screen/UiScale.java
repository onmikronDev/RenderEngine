package dev.onmikron.renderEngine.screen;

import dev.onmikron.renderEngine.RenderEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.util.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/** Size of the client's own interface relative to Minecraft's GUI scale. */
public final class UiScale {
    private static boolean active;

    private UiScale() {
    }

    public static float get() {
        return RenderEngine.host().uiScale();
    }

    /** Everything drawn until {@link #end()} is in interface units, scissors included. */
    public static void begin() {
        GlStateManager.pushMatrix();
        GlStateManager.scale(get(), get(), 1.0F);
        active = true;
    }

    public static void end() {
        active = false;
        GlStateManager.popMatrix();
    }

    /** After an error, when its matrix is gone already. */
    public static void leave() {
        active = false;
    }

    /** What is drawn in there is in the units of the game, but moves along with what is around it, unlike between {@link #end} and {@link #begin}. */
    public static void without(Runnable drawing) {
        GlStateManager.pushMatrix();
        GlStateManager.scale(1.0F / get(), 1.0F / get(), 1.0F);
        active = false;
        try {
            drawing.run();
        } finally {
            active = true;
            GlStateManager.popMatrix();
        }
    }

    /** Whether drawing is in interface units now. */
    public static boolean isActive() {
        return active;
    }

    /** The scale in effect right now: 1 outside {@link #begin()} and {@link #end()}. */
    public static float current() {
        return active ? get() : 1.0F;
    }

    /** Screen width in interface units. */
    public static int width() {
        return (int) Math.ceil(new ScaledResolution(Minecraft.getMinecraft()).getScaledWidth() / get());
    }

    /** Screen height in interface units. */
    public static int height() {
        return (int) Math.ceil(new ScaledResolution(Minecraft.getMinecraft()).getScaledHeight() / get());
    }

    /** Real pixels in an interface unit. */
    public static float pixels() {
        return new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor() * get();
    }

    /**
     * The nearest whole pixel. Everything drawn is rounded to pixels by itself, so what belongs together has to start on
     * one, or its parts move against each other by a pixel depending on where it is.
     */
    public static float snap(float position) {
        float pixels = pixels();
        return Math.round(position * pixels) / pixels;
    }

    /** Turns a mouse position in Minecraft's GUI units into interface units. */
    public static int mouse(int position) {
        return (int) (position / get());
    }
}
