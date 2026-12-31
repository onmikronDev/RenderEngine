package dev.onmikron.renderEngine.effect;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.scene.Space;
import dev.onmikron.renderEngine.scene.StageView;
import dev.onmikron.renderEngine.style.RenderStyle;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.resources.DefaultPlayerSkin;

import java.util.List;
import java.util.function.Consumer;

/**
 * A small scene inside the menu with a floor at height 0, in which effects are drawn by the same code as in the world.
 * It needs no world and changes nothing in it. Each preview has one, which keeps its time.
 */
public final class PreviewStage {
    public enum Pose {
        STAND,
        WALK,
        JUMP,
        FLY,
        GLIDE,
        HIT,
        HURT
    }

    private static ModelPlayer wide;
    private static ModelPlayer slim;

    private final StageView view;
    private long last = RenderStyle.nanos();
    private double seconds;
    private double time;
    private double sinceBeat = 1.0E3D;
    private int beats;

    public PreviewStage(StageView view) {
        this.view = view;
    }

    /** Since the last frame. */
    public double seconds() {
        return this.seconds;
    }

    public double time() {
        return this.time;
    }

    /** @return the number of the beat if one is due, which comes that often, else -1 */
    public int beat(double every) {
        if (this.sinceBeat < every) {
            return -1;
        }
        this.sinceBeat = 0.0D;
        return this.beats++;
    }

    public double sinceBeat() {
        return this.sinceBeat;
    }

    /** Within that rectangle, in interface units. */
    public void draw(float x, float y, float w, float h, Runnable scene) {
        long now = RenderStyle.nanos();
        this.seconds = Numbers.clamp((now - this.last) / 1.0E9D, 0.0D, 0.05D);
        this.last = now;
        this.time += this.seconds;
        this.sinceBeat += this.seconds;
        this.view.draw(x, y, w, h, scene);
    }

    // ---------------------------------------------------------------- the player

    /** The player's own model with their skin, without a player. @param part how far a strike is */
    public void figure(double x, double y, double z, float yaw, Pose pose, float part) {
        figure(x, y, z, yaw, pose, part, Minecraft.getMinecraft().thePlayer, model -> {
        });
    }

    /** @param player whose skin it is, or null for the standard one @param more draws what else moves with the model, such as a cape */
    public void figure(double x, double y, double z, float yaw, Pose pose, float part, AbstractClientPlayer player, Consumer<ModelPlayer> more) {
        boolean thin = player != null && "slim".equals(player.getSkinType());
        ModelPlayer model = model(thin);
        pose(model, pose, part);

        List<ModelRenderer> pieces = ImmutableList.of(model.bipedHead, model.bipedBody, model.bipedRightArm, model.bipedLeftArm, model.bipedRightLeg, model.bipedLeftLeg,
                model.bipedHeadwear, model.bipedBodyWear, model.bipedRightArmwear, model.bipedLeftArmwear, model.bipedRightLegwear, model.bipedLeftLegwear);
        StageView.model(() -> {
            Space.move(x, y, z);
            Space.turn(180.0F - yaw, 0.0F, 1.0F, 0.0F);
            if (pose == Pose.GLIDE) {
                Space.move(0.0F, 0.7F, 0.5F);
                Space.turn(-68.0F, 1.0F, 0.0F, 0.0F);
            }
            Space.size(-0.9375F, -0.9375F, 0.9375F);
            Space.move(0.0F, -1.501F, 0.0F);
        }, player == null ? DefaultPlayerSkin.getDefaultSkinLegacy() : player.getLocationSkin(), pose == Pose.HURT ? 0xFF8080 : 0xFFFFFF, pieces, () -> more.accept(model));
    }

    /** The model of {@link #figure}, standing still, for who draws it in another way. */
    public ModelPlayer stand() {
        AbstractClientPlayer player = Minecraft.getMinecraft().thePlayer;
        ModelPlayer model = model(player != null && "slim".equals(player.getSkinType()));
        pose(model, Pose.STAND, 0.0F);
        return model;
    }

    private static ModelPlayer model(boolean thin) {
        if (wide == null) {
            wide = new ModelPlayer(0.0F, false);
            slim = new ModelPlayer(0.0F, true);
        }
        return thin ? slim : wide;
    }

    private void pose(ModelPlayer model, Pose pose, float part) {
        float breath = (float) Math.sin(this.time * 1.7D) * 0.04F;
        float swing = pose == Pose.WALK ? (float) Math.sin(this.time * 7.0D) * 0.7F : 0.0F;
        float arms = 0.06F + breath;
        float forward = 0.0F;
        float legs = 0.0F;
        switch (pose) {
            case JUMP:
                forward = -0.5F;
                legs = 0.35F;
                break;
            case FLY:
                arms = 0.25F + breath;
                forward = 0.15F;
                legs = 0.12F;
                break;
            case GLIDE:
                forward = 0.1F;
                break;
            case HURT:
                arms = 0.35F;
                legs = 0.25F;
                break;
            default:
                break;
        }
        angles(model.bipedHead, pose == Pose.GLIDE ? -0.9F : pose == Pose.HURT ? -0.15F : breath, 0.0F);
        angles(model.bipedBody, 0.0F, 0.0F);
        float strike = pose == Pose.HIT ? (float) Math.sin(Math.min(1.0F, part) * Math.PI) * -1.7F - 0.25F : 0.0F;
        angles(model.bipedRightArm, forward - swing + strike, arms);
        angles(model.bipedLeftArm, forward + swing, -arms);
        angles(model.bipedRightLeg, swing + legs, 0.0F);
        angles(model.bipedLeftLeg, -swing - legs, 0.0F);
        copy(model.bipedHead, model.bipedHeadwear);
        copy(model.bipedBody, model.bipedBodyWear);
        copy(model.bipedRightArm, model.bipedRightArmwear);
        copy(model.bipedLeftArm, model.bipedLeftArmwear);
        copy(model.bipedRightLeg, model.bipedRightLegwear);
        copy(model.bipedLeftLeg, model.bipedLeftLegwear);
    }

    private static void angles(ModelRenderer piece, float x, float z) {
        piece.rotateAngleX = x;
        piece.rotateAngleY = 0.0F;
        piece.rotateAngleZ = z;
    }

    private static void copy(ModelRenderer from, ModelRenderer to) {
        to.rotateAngleX = from.rotateAngleX;
        to.rotateAngleY = from.rotateAngleY;
        to.rotateAngleZ = from.rotateAngleZ;
    }
}
