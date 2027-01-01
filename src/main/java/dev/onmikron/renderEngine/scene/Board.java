package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.scene.model.Tint;
import dev.onmikron.renderEngine.scene.model.WorldModel;
import dev.onmikron.renderEngine.style.RenderStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.util.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.function.Consumer;

/**
 * A menu of the game that stands in the world, from {@link Scene#board}. 0, 0 is its middle, x goes right and y down as on the screen.
 * What stands out of it, in the same units, comes towards the viewer.
 */
public final class Board {
    /** Everything is drawn into the nearest part of the depth range: in front of the world, but still in its own order. */
    private static final double NEAREST = 0.05D;
    private static final float ITEM = 16.0F;
    /** So that text is not in the same place as what it is written on. */
    private static final float TEXT_OUT = 0.5F;
    /** Blocks are drawn smaller than flat items of the same size. */
    private static final float BLOCK_SIZE = 1.25F;

    private int color = Tint.NONE;
    private float opacity = 1.0F;

    private Board() {
    }

    /** ARGB, of what is drawn from now on; white leaves it as it is. */
    public Board color(int argb) {
        this.color = argb;
        return this;
    }

    /** In the color of the client, see {@link RenderStyle}. */
    public Board color() {
        return color(RenderStyle.color());
    }

    /** From 0 to 1, of what is drawn from now on. The game leaves out what is below a tenth. */
    public Board opacity(float opacity) {
        this.opacity = opacity;
        return this;
    }

    private int tint() {
        return Tint.of(this.color, this.opacity);
    }

    private static void blend() {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** @param yaw where someone looks who stands in front of it, also {@code pitch} */
    static void draw(float x, float y, float z, float yaw, float pitch, float pixel, Consumer<Board> drawing) {
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableCull();
        GlStateManager.enableTexture2D();
        GL11.glDepthRange(0.0D, NEAREST);
        try {
            GlStateManager.translate(x, y, z);
            GlStateManager.rotate(-yaw, 0.0F, 1.0F, 0.0F);
            GlStateManager.rotate(pitch, 1.0F, 0.0F, 0.0F);
            // From here on x goes right, y up and z towards the viewer.
            GlStateManager.rotate(180.0F, 0.0F, 1.0F, 0.0F);
            GlStateManager.scale(pixel, pixel, pixel);
            WorldModel.bright(() -> drawing.accept(new Board()));
        } finally {
            GL11.glDepthRange(0.0D, 1.0D);
        }
    }

    /** The part of a picture from {@code u, v} on that is as large as the given bounds, all in its pixels. @param pictureSize how wide and high all of it is */
    public void picture(ResourceLocation texture, float x, float y, float w, float h, float u, float v, float pictureSize) {
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.enableAlpha();
        blend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        Tint.flat(tint(), () -> quad(x, y, w, h, u / pictureSize, v / pictureSize, (u + w) / pictureSize, (v + h) / pictureSize));
    }

    private static void quad(float x, float y, float w, float h, float u0, float v0, float u1, float v1) {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(u0, v0);
        GL11.glVertex2f(x, -y);
        GL11.glTexCoord2f(u0, v1);
        GL11.glVertex2f(x, -y - h);
        GL11.glTexCoord2f(u1, v1);
        GL11.glVertex2f(x + w, -y - h);
        GL11.glTexCoord2f(u1, v0);
        GL11.glVertex2f(x + w, -y);
        GL11.glEnd();
    }

    /** In the game's font. */
    public void text(String text, float x, float y, int rgb) {
        written(x, y, TEXT_OUT, font -> font.drawString(text, 0, 0, rgb));
    }

    /** How many there are: ends at {@code right} and is over the items without standing in front of them. */
    public void count(int count, float right, float y) {
        String text = Integer.toString(count);
        GlStateManager.disableDepth();
        written(right, y, 1.0F, font -> font.drawStringWithShadow(text, -font.getStringWidth(text), 0.0F, 0xFFFFFF));
        GlStateManager.enableDepth();
    }

    private void written(float x, float y, float out, Consumer<FontRenderer> drawing) {
        GlStateManager.disableLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, -y, out);
        GlStateManager.scale(1.0F, -1.0F, 1.0F);
        blend();
        Tint.flat(tint(), () -> drawing.accept(Minecraft.getMinecraft().fontRendererObj));
        GlStateManager.popMatrix();
    }

    /** As in the inventory, around that place. @param size 1 for as large as there */
    public void item(ItemStack stack, float x, float y, float out, float size) {
        boolean block = isBlock(stack);
        float scale = ITEM * size * (block ? BLOCK_SIZE : 1.0F);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        RenderHelper.enableStandardItemLighting();
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, -y, out);
        GlStateManager.scale(scale, scale, scale);
        if (block) {
            GlStateManager.rotate(30.0F, 1.0F, 0.0F, 0.0F);
            GlStateManager.rotate(45.0F, 0.0F, 1.0F, 0.0F);
        } else {
            // As in the menu, where flat items have their full brightness.
            GlStateManager.disableLighting();
        }
        Tint.body(tint(), () -> Minecraft.getMinecraft().getRenderItem().renderItem(stack, ItemCameraTransforms.TransformType.GUI));
        GlStateManager.popMatrix();
        RenderHelper.disableStandardItemLighting();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** How far its middle has to stand out: as little as possible, or it leaves its slot when seen from the side. */
    public static float outOf(ItemStack stack) {
        return isBlock(stack) ? ITEM * 0.5F : 1.0F;
    }

    private static boolean isBlock(ItemStack stack) {
        return Minecraft.getMinecraft().getRenderItem().shouldRenderItemIn3D(stack);
    }

    /** What is drawn in there is that many times as large, around a place that is {@code down} from the middle. */
    public void scaled(float scale, float down, Runnable drawing) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.0F, -down, 0.0F);
        GlStateManager.scale(scale, scale, scale);
        try {
            drawing.run();
        } finally {
            GlStateManager.popMatrix();
        }
    }
}
