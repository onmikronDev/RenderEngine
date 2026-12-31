package dev.onmikron.renderEngine.measure;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.RenderEngine;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GLContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * How long everything of the client takes, by module: events, drawing in the world and on the screen, the HUD and raytracing. Time
 * on the processor counts in the game's thread only, as only that one holds up the picture. What runs inside something else, such as
 * the reflection of an effect while raytracing draws, counts for the inner one alone, so the numbers add up.
 *
 * <p>Only measured while somebody looks ({@link #watch}) or a report is being made ({@link #report}); else it costs nothing. The graphics
 * card answers a few pictures later, as waiting for it would slow the game down.
 */
public final class Costs {
    /** What is shown is the average of so long. */
    private static final long WINDOW_NANOS = 500_000_000L;
    /** The card is that far behind at most; more would mean that nobody reads the answers. */
    private static final int MAX_OPEN = 4096;

    /** Both in milliseconds a picture. */
    public static final class Cost {
        private final String name;
        private final double processor;
        private final double card;

        public Cost(String name, double processor, double card) {
            this.name = name;
            this.processor = processor;
            this.card = card;
        }

        public String name() {
            return this.name;
        }

        public double processor() {
            return this.processor;
        }

        public double card() {
            return this.card;
        }

        public double total() {
            return this.processor + this.card;
        }
    }

    /**
     * @param picture how long one took from start to start, in milliseconds
     * @param second  what a second graphics card did meanwhile, for each of its own pictures; it does not hold up the game
     */
    public static final class Result {
        private final double picture;
        private final List<Cost> costs;
        private final List<Cost> second;

        public Result(double picture, List<Cost> costs, List<Cost> second) {
            this.picture = picture;
            this.costs = costs;
            this.second = second;
        }

        public double picture() {
            return this.picture;
        }

        public List<Cost> costs() {
            return this.costs;
        }

        public List<Cost> second() {
            return this.second;
        }

        /** All of the client's, in milliseconds a picture. */
        public double processor() {
            return this.costs.stream().mapToDouble(Cost::processor).sum();
        }

        public double card() {
            return this.costs.stream().mapToDouble(Cost::card).sum();
        }
    }

    /** Adds up until somebody wants the average. */
    private static final class Tally {
        final Map<String, long[]> sums = new HashMap<>();
        final long started = System.nanoTime();
        int pictures;
        final Map<String, Long> second = new HashMap<>();
        int secondPictures;

        void add(String name, int which, long nanos) {
            this.sums.computeIfAbsent(name, key -> new long[2])[which] += nanos;
        }

        Result result() {
            double each = 1.0E6D * Math.max(1, this.pictures);
            List<Cost> costs = new ArrayList<>();
            this.sums.forEach((name, nanos) -> costs.add(new Cost(name, nanos[0] / each, nanos[1] / each)));
            costs.sort(Comparator.comparingDouble(Cost::total).reversed());
            return new Result((System.nanoTime() - this.started) / each, ImmutableList.copyOf(costs), second());
        }

        void addSecond(Map<String, Long> nanos) {
            this.secondPictures++;
            nanos.forEach((name, time) -> this.second.merge(name, time, Long::sum));
        }

        private List<Cost> second() {
            double each = 1.0E6D * Math.max(1, this.secondPictures);
            return this.second.entrySet().stream().map(entry -> new Cost(entry.getKey(), 0.0D, entry.getValue() / each))
                    .sorted(Comparator.comparingDouble(Cost::card).reversed()).collect(Collectors.toList());
        }
    }

    private static final class Question {
        private final String name;
        private final int begin;
        private final int end;

        private Question(String name, int begin, int end) {
            this.name = name;
            this.begin = begin;
            this.end = end;
        }
    }

    private static final class Section {
        final String name;
        final boolean draws;
        long since;
        int asked;

        Section(String name, boolean draws) {
            this.name = name;
            this.draws = draws;
        }
    }

    private static final Map<Object, String> NAMES = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Deque<Section> SECTIONS = new ArrayDeque<>();
    private static final Deque<Question> OPEN = new ArrayDeque<>();
    private static final Deque<Integer> FREE = new ArrayDeque<>();

    /** From the thread of the second card. */
    private static final Queue<Map<String, Long>> SECOND = new ConcurrentLinkedQueue<>();

    private static volatile boolean on;
    private static Thread game;
    private static long watchedUntil;
    private static Tally tally;
    private static Result shown = new Result(0.0D, ImmutableList.of(), ImmutableList.of());
    private static Tally report;
    private static long reportUntil;
    private static Consumer<Result> reader;

    private Costs() {
    }

    /** Whose time it is when that is called. */
    public static void name(Object owner, String name) {
        NAMES.put(owner, name);
    }

    /** Measures for another second. */
    public static void watch() {
        watchedUntil = System.nanoTime() + 1_000_000_000L;
    }

    /** The last half second, the most expensive one first. */
    public static Result getShown() {
        return shown;
    }

    /** Measures that long and then hands over the average; false while another one is being made. */
    public static boolean report(int seconds, Consumer<Result> then) {
        if (reader != null) {
            return false;
        }
        reader = then;
        report = null;
        reportUntil = System.nanoTime() + seconds * 1_000_000_000L;
        return true;
    }

    /** Whether to call {@link #begin} and {@link #end}. */
    public static boolean isOn() {
        return on && Thread.currentThread() == game;
    }

    /** The same for other threads, which hand over their times with {@link #secondCard}. */
    public static boolean isMeasuring() {
        return on;
    }

    /** Nanoseconds that steps of one picture took on a graphics card that the game does not use. From any thread. */
    public static void secondCard(Map<String, Long> nanos) {
        if (on) {
            SECOND.add(nanos);
        }
    }

    /** From now on it is the time of that one, until {@link #end}. @param draws whether the graphics card gets work */
    public static void begin(Object owner, boolean draws) {
        if (!isOn()) {
            return;
        }
        pause();
        Section section = new Section(nameOf(owner), draws);
        SECTIONS.push(section);
        resume(section);
    }

    public static void end() {
        if (!isOn() || SECTIONS.isEmpty()) {
            return;
        }
        pause();
        SECTIONS.pop();
        if (!SECTIONS.isEmpty()) {
            resume(SECTIONS.peek());
        }
    }

    private static void resume(Section section) {
        section.asked = section.draws && OPEN.size() < MAX_OPEN && GLContext.getCapabilities().OpenGL33 ? ask() : 0;
        section.since = System.nanoTime();
    }

    private static void pause() {
        Section section = SECTIONS.peek();
        if (section == null) {
            return;
        }
        add(section.name, 0, System.nanoTime() - section.since);
        if (section.asked != 0) {
            OPEN.add(new Question(section.name, section.asked, ask()));
        }
    }

    private static void add(String name, int which, long nanos) {
        if (tally != null) {
            tally.add(name, which, nanos);
        }
        if (report != null) {
            report.add(name, which, nanos);
        }
    }

    /** Once a picture, while nothing is being measured. */
    public static void nextPicture() {
        long now = System.nanoTime();
        SECTIONS.clear();
        while (!OPEN.isEmpty() && GL15.glGetQueryObjecti(OPEN.getFirst().end, GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            Question question = OPEN.removeFirst();
            add(question.name, 1, GL33.glGetQueryObjecti64(question.end, GL15.GL_QUERY_RESULT)
                    - GL33.glGetQueryObjecti64(question.begin, GL15.GL_QUERY_RESULT));
            FREE.add(question.begin);
            FREE.add(question.end);
        }
        for (Map<String, Long> nanos = SECOND.poll(); nanos != null; nanos = SECOND.poll()) {
            if (tally != null) {
                tally.addSecond(nanos);
            }
            if (report != null) {
                report.addSecond(nanos);
            }
        }
        if (reader != null && now > reportUntil && report != null) {
            Consumer<Result> then = reader;
            Result result = report.result();
            reader = null;
            report = null;
            then.accept(result);
        }
        game = Thread.currentThread();
        on = now < watchedUntil || reader != null;
        if (!on) {
            tally = null;
            return;
        }
        if (tally != null && now - tally.started > WINDOW_NANOS) {
            shown = tally.result();
            tally = null;
        }
        if (tally == null) {
            tally = new Tally();
        }
        tally.pictures++;
        if (reader != null) {
            if (report == null) {
                report = new Tally();
            }
            report.pictures++;
        }
    }

    private static int ask() {
        int query = FREE.isEmpty() ? GL15.glGenQueries() : FREE.removeFirst();
        GL33.glQueryCounter(query, GL33.GL_TIMESTAMP);
        return query;
    }

    private static String nameOf(Object owner) {
        if (owner instanceof String) {
            return (String) owner;
        }
        String name = NAMES.get(owner);
        if (name == null) {
            name = RenderEngine.host().nameOf(owner);
        }
        return name != null ? name : owner.getClass().getSimpleName();
    }
}
