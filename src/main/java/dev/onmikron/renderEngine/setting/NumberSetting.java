package dev.onmikron.renderEngine.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.onmikron.renderEngine.util.Numbers;

import java.util.function.DoubleSupplier;

public class NumberSetting extends Setting<Double> {
    private final double min;
    private final double max;
    private final double increment;
    private DoubleSupplier limit;
    private String unit = "";

    public NumberSetting(String name, double defaultValue, double min, double max, double increment) {
        super(name, defaultValue);
        this.min = Math.min(min, max);
        this.max = Math.max(min, max);
        this.increment = increment > 0.0D ? increment : 0.0D;
        this.value = coerce(defaultValue);
    }

    @Override
    protected Double coerce(Double newValue) {
        if (newValue == null || !Double.isFinite(newValue)) {
            return getDefaultValue();
        }
        double clamped = Numbers.clamp(newValue, this.min, this.max);
        if (this.increment > 0.0D) {
            double steps = Math.round((clamped - this.min) / this.increment);
            clamped = Numbers.clamp(this.min + steps * this.increment, this.min, this.max);
        }
        return clamped;
    }

    /** What the menu shows behind the number, with its space if it has one. */
    public NumberSetting unit(String unit) {
        this.unit = unit;
        return this;
    }

    public String getUnit() {
        return this.unit;
    }

    public double getMin() {
        return this.min;
    }

    /** The most that counts right now, see {@link #limitedTo}. */
    public double getMax() {
        return this.limit == null ? this.max : Math.min(this.max, this.limit.getAsDouble());
    }

    /** For a maximum that is lower at times. A higher value is kept and saved, and counts again once it may. */
    public NumberSetting limitedTo(DoubleSupplier limit) {
        this.limit = limit;
        return this;
    }

    public double getDouble() {
        return Math.min(getValue(), getMax());
    }

    public float getFloat() {
        return (float) getDouble();
    }

    public int getInt() {
        return (int) Math.round(getDouble());
    }

    @Override
    public JsonElement write() {
        return new JsonPrimitive(getStored());
    }

    @Override
    public void read(JsonElement saved) {
        setValue(saved.getAsDouble());
    }
}
