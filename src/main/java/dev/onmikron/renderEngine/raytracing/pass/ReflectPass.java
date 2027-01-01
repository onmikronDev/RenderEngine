package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL30C;

/** What water, glass, wet ground, lava and polished blocks show. */
final class ReflectPass extends TracePass {
    private final Pass reflect = new Pass("trace.glsl", "lava.glsl", "random.glsl", "place.glsl", "puddle.glsl", "skin.glsl", "seen.glsl", "reflect.fsh");
    private Target reflections;

    ReflectPass() {
        super("Reflections");
    }

    @Override
    boolean isWanted(Shot shot) {
        return shot.reflections != null;
    }

    @Override
    void resize(Shot shot) {
        this.reflections = new Target(shot.width, shot.height, GL30C.GL_RGBA16F);
    }

    @Override
    void draw(Tracer on, Shot shot) {
        on.beginSeeing(this.reflect, shot).all(shot.reflections).draw(this.reflections);
    }

    @Override
    int texture() {
        return this.reflections.texture();
    }

    @Override
    void deleteTargets() {
        this.reflections.delete();
    }

    @Override
    void delete() {
        this.reflect.delete();
    }
}
