package dev.onmikron.renderEngine.screen.picker;

import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.setting.KeySetting;
import dev.onmikron.renderEngine.style.Theme;
import org.lwjgl.input.Keyboard;

/** Chooses the key of a {@link KeySetting}, in one of several {@link Style styles}. A right click takes the key away. */
public final class KeyPicker extends Picker {
    public enum Style {
        /** One field: after a click on it the next key or mouse button is taken. */
        FIELD,
        /** The field, and below it a keyboard to click on. */
        KEYBOARD
    }

    private static final float FIELD = 12.0F;
    private static final float GAP = 3.0F;
    private static final float TEXT = 7.0F;
    private static final float SMALL = 4.5F;
    /** How many keys as wide as a letter fit into a row. */
    private static final float ROW = 15.0F;

    /** @param w compared to a letter */
    private static final class Key {
        private final int key;
        private final String label;
        private final float w;

        private Key(int key, String label, float w) {
            this.key = key;
            this.label = label;
            this.w = w;
        }
    }

    private static final Key[][] KEYS = {
            {key(Keyboard.KEY_F1, "F1", 1.25F), key(Keyboard.KEY_F2, "F2", 1.25F), key(Keyboard.KEY_F3, "F3", 1.25F), key(Keyboard.KEY_F4, "F4", 1.25F),
                    key(Keyboard.KEY_F5, "F5", 1.25F), key(Keyboard.KEY_F6, "F6", 1.25F), key(Keyboard.KEY_F7, "F7", 1.25F), key(Keyboard.KEY_F8, "F8", 1.25F),
                    key(Keyboard.KEY_F9, "F9", 1.25F), key(Keyboard.KEY_F10, "F10", 1.25F), key(Keyboard.KEY_F11, "F11", 1.25F), key(Keyboard.KEY_F12, "F12", 1.25F)},
            {key(Keyboard.KEY_GRAVE, "`", 1.0F), key(Keyboard.KEY_1, "1", 1.0F), key(Keyboard.KEY_2, "2", 1.0F), key(Keyboard.KEY_3, "3", 1.0F),
                    key(Keyboard.KEY_4, "4", 1.0F), key(Keyboard.KEY_5, "5", 1.0F), key(Keyboard.KEY_6, "6", 1.0F), key(Keyboard.KEY_7, "7", 1.0F),
                    key(Keyboard.KEY_8, "8", 1.0F), key(Keyboard.KEY_9, "9", 1.0F), key(Keyboard.KEY_0, "0", 1.0F), key(Keyboard.KEY_MINUS, "-", 1.0F),
                    key(Keyboard.KEY_EQUALS, "=", 1.0F), key(Keyboard.KEY_BACK, "Back", 2.0F)},
            {key(Keyboard.KEY_TAB, "Tab", 1.5F), key(Keyboard.KEY_Q, "Q", 1.0F), key(Keyboard.KEY_W, "W", 1.0F), key(Keyboard.KEY_E, "E", 1.0F),
                    key(Keyboard.KEY_R, "R", 1.0F), key(Keyboard.KEY_T, "T", 1.0F), key(Keyboard.KEY_Y, "Y", 1.0F), key(Keyboard.KEY_U, "U", 1.0F),
                    key(Keyboard.KEY_I, "I", 1.0F), key(Keyboard.KEY_O, "O", 1.0F), key(Keyboard.KEY_P, "P", 1.0F), key(Keyboard.KEY_LBRACKET, "[", 1.0F),
                    key(Keyboard.KEY_RBRACKET, "]", 1.0F), key(Keyboard.KEY_BACKSLASH, "\\", 1.5F)},
            {key(Keyboard.KEY_CAPITAL, "Caps", 1.75F), key(Keyboard.KEY_A, "A", 1.0F), key(Keyboard.KEY_S, "S", 1.0F), key(Keyboard.KEY_D, "D", 1.0F),
                    key(Keyboard.KEY_F, "F", 1.0F), key(Keyboard.KEY_G, "G", 1.0F), key(Keyboard.KEY_H, "H", 1.0F), key(Keyboard.KEY_J, "J", 1.0F),
                    key(Keyboard.KEY_K, "K", 1.0F), key(Keyboard.KEY_L, "L", 1.0F), key(Keyboard.KEY_SEMICOLON, ";", 1.0F), key(Keyboard.KEY_APOSTROPHE, "'", 1.0F),
                    key(Keyboard.KEY_RETURN, "Enter", 2.25F)},
            {key(Keyboard.KEY_LSHIFT, "Shift", 2.25F), key(Keyboard.KEY_Z, "Z", 1.0F), key(Keyboard.KEY_X, "X", 1.0F), key(Keyboard.KEY_C, "C", 1.0F),
                    key(Keyboard.KEY_V, "V", 1.0F), key(Keyboard.KEY_B, "B", 1.0F), key(Keyboard.KEY_N, "N", 1.0F), key(Keyboard.KEY_M, "M", 1.0F),
                    key(Keyboard.KEY_COMMA, ",", 1.0F), key(Keyboard.KEY_PERIOD, ".", 1.0F), key(Keyboard.KEY_SLASH, "/", 1.0F), key(Keyboard.KEY_RSHIFT, "Shift", 2.75F)},
            {key(Keyboard.KEY_LCONTROL, "Ctrl", 1.5F), key(Keyboard.KEY_LMENU, "Alt", 1.5F), key(Keyboard.KEY_SPACE, "Space", 5.0F), key(Keyboard.KEY_RMENU, "Alt", 1.5F),
                    key(Keyboard.KEY_RCONTROL, "Ctrl", 1.5F), key(Keyboard.KEY_LEFT, "\u2190", 1.0F), key(Keyboard.KEY_UP, "\u2191", 1.0F), key(Keyboard.KEY_DOWN, "\u2193", 1.0F),
                    key(Keyboard.KEY_RIGHT, "\u2192", 1.0F)},
            {key(KeySetting.mouse(0), "Mouse 1", 3.0F), key(KeySetting.mouse(1), "Mouse 2", 3.0F), key(KeySetting.mouse(2), "Mouse 3", 3.0F),
                    key(KeySetting.mouse(3), "Mouse 4", 3.0F), key(KeySetting.mouse(4), "Mouse 5", 3.0F)}
    };

    private final KeySetting setting;
    private Style style;
    private boolean listens;

    public KeyPicker(KeySetting setting) {
        this(setting, Style.FIELD);
    }

    public KeyPicker(KeySetting setting, Style style) {
        this.setting = setting;
        this.style = style;
    }

    private static Key key(int key, String label, float w) {
        return new Key(key, label, w);
    }

    public KeyPicker style(Style style) {
        this.style = style;
        return this;
    }

    /** Whether the next key is taken. */
    public boolean isListening() {
        return this.listens;
    }

    /** As wide as it is high. */
    private static float side(float w) {
        return w / ROW;
    }

    @Override
    public float height(float w) {
        return FIELD + (this.style == Style.KEYBOARD ? GAP + side(w) * KEYS.length : 0.0F);
    }

    @Override
    protected void paint(Screen screen, float mouseX, float mouseY) {
        Theme theme = screen.theme();
        boolean isOver = isIn(mouseX, mouseY, this.x, this.y, this.w, FIELD);
        screen.frame(this.x, this.y, this.w, FIELD, isOver ? theme.hover : theme.recessed, this.listens ? theme.accent : theme.border);
        String text = this.listens ? "Press a key..." : this.setting.keyName();
        screen.centered(text, this.x + this.w * 0.5F, this.y + 1.75F, TEXT, this.listens ? theme.accent : this.setting.isSet() ? theme.text : theme.muted);
        if (this.style != Style.KEYBOARD) {
            return;
        }
        Key over = keyAt(mouseX, mouseY);
        float side = side(this.w);
        float top = this.y + FIELD + GAP;
        for (Key[] row : KEYS) {
            float left = this.x;
            for (Key key : row) {
                boolean isChosen = this.setting.is(key.key);
                screen.frame(left + 0.25F, top + 0.25F, key.w * side - 0.5F, side - 0.5F, isChosen ? theme.accent | 0xFF000000 : key == over ? theme.hover : theme.recessed, theme.border);
                screen.centered(key.label, left + key.w * side * 0.5F, top + side * 0.5F - SMALL * 0.68F, SMALL, isChosen ? 0xFFFFFFFF : theme.textOff);
                left += key.w * side;
            }
            top += side;
        }
    }

    private Key keyAt(float mouseX, float mouseY) {
        float side = side(this.w);
        int row = (int) Math.floor((mouseY - this.y - FIELD - GAP) / side);
        if (this.style != Style.KEYBOARD || row < 0 || row >= KEYS.length || mouseX < this.x) {
            return null;
        }
        float left = this.x;
        for (Key key : KEYS[row]) {
            left += key.w * side;
            if (mouseX < left) {
                return key;
            }
        }
        return null;
    }

    @Override
    public boolean press(float mouseX, float mouseY, int button) {
        boolean isOnIt = isIn(mouseX, mouseY, this.x, this.y, this.w, height(this.w));
        if (this.listens) {
            this.listens = false;
            // With the left and right button the player only ends it, as on the keyboard both can be chosen on purpose.
            if (button > 1) {
                this.setting.setValue(KeySetting.mouse(button));
                return true;
            }
            return isOnIt;
        }
        if (!isOnIt) {
            return false;
        }
        Key key = keyAt(mouseX, mouseY);
        if (button == 1) {
            this.setting.setValue(KeySetting.NONE);
        } else if (button == 0 && key != null) {
            this.setting.setValue(key.key);
        } else if (button == 0 && mouseY < this.y + FIELD) {
            this.listens = true;
        }
        return true;
    }

    /** While it listens: escape and delete take the key away. */
    @Override
    public boolean type(char typed, int key) {
        if (!this.listens) {
            return false;
        }
        this.listens = false;
        this.setting.setValue(key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_DELETE ? KeySetting.NONE : key);
        return true;
    }
}
