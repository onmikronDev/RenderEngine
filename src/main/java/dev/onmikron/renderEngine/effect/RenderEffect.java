package dev.onmikron.renderEngine.effect;

import dev.onmikron.renderEngine.post.Post;
import dev.onmikron.renderEngine.post.PostStage;
import dev.onmikron.renderEngine.raytracing.Rays;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.Scene;
import dev.onmikron.renderEngine.screen.Screen;
import net.minecraft.client.Minecraft;

import java.util.function.Consumer;

/**
 * Something the client shows. Write only the methods it needs; {@link dev.onmikron.renderEngine.RenderEngine RenderEngine} calls them while it is added, which
 * {@code effect(...)} of a module or a part does when that is turned on:
 *
 * <pre>
 * final class Ring extends RenderEffect {
 *     public void draw3D(Scene scene) {
 *         scene.ring(this.x, this.y, this.z, 1.0D).outline(0xFFFFFFFF, 2.0F);
 *     }
 * }
 * </pre>
 *
 * In another world it is cleared, and with Ghost Mode cleared and not called, unless it {@link #showsInGhostMode}. An error ends only this effect's turn.
 */
public abstract class RenderEffect {
    protected static final Minecraft mc = Minecraft.getMinecraft();

    /** One with raytracing of its own, see {@link Rays}. */
    public static RenderEffect traced(Consumer<Rays> drawing) {
        return new RenderEffect() {
            @Override
            public void rays(Rays rays) {
                drawing.accept(rays);
            }
        };
    }

    /** One that only draws in the world: {@code effect(RenderEffect.world(scene -> scene.ring(x, y, z, 1.0D).outline(2.0F)))}. */
    public static RenderEffect world(Consumer<Scene> drawing) {
        return new RenderEffect() {
            @Override
            public void draw3D(Scene scene) {
                drawing.accept(scene);
            }
        };
    }

    /** One that only draws on the screen. */
    public static RenderEffect screen(Consumer<Screen> drawing) {
        return new RenderEffect() {
            @Override
            public void draw2D(Screen screen) {
                drawing.accept(screen);
            }
        };
    }

    /** One that only draws in the world and that the player needs to see, so also with Ghost Mode. */
    public static RenderEffect needed(Consumer<Scene> drawing) {
        return new RenderEffect() {
            @Override
            public void draw3D(Scene scene) {
                drawing.accept(scene);
            }

            @Override
            public boolean showsInGhostMode() {
                return true;
            }
        };
    }

    /** Every game tick: notices what happens. */
    public void tick() {
    }

    /** Once a picture, before it is drawn. {@link #draw3D} may come more often, as water shows everything again. */
    public void move(float seconds) {
    }

    /**
     * Once a picture, when the camera is known and before anyone draws: finds out what others need to draw, or gets textures
     * ready. In the order they were turned on, so a service that this one needs comes first. Draws nothing.
     */
    public void prepare(Frame frame) {
    }

    /** In the world. */
    public void draw3D(Scene scene) {
    }

    /** Raytracing of its own. Shows only while the user has that on, and not with a shader pack. */
    public void rays(Rays rays) {
    }

    /** On the screen, below the HUD unless {@link #layer} says otherwise. */
    public void draw2D(Screen screen) {
    }

    /** Changes the whole picture, see {@link Post}. */
    public void post(Post post) {
    }

    /** When it does. */
    public PostStage postStage() {
        return PostStage.AFTER_EFFECTS;
    }

    /** What it is above and below on the screen. */
    public Layer layer() {
        return Layer.MIDDLE;
    }

    /** For what the player needs to see; Ghost Mode only hides decoration. */
    public boolean showsInGhostMode() {
        return false;
    }

    /** Whether it is a body like a player, which hides what is behind it, rather than light. Reflections show the two differently. */
    public boolean isSolid() {
        return false;
    }

    /** For the menu: sets up what {@link #draw3D} then draws around 0, 0, 0. */
    public void preview(PreviewStage stage) {
    }

    /** Forgets everything, as it was turned on or off or the world changed. */
    public void clear() {
    }
}
