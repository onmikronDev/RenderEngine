package dev.onmikron.renderEngine.entity;

import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws the model of a player without what the game does around it, such as names, shadows and colors. Client thread only. */
public final class PlayerBody {
    private static final float PIXEL = 0.0625F;
    /** The game draws players that much smaller than their model. */
    private static final float SIZE = 0.9375F;

    /** What players of one model wear and hold. */
    private static final class Worn {
        private final LayerRenderer<?> armor;
        private final LayerRenderer<?> head;
        private final LayerRenderer<?> item;

        private Worn(LayerRenderer<?> armor, LayerRenderer<?> head, LayerRenderer<?> item) {
            this.armor = armor;
            this.head = head;
            this.item = item;
        }
    }

    private static final Map<RenderPlayer, Worn> WORN = new WeakHashMap<>();

    private PlayerBody() {
    }

    /** Only the model with its skin, facing the given way, at the current origin and in the current color. */
    public static void ghost(RenderPlayer renderer, AbstractClientPlayer player, float yaw, float pitch, float partialTicks) {
        show(renderer.getMainModel(), player);
        renderer.bindTexture(player.getLocationSkin());
        model(renderer, player, yaw, 0.0F, pitch, partialTicks);
    }

    /** The same without the outer layer of the skin and without a texture. */
    public static void plain(RenderPlayer renderer, AbstractClientPlayer player, float yaw, float headYaw, float pitch, float partialTicks) {
        ModelPlayer model = renderer.getMainModel();
        show(model, player);
        model.bipedHeadwear.showModel = false;
        model.bipedBodyWear.showModel = false;
        model.bipedLeftArmwear.showModel = false;
        model.bipedRightArmwear.showModel = false;
        model.bipedLeftLegwear.showModel = false;
        model.bipedRightLegwear.showModel = false;
        model(renderer, player, yaw, headYaw, pitch, partialTicks);
    }

    /** Right after {@link #plain}, what the player wears and holds, with textures. */
    public static void worn(RenderPlayer renderer, AbstractClientPlayer player, float headYaw, float pitch, float partialTicks, boolean armor, boolean item) {
        Worn worn = WORN.computeIfAbsent(renderer, of -> new Worn(new LayerBipedArmor(of), new LayerCustomHead(of.getMainModel().bipedHead), new LayerHeldItem(of)));
        if (armor) {
            layer(worn.armor, player, headYaw, pitch, partialTicks);
            layer(worn.head, player, headYaw, pitch, partialTicks);
        }
        if (item) {
            layer(worn.item, player, headYaw, pitch, partialTicks);
        }
    }

    @SuppressWarnings("unchecked")
    private static void layer(LayerRenderer<?> layer, AbstractClientPlayer player, float headYaw, float pitch, float partialTicks) {
        ((LayerRenderer<AbstractClientPlayer>) layer).doRenderLayer(player, swing(player, partialTicks), swingAmount(player, partialTicks), partialTicks,
                player.ticksExisted + partialTicks, headYaw, pitch, PIXEL);
    }

    private static void model(RenderPlayer renderer, AbstractClientPlayer player, float yaw, float headYaw, float pitch, float partialTicks) {
        float swing = swing(player, partialTicks);
        float amount = swingAmount(player, partialTicks);
        ModelPlayer model = renderer.getMainModel();
        model.swingProgress = player.getSwingProgress(partialTicks);
        model.isRiding = player.isRiding();
        model.isChild = false;
        model.setLivingAnimations(player, swing, amount, partialTicks);
        GlStateManager.rotate(180.0F - yaw, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(-SIZE, -SIZE, SIZE);
        GlStateManager.translate(0.0F, -1.5078125F, 0.0F);
        model.render(player, swing, amount, player.ticksExisted + partialTicks, headYaw, pitch, PIXEL);
    }

    /** As RenderPlayer#setModelVisibilities. */
    private static void show(ModelPlayer model, AbstractClientPlayer player) {
        if (player.isSpectator()) {
            model.setInvisible(false);
            model.bipedHead.showModel = true;
            model.bipedHeadwear.showModel = true;
            return;
        }
        ItemStack held = player.inventory.getCurrentItem();
        model.setInvisible(true);
        model.bipedHeadwear.showModel = player.isWearing(EnumPlayerModelParts.HAT);
        model.bipedBodyWear.showModel = player.isWearing(EnumPlayerModelParts.JACKET);
        model.bipedLeftLegwear.showModel = player.isWearing(EnumPlayerModelParts.LEFT_PANTS_LEG);
        model.bipedRightLegwear.showModel = player.isWearing(EnumPlayerModelParts.RIGHT_PANTS_LEG);
        model.bipedLeftArmwear.showModel = player.isWearing(EnumPlayerModelParts.LEFT_SLEEVE);
        model.bipedRightArmwear.showModel = player.isWearing(EnumPlayerModelParts.RIGHT_SLEEVE);
        model.heldItemLeft = 0;
        model.heldItemRight = held == null ? 0 : 1;
        model.aimedBow = false;
        model.isSneak = player.isSneaking();
        if (held != null && player.getItemInUseCount() > 0) {
            EnumAction action = held.getItemUseAction();
            if (action == EnumAction.BLOCK) {
                model.heldItemRight = 3;
            } else if (action == EnumAction.BOW) {
                model.aimedBow = true;
            }
        }
    }

    private static float swing(AbstractClientPlayer player, float partialTicks) {
        return player.limbSwing - player.limbSwingAmount * (1.0F - partialTicks);
    }

    private static float swingAmount(AbstractClientPlayer player, float partialTicks) {
        return Math.min(1.0F, player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount) * partialTicks);
    }
}
