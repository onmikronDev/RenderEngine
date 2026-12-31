package dev.onmikron.renderEngine.raytracing.card;

import org.apache.logging.log4j.LogManager;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.Locale;

/**
 * Linux's OpenGL library (GLVND) ties its functions to the driver of the first window to save a jump, and then refuses
 * any context that did not come with a window, which is what {@link SecondCard} needs. An environment variable tells it
 * not to.
 */
public final class CardLibrary {
    private CardLibrary() {
    }

    /** Before the game's window is made. */
    public static void allowTwo() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux")) {
            return;
        }
        try (Arena arena = Arena.ofConfined()) {
            Linker linker = Linker.nativeLinker();
            MethodHandle setenv = linker.downcallHandle(linker.defaultLookup().find("setenv").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
            int failed = (int) setenv.invokeExact(arena.allocateFrom("__GLVND_DISALLOW_PATCHING"), arena.allocateFrom("1"), 1);
            if (failed != 0) {
                LogManager.getLogger("RenderEngine/Visuals").info("Only one graphics card can be used");
            }
        } catch (Throwable e) {
            LogManager.getLogger("RenderEngine/Visuals").info("Only one graphics card can be used", e);
        }
    }
}
