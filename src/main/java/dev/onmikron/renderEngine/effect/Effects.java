package dev.onmikron.renderEngine.effect;

import dev.onmikron.renderEngine.anim.Moment;
import dev.onmikron.renderEngine.style.RenderStyle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * What something looks like, the same for a panel on the screen, a shape in the world and a model of the game:
 *
 * <pre>
 * private final Effects glass = Effects.of().blur(12.0F).glow(10.0F);
 *
 * screen.panel(8, 8, 120, 40).effect(this.glass);
 * scene.box(box).effect(this.glass);
 * scene.item(sword, x, y, z, 1.0D).effect(new Hologram());
 * </pre>
 *
 * One of one's own extends it and overrides {@link #apply}. How something moves is up to {@link dev.onmikron.renderEngine.anim.Animations
 * Animations}. One can be used for any number of things. Not with shader packs, where things look as they would without.
 */
public class Effects {
    private final List<Effects> before = new ArrayList<>(0);
    private final List<Consumer<Surface>> looks = new ArrayList<>(2);

    protected Effects() {
    }

    public static Effects of() {
        return new Effects();
    }

    /** One of one's own, or several at once, where the later ones win. What is said after this is added to that. */
    public static Effects of(Effects first, Effects... more) {
        Effects all = new Effects();
        all.before.add(first);
        all.before.addAll(Arrays.asList(more));
        return all;
    }

    /** What changes all the time. Called for each picture and for each thing that it is used for. */
    protected void apply(Surface surface, Moment now) {
    }

    /** Shows what is behind it blurred, that many pixels wide. */
    public Effects blur(float size) {
        return look(surface -> surface.blur(size));
    }

    /** Light around it in the color of the client, as far as that many pixels. */
    public Effects glow(float size) {
        return look(surface -> surface.glow(size));
    }

    public Effects glow(int argb, float size) {
        return look(surface -> surface.glow(argb, size));
    }

    public Effects shadow(float size) {
        return look(surface -> surface.shadow(size));
    }

    public Effects shadow(int argb, float size) {
        return look(surface -> surface.shadow(argb, size));
    }

    /** In the color of the client. */
    public Effects outline(float width) {
        return look(surface -> surface.outline(width));
    }

    public Effects outline(int argb, float width) {
        return look(surface -> surface.outline(argb, width));
    }

    /** From its top to its bottom; for a panel only what is behind its text. */
    public Effects gradient(int top, int bottom) {
        return look(surface -> surface.gradient(top, bottom));
    }

    /** Colors all of it, as much as the alpha says. */
    public Effects tint(int argb) {
        return look(surface -> surface.tint(argb));
    }

    /** Lets through what is behind it, also its light and its blur. @param opacity from 0 to 1 */
    public Effects opacity(float opacity) {
        return look(surface -> surface.opacity(opacity));
    }

    private Effects look(Consumer<Surface> look) {
        this.looks.add(look);
        return this;
    }

    /** For the engine. @param value how much of it is there, see {@link Moment} */
    public final Surface surface(float value) {
        Surface surface = new Surface();
        fill(surface, new Moment(value, RenderStyle.seconds()));
        return surface;
    }

    private void fill(Surface surface, Moment now) {
        this.before.forEach(each -> each.fill(surface, now));
        this.looks.forEach(look -> look.accept(surface));
        apply(surface, now);
    }
}
