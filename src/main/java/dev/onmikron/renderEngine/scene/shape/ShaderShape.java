package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.scene.light.AuraLight;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A square that a shader of your own colors, in the world ({@link dev.onmikron.renderEngine.scene.Scene#shader Scene#shader}) or on the screen ({@link dev.onmikron.renderEngine.screen.Screen#shader Screen#shader}):
 *
 * <pre>scene.shader("example/portal.fsh", x, y, z, 1.5D).flat().set("uPower", 0.8F);</pre>
 *
 * The file is in assets/renderengine/shaders. It gets, if it names them: {@code varying vec2 vUv}, the place from 0 to 1 with 0 at
 * the lower left in the world and the upper left on the screen, and the uniforms {@code uColor}, {@code uSecond}
 * ({@link RenderStyle}, unless told otherwise), {@code uTime} in seconds and {@code uAspect}, its width by its height.
 */
public final class ShaderShape extends Drawn<ShaderShape> {
    private static final WorldPlane GROUND = WorldPlane.fromRotation(0.0F, 90.0F);
    private static final Map<String, ShaderProgram> SHADERS = new HashMap<>();

    private final String shader;
    /** Four corners from the lower left on, or null for a square around its middle that {@link #facing} turns. */
    private float[] corners;
    private float x;
    private float y;
    private float z;
    private float reach;
    private WorldPlane facing;
    private float aspect = 1.0F;
    private final List<Consumer<ShaderProgram>> values = new ArrayList<>();
    private int color = RenderStyle.color();
    private int second = RenderStyle.second();
    private Material material = Material.PAINT;
    private boolean throughWalls;

    private ShaderShape(String shader) {
        this.shader = shader;
    }

    public static ShaderShape around(String shader, float x, float y, float z, float reach) {
        ShaderShape shape = new ShaderShape(shader);
        shape.x = x;
        shape.y = y;
        shape.z = z;
        shape.reach = reach;
        shape.facing = WorldProjection.camera();
        return shape;
    }

    public static ShaderShape between(String shader, float[] corners, float aspect) {
        ShaderShape shape = new ShaderShape(shader);
        shape.corners = corners;
        shape.aspect = aspect;
        return shape;
    }

    /** Lies on the ground instead of facing the viewer. */
    public ShaderShape flat() {
        return facing(GROUND);
    }

    /** Lies in a plane that is turned like that one. */
    public ShaderShape facing(WorldPlane plane) {
        this.facing = plane;
        return this;
    }

    /** {@code uColor}. */
    public ShaderShape color(int argb) {
        this.color = argb;
        return this;
    }

    /** {@code uColor} and {@code uSecond}. */
    public ShaderShape colors(int argb, int second) {
        this.second = second;
        return color(argb);
    }

    public ShaderShape set(String name, float value) {
        this.values.add(program -> program.setUniform1f(name, value));
        return this;
    }

    public ShaderShape set(String name, float x, float y) {
        this.values.add(program -> program.setUniform2f(name, x, y));
        return this;
    }

    public ShaderShape set(String name, float x, float y, float z) {
        this.values.add(program -> program.setUniform3f(name, x, y, z));
        return this;
    }

    /** Also shows behind blocks. */
    public ShaderShape throughWalls() {
        this.throughWalls = true;
        return this;
    }

    /** Shines instead of covering what is behind it. */
    public ShaderShape light() {
        this.material = Material.LIGHT;
        return this;
    }

    /** Nothing happens if the shader does not work here, which is in the log then. */
    public void draw() {
        if (isPlain()) {
            drawPlain();
            return;
        }
        float[] middle = {this.x, this.y, this.z};
        float far = this.reach;
        if (this.corners != null) {
            for (int i = 0; i < 3; i++) {
                middle[i] = (this.corners[i] + this.corners[i + 3] + this.corners[i + 6] + this.corners[i + 9]) / 4.0F;
                far = Math.max(far, Math.abs(this.corners[i] - middle[i]));
            }
        }
        draw(middle[0], middle[1], middle[2], far, this::drawPlain);
    }

    private void drawPlain() {
        ShaderProgram program = SHADERS.computeIfAbsent(this.shader, name -> new ShaderProgram("scene/shape.vsh", name));
        if (!program.isValid()) {
            return;
        }
        Batch.setUp();
        this.material.apply();
        if (this.throughWalls) {
            GlStateManager.disableDepth();
        } else {
            GlStateManager.enableDepth();
        }
        program.bind();
        program.color("uColor", this.color);
        program.color("uSecond", this.second);
        program.setUniform1f("uTime", AuraLight.time());
        program.setUniform1f("uAspect", this.aspect);
        this.values.forEach(value -> value.accept(program));
        WorldPlane plane = this.corners == null ? this.facing.at(this.x, this.y, this.z) : null;
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < 4; i++) {
            float right = i == 1 || i == 2 ? 1.0F : 0.0F;
            float up = i < 2 ? 0.0F : 1.0F;
            GL11.glTexCoord2f(right, up);
            if (plane == null) {
                GL11.glVertex3f(this.corners[i * 3], this.corners[i * 3 + 1], this.corners[i * 3 + 2]);
            } else {
                plane.vertex((right * 2.0F - 1.0F) * this.reach, (up * 2.0F - 1.0F) * this.reach, 0.0F);
            }
        }
        GL11.glEnd();
        ShaderProgram.unbind();
    }
}
