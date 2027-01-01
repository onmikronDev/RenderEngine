package dev.onmikron.renderEngine.setting;

import com.google.gson.JsonElement;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

public abstract class Setting<T> {
    private final String name;
    private final T defaultValue;
    protected T value;
    private Supplier<Boolean> visibility;
    private Consumer<T> onChange;
    private String group;
    private String label;
    private boolean groupSwitch;
    private Access access = Access.SHOWN;

    protected Setting(String name, T defaultValue) {
        this.name = Objects.requireNonNull(name, "name");
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public String getName() {
        return this.name;
    }

    /** What the menu shows; the name is also the key in saved configs. */
    public String getLabel() {
        return this.label == null ? this.name : this.label;
    }

    /** For names that are long only to be unique within their module: the section already tells the rest. */
    public void setLabel(String label) {
        this.label = label;
    }

    /** What counts: while the user has the option disabled, that is not what was set. */
    public T getValue() {
        return this.access == Access.DISABLED ? disabledValue() : this.value;
    }

    /** What was set and belongs in the config, even if it does not count now. */
    public T getStored() {
        return this.value;
    }

    /** What counts while the option is disabled. */
    protected T disabledValue() {
        return this.defaultValue;
    }

    public final Access getAccess() {
        return this.access;
    }

    public final void setAccess(Access access) {
        change(() -> this.access = access);
    }

    /** Tells who listens if another value counts after it. */
    protected final void change(Runnable action) {
        T before = getValue();
        action.run();
        T now = getValue();
        if (this.onChange != null && !Objects.equals(before, now)) {
            this.onChange.accept(now);
        }
    }

    public T getDefaultValue() {
        return this.defaultValue;
    }

    public void setValue(T newValue) {
        T coerced = coerce(newValue);
        change(() -> this.value = coerced);
    }

    protected T coerce(T newValue) {
        return newValue;
    }

    public void reset() {
        setValue(this.defaultValue);
    }

    /** For a file, to be given to {@link #read} again. Null for a setting that is not kept. */
    public JsonElement write() {
        return null;
    }

    /** Takes what {@link #write} gave. What cannot be read throws a RuntimeException and changes nothing. */
    public void read(JsonElement saved) {
    }

    /** The section of the menu the setting is folded away in, or null if it is always listed. */
    public String getGroup() {
        return this.group;
    }

    public void setGroup(String group) {
        this.group = group;
    }

    /** Whether it turns its whole section on and off; the menu then has it in the section's header. */
    public boolean isGroupSwitch() {
        return this.groupSwitch;
    }

    public void setGroupSwitch(boolean groupSwitch) {
        this.groupSwitch = groupSwitch;
    }

    /** Whether the menu lists it. */
    public boolean isVisible() {
        return this.access == Access.SHOWN && isApplicable();
    }

    /** Whether it does something with the other settings as they are, hidden by the user or not. */
    public final boolean isApplicable() {
        return this.visibility == null || Boolean.TRUE.equals(this.visibility.get());
    }

    public Setting<T> visibleWhen(Supplier<Boolean> visibility) {
        this.visibility = visibility;
        return this;
    }

    public Setting<T> onChange(Consumer<T> onChange) {
        this.onChange = onChange;
        return this;
    }
}
