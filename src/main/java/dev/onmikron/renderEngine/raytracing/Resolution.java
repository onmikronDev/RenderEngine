package dev.onmikron.renderEngine.raytracing;

/** Finds the largest share of the pixels to trace with which there are as many pictures a second as the user wants. */
final class Resolution {
    /** Of the width and the height. Few of them, as each change makes all pictures anew. */
    private static final float[] STEPS = {1.0F, 0.85F, 0.72F, 0.6F, 0.5F};
    private static final float SECONDS = 1.0F;
    /** Until more is tried where the frames are limited, and nobody can tell how much time is left. */
    private static final float SECONDS_TO_TRY = 5.0F;
    private static final float LONGEST_WAIT = 120.0F;

    private int step;
    private long last;
    private float sum;
    private int frames;
    /** How long it has gone well. */
    private float good;
    /** How long not to try more, which doubles each time that was too much. */
    private float wait = 10.0F;
    private float waiting;
    private boolean tried;

    /** Once a frame. */
    float update(boolean wanted, float target) {
        long now = System.nanoTime();
        float seconds = (now - this.last) / 1.0E9F;
        this.last = now;
        if (!wanted) {
            this.step = 0;
            this.wait = 10.0F;
            this.waiting = 0.0F;
            clear();
            return 1.0F;
        }
        if (seconds > 0.3F) {
            // Loading or a menu, which says nothing.
            clear();
            return STEPS[this.step];
        }
        this.sum += seconds;
        this.frames++;
        this.waiting = Math.max(0.0F, this.waiting - seconds);
        if (this.sum >= SECONDS) {
            decide(this.sum / this.frames * target);
            this.sum = 0.0F;
            this.frames = 0;
        }
        return STEPS[this.step];
    }

    /** @param time of a frame, 1 for just as long as it may take */
    private void decide(float time) {
        if (time > 1.06F) {
            if (this.tried) {
                this.wait = Math.min(LONGEST_WAIT, this.wait * 2.0F);
                this.tried = false;
            }
            this.good = 0.0F;
            if (this.step < STEPS.length - 1) {
                this.waiting = this.wait;
                this.step = Math.min(STEPS.length - 1, this.step + (time > 1.5F ? 2 : 1));
            }
            return;
        }
        this.good += SECONDS;
        if (this.tried && this.good > 20.0F) {
            this.tried = false;
            this.wait = 10.0F;
        }
        // As much more time as there would be more pixels.
        float more = this.step == 0 ? 1.0F : STEPS[this.step - 1] / STEPS[this.step];
        boolean hasRoom = time * more * more < 0.97F;
        boolean mayBeLimited = time > 0.94F && this.good >= SECONDS_TO_TRY;
        if (this.step > 0 && this.waiting <= 0.0F && (hasRoom || mayBeLimited)) {
            this.step--;
            this.good = 0.0F;
            this.tried = true;
        }
    }

    private void clear() {
        this.sum = 0.0F;
        this.frames = 0;
        this.good = 0.0F;
    }

    /** Of the width. */
    float share() {
        return STEPS[this.step];
    }
}
