package dev.onmikron.renderEngine.raytracing;

import net.minecraft.util.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

/**
 * Raytracing of your own, from {@link dev.onmikron.renderEngine.effect.RenderEffect#rays RenderEffect#rays}:
 *
 * <pre>rays.custom("example/ray_lamp.fsh").at("uLamp", x, y, z).color("uLampColor", 0xFFFFC080).set("uLampReach", 12.0F);</pre>
 *
 * The file is in assets/renderengine/shaders and has one function, which is called for each pixel:
 *
 * <pre>vec4 ray(vec3 hit, vec3 n, vec3 way, float dist)</pre>
 *
 * What it can use is in docs/RAYTRACING.md. It runs where the user's raytracing does, also on a second graphics card, and shows
 * nothing while that is off. An error in it is in the log and turns off that shader alone.
 */
public final class Rays {
    private final List<Custom> customs = new ArrayList<>();

    public Rays() {
    }

    /** They are drawn in the order they are asked for. Each costs time for every pixel, see .costs. */
    public Custom custom(String shader) {
        Custom custom = new Custom(shader);
        this.customs.add(custom);
        return custom;
    }

    /** For the raytracing itself. */
    public List<Custom> all() {
        return this.customs;
    }

    /** Forgets those after the first so many, as something went wrong. */
    public void keep(int count) {
        this.customs.subList(count, this.customs.size()).clear();
    }

    /** One shader and its values. */
    public static final class Custom {
        private final String shader;
        private final Map<String, Object> values = new TreeMap<>();

        private Custom(String shader) {
            this.shader = shader;
        }

        public Custom set(String name, float value) {
            return put(name, value);
        }

        public Custom set(String name, boolean value) {
            return put(name, value);
        }

        public Custom set(String name, float x, float y) {
            return put(name, new float[]{x, y});
        }

        public Custom set(String name, float x, float y, float z) {
            return put(name, new float[]{x, y, z});
        }

        /** A place in the world, a vec3 that can be compared with {@code hit}. */
        public Custom at(String name, double x, double y, double z) {
            return put(name, new Vec3(x, y, z));
        }

        /** A vec4, as light is counted there: twice the number is twice as bright. */
        public Custom color(String name, int argb) {
            float[] color = new float[4];
            for (int i = 0; i < 3; i++) {
                color[i] = (float) Math.pow((argb >> 16 - i * 8 & 255) / 255.0D, 2.2D);
            }
            color[3] = (argb >>> 24) / 255.0F;
            return put(name, color);
        }

        private Custom put(String name, Object value) {
            this.values.put(name, value);
            return this;
        }

        public String shader() {
            return this.shader;
        }

        /** Numbers, flags and arrays of floats; places are a {@link Vec3}. */
        public void each(BiConsumer<String, Object> action) {
            this.values.forEach(action);
        }
    }
}
