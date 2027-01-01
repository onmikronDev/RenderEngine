package dev.onmikron.renderEngine.raytracing.world;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.part.FogPart;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.pass.Uniforms;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/** Says how the fog on the ground is now. fog.fsh draws it. */
public final class Mist {
    /** The noise repeats after that many blocks. */
    private static final double PERIOD = 1024.0D;

    private double drift;
    private long last = System.nanoTime();

    /** @return null for none */
    public Uniforms describe(World world, double[] viewer, float partialTicks) {
        long now = System.nanoTime();
        this.drift = (this.drift + Math.min(1.0D, (now - this.last) / 1.0E9D) * VisualPart.share(Visuals.FOG.speed) * 1.6D) % PERIOD;
        this.last = now;
        if (!Visuals.isTraced() || !Visuals.FOG.on.get() || world.provider.getHasNoSky()) {
            return null;
        }
        Entity eyes = Minecraft.getMinecraft().getRenderViewEntity();
        float density = VisualPart.share(Visuals.FOG.density) * amount(world, partialTicks);
        if (density <= 0.001F || eyes != null && (eyes.isInsideOfMaterial(Material.water) || eyes.isInsideOfMaterial(Material.lava))) {
            return null;
        }
        float[] edge = RenderEngine.fog().getColor();
        float[] sun = RayWorld.airColor(world, partialTicks);
        float[] tint = new float[3];
        for (int i = 0; i < 3; i++) {
            tint[i] = (float) Math.pow(edge[i], 2.2D);
            sun[i] *= VisualPart.share(Visuals.FOG.sun);
        }
        return new Uniforms().set("uDensity", density * density * 0.16F + density * 0.02F).set("uTop", (float) (Visuals.FOG.top.getDouble() - Math.floor(viewer[1])))
                .set("uPatches", VisualPart.share(Visuals.FOG.patches)).set("uTint", tint).set("uSunColor", sun).set("uSunDir", RayWorld.sunWay(world, partialTicks))
                .set("uLamps", VisualPart.share(Visuals.FOG.lamps))
                .set("uPlace", new float[]{(float) ((Math.floor(viewer[0]) + this.drift) % PERIOD), (float) Math.floor(viewer[1]), (float) ((Math.floor(viewer[2]) + this.drift * 0.4D) % PERIOD)})
                .set("uSteps", switch (Visuals.QUALITY.getValue()) {
                    case "Low" -> 10;
                    case "Medium" -> 14;
                    case "High" -> 18;
                    default -> 24;
                });
    }

    private static float amount(World world, float partialTicks) {
        String when = Visuals.FOG.when.getValue();
        if (!when.equals(FogPart.MORNING) && !when.equals(FogPart.MORNING_AND_RAIN)) {
            return 1.0F;
        }
        // From before the sun rises until it is well up.
        float time = Math.floorMod(world.getWorldTime() + 2500L, 24000L) + partialTicks;
        float morning = Math.clamp(time / 1500.0F, 0.0F, 1.0F) * Math.clamp((5500.0F - time) / 2500.0F, 0.0F, 1.0F);
        return when.equals(FogPart.MORNING) ? morning : Math.max(morning, world.getRainStrength(partialTicks) * 0.8F);
    }
}
