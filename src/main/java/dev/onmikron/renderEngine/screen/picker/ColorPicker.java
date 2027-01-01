package dev.onmikron.renderEngine.screen.picker;

import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.setting.ColorSetting;
import dev.onmikron.renderEngine.style.Theme;
import dev.onmikron.renderEngine.text.Text;
import dev.onmikron.renderEngine.util.Numbers;
import org.lwjgl.input.Keyboard;

import java.awt.Color;

/**
 * Chooses the color of a {@link ColorSetting}, in one of several {@link Style styles}. All of them have the code of the color below, which
 * can be typed after a click on it, and a switch for a rainbow.
 */
public final class ColorPicker extends Picker {
    public enum Style {
        /** An area from pale to strong and from bright to dark, and a bar with the colors of the rainbow. */
        SQUARE,
        /** The same area within a ring of colors. */
        WHEEL,
        /** A bar each for red, green and blue. */
        SLIDERS,
        /** Many colors to click on. */
        PALETTE
    }

    private enum Part {
        AREA,
        HUE,
        ALPHA,
        RED,
        GREEN,
        BLUE,
        PALETTE
    }

    private static final float GAP = 3.0F;
    private static final float BAR = 6.0F;
    private static final float FOOT = 10.0F;
    private static final float TEXT = 6.5F;
    private static final float KNOB = 2.0F;
    private static final float AREA_HIGH = 0.55F;
    private static final float WHEEL_SIZE = 0.7F;
    private static final float RING = 0.13F;
    private static final int RING_PARTS = 120;
    private static final int COLUMNS = 12;
    /** How strong and bright the rows of the palette are; the first row is gray. */
    private static final float[][] SHADES = {{0.25F, 1.0F}, {0.5F, 1.0F}, {0.75F, 1.0F}, {1.0F, 1.0F}, {1.0F, 0.75F}, {1.0F, 0.5F}, {1.0F, 0.3F}};
    private static final float SQUARE = 3.0F;

    private final ColorSetting setting;
    private Style style;
    private Part held;
    /** What was chosen, as a color that is black or gray does not tell. */
    private float hue;
    private float strong;
    private float bright;
    private Integer known;
    /** What was typed so far, or null while nobody types. */
    private String typed;

    public ColorPicker(ColorSetting setting) {
        this(setting, Style.SQUARE);
    }

    public ColorPicker(ColorSetting setting, Style style) {
        this.setting = setting;
        this.style = style;
    }

    public ColorPicker style(Style style) {
        if (this.style != style) {
            this.style = style;
            this.held = null;
        }
        return this;
    }

    public Style style() {
        return this.style;
    }

    // ---------------------------------------------------------------- where things are

    private float high(float w) {
        switch (this.style) {
            case SQUARE:
                return w * AREA_HIGH + GAP + BAR;
            case WHEEL:
                return w * WHEEL_SIZE;
            case SLIDERS:
                return BAR * 3.0F + GAP * 2.0F;
            default:
                return w / COLUMNS * (SHADES.length + 1);
        }
    }

    @Override
    public float height(float w) {
        return high(w) + (this.setting.isOpaque() ? 0.0F : GAP + BAR) + GAP + FOOT;
    }

    private float footTop() {
        return this.y + height(this.w) - FOOT;
    }

    private float ringRadius() {
        return this.w * WHEEL_SIZE * 0.5F;
    }

    /** x, y, w and h of a part. */
    private float[] bounds(Part part) {
        switch (part) {
            case AREA:
                if (this.style == Style.SQUARE) {
                    return new float[]{this.x, this.y, this.w, this.w * AREA_HIGH};
                }
                // The largest square within the ring.
                float side = ringRadius() * (1.0F - RING) * 1.33F;
                return new float[]{this.x + (this.w - side) * 0.5F, this.y + ringRadius() - side * 0.5F, side, side};
            case HUE:
                return new float[]{this.x, this.y + this.w * AREA_HIGH + GAP, this.w, BAR};
            case ALPHA:
                return new float[]{this.x, this.y + high(this.w) + GAP, this.w, BAR};
            case RED:
            case GREEN:
            case BLUE:
                return new float[]{this.x + 8.0F, this.y + (part.ordinal() - Part.RED.ordinal()) * (BAR + GAP), this.w - 24.0F, BAR};
            default:
                return new float[]{this.x, this.y, this.w, high(this.w)};
        }
    }

    private boolean has(Part part) {
        switch (part) {
            case AREA:
            case HUE:
                return this.style == Style.SQUARE || this.style == Style.WHEEL;
            case ALPHA:
                return !this.setting.isOpaque();
            case PALETTE:
                return this.style == Style.PALETTE;
            default:
                return this.style == Style.SLIDERS;
        }
    }

    // ---------------------------------------------------------------- what is chosen

    private void look() {
        int argb = this.setting.getValue();
        if (this.known == null || this.known != argb) {
            float[] hsb = Color.RGBtoHSB(argb >>> 16 & 0xFF, argb >>> 8 & 0xFF, argb & 0xFF, null);
            this.bright = hsb[2];
            if (hsb[2] > 0.0F) {
                this.strong = hsb[1];
            }
            if (hsb[1] > 0.0F && hsb[2] > 0.0F) {
                this.hue = hsb[0];
            }
            this.known = argb;
        }
    }

    private void set(int argb) {
        this.setting.setValue(argb);
    }

    private void setOwn() {
        set(this.setting.getValue() & 0xFF000000 | Color.HSBtoRGB(this.hue, this.strong, this.bright) & 0xFFFFFF);
        this.known = this.setting.getValue();
    }

    private void choose(float mouseX, float mouseY) {
        look();
        float[] at = bounds(this.held);
        float right = Numbers.clamp((mouseX - at[0]) / at[2], 0.0F, 1.0F);
        float down = Numbers.clamp((mouseY - at[1]) / at[3], 0.0F, 1.0F);
        int argb = this.setting.getValue();
        int part = Math.round(right * 255.0F);
        switch (this.held) {
            case AREA:
                this.strong = right;
                this.bright = 1.0F - down;
                setOwn();
                break;
            case HUE:
                // All the way to the right would be red again.
                this.hue = this.style == Style.SQUARE ? Math.min(right, 0.999F)
                        : (float) (Math.atan2(mouseX - this.x - this.w * 0.5F, this.y + ringRadius() - mouseY) / (Math.PI * 2.0D) + 1.0D) % 1.0F;
                setOwn();
                break;
            case ALPHA:
                set(argb & 0xFFFFFF | part << 24);
                break;
            case RED:
                set(argb & 0xFF00FFFF | part << 16);
                break;
            case GREEN:
                set(argb & 0xFFFF00FF | part << 8);
                break;
            case BLUE:
                set(argb & 0xFFFFFF00 | part);
                break;
            default:
                float side = this.w / COLUMNS;
                int column = Numbers.clamp((int) ((mouseX - this.x) / side), 0, COLUMNS - 1);
                int row = Numbers.clamp((int) ((mouseY - this.y) / side), 0, SHADES.length);
                set(argb & 0xFF000000 | palette(column, row) & 0xFFFFFF);
        }
    }

    private static int palette(int column, int row) {
        return row == 0 ? Color.HSBtoRGB(0.0F, 0.0F, 1.0F - (float) column / (COLUMNS - 1))
                : Color.HSBtoRGB((float) column / COLUMNS, SHADES[row - 1][0], SHADES[row - 1][1]);
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void paint(Screen screen, float mouseX, float mouseY) {
        if (this.held != null) {
            choose(mouseX, mouseY);
        }
        look();
        switch (this.style) {
            case SQUARE:
                drawArea(screen);
                float[] at = bounds(Part.HUE);
                for (int i = 0; i < 6; i++) {
                    across(screen, at[0] + at[2] * i / 6.0F, at[1], at[2] / 6.0F, at[3], Color.HSBtoRGB(i / 6.0F, 1.0F, 1.0F), Color.HSBtoRGB((i + 1) / 6.0F, 1.0F, 1.0F));
                }
                drawMark(screen, at, this.hue);
                break;
            case WHEEL:
                drawWheel(screen);
                break;
            case SLIDERS:
                drawSliders(screen);
                break;
            default:
                drawPalette(screen, mouseX, mouseY);
        }
        if (has(Part.ALPHA)) {
            float[] at = bounds(Part.ALPHA);
            int argb = this.setting.getValue();
            drawSquares(screen, at[0], at[1], at[2], at[3]);
            across(screen, at[0], at[1], at[2], at[3], argb & 0xFFFFFF, argb | 0xFF000000);
            drawMark(screen, at, (argb >>> 24) / 255.0F);
        }
        drawFoot(screen, mouseX, mouseY);
    }

    private static void across(Screen screen, float x, float y, float w, float h, int left, int right) {
        screen.gradient(x, y, w, h, left, right, right, left);
    }

    /** What is behind a color that is see-through. */
    private static void drawSquares(Screen screen, float x, float y, float w, float h) {
        screen.rect(x, y, w, h, 0xFF9A9A9A);
        for (float down = 0.0F; down < h; down += SQUARE) {
            for (float right = down / SQUARE % 2.0F * SQUARE; right < w; right += SQUARE * 2.0F) {
                screen.rect(x + right, y + down, Math.min(SQUARE, w - right), Math.min(SQUARE, h - down), 0xFF666666);
            }
        }
    }

    private static void drawMark(Screen screen, float[] at, float part) {
        float x = at[0] + Numbers.clamp(part, 0.0F, 1.0F) * (at[2] - KNOB);
        screen.rect(x - 1.0F, at[1] - 1.0F, KNOB + 2.0F, at[3] + 2.0F, 0xFF101010);
        screen.rect(x, at[1] - 0.5F, KNOB, at[3] + 1.0F, 0xFFFFFFFF);
    }

    private void drawArea(Screen screen) {
        float[] at = bounds(Part.AREA);
        int full = Color.HSBtoRGB(this.hue, 1.0F, 1.0F);
        across(screen, at[0], at[1], at[2], at[3], 0xFFFFFFFF, full);
        screen.gradient(at[0], at[1], at[2], at[3], 0, 0, 0xFF000000, 0xFF000000);
        float x = at[0] + this.strong * at[2];
        float y = at[1] + (1.0F - this.bright) * at[3];
        screen.circle(x, y, 3.5F, 0xFF101010);
        screen.circle(x, y, 3.0F, 0xFFFFFFFF);
        screen.circle(x, y, 2.0F, this.setting.getValue() | 0xFF000000);
    }

    private void drawWheel(Screen screen) {
        float radius = ringRadius();
        float centerX = this.x + this.w * 0.5F;
        float centerY = this.y + radius;
        float wide = radius * RING;
        for (int i = 0; i < RING_PARTS; i++) {
            screen.arc(centerX, centerY, radius, wide, 360.0F * i / RING_PARTS, 360.0F / RING_PARTS, Color.HSBtoRGB((i + 0.5F) / RING_PARTS, 1.0F, 1.0F));
        }
        drawArea(screen);
        double angle = this.hue * Math.PI * 2.0D;
        float x = centerX + (float) Math.sin(angle) * (radius - wide * 0.5F);
        float y = centerY - (float) Math.cos(angle) * (radius - wide * 0.5F);
        screen.circle(x, y, wide * 0.5F + 1.0F, 0xFF101010);
        screen.circle(x, y, wide * 0.5F + 0.5F, 0xFFFFFFFF);
        screen.circle(x, y, wide * 0.5F - 0.75F, Color.HSBtoRGB(this.hue, 1.0F, 1.0F));
    }

    private void drawSliders(Screen screen) {
        int argb = this.setting.getValue() | 0xFF000000;
        Theme theme = screen.theme();
        for (Part part : new Part[]{Part.RED, Part.GREEN, Part.BLUE}) {
            float[] at = bounds(part);
            int shift = part == Part.RED ? 16 : part == Part.GREEN ? 8 : 0;
            int value = argb >>> shift & 0xFF;
            screen.text(part.name().substring(0, 1), this.x, at[1] - 1.0F, TEXT, theme.textOff);
            across(screen, at[0], at[1], at[2], at[3], argb & ~(0xFF << shift), argb | 0xFF << shift);
            drawMark(screen, at, value / 255.0F);
            String number = Integer.toString(value);
            screen.text(number, this.x + this.w - screen.textWidth(number, TEXT), at[1] - 1.0F, TEXT, theme.text);
        }
    }

    private void drawPalette(Screen screen, float mouseX, float mouseY) {
        float side = this.w / COLUMNS;
        int chosen = this.setting.getValue() & 0xFFFFFF;
        float[] mark = null;
        for (int row = 0; row <= SHADES.length; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                float left = this.x + column * side;
                float top = this.y + row * side;
                int rgb = palette(column, row);
                screen.rect(left + 0.5F, top + 0.5F, side - 1.0F, side - 1.0F, rgb);
                if ((rgb & 0xFFFFFF) == chosen) {
                    mark = new float[]{left, top};
                } else if (isIn(mouseX, mouseY, left, top, side, side)) {
                    screen.frame(left, top, side, side, rgb, 0xA0FFFFFF);
                }
            }
        }
        if (mark != null) {
            screen.frame(mark[0], mark[1], side, side, chosen | 0xFF000000, 0xFFFFFFFF);
        }
    }

    private float codeWidth() {
        return this.setting.isOpaque() ? 32.0F : 39.0F;
    }

    private void drawFoot(Screen screen, float mouseX, float mouseY) {
        Theme theme = screen.theme();
        float top = footTop();
        drawSquares(screen, this.x, top, FOOT, FOOT);
        screen.frame(this.x, top, FOOT, FOOT, this.setting.get(), theme.border);

        float left = this.x + FOOT + GAP;
        boolean isTyped = this.typed != null;
        screen.frame(left, top, codeWidth(), FOOT, isIn(mouseX, mouseY, left, top, codeWidth(), FOOT) ? theme.hover : theme.recessed, isTyped ? theme.accent : theme.border);
        screen.text(Text.of(isTyped ? "#" + this.typed + "_" : this.setting.hex()).size(TEXT).resize(codeWidth() - 4.0F).color(theme.text), left + 2.0F, top + 1.0F);

        float boxLeft = this.x + this.w - FOOT;
        String label = "Rainbow";
        boolean isOn = this.setting.isRainbow();
        float labelLeft = boxLeft - GAP - screen.textWidth(label, TEXT);
        if (labelLeft > left + codeWidth()) {
            screen.text(label, labelLeft, top + 1.0F, TEXT, isOn ? theme.text : theme.muted);
        }
        screen.frame(boxLeft, top, FOOT, FOOT, theme.recessed, theme.border);
        if (isOn) {
            screen.rect(boxLeft + 2.5F, top + 2.5F, FOOT - 5.0F, FOOT - 5.0F, this.setting.get() | 0xFF000000);
        }
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean press(float mouseX, float mouseY, int button) {
        boolean wasTyped = this.typed != null;
        enter();
        if (!isIn(mouseX, mouseY, this.x - KNOB, this.y - KNOB, this.w + KNOB * 2.0F, height(this.w) + KNOB * 2.0F)) {
            return false;
        }
        if (button == 1) {
            this.setting.reset();
            return true;
        }
        if (button != 0) {
            return true;
        }
        if (mouseY >= footTop()) {
            float left = this.x + FOOT + GAP;
            if (isIn(mouseX, mouseY, left, footTop(), codeWidth(), FOOT) && !wasTyped) {
                this.typed = "";
            } else if (mouseX > left + codeWidth() + GAP) {
                this.setting.setRainbow(!this.setting.isRainbow());
            }
            return true;
        }
        for (Part part : Part.values()) {
            float[] at = bounds(part);
            boolean isOnIt = part == Part.HUE && this.style == Style.WHEEL ? isOnRing(mouseX, mouseY)
                    : isIn(mouseX, mouseY, at[0] - KNOB, at[1] - KNOB, at[2] + KNOB * 2.0F, at[3] + KNOB * 2.0F);
            if (has(part) && isOnIt) {
                this.held = part;
                choose(mouseX, mouseY);
                break;
            }
        }
        return true;
    }

    private boolean isOnRing(float mouseX, float mouseY) {
        double away = Math.hypot(mouseX - this.x - this.w * 0.5F, mouseY - this.y - ringRadius());
        return away <= ringRadius() + KNOB && away >= ringRadius() * (1.0F - RING) - KNOB;
    }

    @Override
    public void release() {
        this.held = null;
    }

    /** The code of the color, after a click on it. Enter takes it, and escape leaves it as it was. */
    @Override
    public boolean type(char letter, int key) {
        if (this.typed == null) {
            return false;
        }
        if (key == Keyboard.KEY_ESCAPE) {
            this.typed = null;
        } else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            enter();
        } else if (key == Keyboard.KEY_BACK) {
            this.typed = this.typed.substring(0, Math.max(0, this.typed.length() - 1));
        } else if (Character.digit(letter, 16) >= 0 && this.typed.length() < (this.setting.isOpaque() ? 6 : 8)) {
            this.typed += Character.toUpperCase(letter);
        }
        return true;
    }

    private void enter() {
        if (this.typed != null && (this.typed.length() == 6 || this.typed.length() == 8)) {
            set(ColorSetting.parse(this.typed));
        }
        this.typed = null;
    }
}
