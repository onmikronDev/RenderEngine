package dev.onmikron.renderEngine.fog;

import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.anim.Smooth;
import dev.onmikron.renderEngine.gl.GlArrays;
import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import dev.onmikron.renderEngine.util.Numbers;
import dev.onmikron.renderEngine.world.BlockStyle;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.src.Config;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/**
 * The fog of the world, in place of the game's own. Worked out once per frame. Blocks are drawn with a small program, for
 * a softer curve and for an edge of the world that gives way to the sky behind it; everything else uses the fixed fog of
 * OpenGL with the same distances. Shader packs do their own and only get told the values.
 */
public final class FogRenderer {
    /** What the fog is for. Clouds keep theirs when fog is turned off, as they would end in a straight line. */
    public enum Target {
        SKY, CLOUDS, WORLD
    }

    /** In percent of what is loaded: where the fog ends. */
    public static final NumberSetting DISTANCE = new NumberSetting("Fog distance", 100.0D, 25.0D, 100.0D, 5.0D);
    /** Whether sections that lie completely in the fog are not drawn. */
    public static final BooleanSetting CULLS = new BooleanSetting("Cull hidden chunks", true);

    /** As good as no fog, for everything that turns fog on again by itself. */
    private static final float NEVER = 1.0E6F;
    /** Fog closes in faster than it opens, so that water and blindness never show more than a moment. */
    private static final float CLOSE_SPEED = 25.0F;
    private static final float OPEN_SPEED = 10.0F;
    private static final float LAVA_DENSITY = 2.0F;
    private static final float BLIND_DISTANCE = 5.0F;
    /** Times the density, how far away less than one of 255 steps of a color is left. */
    private static final float DENSE_REACH = 6.3F;
    /** Which part of the fog lies in front of the place where blocks begin to give way to the sky. */
    private static final float FADE_FROM = 0.6F;

    /** The least alpha that EntityRenderer has drawn of each kind of layer. */
    private static final float CUTOUT_CUTOFF = 0.5F;
    private static final float TRANSLUCENT_CUTOFF = 0.1F;

    private final Minecraft mc;
    private final FogCulling culling = new FogCulling();
    private ShaderProgram terrain;

    private World world;
    /** Whether the game lets this do its fog. If not, it is only asked what OpenGL has. */
    private boolean used;
    private float light;
    private float lastLight;

    /** How much of each there is, from 0 to 1. */
    private final Smooth waterShown = Smooth.real(CLOSE_SPEED, 0.0F).back(OPEN_SPEED);
    private final Smooth lavaShown = Smooth.real(CLOSE_SPEED, 0.0F).back(OPEN_SPEED);
    private final Smooth blindnessShown = Smooth.real(CLOSE_SPEED, 0.0F).back(OPEN_SPEED);
    private float water;
    private float lava;
    private float blindness;
    /** Those of the water last looked through, for the way out of it. */
    private float waterDensity;
    private float waterBrightness;

    private float red;
    private float green;
    private float blue;
    /** Where the world ends for the eye, whatever else is in the way. */
    private float edgeStart;
    private float edge;
    private float start;
    private float end;
    private float density;
    /** How much the fog must be there from its start on, as in the Nether, and not set in slowly. */
    private float early;
    private boolean enabled;
    private boolean skyHidden;

    private Target current;
    private boolean colorSent;
    private boolean uniformsSent;

    public FogRenderer(Minecraft mc) {
        this.mc = mc;
    }

    /** Whether the game is to leave the fog to this, see {@link dev.onmikron.renderEngine.Host#drawsFog}. */
    public boolean isOn() {
        boolean on = RenderEngine.host().drawsFog();
        this.used &= on;
        return on;
    }

    public FogCulling culling() {
        return this.culling;
    }

    /** Dark places have darker fog. Called every tick. */
    public void tick(World world, Entity viewer) {
        float distance = this.mc.gameSettings.renderDistanceChunks / 32.0F;
        float target = world.getLightBrightness(new BlockPos(viewer)) * (1.0F - distance) + distance;
        this.lastLight = this.light;
        this.light += (target - this.light) * 0.1F;
    }

    /** Whether nothing of the sky is left to see, so that it need not be drawn. */
    public boolean hidesSky() {
        return this.skyHidden && !PackBridge.isOn();
    }

    // ---------------------------------------------------------------- once per frame

    /**
     * @param boss how far the sky has darkened for a boss
     * @param nightVision how bright night vision makes it, 0 without the effect
     */
    public void update(float partialTicks, float boss, float nightVision) {
        this.used = true;
        World world = this.mc.theWorld;
        Entity viewer = this.mc.getRenderViewEntity();
        updateSurroundings(world, viewer, partialTicks);
        updateDistances(world, viewer);
        updateColor(world, viewer, partialTicks, boss, nightVision);
        FogState.behind(this.red, this.green, this.blue);
        PackBridge.behind(this.red, this.green, this.blue);
        this.current = null;
        this.colorSent = false;
        this.uniformsSent = false;
    }

    private void updateSurroundings(World world, Entity viewer, float partialTicks) {
        Material material = ActiveRenderInfo.getBlockAtEntityViewpoint(world, viewer, partialTicks).getMaterial();
        EntityLivingBase living = viewer instanceof EntityLivingBase ? (EntityLivingBase) viewer : null;
        if (material == Material.water) {
            boolean breathing = living != null && living.isPotionActive(Potion.waterBreathing);
            int respiration = EnchantmentHelper.getRespiration(viewer);
            this.waterDensity = breathing ? 0.01F
                    : Numbers.clamp(0.1F - respiration * 0.03F, 0.0F, Config.isClearWater() ? 0.02F : 0.1F);
            this.waterBrightness = respiration * 0.2F;
            if (breathing) {
                this.waterBrightness = this.waterBrightness * 0.3F + 0.6F;
            }
        }
        float blind = living != null && !RenderEngine.host().hidesBlindness() ? blindness(living, partialTicks) : 0.0F;
        boolean atOnce = world != this.world;
        this.world = world;
        this.water = approach(this.waterShown, material == Material.water ? 1.0F : 0.0F, atOnce);
        this.lava = approach(this.lavaShown, material == Material.lava ? 1.0F : 0.0F, atOnce);
        this.blindness = approach(this.blindnessShown, blind, atOnce);
    }

    /** Wears off during the last second. */
    private static float blindness(EntityLivingBase living, float partialTicks) {
        return living.isPotionActive(Potion.blindness)
                ? Numbers.clamp((living.getActivePotionEffect(Potion.blindness).getDuration() + 1.0F - partialTicks) / 20.0F, 0.0F, 1.0F) : 0.0F;
    }

    private static float approach(Smooth value, float target, boolean atOnce) {
        if (atOnce) {
            value.jump(target);
        }
        return value.to(target);
    }

    private void updateDistances(World world, Entity viewer) {
        float loaded = this.mc.gameSettings.renderDistanceChunks * 16.0F;
        this.enabled = this.mc.gameSettings.renderFog;
        float startPart = this.mc.gameSettings.ofFogStart;
        this.edge = this.enabled ? loaded * DISTANCE.getFloat() / 100.0F : loaded;
        this.early = 0.0F;
        this.end = this.edge;
        this.edgeStart = this.edge * startPart;
        if (this.enabled && world.provider.doesXZShowFog((int) viewer.posX, (int) viewer.posZ)) {
            // The thick fog of the Nether and the End, in which shapes can still be seen in front of another sky.
            this.end = Math.min(this.edge, Math.min(loaded, 192.0F) * 0.5F);
            startPart = 0.1F;
            this.early = 1.0F;
        }
        this.start = this.end * startPart;
        if (this.blindness > 0.0F) {
            float sudden = Math.min(1.0F, this.blindness * 5.0F);
            this.end += (BLIND_DISTANCE - this.end) * this.blindness;
            this.start = this.end * (startPart + (Math.min(startPart, 0.25F) - startPart) * sudden);
            this.early += (1.0F - this.early) * sudden;
        }
        this.density = this.water * this.waterDensity + this.lava * LAVA_DENSITY;
        this.skyHidden = this.blindness >= 1.0F || this.lava >= 1.0F;

        boolean background = this.skyHidden || !world.provider.isSurfaceWorld() && world.provider.getDimensionId() != 1;
        float reach = this.enabled ? this.edge : NEVER;
        if (background) {
            // Only one color is behind the blocks, so they can go as soon as they have it too.
            reach = Math.min(reach, this.enabled || this.blindness > 0.0F ? this.end : NEVER);
            reach = Math.min(reach, this.density > 0.0F ? DENSE_REACH / this.density : NEVER);
        }
        boolean program = usesProgram();
        double hidden = reach < NEVER && program ? reach : Double.POSITIVE_INFINITY;
        this.culling.setReach(CULLS.get() ? hidden : Double.POSITIVE_INFINITY, hidden,
                this.enabled && program ? fadeStart() : Double.POSITIVE_INFINITY);
    }

    // ---------------------------------------------------------------- color

    private void updateColor(World world, Entity viewer, float partialTicks, float boss, float nightVision) {
        Vec3 fog = world.getFogColor(partialTicks);
        this.red = (float) fog.x;
        this.green = (float) fog.y;
        this.blue = (float) fog.z;
        if (this.mc.gameSettings.renderDistanceChunks >= 4) {
            addSunset(world, viewer, partialTicks);
        }
        Vec3 sky = world.getSkyColor(viewer, partialTicks);
        float distance = 0.25F + 0.75F * this.mc.gameSettings.renderDistanceChunks / 32.0F;
        blend((float) sky.x, (float) sky.y, (float) sky.z, 1.0F - (float) Math.sqrt(Math.sqrt(distance)));
        float rain = world.getRainStrength(partialTicks);
        scale(1.0F - rain * 0.5F, 1.0F - rain * 0.5F, 1.0F - rain * 0.4F);
        float thunder = 1.0F - world.getThunderStrength(partialTicks) * 0.5F;
        scale(thunder, thunder, thunder);

        blend(0.02F + this.waterBrightness, 0.02F + this.waterBrightness, 0.2F + this.waterBrightness, this.water);
        blend(0.6F, 0.1F, 0.0F, this.lava);

        double y = viewer.lastTickPosY + (viewer.posY - viewer.lastTickPosY) * partialTicks;
        float depth = (float) Numbers.clamp(y * world.provider.getVoidFogYFactor(), 0.0D, 1.0D) * (1.0F - this.blindness);
        float brightness = (this.lastLight + (this.light - this.lastLight) * partialTicks) * depth * depth;
        scale(brightness * (1.0F - boss * 0.3F), brightness * (1.0F - boss * 0.4F), brightness * (1.0F - boss * 0.4F));

        float brightest = Math.max(this.red, Math.max(this.green, this.blue));
        if (nightVision > 0.0F && brightest > 0.0F) {
            float brighter = 1.0F - nightVision + nightVision / brightest;
            scale(brighter, brighter, brighter);
        }
    }

    /** The more one looks at the low sun, the more the fog has its color. */
    private void addSunset(World world, Entity viewer, float partialTicks) {
        float[] sunset = world.provider.calcSunriseSunsetColors(world.getCelestialAngle(partialTicks), partialTicks);
        if (sunset != null) {
            float east = MathHelper.sin(world.getCelestialAngleRadians(partialTicks)) > 0.0F ? -1.0F : 1.0F;
            blend(sunset[0], sunset[1], sunset[2], Math.max(0.0F, (float) viewer.getLook(partialTicks).x * east) * sunset[3]);
        }
    }

    private void blend(float red, float green, float blue, float amount) {
        this.red += (red - this.red) * amount;
        this.green += (green - this.green) * amount;
        this.blue += (blue - this.blue) * amount;
    }

    private void scale(float red, float green, float blue) {
        this.red *= red;
        this.green *= green;
        this.blue *= blue;
    }

    // ---------------------------------------------------------------- OpenGL

    /** Turns the fog on for what is drawn next. Sends only what is different from the last time in this frame. */
    public void apply(Target target) {
        FogState.begin();
        if (!this.colorSent) {
            this.colorSent = true;
            sendColor();
        }
        if (target != this.current) {
            this.current = target;
            sendDistances(target);
        }
    }

    private void sendColor() {
        PackBridge.fog(this.red, this.green, this.blue);
        FogState.color(this.red, this.green, this.blue, Config.isFancyFogAvailable());
    }

    private void sendDistances(Target target) {
        if (this.density > 0.0F && this.blindness <= 0.0F) {
            FogState.density(this.density);
            return;
        }
        if (target == Target.SKY) {
            FogState.range(0.0F, this.blindness > 0.0F ? this.end * 0.8F : this.end);
        } else {
            boolean none = target == Target.WORLD && !this.enabled && this.blindness <= 0.0F;
            FogState.range(none ? NEVER : this.start, none ? NEVER * 2.0F : this.end);
        }
    }

    // ---------------------------------------------------------------- blocks

    private boolean usesProgram() {
        if (PackBridge.isOn()) {
            return false;
        }
        if (this.terrain == null) {
            this.terrain = new ShaderProgram("world/terrain.vsh", "world/terrain.fsh");
        }
        return this.terrain.isValid();
    }

    /**
     * Before the blocks of a layer.
     *
     * @return whether {@link #endBlocks} has to follow
     */
    public boolean beginBlocks(EnumWorldBlockLayer layer) {
        if (!this.enabled && this.density <= 0.0F && this.blindness <= 0.0F && !BlockStyle.isNeeded() || !usesProgram()) {
            return false;
        }
        this.terrain.bind();
        if (!this.uniformsSent) {
            this.uniformsSent = true;
            sendUniforms();
        }
        if (layer == EnumWorldBlockLayer.TRANSLUCENT) {
            // The program compares the alpha itself, before it fades.
            sendLayer(TRANSLUCENT_CUTOFF, true);
            FogState.cutoff(0.0F);
        } else {
            sendLayer(-1.0F, true);
        }
        return true;
    }

    /**
     * Between the opaque blocks in front of the fading ones and those: only these have to be mixed with the sky. They
     * come in order from near to far, so what is behind a block has either been left out or has the same color.
     */
    public void beginFading(EnumWorldBlockLayer layer) {
        sendLayer(layer == EnumWorldBlockLayer.SOLID ? -1.0F : CUTOUT_CUTOFF, false);
        FogState.beginFading();
    }

    /** Back to the state that EntityRenderer has set for the layer. */
    public void endFading(EnumWorldBlockLayer layer) {
        FogState.endFading(CUTOUT_CUTOFF, layer != EnumWorldBlockLayer.SOLID);
    }

    public void endBlocks(EnumWorldBlockLayer layer) {
        ShaderProgram.unbind();
        if (layer == EnumWorldBlockLayer.TRANSLUCENT) {
            FogState.cutoff(TRANSLUCENT_CUTOFF);
        }
    }

    private void sendLayer(float cutoff, boolean ownAlpha) {
        this.terrain.setUniform4f("Layer", cutoff, ownAlpha ? 1.0F : 0.0F, 0.0F, 0.0F);
    }

    private float fadeStart() {
        return this.edgeStart + (this.edge - this.edgeStart) * FADE_FROM;
    }

    /** Start, end, density, and 1 if it does not set in slowly, for what draws over blocks and has to look the same. */
    public float[] getRange() {
        if (!this.used) {
            boolean on = GL11.glIsEnabled(GL11.GL_FOG);
            boolean linear = GL11.glGetInteger(GL11.GL_FOG_MODE) == GL11.GL_LINEAR;
            return new float[]{on && linear ? GL11.glGetFloat(GL11.GL_FOG_START) : NEVER, on && linear ? GL11.glGetFloat(GL11.GL_FOG_END) : NEVER * 2.0F,
                    on && !linear ? GL11.glGetFloat(GL11.GL_FOG_DENSITY) : 0.0F, 0.0F};
        }
        boolean clear = !this.enabled && this.blindness <= 0.0F;
        return new float[]{clear ? NEVER : this.start, clear ? NEVER * 2.0F : this.end, this.density, this.early};
    }

    public float[] getColor() {
        if (!this.used) {
            float[] color = new float[4];
            GlArrays.getFloats(GL11.GL_FOG_COLOR, color);
            return new float[]{color[0], color[1], color[2]};
        }
        return new float[]{this.red, this.green, this.blue};
    }

    private void sendUniforms() {
        this.terrain.setUniform1i("Texture", 0);
        this.terrain.setUniform1i("Lightmap", 1);
        float[] range = getRange();
        this.terrain.setUniform4f("Range", range[0], range[1], range[2], range[3]);
        this.terrain.setUniform4f("Fade", this.enabled ? fadeStart() : NEVER, this.enabled ? this.edge : NEVER * 2.0F, 0.0F, 0.0F);
        BlockStyle.send(this.terrain);
    }
}
