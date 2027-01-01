package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.raytracing.Rays;

/** The example of docs/RAYTRACING.md for raytracing of one's own: a lamp that casts shadows. */
public final class LampExample extends RenderEffect {
    private final double x;
    private final double y;
    private final double z;

    public LampExample(double x, double y, double z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void rays(Rays rays) {
        rays.custom("example/ray_lamp.fsh").at("uLamp", this.x, this.y, this.z).color("uLampColor", 0xFFFFA040).set("uLampReach", 14.0F);
    }
}
