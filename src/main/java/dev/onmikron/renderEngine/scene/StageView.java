package dev.onmikron.renderEngine.scene;

import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.screen.ScissorStack;
import dev.onmikron.renderEngine.screen.UiScale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.Project;

/**
 * A little world of its own within a menu, with a camera that looks at its middle.
 *
 * @param turn around the middle @param down from above @param far how far away @param height of the middle
 */
public final class StageView {
    private final float turn;
    private final float down;
    private final float far;
    private final float height;

    public StageView(float turn, float down, float far, float height) {
        this.turn = turn;
        this.down = down;
        this.far = far;
        this.height = height;
    }

    public float turn() {
        return this.turn;
    }

    public float down() {
        return this.down;
    }

    public float far() {
        return this.far;
    }

    public float height() {
        return this.height;
    }

    private static final float FOV = 40.0F;
    private static final float PIXEL = 0.0625F;

    /** Within that rectangle, in interface units. What the scene draws in the world is drawn there. */
    public void draw(float x, float y, float w, float h, Runnable scene) {
        Minecraft mc = Minecraft.getMinecraft();
        float pixels = UiScale.pixels();
        int left = Math.round(x * pixels);
        int bottom = mc.displayHeight - Math.round((y + h) * pixels);
        // Draws what the menu has so far, too.
        ScissorStack.push(x, y, w, h);
        GlStateManager.viewport(left, bottom, Math.max(1, Math.round(w * pixels)), Math.max(1, Math.round(h * pixels)));
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Project.gluPerspective(FOV, w / h, 0.05F, 60.0F);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        Space.move(0.0F, 0.0F, -this.far);
        Space.turn(this.down, 1.0F, 0.0F, 0.0F);
        Space.turn(this.turn, 0.0F, 1.0F, 0.0F);
        Space.move(0.0F, -this.height, 0.0F);
        GlStateManager.enableDepth();
        clearDepth();

        RenderManager viewer = mc.getRenderManager();
        double viewerX = viewer.viewerPosX;
        double viewerY = viewer.viewerPosY;
        double viewerZ = viewer.viewerPosZ;
        viewer.viewerPosX = 0.0D;
        viewer.viewerPosY = 0.0D;
        viewer.viewerPosZ = 0.0D;
        try {
            WorldProjection.withCamera(scene);
        } finally {
            viewer.viewerPosX = viewerX;
            viewer.viewerPosY = viewerY;
            viewer.viewerPosZ = viewerZ;
            clearDepth();
            GlStateManager.matrixMode(GL11.GL_PROJECTION);
            GlStateManager.popMatrix();
            GlStateManager.matrixMode(GL11.GL_MODELVIEW);
            GlStateManager.popMatrix();
            GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            ScissorStack.pop();
        }
    }

    /** Only inside the scissors. */
    private static void clearDepth() {
        GlStateManager.depthMask(true);
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    /**
     * Pieces of one of the game's models there, lit as in a menu.
     *
     * @param place moves them there, with {@link Space}
     * @param tint  what the picture is multiplied by
     * @param after draws what else is to move with them
     */
    public static void model(Runnable place, ResourceLocation picture, int tint, Iterable<ModelRenderer> pieces, Runnable after) {
        Space.within(() -> {
            place.run();
            GlStateManager.enableTexture2D();
            GlStateManager.enableAlpha();
            GlStateManager.disableCull();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
            GlStateManager.enableRescaleNormal();
            RenderHelper.enableStandardItemLighting();
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GlStateManager.disableTexture2D();
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GlStateManager.color((tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, 1.0F);
            Minecraft.getMinecraft().getTextureManager().bindTexture(picture);
            for (ModelRenderer piece : pieces) {
                piece.render(PIXEL);
            }
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            after.run();
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableBlend();
            GlStateManager.enableCull();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        });
    }
}
