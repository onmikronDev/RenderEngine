package dev.onmikron.renderEngine.raytracing.pass;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL33;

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
        GL33.glQueryCounter(this.begins.computeIfAbsent(name, key -> GL15.glGenQueries()), GL33.GL_TIMESTAMP);
    }

    @Override
    public void end() {
        GL33.glQueryCounter(this.ends.computeIfAbsent(this.open, key -> GL15.glGenQueries()), GL33.GL_TIMESTAMP);
    }

    /** Nanoseconds of all since the last time. Waits for the card, so only when it is done anyway. */
    public Map<String, Long> read() {
        Map<String, Long> nanos = new LinkedHashMap<>();
        this.begins.forEach((name, begin) -> {
            nanos.put(name, GL33.glGetQueryObjecti64(this.ends.get(name), GL15.GL_QUERY_RESULT) - GL33.glGetQueryObjecti64(begin, GL15.GL_QUERY_RESULT));
            GL15.glDeleteQueries(begin);
            GL15.glDeleteQueries(this.ends.get(name));
        });
        this.begins.clear();
        this.ends.clear();
        return nanos;
    }
}
