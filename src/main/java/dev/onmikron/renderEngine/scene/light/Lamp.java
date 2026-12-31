package dev.onmikron.renderEngine.scene.light;

import net.minecraft.util.Vec3;

/** Lights up what is around it for one picture, see {@link dev.onmikron.renderEngine.scene.Scene#lamp Scene#lamp}. {@code strength} is about 0.2 for a small one. */
public record Lamp(Vec3 middle, float radius, int color, float strength) {
}
