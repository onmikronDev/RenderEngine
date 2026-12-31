package dev.onmikron.renderEngine.gl;

import com.google.common.io.ByteStreams;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.io.IOException;
import java.io.InputStream;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

public final class ShaderProgram {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Shader");
    private static final String SHADER_BASE = "/assets/renderengine/shaders/";

    private final int programId;
    private final Map<String, Integer> uniformCache = new HashMap<>();

    public ShaderProgram(String vertexName, String fragmentName) {
        String vertSource = readResource(SHADER_BASE + vertexName);
        String fragSource = readResource(SHADER_BASE + fragmentName);

        if (vertSource == null || fragSource == null) {
            this.programId = 0;
            return;
        }

        int vertId = compileShader(GL20.GL_VERTEX_SHADER, vertSource, vertexName);
        int fragId = compileShader(GL20.GL_FRAGMENT_SHADER, fragSource, fragmentName);
        if (vertId == 0 || fragId == 0) {
            if (vertId != 0) GL20.glDeleteShader(vertId);
            if (fragId != 0) GL20.glDeleteShader(fragId);
            this.programId = 0;
            return;
        }

        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vertId);
        GL20.glAttachShader(program, fragId);
        GL20.glLinkProgram(program);

        GL20.glDetachShader(program, vertId);
        GL20.glDetachShader(program, fragId);
        GL20.glDeleteShader(vertId);
        GL20.glDeleteShader(fragId);

        if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(program, 4096);
            LOGGER.error("Failed to link shader program ({} + {}):\n{}", vertexName, fragmentName, log);
            GL20.glDeleteProgram(program);
            this.programId = 0;
            return;
        }

        this.programId = program;
    }

    public boolean isValid() {
        return this.programId != 0;
    }

    public void bind() {
        if (isValid()) {
            GL20.glUseProgram(this.programId);
        }
    }

    public static void unbind() {
        GL20.glUseProgram(0);
    }

    private int getUniformLocation(String name) {
        return isValid() ? this.uniformCache.computeIfAbsent(name, key -> GL20.glGetUniformLocation(this.programId, key)) : -1;
    }

    public void setUniform1f(String name, float v0) {
        int loc = getUniformLocation(name);
        if (loc >= 0) {
            GL20.glUniform1f(loc, v0);
        }
    }

    public void setUniform2f(String name, float v0, float v1) {
        int loc = getUniformLocation(name);
        if (loc >= 0) {
            GL20.glUniform2f(loc, v0, v1);
        }
    }

    public void setUniform3f(String name, float v0, float v1, float v2) {
        int loc = getUniformLocation(name);
        if (loc >= 0) {
            GL20.glUniform3f(loc, v0, v1, v2);
        }
    }

    public void setUniform4f(String name, float v0, float v1, float v2, float v3) {
        int loc = getUniformLocation(name);
        if (loc >= 0) {
            GL20.glUniform4f(loc, v0, v1, v2, v3);
        }
    }

    public void setUniform1i(String name, int v0) {
        int loc = getUniformLocation(name);
        if (loc >= 0) {
            GL20.glUniform1i(loc, v0);
        }
    }

    /** @param matrix 16 values, column after column */
    public void setUniformMatrix4(String name, FloatBuffer matrix) {
        int loc = getUniformLocation(name);
        if (loc >= 0) {
            GL20.glUniformMatrix4fv(loc, false, matrix);
        }
    }

    public void color(String name, int argb) {
        float a = ((argb >>> 24) & 0xFF) / 255.0F;
        float r = ((argb >>> 16) & 0xFF) / 255.0F;
        float g = ((argb >>> 8) & 0xFF) / 255.0F;
        float b = (argb & 0xFF) / 255.0F;
        setUniform4f(name, r, g, b, a);
    }

    private static int compileShader(int type, String source, String name) {
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shader, 4096);
            LOGGER.error("Failed to compile shader {}:\n{}", name, log);
            GL20.glDeleteShader(shader);
            return 0;
        }
        return shader;
    }

    private static String readResource(String path) {
        try (InputStream stream = ShaderProgram.class.getResourceAsStream(path)) {
            if (stream == null) {
                LOGGER.error("Shader resource not found: {}", path);
                return null;
            }
            return new String(ByteStreams.toByteArray(stream), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.error("Failed to read shader resource: {}", path, e);
            return null;
        }
    }
}
