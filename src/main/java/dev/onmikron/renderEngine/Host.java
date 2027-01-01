package dev.onmikron.renderEngine;

import dev.onmikron.renderEngine.style.Theme;
import dev.onmikron.renderEngine.text.TextFont;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ingame.GuiChat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

import java.nio.file.Path;

/**
 * What the engine asks the client that uses it: colors, sizes, and what the user turned off. Everything has an answer, so
 * write only the methods that matter and hand it to {@link RenderEngine#start}. Called often, so answer quickly.
 */
public interface Host {
    /** As the panels look without a theme of the client. */
    Theme STANDARD = new Theme("Standard", 0xFF14161C, 0xFF1A1D25, 0xFF0F1116, 0xFF232732, 0xFF2C313D, 0xFF2C313D,
            0xFF7AA2F7, 0x807AA2F7, 0xFFE6E9F0, 0xFFA3A9B8, 0xFF7B8294, 0xFFBB9AF7);

    // ---------------------------------------------------------------- how it looks

    /** Of panels and text. */
    default Theme theme() {
        return STANDARD;
    }

    /** That of all text which does not say another. Any font can be it, see {@link TextFont#of(String)}. */
    default TextFont font() {
        return TextFont.STANDARD;
    }

    /** ARGB: the color of everything that does not say another. It may move. */
    default int accent() {
        return theme().accent | 0xFF000000;
    }

    /** ARGB: the other end of gradients. */
    default int second() {
        return (theme().second != 0 ? theme().second : theme().accent) | 0xFF000000;
    }

    /** Whether {@link dev.onmikron.renderEngine.style.RenderStyle#color(String, int)} gives visuals the accent in place of a color of their own. */
    default boolean colorsEffects() {
        return false;
    }

    /** How bright what glows is, on top of {@link dev.onmikron.renderEngine.style.RenderStyle#GLOW RenderStyle#GLOW}: 1 as designed, 0 for no glow. */
    default float glow() {
        return 1.0F;
    }

    /** Size of the interface relative to the game's GUI scale. */
    default float uiScale() {
        return 1.0F;
    }

    /** Whether the game shows blurred behind {@link dev.onmikron.renderEngine.screen.Screen#panel Screen#panel}. */
    default boolean blursPanels() {
        return true;
    }

    /** How solid {@link dev.onmikron.renderEngine.screen.Screen#panel Screen#panel} is: 1 as designed, 0 for none. */
    default float panelOpacity() {
        return 1.0F;
    }

    /** What to draw in place of a text, such as with other names for players. */
    default String text(String text) {
        return text;
    }

    // ---------------------------------------------------------------- what is shown

    /** Whether only effects show that say {@link dev.onmikron.renderEngine.effect.RenderEffect#showsInGhostMode RenderEffect#showsInGhostMode}. */
    default boolean isGhostMode() {
        return false;
    }

    /** Whether the client does not draw this entity, so that reflections leave it out too. */
    default boolean hides(Entity entity) {
        return false;
    }

    /** Whether the engine does the fog of the world. Without it there are no lamps on blocks and no wind but with raytracing. */
    default boolean drawsFog() {
        return true;
    }

    default boolean hidesBlindness() {
        return false;
    }

    /** Whether something falls from the sky while it rains. @param real whether it does in this biome */
    default boolean falls(boolean real) {
        return real;
    }

    /** Whether that is rain and not snow. @param real whether it is in this biome */
    default boolean isRain(boolean real) {
        return real;
    }

    /** How far every place is moved towards full light, from 0 to 1. */
    default float fullBright() {
        return 0.0F;
    }

    /** Whom a shader pack is told about, or null. */
    default EntityLivingBase target() {
        return null;
    }

    // ---------------------------------------------------------------- the rest

    /** Whether the player can move panels now, see {@link dev.onmikron.renderEngine.screen.Panel#movable Panel#movable}. The mouse has to be free. */
    default boolean movesPanels() {
        return Minecraft.getMinecraft().currentScreen instanceof GuiChat;
    }

    /** Where {@code visuals.json} with the options of the raytracing and {@code panels.json} with the places of panels are. */
    default Path dataFolder() {
        return Minecraft.getMinecraft().mcDataDir.toPath().resolve("renderengine");
    }

    /** Where ffmpeg is, which {@link dev.onmikron.renderEngine.picture.Media Media} needs for videos. Null for one in the {@link #dataFolder}, or else the one that the computer has. */
    default String ffmpeg() {
        return null;
    }

    /** What {@link dev.onmikron.renderEngine.measure.Costs Costs} calls that one, or null for the name of its class. */
    default String nameOf(Object owner) {
        return null;
    }

    /** Whether an error of an effect has been dealt with. If not, the log has it once. */
    default boolean survives(Object owner, Throwable error) {
        return false;
    }
}
