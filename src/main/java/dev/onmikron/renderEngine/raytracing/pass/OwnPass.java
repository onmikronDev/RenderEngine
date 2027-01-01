package dev.onmikron.renderEngine.raytracing.pass;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL44C;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** The shaders of effects, see {@link dev.onmikron.renderEngine.raytracing.Rays}. All of them are in one picture, each over those before. */
final class OwnPass extends TracePass {
    /** Errors that are in the log already. There can be two tracers. */
    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();

    /** Null for those that do not work. */
    private final Map<String, Pass> shaders = new HashMap<>();
    /** Null while nobody has asked for one yet. */
    private final Target[] targets = new Target[2];
    private int now;

    OwnPass() {
        super("Own");
    }

    @Override
    boolean isWanted(Shot shot) {
        return !shot.own.isEmpty();
    }

    @Override
    void resize(Shot shot) {
        if (shot.hasOwn) {
            for (int i = 0; i < 2; i++) {
                this.targets[i] = new Target(shot.width, shot.height, GL30C.GL_RGBA16F);
            }
        }
    }

    /** Each has a time of its own. */
    @Override
    void run(Tracer on, Shot shot) {
        draw(on, shot);
    }

    @Override
    void draw(Tracer on, Shot shot) {
        boolean hasBelow = false;
        for (Shot.Own own : shot.own) {
            Pass shader = shader(own.shader());
            if (shader == null) {
                continue;
            }
            int below = hasBelow ? texture() : 0;
            this.now = 1 - this.now;
            Target to = this.targets[this.now];
            on.measured(own.shader(), () -> on.beginSeeing(shader, shot).texture("uBelow", below).set("uHasBelow", below != 0)
                    .all(shot.seen).all(own.values()).draw(to));
            hasBelow = true;
        }
        if (!hasBelow) {
            GL44C.glClearTexImage(texture(), 0, GL11C.GL_RGBA, GL11C.GL_FLOAT, (ByteBuffer) null);
        }
    }

    private Pass shader(String name) {
        if (!this.shaders.containsKey(name)) {
            Pass shader = null;
            try {
                shader = new Pass("trace.glsl", "lava.glsl", "random.glsl", "place.glsl", "own_head.glsl", "skin.glsl", "seen.glsl", Pass.OWN_FOLDER + name, "own.fsh");
            } catch (IllegalStateException e) {
                if (REPORTED.add(name + e.getMessage())) {
                    LogManager.getLogger("RenderEngine/Visuals").error("The raytracing shader {} is left out: {}", name, e.getMessage());
                }
            }
            this.shaders.put(name, shader);
        }
        return this.shaders.get(name);
    }

    @Override
    int texture() {
        return this.targets[this.now] == null ? 0 : this.targets[this.now].texture();
    }

    @Override
    void deleteTargets() {
        for (int i = 0; i < 2; i++) {
            if (this.targets[i] != null) {
                this.targets[i].delete();
                this.targets[i] = null;
            }
        }
    }

    @Override
    void delete() {
        for (Pass shader : this.shaders.values()) {
            if (shader != null) {
                shader.delete();
            }
        }
        this.shaders.clear();
    }
}
