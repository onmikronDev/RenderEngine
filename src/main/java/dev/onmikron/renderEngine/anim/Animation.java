package dev.onmikron.renderEngine.anim;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * How something comes and goes. What is drawn stays as if it did not move, {@code screen.animated} does the rest:
 *
 * <pre>
 * private final Animation card = Animation.of(0.25F).fade().slide(0.0F, 8.0F);
 *
 * screen.animated(this.card, target, x, y, w, h, t -> screen.text(t.name(), x + 6.0F, y + 5.0F));
 * </pre>
 *
 * It keeps its own time, as fast as the {@link RenderStyle} says, and goes on from where it is when it has to turn around. Every
 * thing that comes and goes by itself needs one of its own. Client thread only.
 */
public final class Animation {
    /** How something looks at one moment. @param opacity from 0 to 1. @param size 1 as designed. @param unfolded the part of its height that shows */
    public static final class Look {
        private final float opacity;
        private final float x;
        private final float y;
        private final float z;
        private final float size;
        private final float unfolded;

        public Look(float opacity, float x, float y, float z, float size, float unfolded) {
            this.opacity = opacity;
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.unfolded = unfolded;
        }

        public float opacity() {
            return this.opacity;
        }

        public float x() {
            return this.x;
        }

        public float y() {
            return this.y;
        }

        public float z() {
            return this.z;
        }

        public float size() {
            return this.size;
        }

        public float unfolded() {
            return this.unfolded;
        }

        static final Look REST = new Look(1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F);

        /** That much of the way to the other one, also a little further. */
        Look to(Look other, float part) {
            return new Look(Numbers.clamp(mix(this.opacity, other.opacity, part), 0.0F, 1.0F), mix(this.x, other.x, part), mix(this.y, other.y, part),
                    mix(this.z, other.z, part), Math.max(0.0F, mix(this.size, other.size, part)), Numbers.clamp(mix(this.unfolded, other.unfolded, part), 0.0F, 1.0F));
        }
    }

    /** One way, in or out. */
    private static final class Way {
        final float seconds;
        Look hidden = Look.REST;
        Easing easing = Easing.OUT_CUBIC;
        /** Quick at first on the way out too, instead of backwards, and as long wherever it begins. */
        boolean forward;
        /** Seconds before it sets off. */
        float delay;

        Way(float seconds) {
            this.seconds = seconds;
        }
    }

    /** One of several. @param place which row it is in, also in between two */
    public static final class Shown<T> {
        private final T what;
        private final Look look;
        private final float value;
        private final float place;

        public Shown(T what, Look look, float value, float place) {
            this.what = what;
            this.look = look;
            this.value = value;
            this.place = place;
        }

        public T what() {
            return this.what;
        }

        public Look look() {
            return this.look;
        }

        public float value() {
            return this.value;
        }

        public float place() {
            return this.place;
        }
    }

    private static final class Played {
        private final Object what;
        private final Animation animation;
        private final long begun;

        private Played(Object what, Animation animation, long begun) {
            this.what = what;
            this.animation = animation;
            this.begun = begun;
        }
    }

    /** @param nth of those that are equal */
    private static final class Key {
        private final Object what;
        private final int nth;

        private Key(Object what, int nth) {
            this.what = what;
            this.nth = nth;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Key)) {
                return false;
            }
            Key that = (Key) other;
            return Objects.equals(this.what, that.what) && this.nth == that.nth;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.what, this.nth);
        }
    }

    private static final class Row {
        final Animation animation;
        final Smooth place = new Smooth(GLIDE);
        Object what;
        int index;
        boolean there;

        Row(Animation animation) {
            this.animation = animation;
        }
    }

    /** How fast rows go to their new place. */
    private static final float GLIDE = 14.0F;
    /** More at once are too many to see. */
    private static final int MOST_PLAYED = 64;

    private final Way in;
    private Way out;
    /** The one that is being described. */
    private Way described;

    private boolean shown;
    /** Where it was when it last turned around. */
    private Look from = Look.REST;
    private float fromValue;
    private long since;
    /** How long the way from there takes; 0 if it has arrived. */
    private float seconds;
    /** What was shown last, for the way out. */
    private Object last;

    private float hold;
    private final List<Played> played = new ArrayList<>(0);
    private final Map<Key, Row> rows = new LinkedHashMap<>(0);

    private Animation(Way in, Way out) {
        this.in = in;
        this.out = out;
        this.described = out;
    }

    /** That long for the way in, and as long for the way out unless {@link #out} says otherwise. */
    public static Animation of(float seconds) {
        Way both = new Way(seconds);
        return new Animation(both, both);
    }

    /** Quick at first and then slower and slower, both ways, as most of the HUD. @param speed as that of a {@link Smooth} */
    public static Animation smooth(float speed) {
        Animation animation = of(Easing.SMOOTH_LENGTH / speed);
        return animation.ease(Easing.SMOOTH).forward();
    }

    // ---------------------------------------------------------------- how it comes and goes

    /** See-through at first. */
    public Animation fade() {
        Look was = this.described.hidden;
        return hidden(new Look(0.0F, was.x, was.y, was.z, was.size, was.unfolded));
    }

    /** Begins that far from its place: to the right and down on the screen, east and up in the world, in blocks there. */
    public Animation slide(float x, float y) {
        return slide(x, y, 0.0F);
    }

    /** The same in the world, also to the south. */
    public Animation slide(float x, float y, float z) {
        Look was = this.described.hidden;
        return hidden(new Look(was.opacity, x, y, z, was.size, was.unfolded));
    }

    /** Grows out of its middle. */
    public Animation grow() {
        return grow(0.0F);
    }

    /** The same from that size on, 1 as designed. */
    public Animation grow(float from) {
        Look was = this.described.hidden;
        return hidden(new Look(was.opacity, was.x, was.y, was.z, from, was.unfolded));
    }

    /** Opens from its top edge. Only on the screen. */
    public Animation unfold() {
        Look was = this.described.hidden;
        return hidden(new Look(was.opacity, was.x, was.y, was.z, was.size, 0.0F));
    }

    private Animation hidden(Look look) {
        this.described.hidden = look;
        return this;
    }

    /** How the way is spread over the time; for the way out it runs backwards. */
    public Animation ease(Easing easing) {
        this.described.easing = easing;
        this.described.forward = false;
        return this;
    }

    /** Begins the way out like the way in instead of running it backwards, and takes the whole time wherever it turns around. */
    public Animation forward() {
        this.described.forward = true;
        return this;
    }

    /** Waits that long before it sets off, for parts that follow one another. */
    public Animation after(float seconds) {
        this.described.delay = seconds;
        return this;
    }

    /** What is said after this is only about the way out, which otherwise is the way in backwards. */
    public Animation out(float seconds) {
        this.out = new Way(seconds);
        this.described = this.out;
        return this;
    }

    /** How long what was {@link #play}ed stays there in between; otherwise it goes as soon as it has come. */
    public Animation hold(float seconds) {
        this.hold = seconds;
        return this;
    }

    // ---------------------------------------------------------------- several at once

    /**
     * Shows that once, such as the place of a hit: it comes and goes by itself. Can be called again before the last one is
     * gone. {@code scene.animated} and {@code screen.animated} without anything to show draw all of them.
     */
    public void play(Object what) {
        played();
        if (this.played.size() >= MOST_PLAYED) {
            this.played.remove(0);
        }
        Animation one = new Animation(this.in, this.out);
        one.show(true);
        this.played.add(new Played(what, one, one.since));
    }

    /** Those that are not gone, the oldest first. For the engine. */
    @SuppressWarnings("unchecked")
    public <T> List<Shown<T>> played() {
        if (this.played.isEmpty()) {
            return ImmutableList.of();
        }
        long until = Math.round((this.in.delay + this.in.seconds + this.hold) * 1.0E9D);
        List<Shown<T>> shown = new ArrayList<>(this.played.size());
        for (Iterator<Played> all = this.played.iterator(); all.hasNext(); ) {
            Played one = all.next();
            if (one.animation.shown && RenderStyle.nanos() - one.begun >= until) {
                one.animation.show(false);
                // Also if nobody has looked for a while.
                one.animation.since = one.begun + until;
            }
            if (one.animation.isVisible()) {
                shown.add(new Shown<>((T) one.what, one.animation.look(), one.animation.value(), 0.0F));
            } else {
                all.remove();
            }
        }
        return shown;
    }

    /** What is there now and what still goes, which comes first as it is below the others. For the engine. */
    @SuppressWarnings("unchecked")
    public <T> List<Shown<T>> rows(List<T> now) {
        this.rows.values().forEach(row -> row.there = false);
        Map<T, Integer> equal = new HashMap<>();
        for (int i = 0; i < now.size(); i++) {
            T what = now.get(i);
            Row row = this.rows.computeIfAbsent(new Key(what, equal.merge(what, 1, Integer::sum)), key -> new Row(new Animation(this.in, this.out)));
            row.what = what;
            row.index = i;
            row.there = true;
        }
        List<Shown<T>> going = new ArrayList<>();
        List<Shown<T>> there = new ArrayList<>(now.size());
        for (Iterator<Row> all = this.rows.values().iterator(); all.hasNext(); ) {
            Row row = all.next();
            row.animation.show(row.there);
            if (row.animation.isVisible()) {
                (row.there ? there : going).add(new Shown<>((T) row.what, row.animation.look(), row.animation.value(), row.place.to(row.index)));
            } else {
                all.remove();
            }
        }
        going.addAll(there);
        return going;
    }

    // ---------------------------------------------------------------- where it is

    /** Whether it should be there from now on. {@code screen.animated} does this itself. */
    public void show(boolean show) {
        if (this.shown == show) {
            return;
        }
        float value = Numbers.clamp(value(), 0.0F, 1.0F);
        this.from = isVisible() ? look() : this.in.hidden;
        this.fromValue = value;
        this.since = RenderStyle.nanos();
        this.shown = show;
        // Half of the way takes half of the time.
        Way way = show ? this.in : this.out;
        float left = show ? 1.0F - value : value;
        this.seconds = way.forward && left > 0.0F ? way.seconds : way.seconds * left;
    }

    /** Jumps to where it is going. */
    public void finish() {
        this.seconds = 0.0F;
    }

    /** Whether it is there or on its way in. */
    public boolean isShown() {
        return this.shown;
    }

    /** Gone at once. */
    public void vanish() {
        show(false);
        finish();
    }

    /** Whether anything of it is to be seen, also on its way out. */
    public boolean isVisible() {
        return this.shown || passed(0.0F) < 1.0F;
    }

    /** From 0, gone, to 1, all there; some {@link Easing}s go a little further in between. */
    public float value() {
        return value(0.0F);
    }

    /** The same for a part that follows that many seconds later, such as the rows of a list that opens. */
    public float value(float later) {
        return mix(this.fromValue, this.shown ? 1.0F : 0.0F, part(this.shown ? this.in : this.out, this.shown, passed(later)));
    }

    /** What is {@code gone} while it is gone and {@code there} once it is there. */
    public float mix(float gone, float there) {
        return mix(gone, there, value());
    }

    /** Only while it {@link #isVisible}. */
    public Look look() {
        return this.from.to(this.shown ? Look.REST : this.out.hidden, part(this.shown ? this.in : this.out, this.shown, passed(0.0F)));
    }

    /** What one that was {@link #play}ed looks like that many seconds after it began, for what keeps its own time. Null once it is gone. */
    public Look at(float age) {
        float in = age - this.in.delay;
        if (in < this.in.seconds) {
            return this.in.hidden.to(Look.REST, part(this.in, true, Math.max(0.0F, in / this.in.seconds)));
        }
        float out = in - this.in.seconds - this.hold - this.out.delay;
        if (out >= this.out.seconds) {
            return null;
        }
        return Look.REST.to(this.out.hidden, part(this.out, false, Math.max(0.0F, out / this.out.seconds)));
    }

    /** What to draw: that, or on the way out what it was last. Null once it is gone. */
    @SuppressWarnings("unchecked")
    public <T> T show(T what) {
        show(what != null);
        if (what != null) {
            this.last = what;
        } else if (!isVisible()) {
            this.last = null;
        }
        return (T) this.last;
    }

    /** How much of the time since it turned around has passed, from 0 to 1. */
    private float passed(float later) {
        if (this.seconds <= 0.0F) {
            return 1.0F;
        }
        float delay = (this.shown ? this.in : this.out).delay + later;
        return Numbers.clamp(((RenderStyle.nanos() - this.since) / 1.0E9F - delay) / this.seconds, 0.0F, 1.0F);
    }

    /** How much of the way it has gone. */
    private static float part(Way way, boolean in, float passed) {
        return in || way.forward ? way.easing.apply(passed) : 1.0F - way.easing.apply(1.0F - passed);
    }

    private static float mix(float from, float to, float part) {
        return from + (to - from) * part;
    }
}
