package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL30C;

/** Fog on the ground. In alpha what it leaves of all behind it. */
final class FogPass extends TracePass {
    private final Pass fog = new Pass("trace.glsl", "place.glsl", "fog.fsh");
    private Target picture;

    FogPass() {
        super("Fog");
    }

    @Override
    boolean isWanted(Shot shot) {
        return shot.fog != null;
    }

    @Override
    void resize(Shot shot) {
        this.picture = new Target(shot.skyWidth, shot.skyHeight, GL30C.GL_RGBA16F);
    }

    @Override
    void draw(Tracer on, Shot shot) {
        on.begin(this.fog, shot).texture("uNoise", on.noise).set("uSize", new int[]{this.picture.width, this.picture.height, 0}).all(shot.fog).draw(this.picture);
    }

    @Override
    int texture() {
        return this.picture.texture();
    }

    @Override
    void deleteTargets() {
        this.picture.delete();
    }

    @Override
    void delete() {
        this.fog.delete();
    }
}
