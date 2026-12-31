package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.pass.Uniforms;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;

/** How the clouds and the northern lights look now and where the wind has them. {@link dev.onmikron.renderEngine.raytracing.pass.Tracer Tracer} draws them. */
public final class Clouds {
    private static final double PERIOD = 1024.0D;
    private static final float THICK = 70.0F;

    private double windX;
    private double windZ;
    private long lastWind = System.nanoTime();

    public Uniforms describe(World world, double[] viewer, float partialTicks, float time) {
        blow();
        Uniforms out = new Uniforms().set("uPlace", new float[]{(float) floorMod(viewer[0] + this.windX), (float) viewer[1],
                (float) floorMod(viewer[2] + this.windZ)}).set("uTime", time).set("uSteps", steps());
        light(out, world, partialTicks);
        return out;
    }

    private static int steps() {
        return switch (Visuals.QUALITY.getValue()) {
            case "Low" -> 24;
            case "Medium" -> 40;
            case "High" -> 64;
            default -> 96;
        };
    }

    private void blow() {
        long now = System.nanoTime();
        double seconds = Math.min(1.0D, (now - this.lastWind) / 1.0E9D);
        this.lastWind = now;
        this.windX = (this.windX + seconds * 6.0D * VisualPart.share(Visuals.CLOUDS.wind)) % PERIOD;
        this.windZ = (this.windZ + seconds * 2.0D * VisualPart.share(Visuals.CLOUDS.wind)) % PERIOD;
    }

    private static void light(Uniforms out, World world, float partialTicks) {
        double angle = world.getCelestialAngle(partialTicks) * Math.PI * 2.0D;
        double up = Math.cos(angle);
        // By night it is the moon, on the other side.
        double side = up >= 0.0D ? 1.0D : -1.0D;
        double[] way = {-Math.sin(angle) * side, up * side, 0.28D};
        double length = Math.sqrt(way[0] * way[0] + way[1] * way[1] + way[2] * way[2]);
        float[] sun = {(float) (way[0] / length), (float) (way[1] / length), (float) (way[2] / length)};
        float rain = world.getRainStrength(partialTicks);
        float high = smooth(0.02F, 0.18F, sun[1]);
        float day = smooth(-0.12F, 0.12F, (float) up);
        float warm = 1.0F - smooth(0.05F, 0.45F, sun[1]);
        float[] color = side > 0.0D ? new float[]{1.0F, 0.95F - 0.35F * warm, 0.86F - 0.56F * warm} : new float[]{0.62F, 0.76F, 1.0F};
        Vec3 sky = world.getSkyColor(Minecraft.getMinecraft().getRenderViewEntity(), partialTicks);
        Vec3 fog = world.getFogColor(partialTicks);
        float[] sunColor = new float[3];
        for (int i = 0; i < 3; i++) {
            sunColor[i] = color[i] * high * (1.0F - rain * 0.7F) * (side > 0.0D ? 1.0F : 0.07F);
        }
        float cover = VisualPart.share(Visuals.CLOUDS.cover);
        out.set("uSunDir", sun).set("uSunColor", sunColor)
                .set("uSkyTop", sky(new double[]{sky.x, sky.y, sky.z}, day)).set("uHorizon", sky(new double[]{fog.x, fog.y, fog.z}, day))
                .set("uLow", Visuals.CLOUDS.height.getFloat()).set("uThick", THICK)
                .set("uCover", cover * (1.0F - rain) + rain * Math.max(0.85F, cover))
                .set("uDense", 0.3F + 1.7F * VisualPart.share(Visuals.CLOUDS.density))
                .set("uAurora", VisualPart.share(Visuals.CLOUDS.aurora) * (1.0F - smooth(-0.25F, -0.05F, (float) up)) * (1.0F - rain))
                .set("uUnder", 0.05F + 0.85F * day);
    }

    private static float[] sky(double[] seen, float day) {
        float[] even = {0.42F, 0.47F, 0.56F};
        float[] color = new float[3];
        for (int i = 0; i < 3; i++) {
            color[i] = (float) (0.6D * even[i] + 0.4D * Math.pow(seen[i], 2.2D) * day + 0.4D * even[i] * (1.0D - day));
        }
        return color;
    }

    public static float top() {
        return Visuals.CLOUDS.height.getFloat() + THICK;
    }

    private static float smooth(float from, float to, float value) {
        float t = Math.clamp((value - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static double floorMod(double value) {
        return value - Math.floor(value / PERIOD) * PERIOD;
    }
}
