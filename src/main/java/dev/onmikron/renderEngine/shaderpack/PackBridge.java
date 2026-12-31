package dev.onmikron.renderEngine.shaderpack;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.src.Config;
import net.optifine.shaders.Program;
import net.optifine.shaders.Shaders;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.IntBuffer;

/**
 * The only way from our drawing to the shader packs of OptiFine, as the VisualsBridge is to the raytracing. Whoever has to know
 * whether a pack is on, or wants something of it, asks here.
 */
public final class PackBridge {
    /** OptiFine keeps it to itself. */
    private static final VarHandle DEPTHS = depths();

    private PackBridge() {
    }

    private static VarHandle depths() {
        try {
            return MethodHandles.privateLookupIn(Shaders.class, MethodHandles.lookup()).findStaticVarHandle(Shaders.class, "dfbDepthTextures", IntBuffer.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    /** Whether a shader pack draws the world. It does so on pictures of its own, with programs of its own. */
    public static boolean isOn() {
        return Config.isShaders();
    }

    /** Changes when a pack is loaded or taken away: what was prepared for drawing before is of no use any more. */
    public static int version() {
        return Shaders.countResetDisplayLists;
    }

    /** What the pack draws with now, or nothing. Display lists differ by it, as a program can hold the alpha test. */
    public static String drawing() {
        return isOn() ? Shaders.activeProgram.getName() + Shaders.isRenderingWorld : "";
    }

    /** Takes the pack's program away, so that ours decides about everything. @return what {@link #giveBack} needs */
    public static Object take() {
        if (!isOn()) {
            return null;
        }
        Program program = Shaders.activeProgram;
        Shaders.useProgram(Shaders.ProgramNone);
        return program;
    }

    public static void giveBack(Object taken) {
        if (taken != null) {
            Shaders.useProgram((Program) taken);
        }
    }

    /** The texture with how far away everything in the finished picture is. */
    public static int depth() {
        try {
            return ((IntBuffer) DEPTHS.get()).get(0);
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    /** How much closer than it is a pack says the hand is. */
    public static float handDepth() {
        return Shaders.configHandDepthMul;
    }

    /** The theme's color as red, green and blue from 0 to 1. A pack gets it as {@code uniform vec3 engineColor}. */
    public static float[] color() {
        int rgb = RenderStyle.color();
        return new float[]{(rgb >> 16 & 0xFF) / 255.0F, (rgb >> 8 & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F};
    }

    /** Where the middle of the {@link dev.onmikron.renderEngine.Host#target Host#target} is, seen from the camera, and nothing without one: {@code uniform vec3 engineTarget}. */
    public static float[] target(double cameraX, double cameraY, double cameraZ) {
        EntityLivingBase target = RenderEngine.host().target();
        return target == null ? new float[3] : new float[]{(float) (target.posX - cameraX),
                (float) (target.posY + target.height / 2.0F - cameraY), (float) (target.posZ - cameraZ)};
    }

    /** What is left of the player's health, from 0 to 1: {@code uniform float engineHealth}. */
    public static float health() {
        EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
        return player == null ? 1.0F : Math.min(1.0F, player.getHealth() / player.getMaxHealth());
    }

    public static void behind(float red, float green, float blue) {
        if (isOn()) {
            Shaders.setClearColor(red, green, blue, 0.0F);
        }
    }

    public static void fog(float red, float green, float blue) {
        if (isOn()) {
            Shaders.setFogColor(red, green, blue);
        }
    }
}
