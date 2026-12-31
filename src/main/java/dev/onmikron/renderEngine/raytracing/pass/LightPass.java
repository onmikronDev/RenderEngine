package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL30C;

/** Light from around, gathered with a few rays and what the last picture had, and then softened. */
final class LightPass extends TracePass {
    private static final int SOFTENED = 3;

    private final Pass gather = new Pass("trace.glsl", "random.glsl", "place.glsl", "light.fsh");
    private final Pass soften = new Pass("trace.glsl", "random.glsl", "place.glsl", "soften.fsh");
    /** As it was gathered, with the surfaces it is on: this one's and the last one's, in turns. */
    private final Target[] lights = new Target[2];
    private final Target[] soft = new Target[2];
    private int now;
    private boolean hadAny;

    LightPass() {
        super("Light");
    }

    @Override
    boolean isWanted(Shot shot) {
        return shot.light != null;
    }

    @Override
    void resize(Shot shot) {
        for (int i = 0; i < 2; i++) {
            this.lights[i] = new Target(shot.skyWidth, shot.skyHeight, GL30C.GL_RGBA16F, GL30C.GL_RGBA16F);
            this.soft[i] = new Target(shot.skyWidth, shot.skyHeight, GL30C.GL_RGBA16F);
        }
        this.hadAny = false;
    }

    @Override
    void draw(Tracer on, Shot shot) {
        this.now = 1 - this.now;
        Target made = this.lights[this.now];
        Target before = this.lights[1 - this.now];
        float[] moved = shot.movedSince(on.last);
        on.begin(this.gather, shot).texture("uLastLight", before.texture()).texture("uLastSurface", before.textures[1])
                .matrix("uLastView", on.last.view).set("uLastEye", on.last.eye).set("uMoved", moved)
                .set("uFirst", !this.hadAny || !on.isNear(shot, moved)).set("uFrame", on.frame).set("uSize", new int[]{made.width, made.height, 0})
                .all(shot.light).draw(made);
        for (int i = 0; i < SOFTENED; i++) {
            on.begin(this.soften, shot).texture("uGathered", i == 0 ? made.texture() : this.soft[i - 1 & 1].texture())
                    .texture("uSurface", made.textures[1]).set("uStep", 1 << i).set("uLast", i == SOFTENED - 1).all(shot.light).draw(this.soft[i & 1]);
        }
        this.hadAny = true;
    }

    @Override
    void skip() {
        this.hadAny = false;
    }

    @Override
    int texture() {
        return this.soft[SOFTENED - 1 & 1].texture();
    }

    @Override
    void deleteTargets() {
        for (int i = 0; i < 2; i++) {
            this.lights[i].delete();
            this.soft[i].delete();
        }
    }

    @Override
    void delete() {
        this.gather.delete();
        this.soften.delete();
    }
}
