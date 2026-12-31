package dev.onmikron.example;

import dev.onmikron.renderEngine.effect.RenderEffect;
import dev.onmikron.renderEngine.entity.Figures;
import dev.onmikron.renderEngine.scene.Scene;
import net.minecraft.entity.player.EntityPlayer;

/** Other players in plain colors, one behind walls and another where they can be seen, with an outline. */
public final class ChamsExample extends RenderEffect {
    private static final int HIDDEN = 0xFFFF5050;
    private static final int VISIBLE = 0xFF50FF90;

    @Override
    public void draw3D(Scene scene) {
        Figures chams = scene.figures().armor().item().fill(0.5F).outline();
        // Light around them instead:      scene.figures().armor().item().halo(1.5F, 10.0F, 1.0F)
        // A shader of your own instead:   scene.figures().armor().item().shader("entity/chams_gradient.fsh")
        for (EntityPlayer player : mc.theWorld.playerEntities) {
            if (player != mc.thePlayer && player.isEntityAlive() && !player.isInvisible()) {
                chams.player(player).hidden(HIDDEN).visible(VISIBLE).seen(mc.thePlayer.canEntityBeSeen(player));
            }
        }
    }
}
