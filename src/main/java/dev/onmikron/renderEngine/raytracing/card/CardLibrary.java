package dev.onmikron.renderEngine.raytracing.card;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.linux.DynamicLinkLoader;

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
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long setenv = DynamicLinkLoader.dlsym(DynamicLinkLoader.dlopen((CharSequence) null, DynamicLinkLoader.RTLD_LAZY), "setenv");
            if (setenv == 0L || JNI.invokePPI(MemoryUtil.memAddress(stack.ASCII("__GLVND_DISALLOW_PATCHING")),
                    MemoryUtil.memAddress(stack.ASCII("1")), 1, setenv) != 0) {
                LogManager.getLogger("RenderEngine/Visuals").info("Only one graphics card can be used");
            }
        } catch (Throwable e) {
            LogManager.getLogger("RenderEngine/Visuals").info("Only one graphics card can be used", e);
        }
    }
}
