package dev.onmikron.renderEngine.screen.picker;

import dev.onmikron.renderEngine.screen.Screen;

/**
 * Something in a menu with which the player chooses a value. Keep it in a field, draw it in each picture, and hand it what the
 * player does:
 *
 * <pre>
 * picker.draw(screen, x, y, 120, mouseX, mouseY);
 * picker.press(mouseX, mouseY, button);   // mouseClicked
 * picker.release();                       // mouseReleased
 * picker.wheel(mouseX, mouseY, 1);        // up, or -1 down
 * picker.type(typed, key);                // keyTyped
 * </pre>
 *
 * Places are in interface units, as everywhere on the {@link Screen}.
 */
public abstract class Picker {
    /** Where it was drawn last. */
    protected float x;
    protected float y;
    protected float w;

    /** How high it is when it is that wide. */
    public abstract float height(float w);

    public final void draw(Screen screen, float x, float y, float w, float mouseX, float mouseY) {
        this.x = x;
        this.y = y;
        this.w = w;
        paint(screen, mouseX, mouseY);
    }

    protected abstract void paint(Screen screen, float mouseX, float mouseY);

    /** @return whether it was on something of this */
    public abstract boolean press(float mouseX, float mouseY, int button);

    public void release() {
    }

    /** @return whether it was for this */
    public boolean wheel(float mouseX, float mouseY, int up) {
        return false;
    }

    /** @return whether it was for this, and so nothing else should happen, such as the menu closing */
    public boolean type(char typed, int key) {
        return false;
    }

    protected static boolean isIn(float mouseX, float mouseY, float x, float y, float w, float h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
