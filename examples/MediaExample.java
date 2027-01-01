package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.Effects;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.screen.Screen;

/** The example of docs/MEDIA.md: one picture, GIF or video on a panel that can be moved, and as a screen in the world. */
public final class MediaExample extends RenderEffect {
    private final Effects light = Effects.of().glow(0xFF40C0FF, 16.0F);
    private final Media media;
    private final double x;
    private final double y;
    private final double z;

    /** @param media such as {@code Media.of("https://example.com/cat.gif")} @param x where the screen stands, also y and z */
    public MediaExample(Media media, double x, double y, double z) {
        this.media = media;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw2D(Screen screen) {
        screen.panel(120.0F, 175.0F, panel -> {
            panel.picture(this.media, 96.0F, 54.0F);
            panel.text(this.media.error() != null ? "error" : this.media.isReady() ? "playing" : "loading");
        }).movable("example.media");
    }

    @Override
    public void draw3D(Scene scene) {
        scene.picture(this.media, this.x, this.y + 1.5D, this.z, 2.0D).facing(WorldPlane.fromRotation(0.0F, 0.0F)).effect(this.light);
    }
}
