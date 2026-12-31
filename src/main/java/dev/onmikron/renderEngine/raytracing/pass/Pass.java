package dev.onmikron.renderEngine.raytracing.pass;

import com.google.common.io.ByteStreams;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL45C;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * A shader that fills a whole picture. Belongs to the graphics context it was made in, which need not be the game's: so
 * it uses nothing of the game, and leaves the bound textures below unit {@link #FIRST_UNIT} alone.
 */
public final class Pass {
    /** The game keeps track of what it has bound to the ones below. */
    private static final int FIRST_UNIT = 16;
    private static final String FOLDER = "/assets/renderengine/shaders/raytracing/";
    /** Before the names of shaders that effects bring. */
    static final String OWN_FOLDER = "/assets/renderengine/shaders/";

    private final int program;
    private final Map<String, Integer> places = new HashMap<>();
    private int units;

    /** @param parts files that make up the fragment shader together */
    public Pass(String... parts) {
        this("screen.vsh", parts);
    }

    /** One that draws shapes of its own instead of filling the picture. */
    public static Pass of(String vertex, String... parts) {
        return new Pass(vertex, parts);
    }

    private Pass(String vertexFile, String[] parts) {
        StringBuilder source = new StringBuilder();
        for (String part : parts) {
            if (part.startsWith("/")) {
                // Errors in it are then counted from its own first line.
                source.append("\n#line 1\n");
            }
            // Only the first one says which version it is all written in.
            String text = read(part);
            source.append(source.length() == 0 || !text.startsWith("#version") ? text : text.substring(text.indexOf('\n')));
        }
        int vertex = compile(GL20C.GL_VERTEX_SHADER, read(vertexFile), vertexFile);
        int fragment = compile(GL20C.GL_FRAGMENT_SHADER, source.toString(), parts[parts.length - 1]);
        this.program = GL20C.glCreateProgram();
        GL20C.glAttachShader(this.program, vertex);
        GL20C.glAttachShader(this.program, fragment);
        GL20C.glLinkProgram(this.program);
        GL20C.glDeleteShader(vertex);
        GL20C.glDeleteShader(fragment);
        if (GL20C.glGetProgrami(this.program, GL20C.GL_LINK_STATUS) == GL11C.GL_FALSE) {
            throw new IllegalStateException(parts[parts.length - 1] + ": " + GL20C.glGetProgramInfoLog(this.program, 4096));
        }
    }

    private static int compile(int type, String source, String name) {
        int shader = GL20C.glCreateShader(type);
        GL20C.glShaderSource(shader, source);
        GL20C.glCompileShader(shader);
        if (GL20C.glGetShaderi(shader, GL20C.GL_COMPILE_STATUS) == GL11C.GL_FALSE) {
            throw new IllegalStateException(name + ": " + GL20C.glGetShaderInfoLog(shader, 4096));
        }
        return shader;
    }

    private static String read(String name) {
        try (InputStream stream = Pass.class.getResourceAsStream(name.startsWith("/") ? name : FOLDER + name)) {
            if (stream == null) {
                throw new IllegalStateException("No shader " + name);
            }
            return new String(ByteStreams.toByteArray(stream), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(name, e);
        }
    }

    public Pass begin() {
        GL20C.glUseProgram(this.program);
        this.units = 0;
        return this;
    }

    private int place(String name) {
        return this.places.computeIfAbsent(name, key -> GL20C.glGetUniformLocation(this.program, key));
    }

    public Pass texture(String name, int texture) {
        int unit = FIRST_UNIT + this.units++;
        GL45C.glBindTextureUnit(unit, texture);
        GL20C.glUniform1i(place(name), unit);
        return this;
    }

    public Pass set(String name, float value) {
        GL20C.glUniform1f(place(name), value);
        return this;
    }

    public Pass set(String name, float x, float y) {
        GL20C.glUniform2f(place(name), x, y);
        return this;
    }

    public Pass set(String name, float[] xyz) {
        GL20C.glUniform3f(place(name), xyz[0], xyz[1], xyz[2]);
        return this;
    }

    public Pass set(String name, int value) {
        GL20C.glUniform1i(place(name), value);
        return this;
    }

    public Pass set(String name, boolean value) {
        return set(name, value ? 1 : 0);
    }

    public Pass set(String name, int[] xyz) {
        GL20C.glUniform3i(place(name), xyz[0], xyz[1], xyz[2]);
        return this;
    }

    public Pass matrix(String name, float[] matrix) {
        GL20C.glUniformMatrix4fv(place(name), false, matrix);
        return this;
    }

    public Pass vectors(String name, float[] values) {
        GL20C.glUniform4fv(place(name), values);
        return this;
    }

    Pass all(Uniforms values) {
        values.each((name, value) -> {
            if (value instanceof Float) {
                set(name, (Float) value);
            } else if (value instanceof Integer) {
                set(name, (Integer) value);
            } else if (value instanceof Boolean) {
                set(name, (Boolean) value);
            } else if (value instanceof int[]) {
                set(name, (int[]) value);
            } else if (value instanceof float[]) {
                float[] v = (float[]) value;
                if (v.length == 2) {
                    set(name, v[0], v[1]);
                } else if (v.length == 3) {
                    set(name, v);
                } else {
                    vectors(name, v);
                }
            } else {
                throw new IllegalArgumentException(name);
            }
        });
        return this;
    }

    public void draw(Target target) {
        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, target.framebuffer);
        GL11C.glViewport(0, 0, target.width, target.height);
        fill();
    }

    /** So many squares of two triangles. Can be repeated with other values until {@link #end}. */
    public void drawShapes(Target target, int count) {
        if (count > 0) {
            GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, target.framebuffer);
            GL11C.glViewport(0, 0, target.width, target.height);
            GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, count * 6);
        }
    }

    public void fill() {
        GL11C.glDrawArrays(GL11C.GL_TRIANGLES, 0, 3);
        end();
    }

    public void end() {
        for (int i = 0; i < this.units; i++) {
            GL45C.glBindTextureUnit(FIRST_UNIT + i, 0);
        }
    }

    public void delete() {
        GL20C.glDeleteProgram(this.program);
    }
}
