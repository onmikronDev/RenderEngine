package dev.onmikron.renderEngine.setting;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class ModeSetting extends Setting<String> {
    private List<String> modes;
    /** Of the modes that the user has hidden or disabled. */
    private final Map<String, Access> access = new HashMap<>();

    public ModeSetting(String name, String defaultMode, String... modes) {
        this(name, defaultMode, ImmutableList.copyOf(modes));
    }

    public ModeSetting(String name, String defaultMode, List<String> modes) {
        super(name, defaultMode);
        if (modes == null || modes.isEmpty()) {
            throw new IllegalArgumentException("ModeSetting requires at least one mode");
        }
        this.modes = ImmutableList.copyOf(modes);
        this.value = coerce(defaultMode);
    }

    @Override
    protected String coerce(String newValue) {
        String mode = find(newValue);
        if (mode == null) {
            mode = find(getDefaultValue());
        }
        return mode != null ? mode : this.modes.get(0);
    }

    /** As it is spelled in the list, or null. */
    private String find(String name) {
        for (String mode : this.modes) {
            if (mode.equalsIgnoreCase(name)) {
                return mode;
            }
        }
        return null;
    }

    /** For a list that changes while the game runs. */
    protected final void replaceModes(List<String> modes) {
        this.modes = ImmutableList.copyOf(modes);
    }

    public List<String> getModes() {
        return this.modes;
    }

    @Override
    public String getValue() {
        return allowed(super.getValue());
    }

    /** The mode itself, or the first one that is not disabled instead. */
    private String allowed(String mode) {
        if (getAccess(mode) != Access.DISABLED) {
            return mode;
        }
        for (String other : this.modes) {
            if (getAccess(other) != Access.DISABLED) {
                return other;
            }
        }
        return mode;
    }

    public Access getAccess(String mode) {
        return this.access.getOrDefault(mode, Access.SHOWN);
    }

    /** @return false if there is no such mode, or it would be the last one to be disabled */
    public boolean setAccess(String name, Access access) {
        String mode = find(name);
        if (mode == null || access == Access.DISABLED
                && this.modes.stream().allMatch(other -> other.equals(mode) || getAccess(other) == Access.DISABLED)) {
            return false;
        }
        change(() -> {
            if (access == Access.SHOWN) {
                this.access.remove(mode);
            } else {
                this.access.put(mode, access);
            }
        });
        return true;
    }

    /** Those to choose from. A hidden one is there only while it is in use. */
    public List<String> getShownModes() {
        if (this.access.isEmpty()) {
            return this.modes;
        }
        String used = getValue();
        return this.modes.stream().filter(mode -> getAccess(mode) == Access.SHOWN || mode.equals(used)).collect(Collectors.toList());
    }

    public boolean is(String mode) {
        return getValue().equalsIgnoreCase(mode);
    }

    /** Selects the next mode, or the previous one, wrapping around at the ends. */
    public void cycle(boolean forward) {
        List<String> shown = getShownModes();
        int next = Math.floorMod(shown.indexOf(getValue()) + (forward ? 1 : -1), shown.size());
        setValue(shown.get(next));
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(getStored());
    }

    @Override
    public void read(JsonElement saved) {
        setValue(saved.getAsString());
    }
}
