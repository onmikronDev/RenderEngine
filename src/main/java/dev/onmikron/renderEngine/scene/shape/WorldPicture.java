package dev.onmikron.renderEngine.scene.shape;

import dev.onmikron.renderEngine.camera.WorldProjection;
import dev.onmikron.renderEngine.gl.GlState;
import dev.onmikron.renderEngine.picture.Media;
import dev.onmikron.renderEngine.scene.Drawn;
import dev.onmikron.renderEngine.scene.WorldPlane;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.Vec3;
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
    private boolean throughWalls;

    public WorldPicture(Media media, float x, float y, float z, float high) {
        this.media = media;
        this.x = x;
        this.y = y;
        this.z = z;
        this.high = high;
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
            if (isPlain()) {
                drawPlain(wide);
            } else {
                draw(this.x, this.y, this.z, Math.max(wide, this.high) * 0.5F, () -> drawPlain(wide));
            }
        });
    }

    private void drawPlain(float wide) {
        WorldPlane plane = this.facing.at(this.x, this.y, this.z);
        float[] corners = new float[12];
        for (int i = 0; i < 4; i++) {
            Vec3 way = plane.way(i < 2 ? -wide * 0.5F : wide * 0.5F, i == 0 || i == 3 ? this.high * 0.5F : -this.high * 0.5F, 0.0F);
            corners[i * 3] = this.x + (float) way.x;
            corners[i * 3 + 1] = this.y + (float) way.y;
            corners[i * 3 + 2] = this.z + (float) way.z;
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
