package dev.onmikron.renderEngine.raytracing;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import dev.onmikron.renderEngine.setting.ModeSetting;
import dev.onmikron.renderEngine.setting.NumberSetting;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Looks that set several sliders at once. Each keeps what the user changes in it. */
public final class VisualLooks {
    /** The user's own. */
    private static final String OWN = "Mine";
    private static final String KEY = "Looks";
    /** Only changed by {@link #set}, which sets the sliders too. */
    static final ModeSetting LOOK = new ModeSetting("Look", OWN, OWN, "Soft", "Muted", "Cinematic", "Clean");
    private static final List<NumberSetting> SLIDERS = ImmutableList.of(Visuals.LAVA.glow, Visuals.CLOUDS.cover, Visuals.PICTURE.bloom, Visuals.PICTURE.film,
            Visuals.PICTURE.exposure, Visuals.PICTURE.contrast, Visuals.PICTURE.saturation, Visuals.PICTURE.warmth, Visuals.PICTURE.sharpness,
            Visuals.PICTURE.vignette, Visuals.PICTURE.grain, Visuals.PICTURE.fringes);
    /** In that order. */
    private static final Map<String, List<Integer>> PRESETS = ImmutableMap.of(
            "Soft", ImmutableList.of(90, 45, 50, 55, 106, 92, 98, 14, 5, 8, 0, 0),
            "Muted", ImmutableList.of(65, 55, 15, 50, 100, 94, 62, -6, 15, 12, 6, 0),
            "Cinematic", ImmutableList.of(110, 65, 45, 80, 76, 118, 86, 10, 20, 50, 18, 12),
            "Clean", ImmutableList.of(70, 25, 8, 15, 110, 104, 112, 0, 45, 0, 0, 0));
    /** The sliders of the looks that are not chosen now, as the user left them. */
    private static final Map<String, List<Double>> LEFT = new LinkedHashMap<>();

    private VisualLooks() {
    }

    public static String get() {
        return LOOK.getValue();
    }

    public static List<String> all() {
        return LOOK.getModes();
    }

    public static void set(String look) {
        String before = LOOK.getValue();
        LOOK.setValue(look);
        if (LOOK.is(before)) {
            return;
        }
        LEFT.put(before, SLIDERS.stream().map(NumberSetting::getValue).collect(Collectors.toList()));
        List<Double> left = LEFT.remove(LOOK.getValue());
        if (left != null) {
            setSliders(left);
        } else {
            reset();
        }
    }

    /** Back to how the look has it. Nothing for the user's own. */
    static void reset() {
        List<Integer> preset = PRESETS.get(LOOK.getValue());
        if (preset != null) {
            setSliders(preset);
        }
    }

    private static void setSliders(List<? extends Number> values) {
        for (int i = 0; i < SLIDERS.size(); i++) {
            SLIDERS.get(i).setValue(values.get(i).doubleValue());
        }
    }

    /** After the settings themselves. */
    static void load(JsonObject json) {
        LEFT.clear();
        if (!json.has(KEY)) {
            return;
        }
        for (Map.Entry<String, JsonElement> look : json.getAsJsonObject(KEY).entrySet()) {
            if (LOOK.getModes().contains(look.getKey()) && !LOOK.is(look.getKey())) {
                JsonObject values = look.getValue().getAsJsonObject();
                List<Integer> preset = PRESETS.get(look.getKey());
                List<Double> left = new ArrayList<>();
                for (int i = 0; i < SLIDERS.size(); i++) {
                    NumberSetting slider = SLIDERS.get(i);
                    left.add(values.has(slider.getName()) ? values.get(slider.getName()).getAsDouble()
                            : preset != null ? preset.get(i).doubleValue() : slider.getDefaultValue());
                }
                LEFT.put(look.getKey(), left);
            }
        }
    }

    static void save(JsonObject json) {
        JsonObject before = json.has(KEY) ? json.getAsJsonObject(KEY) : new JsonObject();
        JsonObject looks = new JsonObject();
        LEFT.forEach((look, values) -> {
            JsonObject sliders = before.has(look) ? before.getAsJsonObject(look) : new JsonObject();
            for (int i = 0; i < SLIDERS.size(); i++) {
                sliders.addProperty(SLIDERS.get(i).getName(), values.get(i));
            }
            looks.add(look, sliders);
        });
        json.add(KEY, looks);
    }
}
