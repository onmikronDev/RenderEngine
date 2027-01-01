package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.screen.Screen;

/** The example of docs/SHADERS.md: a portal with a shader of its own. */
public final class PortalExample extends RenderEffect {
    private final double x;
    private final double y;
    private final double z;

    public PortalExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void draw3D(Scene scene) {
        scene.shader("example/portal.fsh", this.x, this.y + 0.02D, this.z, 1.5D).flat().set("uPower", 1.0F);
        scene.ring(this.x, this.y + 0.03D, this.z, 1.5D).outline(2.0F).glow(8.0F);
    }

    @Override
    public void draw2D(Screen screen) {
        Screen.Spot above = screen.at(this.x, this.y + 1.0D, this.z);
        if (above != null) {
            screen.centered("Portal", above.x(), above.y(), 10.0F, 0xFFFFFFFF);
        }
    }
}
