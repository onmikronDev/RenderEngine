package dev.onmikron.renderEngine.effect;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.measure.Costs;
import net.minecraft.client.Minecraft;
import net.minecraft.world.World;
import org.apache.logging.log4j.LogManager;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** The effects that are on, in the order they were turned on: which of them may show now, and calls that an error does not leave. */
public final class EffectList {
    private static final List<RenderEffect> EFFECTS = new CopyOnWriteArrayList<>();
    /** Errors that are in the log already. */
    private static final Set<String> REPORTED = new HashSet<>();
    private static World world;
    private static boolean ghost;

    private EffectList() {
    }

    public static void add(RenderEffect effect) {
        if (!EFFECTS.contains(effect)) {
            effect.clear();
            EFFECTS.add(effect);
        }
    }

    public static void remove(RenderEffect effect) {
        if (EFFECTS.remove(effect)) {
            effect.clear();
        }
    }

    public static boolean isEmpty() {
        return EFFECTS.isEmpty();
    }

    public static boolean any(Predicate<RenderEffect> which) {
        return EFFECTS.stream().anyMatch(which);
    }

    /** Whether there is a world to show effects in. Clears those that may not show any more. */
    public static boolean refresh() {
        World now = Minecraft.getMinecraft().theWorld;
        ghost = RenderEngine.host().isGhostMode();
        boolean changed = now != world;
        if (changed || ghost) {
            world = now;
            for (RenderEffect effect : EFFECTS) {
                if (changed || !isShown(effect)) {
                    call(effect, RenderEffect::clear);
                }
            }
        }
        return now != null;
    }

    public static boolean isShown(RenderEffect effect) {
        return !ghost || effect.showsInGhostMode();
    }

    /** Those that may show. */
    public static void each(Consumer<RenderEffect> what) {
        for (RenderEffect effect : EFFECTS) {
            if (isShown(effect)) {
                what.accept(effect);
            }
        }
    }

    /** Also measures it. @param draws whether the graphics card gets work */
    public static <T> boolean measured(T owner, boolean draws, Consumer<T> what) {
        Costs.begin(owner, draws);
        try {
            return call(owner, what);
        } finally {
            Costs.end();
        }
    }

    /** @return whether it went well; if not, the log has it once */
    public static <T> boolean call(T owner, Consumer<T> what) {
        try {
            what.accept(owner);
            return true;
        } catch (Exception | LinkageError e) {
            if (!RenderEngine.host().survives(owner, e)) {
                StackTraceElement[] trace = e.getStackTrace();
                String name = owner.getClass().getSimpleName();
                if (REPORTED.add(name + e.getClass().getName() + (trace.length == 0 ? "" : trace[0]))) {
                    LogManager.getLogger().error("Error in the effect {}", name, e);
                }
            }
            return false;
        }
    }
}
