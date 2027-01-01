package dev.onmikron.renderEngine.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public class BooleanSetting extends Setting<Boolean> {
    public BooleanSetting(String name, boolean defaultValue) {
        super(name, defaultValue);
    }

    @Override
    protected Boolean coerce(Boolean newValue) {
        return newValue != null ? newValue : getDefaultValue();
    }

    @Override
    protected Boolean disabledValue() {
        return false;
    }

    public boolean get() {
        return Boolean.TRUE.equals(getValue());
    }

    public void toggle() {
        setValue(!get());
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(getStored());
    }

    @Override
    public void read(JsonElement saved) {
        setValue(saved.getAsBoolean());
    }
}
