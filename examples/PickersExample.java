package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.Layer;
import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.screen.picker.ColorPicker;
import dev.onmikron.renderEngine.screen.picker.KeyPicker;
import dev.onmikron.renderEngine.screen.picker.ListPicker;
import dev.onmikron.renderEngine.screen.picker.Picker;
import dev.onmikron.renderEngine.setting.ColorSetting;
import dev.onmikron.renderEngine.setting.FontSetting;
import dev.onmikron.renderEngine.setting.KeySetting;
import dev.onmikron.renderEngine.text.Text;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Arrays;
import java.util.List;

/**
 * The example of docs/SETTINGS.md: a menu with all kinds of pickers. Add {@link #effect} once, and open it with
 * {@code mc.displayGuiScreen(new PickersExample())}.
 */
public final class PickersExample extends GuiScreen {
    private static final ColorSetting COLOR = new ColorSetting("Color", 0xFF7AA2F7);
    private static final KeySetting KEY = new KeySetting("Key", Keyboard.KEY_R);
    private static final FontSetting FONT = new FontSetting("Font");

    /** What is above it, where it is and how wide, and the picker. */
    private static final class Shown {
        private final String title;
        private final float x;
        private final float y;
        private final float w;
        private final Picker picker;

        private Shown(String title, float x, float y, float w, Picker picker) {
            this.title = title;
            this.x = x;
            this.y = y;
            this.w = w;
            this.picker = picker;
        }
    }

    private static final List<Shown> ALL = Arrays.asList(
            new Shown("SQUARE", 10.0F, 22.0F, 96.0F, new ColorPicker(COLOR)),
            new Shown("WHEEL", 116.0F, 22.0F, 96.0F, new ColorPicker(COLOR, ColorPicker.Style.WHEEL)),
            new Shown("SLIDERS", 10.0F, 128.0F, 96.0F, new ColorPicker(COLOR, ColorPicker.Style.SLIDERS)),
            new Shown("PALETTE", 116.0F, 128.0F, 96.0F, new ColorPicker(COLOR, ColorPicker.Style.PALETTE)),
            new Shown("KEYBOARD", 222.0F, 22.0F, 160.0F, new KeyPicker(KEY, KeyPicker.Style.KEYBOARD)),
            new Shown("FIELD", 222.0F, 132.0F, 75.0F, new KeyPicker(KEY)),
            new Shown("LIST", 307.0F, 132.0F, 75.0F, new ListPicker(FONT)));

    private final Screen screen = Screen.get();

    /** Draws the menu where the engine draws. */
    public static RenderEffect effect() {
        return new RenderEffect() {
            @Override
            public void draw2D(Screen screen) {
                if (Minecraft.getMinecraft().currentScreen instanceof PickersExample) {
                    ((PickersExample) Minecraft.getMinecraft().currentScreen).draw();
                }
            }

            @Override
            public Layer layer() {
                return Layer.TOP;
            }
        };
    }

    private void draw() {
        this.screen.panel(4.0F, 4.0F, 384.0F, 234.0F);
        for (Shown each : ALL) {
            this.screen.text(each.title, each.x, each.y - 11.0F, 7.0F, this.screen.theme().muted);
            each.picker.draw(this.screen, each.x, each.y, each.w, this.screen.mouseX(), this.screen.mouseY());
        }
        this.screen.text(Text.of("Ação! 123").font(FONT.get()).color(COLOR.get()).autoResize(75.0F, 40.0F), 222.0F, 160.0F);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        // Each is told, as one that is clicked beside stops waiting for a key.
        ALL.forEach(each -> each.picker.press(this.screen.mouseX(), this.screen.mouseY(), button));
    }

    @Override
    protected void mouseReleased(int x, int y, int button) {
        ALL.forEach(each -> each.picker.release());
    }

    @Override
    public void handleMouseInput() throws java.io.IOException {
        super.handleMouseInput();
        int wheel = Integer.signum(Mouse.getEventDWheel());
        if (wheel != 0) {
            ALL.forEach(each -> each.picker.wheel(this.screen.mouseX(), this.screen.mouseY(), wheel));
        }
    }

    @Override
    protected void keyTyped(char typed, int key) {
        if (ALL.stream().noneMatch(each -> each.picker.type(typed, key)) && key == Keyboard.KEY_ESCAPE) {
            this.mc.displayGuiScreen(null);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
