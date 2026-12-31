package dev.onmikron.renderEngine.text;

/** The color of a text that changes along its line. */
@FunctionalInterface
public interface TextColor {
    /** @param x where on the screen a letter starts */
    int at(float x);
}
