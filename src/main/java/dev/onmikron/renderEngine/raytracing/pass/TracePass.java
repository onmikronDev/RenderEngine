package dev.onmikron.renderEngine.raytracing.pass;

/**
 * One step of the {@link Tracer}, which makes one picture. To add one, extend this and put it into the list there, in the place
 * where what it needs is ready. Its time is shown in the costs under its name.
 */
abstract class TracePass {
    final String name;

    TracePass(String name) {
        this.name = name;
    }

    abstract boolean isWanted(Shot shot);

    /** Makes what it draws on in the size of this one. The old ones are deleted already. */
    abstract void resize(Shot shot);

    abstract void draw(Tracer on, Shot shot);

    /** Draws and measures it. */
    void run(Tracer on, Shot shot) {
        on.measured(this.name, () -> draw(on, shot));
    }

    /** Instead, when it is not wanted. */
    void skip() {
    }

    /** What it has made last. */
    abstract int texture();

    abstract void deleteTargets();

    /** Also its shaders. */
    abstract void delete();
}
