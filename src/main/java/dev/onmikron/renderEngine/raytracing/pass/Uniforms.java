package dev.onmikron.renderEngine.raytracing.pass;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/** Values for a {@link Pass} that another thread may draw later. Arrays belong to it once they are in. */
public final class Uniforms {
    private final Map<String, Object> values = new HashMap<>();

    /** @param value a number, a flag, two or three floats, three ints, or floats for vectors of four */
    public Uniforms set(String name, Object value) {
        this.values.put(name, value);
        return this;
    }

    public void each(BiConsumer<String, Object> action) {
        this.values.forEach(action);
    }
}
