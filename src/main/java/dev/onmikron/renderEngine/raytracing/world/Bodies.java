package dev.onmikron.renderEngine.raytracing.world;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.raytracing.Visuals;
import dev.onmikron.renderEngine.raytracing.pass.Shot;
import dev.onmikron.renderEngine.util.Numbers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelBox;
import net.minecraft.client.model.ModelHorse;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityCaveSpider;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.EntityGiantZombie;
import net.minecraft.entity.monster.EntityGuardian;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Players and mobs as the boxes of their own models, in the pose they are drawn in, for shadows and reflections. Each
 * body also has a ball around it, so that rays that pass it do not look at its boxes.
 */
final class Bodies {
    private static final double RANGE = 48.0D;
    /** As in shadow.fsh and seen.glsl. */
    private static final int MAX_BODIES = 24;
    private static final int MAX_BOXES = 120;
    private static final int MAX_PARTS = 16;
    /** Of a model above the ground, in blocks. */
    private static final double MODEL_TOP = 1.5078125D;

    /** A turn and a place, both in the world. */
    private static final class Joint {
        private final double[] turn;
        private final double[] at;

        private Joint(double[] turn, double[] at) {
            this.turn = turn;
            this.at = at;
        }
    }

    /** @param color which of the three of {@link Figures} */
    private static final class Box {
        private final double[] turn;
        private final double[] middle;
        private final double[] half;
        private final int color;

        private Box(double[] turn, double[] middle, double[] half, int color) {
            this.turn = turn;
            this.middle = middle;
            this.half = half;
            this.color = color;
        }

        double volume() {
            return this.half[0] * this.half[1] * this.half[2];
        }
    }

    private final Figures figures = new Figures();
    private Method age;
    float[] boxes = new float[MAX_BOXES * 12];
    /** Two vectors for each: middle and radius, then first box, the one after the last, half its width and where its feet are. */
    float[] balls = new float[MAX_BODIES * 8];
    int count;

    void fill(Shot shot, World world, float partialTicks) {
        this.boxes = new float[MAX_BOXES * 12];
        this.balls = new float[MAX_BODIES * 8];
        this.count = 0;
        int used = 0;
        List<EntityLivingBase> near = world.loadedEntityList.stream().filter(EntityLivingBase.class::isInstance).map(EntityLivingBase.class::cast)
                .filter(entity -> !entity.isInvisible() && distance(entity, shot) < RANGE * RANGE)
                .sorted(Comparator.comparingDouble(entity -> distance(entity, shot))).limit(MAX_BODIES).collect(Collectors.toList());
        for (EntityLivingBase entity : near) {
            double[] at = {entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * partialTicks - Math.floor(shot.viewer[0]),
                    entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * partialTicks - Math.floor(shot.viewer[1]),
                    entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * partialTicks - Math.floor(shot.viewer[2])};
            List<Box> parts = partsOf(entity, at, partialTicks);
            if (parts.isEmpty() || used + parts.size() > MAX_BOXES) {
                parts = ImmutableList.of(whole(entity, at, partialTicks));
            }
            if (used + parts.size() > MAX_BOXES) {
                break;
            }
            float[][] colors = Visuals.BODIES.on.get() ? this.figures.colorsOf(entity) : null;
            put(parts, colors, used);
            this.balls[this.count * 8 - 2] = entity.width * 0.5F;
            this.balls[this.count * 8 - 1] = (float) at[1];
            used += parts.size();
        }
    }

    private static double distance(Entity entity, Shot shot) {
        return entity.getDistanceSq(shot.viewer[0], shot.viewer[1], shot.viewer[2]);
    }

    private void put(List<Box> parts, float[][] colors, int first) {
        double[] middle = new double[3];
        for (Box part : parts) {
            for (int i = 0; i < 3; i++) {
                middle[i] += part.middle[i] / parts.size();
            }
        }
        double radius = 0.0D;
        int to = first * 12;
        for (Box part : parts) {
            radius = Math.max(radius, length(part.middle[0] - middle[0], part.middle[1] - middle[1], part.middle[2] - middle[2]) + length(part.half[0], part.half[1], part.half[2]));
            for (int i = 0; i < 3; i++) {
                this.boxes[to + i] = (float) part.middle[i];
                this.boxes[to + 4 + i] = (float) part.half[i];
            }
            this.boxes[to + 3] = colors == null ? 0.0F : packed(colors[part.color]);
            for (int i = 0; i < 4; i++) {
                this.boxes[to + 8 + i] = (float) part.turn[i];
            }
            to += 12;
        }
        int ball = this.count++ * 8;
        for (int i = 0; i < 3; i++) {
            this.balls[ball + i] = (float) middle[i];
        }
        this.balls[ball + 3] = (float) radius;
        this.balls[ball + 4] = first;
        this.balls[ball + 5] = first + parts.size();
    }

    private static double length(double x, double y, double z) {
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** Three bytes in one number, which a float holds exactly. */
    private static float packed(float[] color) {
        int all = 0;
        for (int i = 0; i < 3; i++) {
            all = all << 8 | Numbers.clamp(Math.round(color[i] * 255.0F), 0, 255);
        }
        return all;
    }

    /** For what has no model that is known here. */
    private static Box whole(EntityLivingBase entity, double[] at, float partialTicks) {
        double yaw = Math.toRadians(-turned(entity.prevRenderYawOffset, entity.renderYawOffset, partialTicks));
        double half = entity.height * 0.45D;
        return new Box(around(1, yaw), new double[]{at[0], at[1] + entity.height * 0.5D, at[2]}, new double[]{entity.width * 0.42D, half, entity.width * 0.42D}, 1);
    }

    // ---------------------------------------------------------------- the model, as RendererLivingEntity#doRender poses it

    @SuppressWarnings({"unchecked", "rawtypes"})
    private List<Box> partsOf(EntityLivingBase entity, double[] at, float partialTicks) {
        Render<?> render = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(entity);
        if (!(render instanceof RendererLivingEntity) || entity instanceof EntityDragon) {
            return ImmutableList.of();
        }
        RendererLivingEntity<EntityLivingBase> living = (RendererLivingEntity<EntityLivingBase>) render;
        ModelBase model = living.getMainModel();
        ModelBiped biped = model instanceof ModelBiped ? (ModelBiped) model : null;
        boolean sneaks = biped != null && biped.isSneak;
        int right = biped == null ? 0 : biped.heldItemRight;
        int left = biped == null ? 0 : biped.heldItemLeft;
        boolean aims = biped != null && biped.aimedBow;
        try {
            float yaw = turned(entity.prevRenderYawOffset, entity.renderYawOffset, partialTicks);
            float head = turned(entity.prevRotationYawHead, entity.rotationYawHead, partialTicks);
            if (entity.isRiding() && entity.ridingEntity instanceof EntityLivingBase) {
                EntityLivingBase below = (EntityLivingBase) entity.ridingEntity;
                yaw = turned(below.prevRenderYawOffset, below.renderYawOffset, partialTicks);
                float aside = Numbers.clamp(MathHelper.wrapAngleTo180_float(head - yaw), -85.0F, 85.0F);
                yaw = head - aside + (aside * aside > 2500.0F ? aside * 0.2F : 0.0F);
            }
            model.swingProgress = entity.getSwingProgress(partialTicks);
            model.isRiding = entity.isRiding();
            model.isChild = entity.isChild();
            if (biped != null && entity instanceof EntityPlayer) {
                hold(biped, (EntityPlayer) entity);
            }
            float pitch = entity.prevRotationPitch + (entity.rotationPitch - entity.prevRotationPitch) * partialTicks;
            float amount = Math.min(1.0F, entity.prevLimbSwingAmount + (entity.limbSwingAmount - entity.prevLimbSwingAmount) * partialTicks);
            float swing = (entity.limbSwing - entity.limbSwingAmount * (1.0F - partialTicks)) * (entity.isChild() ? 3.0F : 1.0F);
            model.setLivingAnimations(entity, swing, amount, partialTicks);
            model.setRotationAngles(swing, amount, ageOf(living, entity, partialTicks), head - yaw, pitch, 0.0625F, entity);

            double[] turn = around(1, Math.toRadians(180.0F - yaw));
            if (entity.deathTime > 0) {
                turn = times(turn, around(2, Math.toRadians(90.0F * Math.min(1.0F, MathHelper.sqrt_float(Math.max(0.0F, entity.deathTime + partialTicks - 1.0F) / 20.0F * 1.6F)))));
            }
            // Models are upside down.
            turn = times(turn, around(2, Math.PI));
            double scale = scaleOf(entity);
            double[] feet = at.clone();
            if (entity.isSneaking() && entity instanceof EntityPlayer && !(entity instanceof EntityPlayerSP)) {
                feet[1] -= 0.125D;
            }
            // Young ones are half as large, with their feet where they were.
            double top = entity.isChild() ? -MODEL_TOP + 0.75D : -MODEL_TOP;
            Joint root = new Joint(turn, plus(feet, turned(turn, new double[]{0.0D, top * scale, 0.0D})));
            return read(model, biped, root, scale * (entity.isChild() ? 0.5D : 1.0D) / 16.0D);
        } catch (RuntimeException e) {
            // Of a model that needs more than it gets here.
            return ImmutableList.of();
        } finally {
            if (biped != null) {
                biped.isSneak = sneaks;
                biped.heldItemRight = right;
                biped.heldItemLeft = left;
                biped.aimedBow = aims;
            }
        }
    }

    /** As RenderPlayer#setModelVisibilities. */
    private static void hold(ModelBiped model, EntityPlayer player) {
        ItemStack held = player.inventory.getCurrentItem();
        model.isSneak = player.isSneaking();
        model.heldItemLeft = 0;
        model.heldItemRight = held == null ? 0 : 1;
        model.aimedBow = false;
        if (held != null && player.getItemInUseCount() > 0) {
            EnumAction action = held.getItemUseAction();
            model.heldItemRight = action == EnumAction.BLOCK ? 3 : 1;
            model.aimedBow = action == EnumAction.BOW;
        }
    }

    /** Wings and tails of some move by another number than their age. */
    private float ageOf(RendererLivingEntity<?> render, EntityLivingBase entity, float partialTicks) {
        try {
            if (this.age == null) {
                this.age = RendererLivingEntity.class.getDeclaredMethod("handleRotationFloat", EntityLivingBase.class, float.class);
                this.age.setAccessible(true);
            }
            return (Float) this.age.invoke(render, entity, partialTicks);
        } catch (ReflectiveOperationException e) {
            return entity.ticksExisted + partialTicks;
        }
    }

    /** As preRenderCallback of their renderers. */
    private static double scaleOf(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer || entity instanceof EntityVillager || entity instanceof EntityWitch) {
            return 0.9375D;
        }
        if (entity instanceof EntitySlime) {
            return ((EntitySlime) entity).getSlimeSize();
        }
        if (entity instanceof EntityCaveSpider) {
            return 0.7D;
        }
        if (entity instanceof EntityBat) {
            return 0.35D;
        }
        if (entity instanceof EntityGhast) {
            return 4.5D;
        }
        if (entity instanceof EntityGiantZombie) {
            return 6.0D;
        }
        if (entity instanceof EntityWither) {
            return 2.0D;
        }
        if (entity instanceof EntityGuardian && ((EntityGuardian) entity).isElder()) {
            return 2.35D;
        }
        if (entity instanceof EntitySkeleton && ((EntitySkeleton) entity).getSkeletonType() == 1) {
            return 1.2D;
        }
        return entity instanceof EntityOcelot && ((EntityOcelot) entity).isTamed() ? 0.8D : 1.0D;
    }

    private static List<Box> read(ModelBase model, ModelBiped biped, Joint root, double size) {
        List<Box> out = new ArrayList<>();
        if (biped != null) {
            // Without the second layer of clothes.
            add(out, biped.bipedHead, root, size, 2, false);
            add(out, biped.bipedBody, root, size, 1, false);
            add(out, biped.bipedRightArm, root, size, 1, false);
            add(out, biped.bipedLeftArm, root, size, 1, false);
            add(out, biped.bipedRightLeg, root, size, 0, false);
            add(out, biped.bipedLeftLeg, root, size, 0, false);
            return out;
        }
        Set<ModelRenderer> children = new HashSet<>();
        for (ModelRenderer part : model.boxList) {
            if (part.childModels != null) {
                children.addAll(part.childModels);
            }
        }
        for (ModelRenderer part : model.boxList) {
            if (!children.contains(part)) {
                add(out, part, root, size, 1, true);
            }
        }
        if (model instanceof ModelHorse) {
            // It always has the parts for chests and saddles, which are small.
            out.sort(Comparator.comparingDouble(Box::volume).reversed());
        }
        return out.size() <= MAX_PARTS ? out : out.stream().sorted(Comparator.comparingDouble(Box::volume).reversed()).limit(MAX_PARTS).collect(Collectors.toList());
    }

    private static void add(List<Box> out, ModelRenderer part, Joint parent, double size, int color, boolean deep) {
        if (part == null || part.isHidden || !part.showModel) {
            return;
        }
        double[] on = {part.rotationPointX * size + part.offsetX * size * 16.0D, part.rotationPointY * size + part.offsetY * size * 16.0D,
                part.rotationPointZ * size + part.offsetZ * size * 16.0D};
        double[] turn = times(parent.turn, times(around(2, part.rotateAngleZ), times(around(1, part.rotateAngleY), around(0, part.rotateAngleX))));
        Joint here = new Joint(turn, plus(parent.at, turned(parent.turn, on)));
        for (ModelBox box : part.cubeList) {
            double[] middle = {(box.posX1 + box.posX2) * 0.5D * size, (box.posY1 + box.posY2) * 0.5D * size, (box.posZ1 + box.posZ2) * 0.5D * size};
            // Flat ones would be missed.
            double[] half = {Math.max(0.01D, Math.abs(box.posX2 - box.posX1) * 0.5D * size), Math.max(0.01D, Math.abs(box.posY2 - box.posY1) * 0.5D * size),
                    Math.max(0.01D, Math.abs(box.posZ2 - box.posZ1) * 0.5D * size)};
            out.add(new Box(turn, plus(here.at, turned(turn, middle)), half, color));
        }
        if (deep && part.childModels != null) {
            for (ModelRenderer child : part.childModels) {
                add(out, child, here, size, color, true);
            }
        }
    }

    // ---------------------------------------------------------------- turns, as x, y, z and w

    private static float turned(float from, float to, float share) {
        return from + MathHelper.wrapAngleTo180_float(to - from) * share;
    }

    private static double[] around(int axis, double angle) {
        double[] out = new double[4];
        out[axis] = Math.sin(angle * 0.5D);
        out[3] = Math.cos(angle * 0.5D);
        return out;
    }

    /** First b, then a. */
    private static double[] times(double[] a, double[] b) {
        return new double[]{a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1], a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3], a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
    }

    private static double[] turned(double[] q, double[] v) {
        double x = q[1] * v[2] - q[2] * v[1] + q[3] * v[0];
        double y = q[2] * v[0] - q[0] * v[2] + q[3] * v[1];
        double z = q[0] * v[1] - q[1] * v[0] + q[3] * v[2];
        return new double[]{v[0] + 2.0D * (q[1] * z - q[2] * y), v[1] + 2.0D * (q[2] * x - q[0] * z), v[2] + 2.0D * (q[0] * y - q[1] * x)};
    }

    private static double[] plus(double[] a, double[] b) {
        return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }
}
