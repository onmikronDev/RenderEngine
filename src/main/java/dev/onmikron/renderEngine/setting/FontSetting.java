package dev.onmikron.renderEngine.setting;

import com.google.common.collect.ImmutableSet;
import com.google.gson.JsonElement;
import dev.onmikron.renderEngine.text.TextFont;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A font to choose: the engine's, the game's, those in {@link TextFont#folder} and those of the computer. Give it to
 * {@link dev.onmikron.renderEngine.Host#font Host#font}, or to one text. {@link dev.onmikron.renderEngine.screen.picker.ListPicker ListPicker} shows
 * all of them.
 */
public class FontSetting extends ModeSetting {
    private boolean complete;

    public FontSetting(String name) {
        this(name, TextFont.STANDARD.name());
    }

    /** @param font as for {@link TextFont#of(String)}, so also a file or a link */
    public FontSetting(String name, String font) {
        super(name, font, ImmutableSet.of(TextFont.STANDARD.name(), TextFont.MINECRAFT.name(), font).asList());
    }

    public TextFont get() {
        return TextFont.of(getValue());
    }

    /** Also looks for them, so they may be more the next time. */
    @Override
    public List<String> getModes() {
        if (!this.complete) {
            this.complete = TextFont.isSearched();
            fill();
        }
        return super.getModes();
    }

    /** Looks into the folder again. */
    public void refresh() {
        this.complete = false;
    }

    private void fill() {
        List<String> names = new ArrayList<>(TextFont.names());
        for (String kept : Arrays.asList(getDefaultValue(), this.value)) {
            if (names.stream().noneMatch(kept::equalsIgnoreCase)) {
                names.add(kept);
            }
        }
        replaceModes(names);
    }

    /** Also one that is not in the list, such as a link. */
    public void set(String font) {
        if (super.getModes().stream().noneMatch(font::equalsIgnoreCase)) {
            List<String> more = new ArrayList<>(super.getModes());
            more.add(font);
            replaceModes(more);
        }
        setValue(font);
    }

    @Override
    public List<String> getShownModes() {
        getModes();
        return super.getShownModes();
    }

    @Override
    public void read(JsonElement saved) {
        set(saved.getAsString());
    }
}
