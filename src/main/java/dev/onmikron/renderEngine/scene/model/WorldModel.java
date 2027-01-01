package dev.onmikron.renderEngine.scene.model;

import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * An item, block or other model of the game in a {@link dev.onmikron.renderEngine.scene.Scene Scene}, as bright as by day:
 *
 * <pre>scene.block(state, x, y, z, 1.0D).color(0xFFFF5050).opacity(0.5F);</pre>
 */
public final class WorldModel extends Drawn<WorldModel> {
    /** The part of the depth range for what shows through walls: it still hides its own far side. */
    private static final double NEAREST = 0.05D;

    private final Runnable model;
    private final float x;
    private final float y;
    private final float z;
    private final float size;
    /** From its middle, or 0 where nobody knows it. */
    private final float reach;
    private float turned;
    private int color = Tint.NONE;
    private float opacity = 1.0F;
    private boolean throughWalls;

    private WorldModel(Runnable model, float x, float y, float z, float size, float reach) {
        this.model = model;
        this.reach = reach;
        this.x = x;
        this.y = y;
        this.z = z;
        this.size = size;
    }

    public static WorldModel item(ItemStack stack, float x, float y, float z, float size) {
        return new WorldModel(() -> Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.GROUND),
                x, y, z, size, size * 0.5F);
    }

    public static WorldModel block(IBlockState state, float x, float y, float z, float size) {
        return new WorldModel(() -> {
            Minecraft mc = Minecraft.getMinecraft();
            mc.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
            GlStateManager.pushMatrix();
            // The game turns it by 90 degrees, as it does in carts.
            GlStateManager.rotate(-90.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.translate(-0.5F, -0.5F, 0.5F);
            mc.getBlockRendererDispatcher().renderBlockBrightness(state, 1.0F);
            GlStateManager.popMatrix();
        }, x, y, z, size, size * 0.5F);
    }

    public static WorldModel model(ResourceLocation texture, Runnable model, float x, float y, float z, float size) {
        return new WorldModel(() -> {
            Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
            GlStateManager.disableCull();
            GlStateManager.pushMatrix();
            GlStateManager.scale(1.0F, -1.0F, -1.0F);
            model.run();
            GlStateManager.popMatrix();
            GlStateManager.enableCull();
        }, x, y, z, size, 0.0F);
    }

    /** Around the axis that points up, in degrees. */
    public WorldModel turned(float degrees) {
        this.turned = degrees;
        return this;
    }

    /** ARGB; white leaves it as it is. */
    public WorldModel color(int argb) {
        this.color = argb;
        return this;
    }

    /** In the color of the client, see {@link RenderStyle}. */
    public WorldModel color() {
        return color(RenderStyle.color());
    }

    /** From 0 to 1. The game leaves out what is below a tenth. */
    @Override
    public WorldModel opacity(float opacity) {
        this.opacity = opacity;
        return this;
    }

    /** Also shows behind blocks. */
    public WorldModel throughWalls() {
        this.throughWalls = true;
        return this;
    }

    public static void draw(List<WorldModel> models) {
        bright(() -> {
            GlStateManager.enableTexture2D();
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GlStateManager.enableAlpha();
            GlStateManager.enableCull();
            GlStateManager.enableRescaleNormal();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            RenderHelper.enableStandardItemLighting();
            for (WorldModel model : models) {
                if (model.isPlain()) {
                    model.draw();
                } else {
                    model.draw(model.x, model.y, model.z, model.reach, model::draw);
                }
            }
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
        });
    }

    private void draw() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.pushMatrix();
        GlStateManager.translate(this.x, this.y, this.z);
        GlStateManager.rotate(this.turned, 0.0F, 1.0F, 0.0F);
        GlStateManager.scale(this.size, this.size, this.size);
        if (this.throughWalls) {
            GL11.glDepthRange(0.0D, NEAREST);
        }
        try {
            Tint.body(Tint.of(this.color, this.opacity), this.model);
        } finally {
            if (this.throughWalls) {
                GL11.glDepthRange(0.0D, 1.0D);
            }
            GlStateManager.popMatrix();
        }
    }

    /** What is drawn in there does not get darker at night. */
    public static void bright(Runnable drawing) {
        float lightX = OpenGlHelper.lastBrightnessX;
        float lightY = OpenGlHelper.lastBrightnessY;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, 240.0F);
        try {
            drawing.run();
        } finally {
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        }
    }
}
