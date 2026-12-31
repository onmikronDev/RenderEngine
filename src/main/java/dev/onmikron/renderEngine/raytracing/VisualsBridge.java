package dev.onmikron.renderEngine.raytracing;

import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.light.Lamp;

import java.util.List;

/**
 * What the engine tells the new graphics, which do raytracing and reflections. They are a renderer of their own, partly
 * on another graphics card, so nothing of OpenGL goes through here. Effects do not know them: they ask the {@link dev.onmikron.renderEngine.scene.Scene Scene}.
 */
public interface VisualsBridge {
    /** While there are none. */
    VisualsBridge NONE = new VisualsBridge() {
        @Override
        public void beforeEffects(Frame frame, Rays rays) {
        }

        @Override
        public void afterEffects(Frame frame, List<Lamp> lamps) {
        }
    };

    /**
     * When only the world is drawn, while its matrices are set. Not with a shader pack.
     *
     * @param rays raytracing that effects bring themselves
     */
    void beforeEffects(Frame frame, Rays rays);

    /**
     * When everything is drawn in the world but the light around effects, while its matrices are set. Not for reflections.
     *
     * @param lamps all that effects asked for in this picture, in place of those of the last one
     */
    void afterEffects(Frame frame, List<Lamp> lamps);
}
