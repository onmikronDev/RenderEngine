package dev.onmikron.renderEngine.screen;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.style.Theme;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Where the player has put the panels that are {@link Panel#movable}. Client thread only. */
public final class PanelPlaces {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Panels");
    /** So near to an edge or the middle it jumps there. */
    private static final float NEAR = 4.0F;
    /** What is left between a panel and the edge that it jumped to. */
    private static final float MARGIN = 4.0F;

    /** @param side to which edge it keeps its distance: 0 left or top, 0.5 the middle, 1 right or bottom */
    private static final class Kept {
        private final float sideX;
        private final float sideY;
        private final float x;
        private final float y;

        private Kept(float sideX, float sideY, float x, float y) {
            this.sideX = sideX;
            this.sideY = sideY;
            this.x = x;
            this.y = y;
        }

        float x() {
            return this.x;
        }

        float y() {
            return this.y;
        }

        Screen.Spot of(float w, float h) {
            return new Screen.Spot((UiScale.width() - w) * this.sideX + this.x, (UiScale.height() - h) * this.sideY + this.y);
        }
    }

    private static final class Box {
        private final float x;
        private final float y;
        private final float w;
        private final float h;

        private Box(float x, float y, float w, float h) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
        }

        float x() {
            return this.x;
        }

        float y() {
            return this.y;
        }

        boolean has(float atX, float atY) {
            return atX >= this.x && atY >= this.y && atX < this.x + this.w && atY < this.y + this.h;
        }
    }

    private static Map<String, Kept> places;
    /** In this picture and in the last one; the later ones are above the others. */
    private static Map<String, Box> drawn = new LinkedHashMap<>();
    private static Map<String, Box> last = new LinkedHashMap<>();
    /** The one that the player holds. */
    private static String held;
    private static float heldX;
    private static float heldY;
    private static boolean wasDown;
    private static boolean wasRightDown;
    private static String over;
    private static boolean middleX;
    private static boolean middleY;

    private PanelPlaces() {
    }

    /** Before the panels of a picture are drawn. */
    public static void move(Screen screen) {
        last = drawn;
        drawn = new LinkedHashMap<>();
        over = null;
        middleX = false;
        middleY = false;
        boolean can = RenderEngine.host().movesPanels() && !Mouse.isGrabbed();
        boolean down = can && Mouse.isButtonDown(0);
        boolean rightDown = can && Mouse.isButtonDown(1);
        if (can) {
            float mouseX = Mouse.getX() / UiScale.pixels();
            float mouseY = (Minecraft.getMinecraft().displayHeight - Mouse.getY()) / UiScale.pixels();
            last.forEach((name, box) -> over = box.has(mouseX, mouseY) ? name : over);
            if (down && !wasDown && over != null) {
                held = over;
                heldX = mouseX - last.get(over).x;
                heldY = mouseY - last.get(over).y;
            }
            if (rightDown && !wasRightDown && over != null && held == null && places().remove(over) != null) {
                save();
            }
            Box box = held == null ? null : last.get(held);
            if (down && box != null) {
                over = held;
                places().put(held, kept(mouseX - heldX, mouseY - heldY, box.w, box.h));
            }
        }
        if (!down && held != null) {
            held = null;
            save();
        }
        wasDown = down;
        wasRightDown = rightDown;
        if (middleX) {
            screen.rect(screen.width() * 0.5F - 0.5F, 0.0F, 1.0F, screen.height(), 0x60FFFFFF);
        }
        if (middleY) {
            screen.rect(0.0F, screen.height() * 0.5F - 0.5F, screen.width(), 1.0F, 0x60FFFFFF);
        }
    }

    private static Kept kept(float x, float y, float w, float h) {
        float[] across = kept(x, w, UiScale.width());
        float[] down = kept(y, h, UiScale.height());
        middleX = across[2] != 0.0F;
        middleY = down[2] != 0.0F;
        return new Kept(across[0], down[0], across[1], down[1]);
    }

    /** To which side it keeps how much distance, and whether it is right in the middle. */
    private static float[] kept(float at, float size, float screen) {
        float room = screen - size;
        at = Numbers.clamp(at, 0.0F, Math.max(0.0F, room));
        if (Math.abs(at - room * 0.5F) < NEAR) {
            return new float[]{0.5F, 0.0F, 1.0F};
        }
        if (Math.abs(at - MARGIN) < NEAR) {
            at = MARGIN;
        } else if (Math.abs(room - MARGIN - at) < NEAR) {
            at = room - MARGIN;
        }
        float middle = (at + size * 0.5F) / screen;
        float side = middle < 1.0F / 3.0F ? 0.0F : middle > 2.0F / 3.0F ? 1.0F : 0.5F;
        return new float[]{side, at - room * side, 0.0F};
    }

    /** Where that one is now, which is where the caller wants it until the player has moved it. */
    static Screen.Spot place(String name, float x, float y, float w, float h) {
        Kept kept = places().get(name);
        Screen.Spot spot = new Screen.Spot(x, y);
        if (kept != null) {
            Screen.Spot wanted = kept.of(w, h);
            // Also in a window that is smaller than the one it was put in.
            spot = new Screen.Spot(UiScale.snap(Numbers.clamp(wanted.x(), 0.0F, Math.max(0.0F, UiScale.width() - w))),
                    UiScale.snap(Numbers.clamp(wanted.y(), 0.0F, Math.max(0.0F, UiScale.height() - h))));
        }
        drawn.put(name, new Box(spot.x(), spot.y(), w, h));
        return spot;
    }

    /** Shows that it can be moved while the mouse is over it. */
    static void drawMark(Screen screen, String name, float x, float y, float w, float h) {
        if (name.equals(over)) {
            screen.frame(x - 1.0F, y - 1.0F, w + 2.0F, h + 2.0F, Theme.withAlpha(screen.theme().accent, name.equals(held) ? 50 : 25), screen.theme().accent | 0xFF000000);
        }
    }

    // ---------------------------------------------------------------- file

    private static Path file() {
        return RenderEngine.host().dataFolder().resolve("panels.json");
    }

    private static Map<String, Kept> places() {
        if (places != null) {
            return places;
        }
        places = new HashMap<>();
        if (Files.isRegularFile(file())) {
            try {
                for (Map.Entry<String, JsonElement> each : new JsonParser().parse(new String(Files.readAllBytes(file()), StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                    JsonObject kept = each.getValue().getAsJsonObject();
                    places.put(each.getKey(), new Kept(kept.get("sideX").getAsFloat(), kept.get("sideY").getAsFloat(), kept.get("x").getAsFloat(), kept.get("y").getAsFloat()));
                }
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Cannot read {}", file(), e);
            }
        }
        return places;
    }

    private static void save() {
        JsonObject json = new JsonObject();
        places().forEach((name, kept) -> {
            JsonObject one = new JsonObject();
            one.addProperty("sideX", kept.sideX);
            one.addProperty("sideY", kept.sideY);
            one.addProperty("x", kept.x);
            one.addProperty("y", kept.y);
            json.add(name, one);
        });
        try {
            Files.createDirectories(file().getParent());
            Files.write(file(), new GsonBuilder().setPrettyPrinting().create().toJson(json).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            LOGGER.warn("Cannot write {}", file(), e);
        }
    }
}
