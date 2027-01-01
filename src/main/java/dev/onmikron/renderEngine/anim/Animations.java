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
 * private final Animations card = Animations.of(0.25F).fade().slide(0.0F, 8.0F);
 *
 * screen.animated(this.card, target, x, y, w, h, t -> screen.text(t.name(), x + 6.0F, y + 5.0F));
 * </pre>
 *
 * It keeps its own time, as fast as the {@link RenderStyle} says, and goes on from where it is when it has to turn around. Every
 * thing that comes and goes by itself needs one of its own. Client thread only.
 */
public class Animations {
    /** How something looks while it is gone. @param opacity from 0 to 1. @param size 1 as designed. @param unfolded the part of its height that shows */
    private static final class Look {
        private final float opacity;
        private final float x;
        private final float y;
        private final float z;
        private final float size;
        private final float unfolded;

        private Look(float opacity, float x, float y, float z, float size, float unfolded) {
            this.opacity = opacity;
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.unfolded = unfolded;
        }

        float opacity() {
            return this.opacity;
        }

        float x() {
            return this.x;
        }

        float y() {
            return this.y;
        }

        float z() {
            return this.z;
        }

        float size() {
            return this.size;
        }

        float unfolded() {
            return this.unfolded;
        }

        static final Look REST = new Look(1.0F, 0.0F, 0.0F, 0.0F, 1.0F, 1.0F);

        /** That much of the way to the other one, also a little further. */
        Pose to(Look other, float part) {
            return new Pose(Numbers.clamp(mix(this.opacity, other.opacity, part), 0.0F, 1.0F), mix(this.x, other.x, part), mix(this.y, other.y, part),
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

        Way copy() {
            Way copy = new Way(this.seconds);
            copy.hidden = this.hidden;
            copy.easing = this.easing;
            copy.forward = this.forward;
            copy.delay = this.delay;
            return copy;
        }
    }

    /** What something does while it is there. */
    private interface Move {
        void apply(Pose pose, Moment now);
    }

    /** One that was made while this picture was drawn, and will be made anew in the next one. */
    private static final class Inline {
        private final Class<?> kind;
        private final int nth;

        private Inline(Class<?> kind, int nth) {
            this.kind = kind;
            this.nth = nth;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Inline && Objects.equals(this.kind, ((Inline) other).kind) && this.nth == ((Inline) other).nth;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.kind, this.nth);
        }
    }

    /** One of several. @param place which row it is in, also in between two */
    public static final class Shown<T> {
        private final T what;
        private final Pose look;
        private final float value;
        private final float place;

        private Shown(T what, Pose look, float value, float place) {
            this.what = what;
            this.look = look;
            this.value = value;
            this.place = place;
        }

        public T what() {
            return this.what;
        }

        public Pose look() {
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
        private final Animations animation;
        private final long begun;

        private Played(Object what, Animations animation, long begun) {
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
            return other instanceof Key && Objects.equals(this.what, ((Key) other).what) && this.nth == ((Key) other).nth;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.what, this.nth);
        }
    }

    private static final class Row {
        final Animations animation;
        final Smooth place = new Smooth(GLIDE);
        Object what;
        int index;
        boolean there;

        Row(Animations animation) {
            this.animation = animation;
        }
    }

    /** How fast rows go to their new place. */
    private static final float GLIDE = 14.0F;
    /** More at once are too many to see. */
    private static final int MOST_PLAYED = 64;
    /** What was not drawn for so many nanoseconds comes anew. */
    private static final long FORGOTTEN = 250_000_000L;
    /** And not in the picture before, which alone may take longer than that. Each one counts twice: before and after the world. */
    private static final long LAST_PICTURE = 2L;
    /** What goes on from picture to picture though it is made anew each time. */
    private static final Map<Inline, Animations> INLINE = new HashMap<>();
    private static final Map<Class<?>, Integer> MADE = new HashMap<>();
    private static long picture;

    private final Way in;
    private Way out;
    /** The one that is being described. */
    private Way described;

    private boolean shown;
    /** Where it was when it last turned around. */
    private Look from = Look.REST;
    /** When it began to come. */
    private long came;
    private float fromValue;
    private long since;
    /** How long the way from there takes; 0 if it has arrived. */
    private float seconds;
    /** What was shown last, for the way out. */
    private Object last;

    private float hold;
    private final List<Played> played = new ArrayList<>(0);
    private final Map<Key, Row> rows = new LinkedHashMap<>(0);

    private final List<Move> moves;
    /** Those that do their part at the same time. */
    private final List<Animations> joined = new ArrayList<>(0);
    /** See {@link #then}. */
    private final List<Animations> next;
    /** Whether somebody says when it comes and goes. Otherwise it does when it is drawn. */
    private boolean told;
    private long asked;
    private long askedIn;
    private final long made = picture;
    /** The class of the one that it was first. */
    private Class<?> kind = getClass();

    private Animations(Way in, Way out, List<Move> moves, List<Animations> next) {
        this.in = in;
        this.out = out;
        this.described = out;
        this.moves = moves;
        this.next = next;
    }

    /**
     * For an animation of one's own: override {@link #apply}, and say in the constructor how it comes and goes, as with {@link #of}.
     *
     * <pre>
     * public final class SwordSpin extends Animations {
     *     public SwordSpin() {
     *         super(0.3F);
     *         fade();
     *     }
     *
     *     protected void apply(Pose pose, Moment now) {
     *         pose.turnY(now.seconds() * 180.0F);
     *     }
     * }
     * </pre>
     *
     * @param seconds as in {@link #of}; 0 to be there at once
     */
    protected Animations(float seconds) {
        this(new Way(seconds));
    }

    private Animations(Way both) {
        this(both, both, new ArrayList<>(0), new ArrayList<>(0));
        // The ones that lists and play make of it have the same list, so they do it too.
        this.moves.add(this::apply);
    }

    /**
     * What it does while it is there. Called for each picture, and for each thing that it is used for: so keep nothing in
     * fields, all that it needs is in {@code now}.
     */
    protected void apply(Pose pose, Moment now) {
    }

    /** That long for the way in, and as long for the way out unless {@link #out} says otherwise. */
    public static Animations of(float seconds) {
        return new Animations(seconds);
    }

    /**
     * One of one's own, or several at once. It comes and goes like the first one, and what is said after this is added to that:
     *
     * <pre>Animations.of(new SwordSpin()).slide(0.0F, 8.0F)</pre>
     */
    public static Animations of(Animations first, Animations... more) {
        Way in = first.in.copy();
        Animations all = new Animations(in, first.out == first.in ? in : first.out.copy(), new ArrayList<>(first.moves), new ArrayList<>(first.next));
        all.hold = first.hold;
        all.kind = first.kind;
        first.joined.forEach(each -> all.joined.add(each.another()));
        for (Animations each : more) {
            all.joined.add(each.another());
        }
        return all;
    }

    /** One that looks the same and has a time of its own. */
    private Animations another() {
        Animations other = new Animations(this.in, this.out, this.moves, this.next);
        other.hold = this.hold;
        this.joined.forEach(each -> other.joined.add(each.another()));
        return other;
    }

    /** Quick at first and then slower and slower, both ways, as most of the HUD. @param speed as that of a {@link Smooth} */
    public static Animations smooth(float speed) {
        Animations animation = of(Easing.SMOOTH_LENGTH / speed);
        return animation.ease(Easing.SMOOTH).forward();
    }

    // ---------------------------------------------------------------- how it comes and goes

    /** See-through at first. */
    public Animations fade() {
        Look was = this.described.hidden;
        return hidden(new Look(0.0F, was.x, was.y, was.z, was.size, was.unfolded));
    }

    /** Begins that far from its place: to the right and down on the screen, east and up in the world, in blocks there. */
    public Animations slide(float x, float y) {
        return slide(x, y, 0.0F);
    }

    /** The same in the world, also to the south. */
    public Animations slide(float x, float y, float z) {
        Look was = this.described.hidden;
        return hidden(new Look(was.opacity, x, y, z, was.size, was.unfolded));
    }

    /** Grows out of its middle. */
    public Animations grow() {
        return grow(0.0F);
    }

    /** The same from that size on, 1 as designed. */
    public Animations grow(float from) {
        Look was = this.described.hidden;
        return hidden(new Look(was.opacity, was.x, was.y, was.z, from, was.unfolded));
    }

    /** Opens from its top edge. Only on the screen. */
    public Animations unfold() {
        Look was = this.described.hidden;
        return hidden(new Look(was.opacity, was.x, was.y, was.z, was.size, 0.0F));
    }

    private Animations hidden(Look look) {
        this.described.hidden = look;
        return this;
    }

    /** How the way is spread over the time; for the way out it runs backwards. */
    public Animations ease(Easing easing) {
        this.described.easing = easing;
        this.described.forward = false;
        return this;
    }

    /** Begins the way out like the way in instead of running it backwards, and takes the whole time wherever it turns around. */
    public Animations forward() {
        this.described.forward = true;
        return this;
    }

    /** Waits that long before it sets off, for parts that follow one another. */
    public Animations after(float seconds) {
        this.described.delay = seconds;
        return this;
    }

    /** What is said after this is only about the way out, which otherwise is the way in backwards. */
    public Animations out(float seconds) {
        this.out = new Way(seconds);
        this.described = this.out;
        return this;
    }

    // ---------------------------------------------------------------- what it does meanwhile

    /** Turns all the time: clockwise on the screen, like a carousel in the world. */
    public Animations spin(float degreesPerSecond) {
        return move((pose, now) -> pose.turn(now.seconds() * degreesPerSecond));
    }

    /** Grows and shrinks all the time. @param amount 0.1 for a tenth more and less @param seconds for once */
    public Animations pulse(float amount, float seconds) {
        return move((pose, now) -> pose.size(1.0F + amount * (float) Math.sin(now.seconds() / seconds * Math.PI * 2.0D)));
    }

    /** Trembles when it comes, less and less. @param far in interface units, or blocks in the world */
    public Animations shake(float far, float seconds) {
        return move((pose, now) -> {
            float left = 1.0F - now.seconds() / seconds;
            if (left > 0.0F) {
                double at = now.seconds() * 55.0D;
                pose.move(far * left * left * (float) Math.sin(at), far * left * left * 0.6F * (float) Math.cos(at * 1.31D));
            }
        });
    }

    /**
     * Does what that one does once this one has come and its {@link #hold} is over, for several things after one another:
     *
     * <pre>Animations.of(0.3F).grow().then(Animations.of(0.5F).shake(3.0F, 0.5F)).then(Animations.of(1.0F).spin(90.0F))</pre>
     *
     * Each has its seconds and its hold, and the last one goes on. Only what it does meanwhile counts, not how it comes and goes.
     */
    public Animations then(Animations next) {
        this.next.add(next);
        return this;
    }

    private Animations move(Move move) {
        this.moves.add(move);
        return this;
    }

    /** How long it has the word before the {@link #next} one. */
    private float turnSeconds() {
        return this.in.delay + this.in.seconds + this.hold;
    }

    private void doMoves(Pose pose, Moment now) {
        this.moves.forEach(move -> move.apply(pose, now));
    }

    private Pose posed(Pose pose, float value, float seconds) {
        float begun = this.next.isEmpty() ? Float.MAX_VALUE : turnSeconds();
        doMoves(pose, new Moment(value, Math.min(seconds, begun)));
        for (int i = 0; i < this.next.size() && seconds >= begun; i++) {
            Animations step = this.next.get(i);
            float length = i == this.next.size() - 1 ? Float.MAX_VALUE : step.turnSeconds();
            // What is over stays as it ended.
            Moment now = new Moment(value, Math.min(seconds - begun, length));
            step.doMoves(pose, now);
            step.joined.forEach(each -> each.doMoves(pose, now));
            begun += length;
        }
        return pose;
    }

    /** How long what was {@link #play}ed stays there in between; otherwise it goes as soon as it has come. */
    public Animations hold(float seconds) {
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
        Animations one = another();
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
                one.animation.joined.forEach(each -> each.since = one.begun + until);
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
            Row row = this.rows.computeIfAbsent(new Key(what, equal.merge(what, 1, Integer::sum)), key -> new Row(another()));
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
        this.told = true;
        turnTo(show);
    }

    private void turnTo(boolean show) {
        this.joined.forEach(each -> each.turnTo(show));
        if (this.shown == show) {
            return;
        }
        float value = Numbers.clamp(value(), 0.0F, 1.0F);
        boolean there = isOwnVisible();
        this.from = there ? resting() : this.in.hidden;
        this.fromValue = value;
        this.since = RenderStyle.nanos();
        if (!there) {
            this.came = this.since;
        }
        this.shown = show;
        // Half of the way takes half of the time.
        Way way = show ? this.in : this.out;
        float left = show ? 1.0F - value : value;
        this.seconds = way.forward && left > 0.0F ? way.seconds : way.seconds * left;
    }

    /**
     * What something looks like that is drawn with it, null while it is gone. If nobody says when it comes and goes, it comes when it
     * is drawn for the first time, and again after it was not for a moment. For the engine.
     */
    public Pose drawn() {
        if (!this.told) {
            goOn();
            long now = RenderStyle.nanos();
            if (now - this.asked > FORGOTTEN && picture - this.askedIn > LAST_PICTURE) {
                turnTo(false);
                finish();
            }
            this.asked = now;
            this.askedIn = picture;
            turnTo(true);
        }
        return isVisible() ? look() : null;
    }

    /** One that is made where it is used begins anew with each picture, so it takes over from the one in its place before. */
    private void goOn() {
        if (this.asked != 0L || this.made != picture) {
            return;
        }
        Animations before = INLINE.put(new Inline(this.kind, MADE.merge(this.kind, 1, Integer::sum)), this);
        if (before != null) {
            takeOver(before);
        }
    }

    /** Before anything is drawn. For the engine. */
    public static void nextPicture() {
        picture++;
        MADE.clear();
    }

    private void takeOver(Animations before) {
        this.shown = before.shown;
        this.from = before.from;
        this.fromValue = before.fromValue;
        this.since = before.since;
        this.seconds = before.seconds;
        this.came = before.came;
        this.asked = before.asked;
        this.askedIn = before.askedIn;
        for (int i = 0; i < Math.min(this.joined.size(), before.joined.size()); i++) {
            this.joined.get(i).takeOver(before.joined.get(i));
        }
    }

    /** Jumps to where it is going. */
    public void finish() {
        this.joined.forEach(Animations::finish);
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
        return isOwnVisible() || this.joined.stream().anyMatch(Animations::isVisible);
    }

    private boolean isOwnVisible() {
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
    public Pose look() {
        Pose pose = posed(way(), value(), (RenderStyle.nanos() - this.came) / 1.0E9F);
        this.joined.forEach(each -> pose.and(each.look()));
        return pose;
    }

    private Pose way() {
        return this.from.to(this.shown ? Look.REST : this.out.hidden, part(this.shown ? this.in : this.out, this.shown, passed(0.0F)));
    }

    /** Without what it does meanwhile, which goes on by itself when it turns around. */
    private Look resting() {
        Pose pose = way();
        return new Look(pose.opacity(), pose.x(), pose.y(), pose.z(), pose.size(), pose.unfolded());
    }

    /** What one that was {@link #play}ed looks like that many seconds after it began, for what keeps its own time. Null once it is gone. */
    public Pose at(float age) {
        Pose pose = ownAt(age);
        if (pose != null) {
            for (Animations each : this.joined) {
                Pose other = each.ownAt(age);
                pose.and(other != null ? other : Look.REST.to(each.out.hidden, 1.0F));
            }
        }
        return pose;
    }

    private Pose ownAt(float age) {
        float in = age - this.in.delay;
        if (in < this.in.seconds) {
            float part = part(this.in, true, Math.max(0.0F, in / this.in.seconds));
            return posed(this.in.hidden.to(Look.REST, part), part, age);
        }
        float out = in - this.in.seconds - this.hold - this.out.delay;
        if (out >= this.out.seconds) {
            return null;
        }
        float part = part(this.out, false, Math.max(0.0F, out / this.out.seconds));
        return posed(Look.REST.to(this.out.hidden, part), 1.0F - part, age);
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
