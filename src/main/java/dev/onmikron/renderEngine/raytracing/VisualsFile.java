package dev.onmikron.renderEngine.raytracing;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.setting.Setting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Keeps the options of the new graphics. They belong to the computer, not to a config, so they have a file of their own. */
public final class VisualsFile {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Visuals");

    /** The file as it was read: what this version does not know stays in it. */
    private static JsonObject read = new JsonObject();

    private VisualsFile() {
    }

    private static Path file() {
        return RenderEngine.host().dataFolder().resolve("visuals.json");
    }

    public static void load() {
        if (!Files.isRegularFile(file())) {
            return;
        }
        try {
            JsonObject json = new JsonParser().parse(new String(Files.readAllBytes(file()), StandardCharsets.UTF_8)).getAsJsonObject();
            read = json;
            for (Setting<?> setting : Visuals.settings()) {
                JsonElement value = json.get(setting.getName());
                if (value == null) {
                    continue;
                }
                try {
                    setting.read(value);
                } catch (RuntimeException e) {
                    // The others still count.
                    LOGGER.warn("Cannot read {} in {}: {}", setting.getName(), file(), value);
                }
            }
            VisualLooks.load(json);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Cannot read {}", file(), e);
        }
    }

    public static void save() {
        JsonObject json = read;
        for (Setting<?> setting : Visuals.settings()) {
            JsonElement value = setting.write();
            if (value != null) {
                json.add(setting.getName(), value);
            }
        }
        VisualLooks.save(json);
        try {
            Files.createDirectories(file().getParent());
            Files.write(file(), new GsonBuilder().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOGGER.warn("Cannot write {}", file(), e);
        }
    }
}
