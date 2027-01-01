package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.anim.Pose;
import dev.onmikron.renderEngine.effect.Surface;

import java.util.function.BiConsumer;

/**
 * Several things that move and look like one, on the screen or in the world. Say what it does right after asking for it:
 *
 * <pre>
 * screen.group(x, y, w, h, () -&gt; {
 *     screen.rect(...);
 *     screen.text(...);
 * }).animation(card).effect(light).opacity(0.8F);
 * </pre>
 *
 * Light, shadow and outline go around all of it, not around each. Can be within another one. What is in it is drawn when the next
 * thing is, as only then it is known what it does.
 */
public final class Group extends Drawn<Group> {
    /** Whether all of it can be drawn as if it were not in here. */
    boolean isAsItIs() {
        return isPlain();
    }

    /** For the engine. @param drawing is given where it is now and what it looks like, which is null without an effect */
    public void draw(BiConsumer<Pose, Surface> drawing) {
        Pose pose = pose();
        if (pose != null && !pose.isGone()) {
            drawing.accept(pose, surface());
        }
    }
}
