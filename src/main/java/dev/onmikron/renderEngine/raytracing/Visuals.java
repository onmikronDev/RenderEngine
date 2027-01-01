package dev.onmikron.renderEngine.raytracing;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.raytracing.part.BlocksPart;
import dev.onmikron.renderEngine.raytracing.part.BodiesPart;
import dev.onmikron.renderEngine.raytracing.part.CloudsPart;
import dev.onmikron.renderEngine.raytracing.part.FallingPart;
import dev.onmikron.renderEngine.raytracing.part.FogPart;
import dev.onmikron.renderEngine.raytracing.part.FootprintsPart;
import dev.onmikron.renderEngine.raytracing.part.GlassPart;
import dev.onmikron.renderEngine.raytracing.part.LavaPart;
import dev.onmikron.renderEngine.raytracing.part.LightPart;
import dev.onmikron.renderEngine.raytracing.part.PicturePart;
import dev.onmikron.renderEngine.raytracing.part.PlainPart;
import dev.onmikron.renderEngine.raytracing.part.SpeedPart;
import dev.onmikron.renderEngine.raytracing.part.SunPart;
import dev.onmikron.renderEngine.raytracing.part.VisualPart;
import dev.onmikron.renderEngine.raytracing.part.WaterPart;
import dev.onmikron.renderEngine.raytracing.part.WeatherPart;
import dev.onmikron.renderEngine.scene.Frame;
import dev.onmikron.renderEngine.scene.light.Lamp;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.ModeSetting;
import dev.onmikron.renderEngine.setting.Setting;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GLContext;

import java.util.ArrayList;
import java.util.List;

/**
 * The new graphics: whether they are on, the {@link VisualPart}s that have their options, and what the game calls. The file
 * is up to {@link VisualsFile}, the looks to {@link VisualLooks} and the drawing to {@link VisualRenderer}.
 */
public final class Visuals {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Visuals");

    /** Its name where costs are shown. */
    public static final String COSTS = "Visuals: Raytracing";

    public static final BooleanSetting ENABLED = new BooleanSetting("Visuals", false);
    public static final ModeSetting QUALITY = new ModeSetting("Quality", "Medium", "Low", "Medium", "High", "Ultra");
    public static final BooleanSetting RAYS = new BooleanSetting("Raytracing", true);

    public static final SpeedPart SPEED = new SpeedPart();
    public static final SunPart SUN = new SunPart();
    public static final LightPart LIGHT = new LightPart();
    public static final WaterPart WATER = new WaterPart();
    public static final BodiesPart BODIES = new BodiesPart();
    public static final GlassPart GLASS = new GlassPart();
    public static final BlocksPart BLOCKS = new BlocksPart();
    static final PlainPart PLAIN = new PlainPart();
    public static final WeatherPart WEATHER = new WeatherPart();
    public static final FallingPart FALLING = new FallingPart();
    public static final LavaPart LAVA = new LavaPart();
    public static final CloudsPart CLOUDS = new CloudsPart();
    public static final FogPart FOG = new FogPart();
    public static final FootprintsPart FOOTPRINTS = new FootprintsPart();
    static final PicturePart PICTURE = new PicturePart();
    /** In the order of the menu. */
    private static final List<VisualPart> PARTS = ImmutableList.of(SPEED, SUN, LIGHT, WATER, BODIES, GLASS, BLOCKS, WEATHER, FALLING, LAVA, FOOTPRINTS, FOG, CLOUDS, PICTURE, PLAIN);

    private static VisualRenderer renderer;
    private static boolean hidesShadows;
    /** Why it does not work here, or null. */
    private static String problem;

    private Visuals() {
    }

    /** For the engine that draws the effects. */
    public static VisualsBridge bridge() {
        return new VisualsBridge() {
            @Override
            public void beforeEffects(Frame frame, Rays rays) {
                drawWorld(frame.partialTicks(), rays);
            }

            @Override
            public void afterEffects(Frame frame, List<Lamp> lamps) {
                if (renderer != null && isOn()) {
                    renderer.setLamps(lamps);
                    renderer.drawMirrors(frame.partialTicks());
                }
            }
        };
    }

    public static List<VisualPart> parts() {
        return PARTS;
    }

    /** All that the file has. */
    public static List<Setting<?>> settings() {
        List<Setting<?>> all = new ArrayList<>(ImmutableList.of(ENABLED, QUALITY, VisualLooks.LOOK, RAYS));
        PARTS.forEach(part -> part.options().forEach(option -> all.add(option.setting())));
        return all;
    }

    /** All but whether it is on, what does the work, and the look: its sliders go to where it has them. */
    public static void reset() {
        RAYS.reset();
        PARTS.forEach(part -> part.options().forEach(option -> option.setting().reset()));
        VisualLooks.reset();
    }

    /** Whether the user wants raytracing. */
    public static boolean isTraced() {
        return ENABLED.get() && RAYS.get();
    }

    /** Whether raytracing is on and works right now. */
    public static boolean isTracing() {
        return isOn() && RAYS.get();
    }

    /** Whether what modules draw shows in water, glass and puddles. */
    public static boolean reflectsEffects() {
        return isTraced() && BODIES.visuals.get();
    }

    // ---------------------------------------------------------------- what the game calls

    private static boolean isOn() {
        // Shader packs do all of this their own way.
        return ENABLED.get() && problem == null && !PackBridge.isOn() && Minecraft.getMinecraft().theWorld != null;
    }

    /** Whether the game's own clouds have to go. */
    public static boolean hidesClouds() {
        return isOn() && CLOUDS.on.get();
    }

    /** Whether the game's own splashes of rain have to go, as the ground has rings instead. */
    public static boolean hidesSplashes() {
        return isOn() && (FALLING.splashes.get() || RAYS.get() && WEATHER.hasRings());
    }

    /** Whether the game's own rain has to go, but not its snow. */
    public static boolean hidesRain() {
        return isOn() && FALLING.on.get();
    }

    /** Before players and mobs are drawn: the game's round shadows below them have to go where real ones are. */
    public static void prepareShadows() {
        boolean hides = isOn() && renderer != null && renderer.hasShadows();
        if (hides || hidesShadows) {
            Minecraft.getMinecraft().getRenderManager().setRenderShadow(!hides);
        }
        hidesShadows = hides;
    }

    /** When the world is drawn, but not yet the hand, and nothing of what modules add to it. */
    private static void drawWorld(float partialTicks, Rays rays) {
        if (!isOn()) {
            close();
            return;
        }
        try {
            if (renderer == null) {
                if (!GLContext.getCapabilities().OpenGL45 || !OpenGlHelper.isFramebufferEnabled()) {
                    problem = "This needs OpenGL 4.5, which this card or driver does not have";
                    return;
                }
                renderer = new VisualRenderer();
            }
            renderer.draw(partialTicks, rays.all());
        } catch (RuntimeException e) {
            LOGGER.error("The new graphics are off until the next start", e);
            problem = "Something went wrong, the game's log says what";
            close();
        }
    }

    private static void close() {
        if (renderer != null) {
            VisualRenderer old = renderer;
            renderer = null;
            old.delete();
        }
    }

    /** For the menu: whether it works here. */
    public static String getStatus() {
        if (problem != null) {
            return problem;
        }
        if (PackBridge.isOn()) {
            return "Off while a shader pack is loaded";
        }
        return !ENABLED.get() ? "Off" : renderer == null ? "Starts in a world" : renderer.getStatus();
    }

    /** The value that belongs to the {@link #QUALITY} that is set. */
    public static <T> T byQuality(T low, T medium, T high, T ultra) {
        switch (QUALITY.getValue()) {
            case "Low":
                return low;
            case "Medium":
                return medium;
            case "High":
                return high;
            default:
                return ultra;
        }
    }
}
