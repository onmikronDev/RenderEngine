package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL30C;

/** Clouds and northern lights, which take over most of the last picture. */
final class CloudPass extends TracePass {
    private final Pass clouds = new Pass("clouds.fsh");
    /** This one's and the last one's, in turns. */
    private final Target[] skies = new Target[2];
    private int now;
    private boolean hadAny;

    CloudPass() {
        super("Clouds");
    }

    @Override
    boolean isWanted(Shot shot) {
        return shot.clouds != null;
    }

    @Override
    void resize(Shot shot) {
        for (int i = 0; i < 2; i++) {
            this.skies[i] = new Target(shot.skyWidth, shot.skyHeight, GL30C.GL_RGBA16F);
        }
        this.hadAny = false;
    }

    @Override
    void draw(Tracer on, Shot shot) {
        this.now = 1 - this.now;
        float[] moved = shot.movedSince(on.last);
        this.clouds.begin().texture("uNoise", on.noise).texture("uDepth", on.depth).texture("uLast", this.skies[1 - this.now].texture())
                .matrix("uToWorld", shot.toWorld).matrix("uLastView", on.last.view).set("uMoved", moved).set("uEye", shot.eye)
                .set("uFrame", on.frame).set("uFirst", !this.hadAny || !on.isNear(shot, moved)).all(shot.clouds).draw(this.skies[this.now]);
        this.hadAny = true;
    }

    @Override
    void skip() {
        this.hadAny = false;
    }

    @Override
    int texture() {
        return this.skies[this.now].texture();
    }

    @Override
    void deleteTargets() {
        this.skies[0].delete();
        this.skies[1].delete();
    }

    @Override
    void delete() {
        this.clouds.delete();
    }
}
