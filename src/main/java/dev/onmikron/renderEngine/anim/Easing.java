package dev.onmikron.renderEngine.anim;

import dev.onmikron.renderEngine.util.Numbers;

public enum Easing {
    /** Far beyond the goal and back, for what jumps out at the player. */
    POP {
        @Override
        public float apply(float t) {
            return beyond(t, 2.4F);
        }
    },
    /** Still farther. */
    POP_FAR {
        @Override
        public float apply(float t) {
            return beyond(t, 3.2F);
        }
    },
    LINEAR {
        @Override
        public float apply(float t) {
            return clamp01(t);
        }
    },
    /** Most of the way at first and slower and slower, as {@link Smooth} does it. */
    SMOOTH {
        @Override
        public float apply(float t) {
            return clamp01((float) ((1.0D - Math.exp(-SMOOTH_LENGTH * clamp01(t))) / (1.0D - Math.exp(-SMOOTH_LENGTH))));
        }
    },
    OUT_QUAD {
        @Override
        public float apply(float t) {
            float inv = 1.0F - clamp01(t);
            return 1.0F - inv * inv;
        }
    },
    IN_CUBIC {
        @Override
        public float apply(float t) {
            float x = clamp01(t);
            return x * x * x;
        }
    },
    OUT_CUBIC {
        @Override
        public float apply(float t) {
            float x = clamp01(t);
            float inv = 1.0F - x;
            return 1.0F - inv * inv * inv;
        }
    },
    OUT_BACK {
        @Override
        public float apply(float t) {
            float x = clamp01(t);
            float c1 = 1.70158F;
            float c3 = c1 + 1.0F;
            float inv = x - 1.0F;
            return 1.0F + c3 * inv * inv * inv + c1 * inv * inv;
        }
    },
    /** Swings around the goal a few times, like something on a spring. */
    SPRING {
        @Override
        public float apply(float t) {
            float x = clamp01(t);
            return (float) (1.0D - Math.exp(-5.0D * x) * Math.cos(x * Math.PI * 4.0D) * (1.0D - x));
        }
    };

    /** What is left after so many of its time constants cannot be seen. */
    static final float SMOOTH_LENGTH = 7.0F;

    public abstract float apply(float t);

    private static float beyond(float t, float times) {
        float eased = OUT_BACK.apply(t);
        return eased + Math.max(0.0F, eased - 1.0F) * times;
    }

    private static float clamp01(float t) {
        return Numbers.clamp(t, 0.0F, 1.0F);
    }
}
