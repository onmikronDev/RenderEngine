package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL33C;

import java.util.LinkedHashMap;
import java.util.Map;

/** How long steps take on a card that the game does not use. For the thread that has its context. */
public final class PassClock implements Tracer.Clock {
    private final Map<String, Integer> begins = new LinkedHashMap<>();
    private final Map<String, Integer> ends = new LinkedHashMap<>();
    private String open;

    @Override
    public void begin(String name) {
        this.open = name;
        GL33C.glQueryCounter(this.begins.computeIfAbsent(name, key -> GL15C.glGenQueries()), GL33C.GL_TIMESTAMP);
    }

    @Override
    public void end() {
        GL33C.glQueryCounter(this.ends.computeIfAbsent(this.open, key -> GL15C.glGenQueries()), GL33C.GL_TIMESTAMP);
    }

    /** Nanoseconds of all since the last time. Waits for the card, so only when it is done anyway. */
    public Map<String, Long> read() {
        Map<String, Long> nanos = new LinkedHashMap<>();
        this.begins.forEach((name, begin) -> {
            nanos.put(name, GL33C.glGetQueryObjecti64(this.ends.get(name), GL15C.GL_QUERY_RESULT) - GL33C.glGetQueryObjecti64(begin, GL15C.GL_QUERY_RESULT));
            GL15C.glDeleteQueries(begin);
            GL15C.glDeleteQueries(this.ends.get(name));
        });
        this.begins.clear();
        this.ends.clear();
        return nanos;
    }
}
