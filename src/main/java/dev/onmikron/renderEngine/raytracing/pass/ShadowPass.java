package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL30C;

/** Shadows of the sun and the moon. */
final class ShadowPass extends TracePass {
    private final Pass shadow = new Pass("trace.glsl", "random.glsl", "place.glsl", "shadow.fsh");
    private final Pass shade = new Pass("trace.glsl", "random.glsl", "place.glsl", "shade.fsh");
    private final Target[] shadows = new Target[2];

    ShadowPass() {
        super("Shadows");
    }

    @Override
    boolean isWanted(Shot shot) {
        return shot.shadows != null;
    }

    @Override
    void resize(Shot shot) {
        for (int i = 0; i < 2; i++) {
            this.shadows[i] = new Target(shot.width, shot.height, GL30C.GL_RGBA16F);
        }
    }

    @Override
    void draw(Tracer on, Shot shot) {
        // One ray for all, and then more of them where a shadow ends.
        on.begin(this.shadow, shot).texture("uFound", 0).set("uHasFound", false).all(shot.shadows).draw(this.shadows[1]);
        on.begin(this.shadow, shot).texture("uFound", this.shadows[1].texture()).set("uHasFound", true).all(shot.shadows).draw(this.shadows[0]);
        for (int i = 0; i < 2; i++) {
            on.begin(this.shade, shot).texture("uShadow", this.shadows[i].texture()).set("uStep", i + 1).set("uLast", i == 1)
                    .all(shot.shadows).draw(this.shadows[1 - i]);
        }
    }

    @Override
    int texture() {
        return this.shadows[0].texture();
    }

    @Override
    void deleteTargets() {
        this.shadows[0].delete();
        this.shadows[1].delete();
    }

    @Override
    void delete() {
        this.shadow.delete();
        this.shade.delete();
    }
}
