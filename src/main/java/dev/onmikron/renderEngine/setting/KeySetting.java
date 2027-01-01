package dev.onmikron.renderEngine.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Locale;

/**
 * A key or mouse button to choose, which {@link dev.onmikron.renderEngine.screen.picker.KeyPicker KeyPicker} shows. Keys have the numbers of
 * {@link Keyboard}, and mouse buttons those of the game: the button minus 100.
 */
public class KeySetting extends Setting<Integer> {
    public static final int NONE = Keyboard.KEY_NONE;
    private static final int MOUSE = -100;

    /** @param key such as Keyboard.KEY_R, or {@link #NONE} */
    public KeySetting(String name, int key) {
        super(name, key);
    }

    /** The number of a mouse button: 0 left, 1 right, 2 the wheel. */
    public static int mouse(int button) {
        return MOUSE + button;
    }

    @Override
    protected Integer coerce(Integer newValue) {
        return newValue == null ? getDefaultValue() : newValue;
    }

    @Override
    protected Integer disabledValue() {
        return NONE;
    }

    public int get() {
        return getValue();
    }

    public boolean isSet() {
        return get() != NONE;
    }

    /** Whether the player holds it now. In a menu too, so look at {@code mc.currentScreen} first. */
    public boolean isDown() {
        int key = get();
        return key < 0 ? Mouse.isButtonDown(key - MOUSE) : key != NONE && Keyboard.isKeyDown(key);
    }

    /** Whether it is that one, for where the game tells which key was pressed. */
    public boolean is(int key) {
        return isSet() && get() == key;
    }

    /** What to show: "R", "Mouse 4", or "None". */
    public String keyName() {
        return nameOf(get());
    }

    public static String nameOf(int key) {
        if (key < 0) {
            return "Mouse " + (key - MOUSE + 1);
        }
        String name = key == NONE || key >= Keyboard.KEYBOARD_SIZE ? null : Keyboard.getKeyName(key);
        if (name == null) {
            return key == NONE ? "None" : "Key " + key;
        }
        return switch (name) {
            case "LSHIFT" -> "Left Shift";
            case "RSHIFT" -> "Right Shift";
            case "LCONTROL" -> "Left Ctrl";
            case "RCONTROL" -> "Right Ctrl";
            case "LMENU" -> "Left Alt";
            case "RMENU" -> "Right Alt";
            case "BACK" -> "Backspace";
            case "CAPITAL" -> "Caps Lock";
            default -> name.length() < 2 ? name : name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
        };
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(getStored());
    }

    @Override
    public void read(JsonElement saved) {
        setValue(saved.getAsInt());
    }
}
