package dev.onmikron.renderEngine.raytracing.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.opengl.GL45C;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/** Which colors players and mobs have, for reflections of those that are not on the screen. */
public final class Figures {
    private static final long KNOWN_FOR = 20_000_000_000L;
    private static final int LARGEST = 512;
    /** Legs, chest and face in a skin, in 64ths: from, to. */
    private static final int[][] PARTS = {{4, 20, 8, 32}, {20, 20, 28, 32}, {8, 8, 16, 16}};
    private static final float[] GREY = {0.3F, 0.3F, 0.3F};

    private static final class Known {
        private final long since;
        private final float[][] colors;

        private Known(long since, float[][] colors) {
            this.since = since;
            this.colors = colors;
        }
    }

    private final Map<ResourceLocation, Known> known = new HashMap<>();
    private Method texture;

    /** @return red, green and blue from 0 to 1 for legs, chest and head; for mobs all three are the same */
    float[][] colorsOf(EntityLivingBase entity) {
        ResourceLocation place = entity instanceof AbstractClientPlayer ? ((AbstractClientPlayer) entity).getLocationSkin() : textureOf(entity);
        if (place == null) {
            return new float[][]{GREY, GREY, GREY};
        }
        Known now = this.known.get(place);
        // A skin can still be on its way.
        if (now == null || System.nanoTime() - now.since > KNOWN_FOR) {
            now = new Known(System.nanoTime(), read(place, entity instanceof AbstractClientPlayer));
            this.known.put(place, now);
        }
        return now.colors;
    }

    private ResourceLocation textureOf(Entity entity) {
        try {
            if (this.texture == null) {
                this.texture = Render.class.getDeclaredMethod("getEntityTexture", Entity.class);
                this.texture.setAccessible(true);
            }
            Render<?> render = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject(entity);
            return render == null ? null : (ResourceLocation) this.texture.invoke(render, entity);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static float[][] read(ResourceLocation place, boolean isPlayer) {
        ITextureObject texture = Minecraft.getMinecraft().getTextureManager().getTexture(place);
        int id = texture == null ? 0 : texture.getGlTextureId();
        int width = id == 0 ? 0 : GL45C.glGetTextureLevelParameteri(id, 0, GL11C.GL_TEXTURE_WIDTH);
        int height = id == 0 ? 0 : GL45C.glGetTextureLevelParameteri(id, 0, GL11C.GL_TEXTURE_HEIGHT);
        if (width <= 0 || height <= 0 || width > LARGEST || height > LARGEST) {
            return new float[][]{GREY, GREY, GREY};
        }
        ByteBuffer pixels = BufferUtils.createByteBuffer(width * height * 4);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, 4);
        GL45C.glGetTextureImage(id, 0, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, pixels);
        if (!isPlayer) {
            float[] all = average(pixels, width, 0, 0, width, height);
            return new float[][]{all, all, all};
        }
        float[][] colors = new float[3][];
        for (int i = 0; i < 3; i++) {
            int[] part = PARTS[i];
            colors[i] = average(pixels, width, part[0] * width / 64, part[1] * width / 64, part[2] * width / 64, Math.min(height, part[3] * width / 64));
        }
        return colors;
    }

    private static float[] average(ByteBuffer pixels, int width, int fromX, int fromY, int toX, int toY) {
        float[] sum = new float[3];
        int count = 0;
        for (int y = fromY; y < toY; y++) {
            for (int x = fromX; x < toX; x++) {
                int at = (y * width + x) * 4;
                if ((pixels.get(at + 3) & 255) > 100) {
                    count++;
                    for (int i = 0; i < 3; i++) {
                        sum[i] += (pixels.get(at + i) & 255) / 255.0F;
                    }
                }
            }
        }
        return count == 0 ? GREY : new float[]{sum[0] / count, sum[1] / count, sum[2] / count};
    }
}
