package dev.onmikron.renderEngine.raytracing.part;

import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;

/** Colors and light of the whole picture. */
public final class PicturePart extends VisualPart {
    public final BooleanSetting edges = toggle("Smooth edges", true, "Smooth edges", "No stairs along the edges of things. Their textures stay sharp");
    public final NumberSetting bloom = percent("Bloom", 35, 100, "Bloom", "Bright things glow");
    public final NumberSetting film = percent("Film tones", 40, 100, "Film tones", "Softer in the brightest and darkest parts");
    public final NumberSetting exposure = number("Exposure", 105, 50, 200, 1, "%", "Exposure", "How bright everything is");
    public final NumberSetting contrast = number("Contrast", 103, 50, 150, 1, "%", "Contrast", "Between bright and dark");
    public final NumberSetting saturation = percent("Saturation", 110, 200, "Saturation", "How strong colors are");
    public final NumberSetting warmth = number("Warmth", 0, -100, 100, 1, "", "Warmth", "Towards orange, or towards blue");
    public final NumberSetting sharpness = percent("Sharpness", 25, 100, "Sharpness", "Clearer edges");
    public final NumberSetting vignette = percent("Vignette", 15, 100, "Vignette", "Darker corners");
    public final NumberSetting grain = percent("Film grain", 0, 100, "Film grain", "Fine noise, as on film");
    public final NumberSetting fringes = percent("Color fringes", 0, 100, "Color fringes", "As at the edge of a lens");

    public PicturePart() {
        super("Picture", Needs.GRAPHICS);
    }
}
