package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.pass.Pass;
import dev.onmikron.renderEngine.raytracing.pass.Shot;
import dev.onmikron.renderEngine.raytracing.pass.Target;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL45;

import java.nio.FloatBuffer;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Rain around the viewer as single drops, instead of the game's pictures of it. The graphics card does all the moving. */
public final class Rain {
    /** Columns to each side that are known, as in rain.vsh. */
    private static final int SIZE = 64;
    /** All of them take 8 frames. */
    private static final int ROWS_A_FRAME = 8;
    private static final int MAX_BODIES = 24;
    private static final int DROPS = 16000;
    private static final int SPLASHES = 2200 * 5;
    private static final int DRIPS = 6000;
    private static final int SPLASHES_ON_BODIES = 40 * 3;
    // As in rain.vsh
    private static final int DROPS_A_BURST = 90;
    private static final int DROPS_A_SPILL = 700;
    private static final int WATER = 4;
    private static final int SOFT = 8;

    private final Pass pass = Pass.of("rain.vsh", "rain.fsh");
    private final int tops = Target.picture(SIZE, SIZE, GL30.GL_RG32F, GL11.GL_NEAREST);
    private final FloatBuffer row = BufferUtils.createFloatBuffer(SIZE * 2);
    private World world;
    private int nextRow;
    /** Drops on the camera, from 0 to 1. */
    private float lens;
    private long lastFrame = System.nanoTime();

    /** @param pool how much water is left on the ground, which goes on dripping */
    public void draw(World world, Shot shot, Target to, int picture, int depth, float pixel, float partialTicks, float pool, float flash, Splashes thrown) {
        float falling = world.getRainStrength(partialTicks);
        updateLens(world, shot, falling);
        boolean drops = Visuals.FALLING.on.get() && falling > 0.0F;
        boolean splashes = Visuals.FALLING.splashes.get() && (falling > 0.0F || pool > 0.0F);
        if (!drops && !splashes) {
            this.world = null;
            if (!thrown.hasDrops()) {
                return;
            }
        } else {
            read(world, shot);
        }
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        int[] block = new int[3];
        float[] inBlock = new float[3];
        for (int i = 0; i < 3; i++) {
            block[i] = (int) Math.floor(shot.viewer[i]);
            inBlock[i] = (float) (shot.viewer[i] - block[i]);
        }
        Vec3 sky = world.getSkyColor(Minecraft.getMinecraft().getRenderViewEntity(), partialTicks);
        // Not from the start of the game: small steps get lost in large numbers.
        double time = System.nanoTime() / 1.0E9D % 512.0D;
        this.pass.begin().texture("uTops", this.tops).texture("uPicture", picture).texture("uDepth", depth).matrix("uView", shot.view)
                .set("uEye", shot.eye).set("uBase", block).set("uInBlock", inBlock).set("uTime", (float) time).set("uPixel", pixel)
                .set("uWind", 1.8F, 0.7F).set("uFlash", flash)
                .set("uSky", new float[]{(float) Math.pow(sky.x, 2.2D), (float) Math.pow(sky.y, 2.2D), (float) Math.pow(sky.z, 2.2D)});
        float amount = VisualPart.share(Visuals.FALLING.amount) * falling;
        if (drops) {
            this.pass.set("uMode", 0).drawShapes(to, Math.round(DROPS * amount));
        }
        if (splashes) {
            this.pass.set("uMode", 1).drawShapes(to, Math.round(SPLASHES * amount));
            this.pass.set("uMode", 2).drawShapes(to, Math.round(DRIPS * Math.max(falling, pool)));
            int bodies = fillBodies(world, shot, partialTicks);
            this.pass.set("uMode", 3).set("uBodyCount", bodies).drawShapes(to, Math.round(SPLASHES_ON_BODIES * bodies * amount));
        }
        if (thrown.hasDrops()) {
            this.pass.set("uMode", 4).vectors("uBursts", thrown.bursts(shot.viewer)).drawShapes(to, thrown.burstCount() * DROPS_A_BURST);
            this.pass.set("uMode", 5).vectors("uSpills", thrown.spills(shot.viewer)).drawShapes(to, thrown.spillCount() * DROPS_A_SPILL);
        }
        this.pass.end();
        GlStateManager.disableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    }

    private int fillBodies(World world, Shot shot, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity viewer = mc.getRenderViewEntity();
        List<EntityLivingBase> near = world.loadedEntityList.stream().filter(EntityLivingBase.class::isInstance).map(EntityLivingBase.class::cast)
                .filter(entity -> !entity.isInvisible() && (entity != viewer || mc.gameSettings.thirdPersonView != 0))
                .filter(entity -> entity.getDistanceSq(shot.viewer[0], shot.viewer[1], shot.viewer[2]) < 16.0D * 16.0D)
                .sorted(Comparator.comparingDouble(entity -> entity.getDistanceSq(shot.viewer[0], shot.viewer[1], shot.viewer[2]))).limit(MAX_BODIES).collect(Collectors.toList());
        float[] bodies = new float[MAX_BODIES * 4];
        for (int i = 0; i < near.size(); i++) {
            EntityLivingBase entity = near.get(i);
            bodies[i * 4] = (float) (entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks - Math.floor(shot.viewer[0]));
            bodies[i * 4 + 1] = (float) (entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks - Math.floor(shot.viewer[1])) + entity.height;
            bodies[i * 4 + 2] = (float) (entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks - Math.floor(shot.viewer[2]));
            bodies[i * 4 + 3] = entity.width * 0.42F;
        }
        this.pass.vectors("uBodies", bodies);
        return near.size();
    }

    // ---------------------------------------------------------------- where it lands

    private void read(World world, Shot shot) {
        int fromX = (int) Math.floor(shot.viewer[0]) - SIZE / 2;
        int fromZ = (int) Math.floor(shot.viewer[2]) - SIZE / 2;
        int rows = world == this.world ? ROWS_A_FRAME : SIZE;
        this.world = world;
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL12.GL_UNPACK_IMAGE_HEIGHT, 0);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < rows; i++) {
            int z = fromZ + this.nextRow++ % SIZE;
            for (int x = fromX; x < fromX + SIZE; x++) {
                pos.set(x, 0, z);
                int height = Numbers.clamp(world.getPrecipitationHeight(pos).getY(), 0, 255);
                int kind = whatFalls(world, pos, height);
                float top = height;
                pos.set(x, height - 1, z);
                Block block = world.getBlockState(pos).getBlock();
                Material material = block.getMaterial();
                if (material.isLiquid()) {
                    top -= 1.0F / 9.0F;
                    kind |= WATER;
                } else if (height > 0) {
                    top -= 1.0F - (float) Numbers.clamp(block.getBlockBoundsMaxY(), 0.0D, 1.0D);
                    kind |= isSoft(material) ? SOFT : 0;
                }
                this.row.put((x & SIZE - 1) * 2, top).put((x & SIZE - 1) * 2 + 1, kind);
            }
            GL45.glTextureSubImage2D(this.tops, 0, 0, z & SIZE - 1, SIZE, 1, GL30.GL_RG, GL11.GL_FLOAT, this.row);
        }
        this.nextRow %= SIZE;
    }

    private static boolean isSoft(Material material) {
        return material == Material.grass || material == Material.ground || material == Material.sand || material == Material.cloth
                || material == Material.leaves || material == Material.snow || material == Material.craftedSnow || material == Material.sponge;
    }

    /** As EntityRenderer#renderRainSnow decides it: 0 nothing, 1 rain, 2 snow. */
    static int whatFalls(World world, BlockPos.MutableBlockPos pos, int height) {
        BiomeGenBase biome = world.getBiomeGenForCoords(pos);
        if (!RenderEngine.host().falls(biome.canRain() || biome.getEnableSnow())) {
            return 0;
        }
        pos.set(pos.getX(), height, pos.getZ());
        float temperature = world.getWorldChunkManager().getTemperatureAtHeight(biome.getFloatTemperature(pos));
        return RenderEngine.host().isRain(temperature >= 0.15F) ? 1 : 2;
    }

    // ---------------------------------------------------------------- on the camera

    private void updateLens(World world, Shot shot, float falling) {
        long now = System.nanoTime();
        float seconds = Math.min(1.0F, (now - this.lastFrame) / 1.0E9F);
        this.lastFrame = now;
        boolean wet = false;
        if (Visuals.FALLING.lens.get() && falling > 0.0F) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            pos.set((int) Math.floor(shot.viewer[0] + shot.eye[0]), 0, (int) Math.floor(shot.viewer[2] + shot.eye[2]));
            int height = world.getPrecipitationHeight(pos).getY();
            wet = shot.viewer[1] + shot.eye[1] > height && whatFalls(world, pos, Numbers.clamp(height, 0, 255)) == 1;
        }
        this.lens = Visuals.FALLING.lens.get() ? Numbers.clamp(this.lens + (wet ? seconds / 2.5F : -seconds / 4.0F), 0.0F, 1.0F) : 0.0F;
    }

    public float getLens() {
        return this.lens;
    }

    public void delete() {
        this.pass.delete();
        GL11.glDeleteTextures(this.tops);
    }
}
