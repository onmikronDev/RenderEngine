package dev.onmikron.renderEngine.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.onmikron.renderEngine.style.RenderStyle;

import java.awt.Color;
import java.util.Locale;

/**
 * A color to choose, which {@link dev.onmikron.renderEngine.screen.picker.ColorPicker ColorPicker} shows. Ask {@link #get} in each picture, as it
 * moves while it is a rainbow.
 */
public class ColorSetting extends Setting<Integer> {
    /** Of a rainbow, in seconds for each round. */
    private static final float ROUND = 6.0F;
    private static final String RAINBOW = "rainbow ";

    private boolean opaque;
    private boolean rainbow;

    /** @param argb with its alpha first, such as 0xFF7AA2F7 */
    public ColorSetting(String name, int argb) {
        super(name, argb);
    }

    /** One that cannot be see-through. */
    public ColorSetting opaque() {
        this.opaque = true;
        this.value = coerce(this.value);
        return this;
    }

    public boolean isOpaque() {
        return this.opaque;
    }

    @Override
    protected Integer coerce(Integer newValue) {
        int argb = newValue == null ? getDefaultValue() : newValue;
        return this.opaque ? argb | 0xFF000000 : argb;
    }

    /** ARGB, as it is right now. */
    public int get() {
        int argb = getValue();
        if (!isRainbow()) {
            return argb;
        }
        float[] hsb = Color.RGBtoHSB(argb >>> 16 & 0xFF, argb >>> 8 & 0xFF, argb & 0xFF, null);
        // One without a color would stay as it is.
        float strong = hsb[1] < 0.1F ? 0.6F : hsb[1];
        return argb & 0xFF000000 | Color.HSBtoRGB(RenderStyle.seconds() / ROUND % 1.0F, strong, Math.max(0.3F, hsb[2])) & 0xFFFFFF;
    }

    /** Whether it goes through all colors, as strong and bright as the one that was chosen. */
    public boolean isRainbow() {
        return this.rainbow && getAccess() != Access.DISABLED;
    }

    public void setRainbow(boolean rainbow) {
        this.rainbow = rainbow;
    }

    @Override
    public void reset() {
        super.reset();
        this.rainbow = false;
    }

    /** Such as #7AA2F7, or #807AA2F7 with its alpha first. */
    public String hex() {
        int argb = getValue();
        return argb >>> 24 == 0xFF ? String.format(Locale.ROOT, "#%06X", argb & 0xFFFFFF) : String.format(Locale.ROOT, "#%08X", argb);
    }

    /** The color that {@link #hex} wrote, with or without the #. Throws a NumberFormatException for anything else. */
    public static int parse(String hex) {
        String digits = hex.startsWith("#") ? hex.substring(1) : hex;
        if (digits.length() != 6 && digits.length() != 8 || digits.startsWith("-") || digits.startsWith("+")) {
            throw new NumberFormatException("Not a color: " + hex);
        }
        int argb = (int) Long.parseLong(digits, 16);
        return digits.length() == 6 ? argb | 0xFF000000 : argb;
    }

    @Override
    public JsonElement write() {
        int argb = getStored();
        return new JsonPrimitive((this.rainbow ? RAINBOW : "") + String.format(Locale.ROOT, "#%08X", argb));
    }

    @Override
    public void read(JsonElement saved) {
        String text = saved.getAsString();
        boolean moves = text.startsWith(RAINBOW);
        setValue(parse(moves ? text.substring(RAINBOW.length()) : text));
        this.rainbow = moves;
    }
}
