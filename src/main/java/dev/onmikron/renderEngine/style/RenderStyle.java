package dev.onmikron.renderEngine.style;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.setting.NumberSetting;
import dev.onmikron.renderEngine.setting.Setting;

import java.util.List;

/**
 * How everything the client draws looks: menus, HUD and effects. What does not say otherwise follows it by itself, such as
 * a shape without a color. The colors are those of the {@link dev.onmikron.renderEngine.Host Host}.
 */
public final class RenderStyle {
    /** In percent; how bright what glows is. */
    public static final NumberSetting GLOW = new NumberSetting("glow", 100.0D, 0.0D, 200.0D, 5.0D);
    /** In percent; how wide the blur behind windows is. */
    public static final NumberSetting BLUR = new NumberSetting("blur", 100.0D, 25.0D, 200.0D, 5.0D);
    /** In percent; how fast menus, HUD and effects move. */
    public static final NumberSetting SPEED = new NumberSetting("animationSpeed", 100.0D, 25.0D, 300.0D, 5.0D);

    public static final List<Setting<?>> SETTINGS = ImmutableList.of(GLOW, BLUR, SPEED);

    private static long real = System.nanoTime();
    private static long shown = real;
    private static final long START = real;

    private RenderStyle() {
    }

    /** The color of the client, which may move. */
    public static int color() {
        return RenderEngine.host().accent();
    }

    /**
     * For a visual without a color setting that has one of its own: that one, or its relative of the client's color while the user
     * wants all modules in it. Color settings do this by themselves.
     *
     * @param visual a name of its own, such as "Module/Visual"
     */
    public static int color(String visual, int otherwise) {
        return RenderEngine.host().colorsEffects() ? otherwise & 0xFF000000 | RenderEngine.host().accent() & 0xFFFFFF : otherwise;
    }

    /** What {@link #color} runs to in a gradient. */
    public static int second() {
        return RenderEngine.host().second();
    }

    /** 1 as designed. */
    public static float glow() {
        return GLOW.getFloat() / 100.0F;
    }

    /** What is left of the light of glowing things: {@link #glow} and what the {@link dev.onmikron.renderEngine.Host Host} makes of it. */
    public static float light() {
        return RenderEngine.host().glow() * glow();
    }

    /** 1 as designed. */
    public static float blur() {
        return BLUR.getFloat() / 100.0F;
    }

    /**
     * Use it like {@link System#nanoTime} for everything that moves on the screen: it runs as fast as the user wants animations
     * to. Not for what the server or the game decides. Client thread only.
     */
    public static long nanos() {
        long now = System.nanoTime();
        shown += Math.round((now - real) * (SPEED.getDouble() / 100.0D));
        real = now;
        return shown;
    }

    /** The same in seconds since the client started, for what moves all the time, such as colors and shaders. */
    public static float seconds() {
        return (nanos() - START) / 1.0E9F;
    }
}
