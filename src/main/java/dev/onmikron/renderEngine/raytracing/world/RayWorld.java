package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.fog.FogRenderer;
import dev.onmikron.renderEngine.raytracing.Rays;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.raytracing.pass.Shot;
import dev.onmikron.renderEngine.raytracing.pass.Uniforms;
import dev.onmikron.renderEngine.scene.light.Lamp;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.List;

/** What the {@link dev.onmikron.renderEngine.raytracing.pass.Tracer Tracer} has to know of the game for shadows and reflections: blocks, light, weather and who is near. */
public final class RayWorld {
    /** Chunks a frame looks at anew for where rain and snow fall. All of them take 64 frames. */
    private static final int COLUMNS_A_FRAME = 4;
    private static final float SECONDS_TO_WET = 6.0F;
    private static final float SECONDS_TO_DRY = 25.0F;
    /** Until puddles are as large as they get, and until the last one is gone. */
    private static final float SECONDS_TO_FILL = 60.0F;
    private static final float SECONDS_TO_EMPTY = 120.0F;
    private static final float FLASH_SECONDS = 0.35F;
    private static final double SHADOW_RANGE = 48.0D;
    private static final int MAX_BODIES = 24;
    /** As in shadow.fsh. */
    private static final int MAX_BOXES = 48;
    /** As in light.fsh. */
    private static final int MAX_GLOWS = 16;

    private final RayBlocks blocks = new RayBlocks();
    private int nextColumn;
    private World lastWorld;
    private int worlds;
    private float wet;
    private float pool;
    private final Figures figures = new Figures();
    /** Of this frame, see {@link #fillBodies}. */
    private float[] boxes = new float[0];
    private float[] boxColors = new float[0];
    private int boxCount;
    private float flash;
    /** What modules let glow in the last picture. */
    private List<Lamp> lamps = List.of();
    private long lastFrame = System.nanoTime();

    /** For a tracer that has nothing yet. */
    public void sendAll() {
        this.blocks.sendAll();
    }

    public void setLamps(List<Lamp> lamps) {
        this.lamps = lamps;
    }

    /** Every frame, also when no shot is taken. */
    public void update(World world, float partialTicks) {
        long now = System.nanoTime();
        float seconds = Math.min(1.0F, (now - this.lastFrame) / 1.0E9F);
        this.lastFrame = now;
        float rain = world.getRainStrength(partialTicks);
        if (world != this.lastWorld) {
            this.lastWorld = world;
            this.worlds++;
            this.blocks.setWorld(world);
            this.wet = rain;
            this.pool = rain * 0.5F;
            this.flash = 0.0F;
        }
        this.wet = rain > this.wet ? Math.min(rain, this.wet + seconds / SECONDS_TO_WET) : Math.max(rain, this.wet - seconds / SECONDS_TO_DRY);
        this.pool = rain > this.pool ? Math.min(rain, this.pool + seconds / SECONDS_TO_FILL) : Math.max(rain, this.pool - seconds / SECONDS_TO_EMPTY);
        boolean strikes = Visuals.WEATHER.thunder.get() && world.getLastLightningBolt() > 0;
        this.flash = strikes ? 1.0F : Math.max(0.0F, this.flash - seconds / FLASH_SECONDS);
    }

    /** How much water is on the ground, from 0 to 1. */
    public float getPool() {
        return this.pool;
    }

    /** The same as far as reflections show it. */
    public float getPuddles() {
        return Visuals.WEATHER.puddles(this.pool);
    }

    public float getFlash() {
        return this.flash;
    }

    public int getWorlds() {
        return this.worlds;
    }

    /** Says what to draw. The blocks for it come with {@link #collect}. */
    public void describe(Shot shot, World world, float pixel, float partialTicks, float time, boolean hasLava, List<Rays.Custom> own) {
        shot.shadows = null;
        shot.reflections = null;
        shot.light = null;
        shot.seen = null;
        shot.own = List.of();
        if (!Visuals.RAYS.get()) {
            return;
        }
        fillBodies(shot, world, partialTicks);
        Uniforms sun = new Uniforms();
        float power = light(sun, world, partialTicks);
        if (Visuals.SUN.on.get() && Visuals.SUN.strength.getInt() > 0 && power > 0.0F) {
            shot.shadows = new Uniforms().set("uRays", switch (Visuals.QUALITY.getValue()) {
                // Only for the edges of shadows, so they may be many.
                case "Low" -> 2;
                case "Medium" -> 4;
                case "High" -> 8;
                default -> 16;
            });
            sun.each(shot.shadows::set);
            shot.shadows.set("uBoxes", this.boxes).set("uBoxCount", this.boxCount);
        }
        describeLight(shot, world, partialTicks);
        Reflections all = new Reflections(this.wet, this.pool, this.blocks.hasGlass(), hasLava);
        Visuals.parts().forEach(part -> part.reflect(all));
        Entity viewer = Minecraft.getMinecraft().getRenderViewEntity();
        boolean reflects = all.isWanted() && (viewer == null || !viewer.isInsideOfMaterial(Material.water));
        if (reflects || !own.isEmpty()) {
            shot.seen = all.values.set("uBoxes", this.boxes).set("uBoxColors", this.boxColors).set("uBoxCount", this.boxCount)
                    .set("uFalling", world.getRainStrength(partialTicks)).set("uTime", time).set("uPixel", pixel);
            sun.each(shot.seen::set);
            sky(shot.seen, world, partialTicks);
            shot.reflections = reflects ? shot.seen : null;
            shot.own = own.stream().map(custom -> new Shot.Own(custom.shader(), valuesOf(custom, shot))).toList();
            shot.hasOwn |= !own.isEmpty();
        }
    }

    /** Places are counted from the block the viewer is in, as everything there. */
    private static Uniforms valuesOf(Rays.Custom custom, Shot shot) {
        Uniforms out = new Uniforms();
        custom.each((name, value) -> out.set(name, value instanceof Vec3 at ? new float[]{(float) (at.x - Math.floor(shot.viewer[0])),
                (float) (at.y - Math.floor(shot.viewer[1])), (float) (at.z - Math.floor(shot.viewer[2]))} : value));
        return out;
    }

    public void collect(Shot shot, World world) {
        if (!Visuals.RAYS.get()) {
            shot.clearBlocks();
            return;
        }
        this.blocks.collect(shot);
        if (this.wet > 0.0F || this.pool > 0.0F) {
            collectFalls(shot, world);
        }
    }

    // ---------------------------------------------------------------- light

    /** @return how strong the sun or the moon is */
    private static float light(Uniforms out, World world, float partialTicks) {
        double angle = world.getCelestialAngle(partialTicks) * Math.PI * 2.0D;
        double up = Math.cos(angle);
        boolean day = up >= 0.0D;
        // The game's sun goes straight overhead. A little to the side of it shadows are never quite below things.
        double[] way = {day ? -Math.sin(angle) : Math.sin(angle), Math.abs(up), 0.28D};
        double length = Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
        float[] sun = {(float) (way[0] / length), (float) (way[1] / length), (float) (way[2] / length)};
        float high = smooth(0.03F, 0.2F, sun[1]);
        float warm = 1.0F - smooth(0.05F, 0.5F, sun[1]);
        float power = world.provider.getHasNoSky() ? 0.0F : high * (1.0F - 0.95F * world.getRainStrength(partialTicks)) * (day ? 1.0F : 0.6F);
        float strength = VisualPart.share(Visuals.SUN.strength);
        float[] lit = day ? new float[]{1.1F + 0.1F * warm, 1.06F - 0.05F * warm, 0.98F - 0.2F * warm} : new float[]{1.12F, 1.17F, 1.3F};
        float[] dark = day ? new float[]{0.36F, 0.41F, 0.53F} : new float[]{0.4F, 0.44F, 0.55F};
        for (int i = 0; i < 3; i++) {
            lit[i] = 1.0F + (lit[i] - 1.0F) * strength;
            dark[i] = 1.0F + (dark[i] - 1.0F) * strength;
        }
        out.set("uSunDir", sun).set("uSun", day ? power : 0.0F).set("uPower", power).set("uLit", lit).set("uDark", dark)
                .set("uFog", RenderEngine.fog().getRange().clone());
        return power;
    }

    /** Light from blocks and lamps around, from what modules let glow, and the sun in the air. */
    private void describeLight(Shot shot, World world, float partialTicks) {
        List<Lamp> lamps = this.lamps;
        boolean bounce = Visuals.LIGHT.bounce.getInt() > 0;
        boolean hasSky = !world.provider.getHasNoSky();
        double angle = world.getCelestialAngle(partialTicks) * Math.PI * 2.0D;
        float up = (float) Math.cos(angle);
        float[] air = airColor(world, partialTicks);
        boolean beams = Visuals.LIGHT.beams.getInt() > 0 && up > 0.0F && air[0] > 0.0F;
        if (!bounce && !beams && lamps.isEmpty()) {
            return;
        }
        Uniforms light = new Uniforms();
        light(light, world, partialTicks);
        float rain = world.getRainStrength(partialTicks);
        float day = smooth(-0.12F, 0.12F, up);
        Vec3 top = world.getSkyColor(Minecraft.getMinecraft().getRenderViewEntity(), partialTicks);
        Vec3 fog = world.getFogColor(partialTicks);
        double[] tops = {top.x, top.y, top.z};
        double[] edges = {fog.x, fog.y, fog.z};
        // The game darkens the night by itself, so light is as strong as by day, only of another color.
        float[] even = {0.42F, 0.47F, 0.56F};
        float[] sun = new float[3];
        float[] sky = new float[3];
        float[] edge = new float[3];
        for (int i = 0; i < 3; i++) {
            sun[i] = air[i] / (up >= 0.0F ? 1.0F : 0.07F) * (1.0F - rain * 0.5F) * (up >= 0.0F ? 0.95F : 0.5F);
            sky[i] = hasSky ? (float) (0.6D * even[i] + 0.4D * Math.pow(tops[i], 2.2D) * day + 0.4D * even[i] * (1.0D - day)) : 0.7F;
            edge[i] = hasSky ? (float) (0.6D * even[i] + 0.4D * Math.pow(edges[i], 2.2D) * day + 0.4D * even[i] * (1.0D - day)) : 0.7F;
        }
        int rays = switch (Visuals.QUALITY.getValue()) {
            case "Low", "Medium" -> 1;
            case "High" -> 2;
            default -> 4;
        };
        shot.light = light.set("uRays", bounce ? rays : 0).set("uBounce", VisualPart.share(Visuals.LIGHT.bounce)).set("uCorners", VisualPart.share(Visuals.LIGHT.corners) * 0.5F).set("uAir", beams)
                .set("uSunLight", sun).set("uSkyLight", sky).set("uEdgeLight", edge)
                .set("uLavaLight", Visuals.LAVA.on.get() ? VisualPart.share(Visuals.LAVA.glow) : 1.0F);
        // As the game has made the picture darker, unless the night is as bright as the day with full bright.
        fillLamps(shot, lamps, 1.0F + 5.0F * (1.0F - day) * (1.0F - RenderEngine.host().fullBright()));
    }

    /** Of the sun, or a little of the moon, in the air. */
    public static float[] airColor(World world, float partialTicks) {
        double angle = world.getCelestialAngle(partialTicks) * Math.PI * 2.0D;
        boolean day = Math.cos(angle) >= 0.0D;
        float height = (float) (Math.abs(Math.cos(angle)) / Math.sqrt(1.0D + 0.28D * 0.28D));
        float warm = 1.0F - smooth(0.05F, 0.45F, height);
        float power = world.provider.getHasNoSky() ? 0.0F : smooth(0.02F, 0.18F, height) * (1.0F - world.getRainStrength(partialTicks) * 0.7F) * (day ? 1.0F : 0.07F);
        return day ? new float[]{power, (0.95F - 0.35F * warm) * power, (0.86F - 0.56F * warm) * power} : new float[]{0.62F * power, 0.76F * power, power};
    }

    /** The nearest ones, if there are too many. Three vectors for each: lower corner and strength, upper corner, color. */
    private static void fillLamps(Shot shot, List<Lamp> lamps, float gain) {
        float[] out = new float[MAX_GLOWS * 12];
        int count = 0;
        Vec3 viewer = new Vec3(shot.viewer[0], shot.viewer[1], shot.viewer[2]);
        for (Lamp lamp : lamps.stream().sorted(Comparator.comparingDouble(lamp -> lamp.middle().squareDistanceTo(viewer))).limit(MAX_GLOWS).toList()) {
            int at = count++ * 12;
            double[] middle = {lamp.middle().x, lamp.middle().y, lamp.middle().z};
            for (int i = 0; i < 3; i++) {
                float here = (float) (middle[i] - Math.floor(shot.viewer[i]));
                out[at + i] = here - lamp.radius();
                out[at + 4 + i] = here + lamp.radius();
                out[at + 8 + i] = (float) Math.pow((lamp.color() >> 16 - i * 8 & 255) / 255.0D, 2.2D);
            }
            out[at + 3] = lamp.strength() * gain;
        }
        shot.light.set("uGlows", out).set("uGlowCount", count);
    }

    /** The light the game has in the world now, as rays find blocks and not what is drawn of them. */
    private void sky(Uniforms out, World world, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        boolean hasSky = !world.provider.getHasNoSky();
        Vec3 top = world.getSkyColor(mc.getRenderViewEntity(), partialTicks);
        double[] tops = {top.x, top.y, top.z};
        FogRenderer fog = RenderEngine.fog();
        float[] edge = fog.getColor();
        float[] seenEdge = new float[3];
        float[] seenTop = new float[3];
        for (int i = 0; i < 3; i++) {
            seenEdge[i] = (float) Math.pow(edge[i], 2.2D);
            seenTop[i] = hasSky ? (float) Math.pow(tops[i], 2.2D) : seenEdge[i];
        }
        out.set("uSkyTop", seenTop).set("uHorizon", seenEdge).set("uDaylight", hasSky ? world.getSunBrightness(partialTicks) : 0.0F)
                .set("uFullBright", RenderEngine.host().fullBright()).set("uFlash", this.flash);
    }

    private static float smooth(float from, float to, float value) {
        float t = Math.clamp((value - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    // ---------------------------------------------------------------- shadows of players and mobs

    /** Two vectors for each box: its middle and the cosine of its turn, half its size and the sine. */
    private void fillBodies(Shot shot, World world, float partialTicks) {
        float[] boxes = new float[MAX_BOXES * 8];
        float[] colors = new float[MAX_BOXES * 4];
        int count = 0;
        List<EntityLivingBase> near = world.loadedEntityList.stream().filter(EntityLivingBase.class::isInstance).map(EntityLivingBase.class::cast)
                .filter(entity -> !entity.isInvisible() && distance(entity, shot) < SHADOW_RANGE * SHADOW_RANGE)
                .sorted(Comparator.comparingDouble(entity -> distance(entity, shot))).limit(MAX_BODIES).toList();
        for (EntityLivingBase entity : near) {
            float x = (float) (entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks - Math.floor(shot.viewer[0]));
            float y = (float) (entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks - Math.floor(shot.viewer[1]));
            float z = (float) (entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks - Math.floor(shot.viewer[2]));
            float turned = entity.renderYawOffset - entity.prevRenderYawOffset;
            double yaw = Math.toRadians(entity.prevRenderYawOffset + (turned - 360.0F * Math.round(turned / 360.0F)) * partialTicks);
            float[][] parts = entity instanceof EntityPlayer
                    // Legs, chest with arms, head
                    ? new float[][]{{0.23F, 0.0F, 0.39F, 0.12F}, {0.46F, 0.39F, 0.78F, 0.12F}, {0.23F, 0.78F, 1.02F, 0.23F}}
                    : new float[][]{{entity.width * 0.42F, 0.05F, 0.95F, entity.width * 0.42F}};
            float[][] own = Visuals.BODIES.on.get() ? this.figures.colorsOf(entity) : null;
            for (int i = 0; i < parts.length; i++) {
                float[] part = parts[i];
                if (count == MAX_BOXES) {
                    break;
                }
                float bottom = part[1] * entity.height;
                float top = part[2] * entity.height;
                if (own != null) {
                    System.arraycopy(own[i], 0, colors, count * 4, 3);
                }
                int at = count++ * 8;
                boxes[at] = x;
                boxes[at + 1] = y + (bottom + top) * 0.5F;
                boxes[at + 2] = z;
                boxes[at + 3] = (float) Math.cos(yaw);
                boxes[at + 4] = part[0];
                boxes[at + 5] = (top - bottom) * 0.5F;
                boxes[at + 6] = part[3];
                boxes[at + 7] = (float) Math.sin(yaw);
            }
        }
        this.boxes = boxes;
        this.boxColors = colors;
        this.boxCount = count;
    }

    private static double distance(Entity entity, Shot shot) {
        return entity.getDistanceSq(shot.viewer[0], shot.viewer[1], shot.viewer[2]);
    }

    // ---------------------------------------------------------------- weather

    private void collectFalls(Shot shot, World world) {
        int middleX = (int) Math.floor(shot.viewer[0] / 16.0D + 0.5D);
        int middleZ = (int) Math.floor(shot.viewer[2] / 16.0D + 0.5D);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < COLUMNS_A_FRAME; i++) {
            int column = this.nextColumn++ % BlockGrid.COLUMNS;
            int chunkX = middleX + column % BlockGrid.SIDE - BlockGrid.SIDE / 2;
            int chunkZ = middleZ + column / BlockGrid.SIDE - BlockGrid.SIDE / 2;
            byte[] values = new byte[16 * 16 * 2];
            for (int at = 0; at < 256; at++) {
                pos.set(chunkX * 16 + (at & 15), 0, chunkZ * 16 + (at >> 4));
                int height = Math.clamp(world.getPrecipitationHeight(pos).getY(), 0, 255);
                values[at * 2] = (byte) height;
                values[at * 2 + 1] = (byte) Rain.whatFalls(world, pos, height);
            }
            shot.falls.add(new Shot.Falls(chunkX, chunkZ, values));
        }
    }

    public void delete() {
        this.blocks.setWorld(null);
    }
}
