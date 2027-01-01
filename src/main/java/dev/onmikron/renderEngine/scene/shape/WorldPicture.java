package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.scene.WorldPlane;
import dev.onmikron.renderEngine.style.Corner;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

/** A {@link Media} in a {@link dev.onmikron.renderEngine.scene.Scene Scene}, around its middle. Faces the viewer unless told otherwise. */
public final class WorldPicture extends Drawn<WorldPicture> {
    /** What is fainter does not hide what is behind it. */
    private static final float FAINT = 0.02F;

    private final Media media;
    private final float x;
    private final float y;
    private final float z;
    private final float high;
    private WorldPlane facing = WorldProjection.camera();
    private Corner corner = Corner.CENTER;
    private boolean throughWalls;

    public WorldPicture(Media media, float x, float y, float z, float high) {
        this.media = media;
        this.x = x;
        this.y = y;
        this.z = z;
        this.high = high;
    }

    /** Which part of it is at its place, instead of its middle: with {@link Corner#BOTTOM} it stands there. */
    public WorldPicture corner(Corner corner) {
        this.corner = corner;
        return this;
    }

    /** Lies in a plane that is turned like that one; seen from behind it is mirrored. */
    public WorldPicture facing(WorldPlane plane) {
        this.facing = plane;
        return this;
    }

    /** In degrees. */
    public WorldPicture turned(float degrees) {
        this.facing = this.facing.rolled(degrees);
        return this;
    }

    /** Also shows behind blocks. */
    public WorldPicture throughWalls() {
        this.throughWalls = true;
        return this;
    }

    /** For the engine. */
    public void draw() {
        GlState.guard(() -> {
            this.media.move();
            if (!this.media.isReady()) {
                return;
            }
            float wide = this.high * this.media.width() / this.media.height();
            WorldPlane plane = this.facing.at(this.x, this.y, this.z).moved((0.5F - this.corner.across()) * wide, (this.corner.down() - 0.5F) * this.high, 0.0F);
            if (isPlain()) {
                drawPlain(plane, wide);
            } else {
                draw(plane.x(), plane.y(), plane.z(), Math.max(wide, this.high) * 0.5F, () -> drawPlain(plane, wide));
            }
        });
    }

    private void drawPlain(WorldPlane plane, float wide) {
        float[] corners = new float[12];
        for (int i = 0; i < 4; i++) {
            float right = i < 2 ? -wide * 0.5F : wide * 0.5F;
            float up = i == 0 || i == 3 ? this.high * 0.5F : -this.high * 0.5F;
            corners[i * 3] = plane.pointX(right, up, 0.0F);
            corners[i * 3 + 1] = plane.pointY(right, up, 0.0F);
            corners[i * 3 + 2] = plane.pointZ(right, up, 0.0F);
        }
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(GL11.GL_GREATER, FAINT);
        GlStateManager.depthMask(true);
        if (this.throughWalls) {
            GlStateManager.disableDepth();
        } else {
            GlStateManager.enableDepth();
        }
        this.media.draw(corners, 1.0F);
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1F);
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
    }
}
