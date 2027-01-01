package dev.onmikron.renderEngine.screen.picker;

import dev.onmikron.renderEngine.screen.Screen;
import dev.onmikron.renderEngine.setting.ModeSetting;
import dev.onmikron.renderEngine.style.Theme;
import dev.onmikron.renderEngine.text.FontManager;
import dev.onmikron.renderEngine.util.Numbers;
import org.lwjgl.input.Keyboard;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Chooses one of many, such as a font, from a list that scrolls. After a click on the field above it only what has the typed letters in it is listed. */
public final class ListPicker extends Picker {
    private static final float ROW = 10.0F;
    private static final float FIELD = 11.0F;
    private static final float GAP = 2.0F;
    private static final float TEXT = 7.0F;
    private static final float BAR = 2.0F;
    private static final int ROWS = 7;

    private final ModeSetting setting;
    /** Which row is the first to see. */
    private int first = -1;
    private String typed = "";
    private boolean listens;
    private boolean scrolls;

    public ListPicker(ModeSetting setting) {
        this.setting = setting;
    }

    private List<String> found() {
        String wanted = this.typed.toLowerCase(Locale.ROOT);
        return this.setting.getShownModes().stream().filter(mode -> mode.toLowerCase(Locale.ROOT).contains(wanted)).collect(Collectors.toList());
    }

    private float listTop() {
        return this.y + FIELD + GAP;
    }

    @Override
    public float height(float w) {
        return FIELD + GAP + ROW * ROWS;
    }

    private void scrollTo(int row, int rows) {
        this.first = Numbers.clamp(row, 0, Math.max(0, rows - ROWS));
    }

    @Override
    protected void paint(Screen screen, float mouseX, float mouseY) {
        Theme theme = screen.theme();
        List<String> found = found();
        String chosen = this.setting.getValue();
        if (this.first < 0) {
            // What is chosen in the middle.
            scrollTo(found.indexOf(chosen) - ROWS / 2, found.size());
        }
        if (this.scrolls) {
            scrollTo(Math.round((mouseY - listTop()) / (ROW * ROWS) * found.size() - ROWS * 0.5F), found.size());
        }
        scrollTo(this.first, found.size());

        screen.frame(this.x, this.y, this.w, FIELD, theme.recessed, this.listens ? theme.accent : theme.border);
        String field = this.listens ? this.typed + "_" : this.typed.isEmpty() ? "Search..." : this.typed;
        screen.text(FontManager.truncate(field, this.w - 6.0F, TEXT, "..."), this.x + 3.0F, this.y + 1.25F, TEXT, this.listens || !this.typed.isEmpty() ? theme.text : theme.muted);
        for (int i = 0; i < ROWS && this.first + i < found.size(); i++) {
            String mode = found.get(this.first + i);
            float top = listTop() + i * ROW;
            boolean isChosen = mode.equals(chosen);
            if (isChosen || isIn(mouseX, mouseY, this.x, top, this.w - BAR - 1.0F, ROW)) {
                screen.rect(this.x, top, this.w - BAR - 1.0F, ROW, isChosen ? theme.accentDim : theme.hover);
            }
            screen.text(FontManager.truncate(mode, this.w - BAR - 7.0F, TEXT, "..."), this.x + 3.0F, top + 0.75F, TEXT, isChosen ? theme.text : theme.textOff);
        }
        if (found.size() > ROWS) {
            float all = ROW * ROWS;
            float high = Math.max(6.0F, all * ROWS / found.size());
            screen.rect(this.x + this.w - BAR, listTop(), BAR, all, theme.track);
            screen.rect(this.x + this.w - BAR, listTop() + (all - high) * this.first / (found.size() - ROWS), BAR, high, theme.accent);
        }
    }

    @Override
    public boolean press(float mouseX, float mouseY, int button) {
        boolean isOnIt = isIn(mouseX, mouseY, this.x, this.y, this.w, height(this.w));
        this.listens = isOnIt && button == 0 && mouseY < this.y + FIELD;
        if (!isOnIt) {
            return false;
        }
        if (button == 1) {
            this.setting.reset();
            this.typed = "";
            this.first = -1;
        } else if (button == 0 && mouseY >= listTop()) {
            List<String> found = found();
            int row = this.first + (int) ((mouseY - listTop()) / ROW);
            if (mouseX >= this.x + this.w - BAR - 1.0F) {
                this.scrolls = found.size() > ROWS;
            } else if (row < found.size()) {
                this.setting.setValue(found.get(row));
            }
        }
        return true;
    }

    @Override
    public void release() {
        this.scrolls = false;
    }

    @Override
    public boolean wheel(float mouseX, float mouseY, int up) {
        if (!isIn(mouseX, mouseY, this.x, this.y, this.w, height(this.w))) {
            return false;
        }
        scrollTo(this.first - up * 2, found().size());
        return true;
    }

    @Override
    public boolean type(char typed, int key) {
        if (!this.listens) {
            return false;
        }
        if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            this.listens = false;
        } else if (key == Keyboard.KEY_BACK) {
            this.typed = this.typed.substring(0, Math.max(0, this.typed.length() - 1));
        } else if (typed >= ' ' && typed != 127) {
            this.typed += typed;
        }
        this.first = 0;
        return true;
    }
}
