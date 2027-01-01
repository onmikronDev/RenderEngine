package dev.onmikron.renderEngine.world;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.camera.CameraMatrices;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.scene.light.Lamp;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;
import dev.onmikron.renderEngine.setting.Setting;
import dev.onmikron.renderEngine.util.Buffers;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What the program of the blocks does without raytracing and without a shader pack: the light of {@link dev.onmikron.renderEngine.scene.Scene#lamp Scene#lamp}, and wind.
 * Both are off until the user turns them on, and then cost only the graphics card, as nothing of the world is built again.
 */
public final class BlockStyle {
    public static final BooleanSetting LAMPS = new BooleanSetting("Lamps on blocks", false);
    public static final NumberSetting LAMP_STRENGTH = new NumberSetting("Lamp strength", 100.0D, 25.0D, 200.0D, 5.0D);
    public static final BooleanSetting WIND = new BooleanSetting("Wind on blocks", false);
    public static final NumberSetting WIND_STRENGTH = new NumberSetting("Wind strength", 100.0D, 25.0D, 200.0D, 5.0D);
    public static final List<Setting<?>> SETTINGS = ImmutableList.of(LAMPS, LAMP_STRENGTH, WIND, WIND_STRENGTH);

    /** As many as the program has. */
    private static final int MOST = 16;
    /** The alpha of what sways, which is as good as none missing. The program knows it by that. */
    private static final int LEAVES = 252;
    private static final int PLANT = 250;
    private static final int WATER = 248;
    /** Integers of one corner without a shader pack: place, color, texture and light. */
    private static final int CORNER = 7;
    private static final int COLOR_AT = 3;
    /** The waves repeat after so many blocks. */
    private static final double REPEAT = 1024.0D;
    private static final double REPEAT_SECONDS = 3600.0D;

    private static final FloatBuffer TO_WORLD = BufferUtils.createFloatBuffer(16);
    private static final FloatBuffer FROM_WORLD = BufferUtils.createFloatBuffer(16);
    private static final float[] VIEW = new float[16];
    private static final float[] PROJECTION = new float[16];

    /** Of the last picture, as effects are drawn after the blocks. */
    private static List<Lamp> lamps = ImmutableList.of();
    /** Whether the raytracing does all of this itself. */
    private static boolean traced;

    private BlockStyle() {
    }

    /** When the effects are done. */
    public static void next(List<Lamp> all, boolean byRays) {
        traced = byRays;
        lamps = all;
    }

    /** Whether the blocks need the program for it. */
    public static boolean isNeeded() {
        return isLit() || isWindy();
    }

    private static boolean isLit() {
        return LAMPS.get() && !traced && !lamps.isEmpty();
    }

    private static boolean isWindy() {
        return WIND.get() && !traced;
    }

    /** Once a picture, with the camera's matrices set. */
    public static void send(ShaderProgram program) {
        boolean lit = isLit();
        boolean windy = isWindy();
        program.setUniform1f("Wind", windy ? WIND_STRENGTH.getFloat() / 100.0F : 0.0F);
        if (!lit) {
            program.setUniform1i("Lamps", 0);
        }
        if (!lit && !windy) {
            return;
        }
        CameraMatrices.read(VIEW, PROJECTION);
        RenderManager eye = Minecraft.getMinecraft().getRenderManager();
        if (windy) {
            Buffers.write(FROM_WORLD, VIEW);
            CameraMatrices.invert(VIEW, TO_WORLD);
            program.setUniformMatrix4("ToWorld", TO_WORLD);
            program.setUniformMatrix4("FromWorld", FROM_WORLD);
            program.setUniform3f("Eye", part(eye.viewerPosX), (float) eye.viewerPosY, part(eye.viewerPosZ));
            program.setUniform1f("Seconds", (float) (System.nanoTime() / 1.0E9D % REPEAT_SECONDS));
        }
        if (lit) {
            List<Lamp> near = lamps;
            if (near.size() > MOST) {
                Vec3 at = new Vec3(eye.viewerPosX, eye.viewerPosY, eye.viewerPosZ);
                near = near.stream().sorted(Comparator.comparingDouble(lamp -> lamp.middle().squareDistanceTo(at) / Math.max(0.01F, lamp.strength())))
                        .limit(MOST).collect(Collectors.toList());
            }
            program.setUniform1i("Lamps", near.size());
            for (int i = 0; i < near.size(); i++) {
                send(program, i, near.get(i), eye);
            }
        }
    }

    private static void send(ShaderProgram program, int at, Lamp lamp, RenderManager eye) {
        float x = (float) (lamp.middle().x - eye.viewerPosX);
        float y = (float) (lamp.middle().y - eye.viewerPosY);
        float z = (float) (lamp.middle().z - eye.viewerPosZ);
        program.setUniform3f("LampAt[" + at + "]", VIEW[0] * x + VIEW[4] * y + VIEW[8] * z + VIEW[12],
                VIEW[1] * x + VIEW[5] * y + VIEW[9] * z + VIEW[13], VIEW[2] * x + VIEW[6] * y + VIEW[10] * z + VIEW[14]);
        float strength = lamp.strength() * LAMP_STRENGTH.getFloat() / 100.0F;
        int rgb = lamp.color();
        program.setUniform3f("LampColor[" + at + "]", (rgb >> 16 & 0xFF) / 255.0F * strength, (rgb >> 8 & 0xFF) / 255.0F * strength, (rgb & 0xFF) / 255.0F * strength);
    }

    private static float part(double place) {
        return (float) (place - Math.floor(place / REPEAT) * REPEAT);
    }

    // ---------------------------------------------------------------- while a section is built, on any thread

    /** RenderChunk, after each block: marks the corners that sway. @param first how many corners there were before it */
    public static void mark(IBlockState state, WorldRenderer to, int first, int blockY) {
        int count = to.getVertexCount();
        Block block = state.getBlock();
        // A shader pack does it its own way, with more numbers for each corner.
        if (count == first || to.getVertexFormat().getIntegerSize() != CORNER) {
            return;
        }
        boolean leaves = block instanceof BlockLeaves;
        boolean plant = block instanceof BlockBush && !(block instanceof BlockLilyPad);
        boolean water = block instanceof BlockLiquid && block.getMaterial() == Material.water;
        if (!leaves && !plant && !water) {
            return;
        }
        // The upper half moves along with the top of the lower one.
        boolean whole = leaves || block instanceof BlockDoublePlant && state.getValue(BlockDoublePlant.HALF) == BlockDoublePlant.EnumBlockHalf.UPPER;
        float above = whole ? Float.NEGATIVE_INFINITY : (blockY & 15) + 0.1F;
        int alpha = leaves ? LEAVES : plant ? PLANT : WATER;
        ByteBuffer corners = to.getByteBuffer();
        for (int corner = first; corner < count; corner++) {
            int at = corner * CORNER * Integer.BYTES;
            if (corners.getFloat(at + Float.BYTES) > above) {
                // Red, green, blue and alpha are a byte each, in this order.
                corners.put(at + COLOR_AT * Integer.BYTES + 3, (byte) alpha);
            }
        }
    }
}
