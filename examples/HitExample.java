package dev.onmikron.example;

import dev.onmikron.renderEngine.anim.Animations;
import dev.onmikron.renderEngine.anim.Easing;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.scene.Scene;
import net.minecraft.util.Vec3;

/** The example of docs/ANIMATIONS.md: a ring at every place that {@link #at} is told, which comes and goes by itself. */
public final class HitExample extends RenderEffect {
    private final Animations hit = Animations.of(0.2F).fade().grow(0.3F).ease(Easing.OUT_BACK).out(0.4F).fade().slide(0.0F, 0.6F);

    public void at(Vec3 place) {
        this.hit.play(place);
    }

    @Override
    public void draw3D(Scene scene) {
        scene.animated(this.hit, at -> {
            scene.ring(at.x, at.y, at.z, 0.8D).fill().outline(3.0F).glow(10.0F);
            scene.text("hit", at.x, at.y + 0.5D, at.z, 0.3D);
        });
    }
}
