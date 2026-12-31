package dev.onmikron.renderEngine.anim;

public final class Anim {
    private Anim() {
    }

    public static float smooth(float current, float target, float speed, float dt) {
        if (dt <= 0.0F || speed <= 0.0F) {
            return current;
        }
        float factor = (float) (1.0D - Math.exp(-speed * dt));
        float next = current + (target - current) * factor;
        if (Math.abs(target - next) < 1.0E-4F) {
            return target;
        }
        return next;
    }
}
