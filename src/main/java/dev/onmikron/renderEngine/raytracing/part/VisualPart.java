package dev.onmikron.renderEngine.raytracing.part;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.pass.Reflections;
import dev.onmikron.renderEngine.setting.BooleanSetting;
import dev.onmikron.renderEngine.setting.ModeSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;
import dev.onmikron.renderEngine.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * One thing of the new graphics, such as water: its options, their rows in the menu, and what the shader for reflections has to
 * know of it. For a new one extend this and put it into the list in {@link Visuals}; the menu and the file follow from that.
 *
 * <pre>
 * final class WaterPart extends VisualPart {
 *     final BooleanSetting on = toggle("Reflective water", true, "Water", "Lakes and rivers with small waves");
 *     final NumberSetting strength = percent("Water strength", 100, 200, "Water strength", "How much they show");
 *
 *     WaterPart() {
 *         super("Raytracing", Needs.RAYS);
 *         when(this.on::get, "Water reflections are off", this.strength);
 *     }
 * }
 * </pre>
 */
public abstract class VisualPart {
    /** Without which all of it does nothing. */
    enum Needs {
        NOTHING("") {
            @Override
            boolean isThere() {
                return true;
            }
        },
        GRAPHICS("The new graphics are off") {
            @Override
            boolean isThere() {
                return Visuals.ENABLED.get();
            }
        },
        RAYS("Raytracing is off") {
            @Override
            boolean isThere() {
                return Visuals.isTraced();
            }
        };

        private final String missing;

        Needs(String missing) {
            this.missing = missing;
        }

        abstract boolean isThere();
    }

    /** One row of the menu. */
    public static final class Option {
        private final Setting<?> setting;
        private final String label;
        private final String hint;
        private final String unit;
        private final Needs needs;
        private BooleanSupplier usable = () -> true;
        private String whyNot;

        private Option(Setting<?> setting, String label, String hint, String unit, Needs needs) {
            this.setting = setting;
            this.label = label;
            this.hint = hint;
            this.unit = unit;
            this.needs = needs;
            this.whyNot = needs.missing;
        }

        public Setting<?> setting() {
            return this.setting;
        }

        public String label() {
            return this.label;
        }

        public String hint() {
            return this.hint;
        }

        /** Of a number. */
        public String unit() {
            return this.unit;
        }

        public boolean isUsable() {
            return this.needs.isThere() && this.usable.getAsBoolean();
        }

        public String whyNot() {
            return this.whyNot;
        }
    }

    private final String section;
    private final Needs needs;
    private final List<Option> options = new ArrayList<>();

    /** @param section of the menu; parts with the same one are below each other */
    VisualPart(String section, Needs needs) {
        this.section = section;
        this.needs = needs;
        // The fields of the class itself come after this, so the options know it.
    }

    public final String section() {
        return this.section;
    }

    /** In the order of the fields. */
    public final List<Option> options() {
        return this.options;
    }

    /** Tells the shader for reflections what it needs, each time a picture is made. */
    public void reflect(Reflections to) {
    }

    // ---------------------------------------------------------------- for the fields

    /** @param key its name in the file, which must stay */
    final BooleanSetting toggle(String key, boolean standard, String label, String hint) {
        return add(new BooleanSetting(key, standard), label, hint, "");
    }

    final NumberSetting percent(String key, int standard, int most, String label, String hint) {
        return number(key, standard, 0, most, 1, "%", label, hint);
    }

    final NumberSetting number(String key, int standard, int least, int most, int step, String unit, String label, String hint) {
        return add(new NumberSetting(key, standard, (double) least, (double) most, (double) step), label, hint, unit);
    }

    /** @param modes the first one is the standard */
    final ModeSetting choice(String key, String label, String hint, String... modes) {
        return add(new ModeSetting(key, modes[0], modes), label, hint, "");
    }

    /** One that is elsewhere, as the render engine needs it too. */
    final void show(Setting<?> setting, String label, String hint, String unit) {
        add(setting, label, hint, unit);
    }

    private <S extends Setting<?>> S add(S setting, String label, String hint, String unit) {
        this.options.add(new Option(setting, label, hint, unit, this.needs));
        return setting;
    }

    /** Those can only be changed while that is so. */
    final void when(BooleanSupplier usable, String whyNot, Setting<?>... settings) {
        List<Setting<?>> which = ImmutableList.copyOf(settings);
        for (Option option : this.options) {
            if (which.contains(option.setting)) {
                option.usable = usable;
                option.whyNot = whyNot;
            }
        }
    }

    /** From 0 to 1, or more for those that go further. */
    public static float share(NumberSetting setting) {
        return setting.getFloat() / 100.0F;
    }
}
