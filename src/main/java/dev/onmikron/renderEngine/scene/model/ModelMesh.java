package dev.onmikron.renderEngine.scene.model;

import dev.onmikron.renderEngine.gl.ShaderProgram;
import dev.onmikron.renderEngine.shaderpack.PackBridge;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Sides of something that the game draws and lights like its own models, such as a cape. It is where {@link dev.onmikron.renderEngine.scene.Space Space} has moved to and
 * has the texture that is bound:
 *
 * <pre>ModelMesh.draw(mesh -> mesh.corner(x, y, z, u, v)...four of them....side(0.0F, 0.0F, 1.0F))</pre>
 */
public final class ModelMesh {
    private static final ModelMesh MESH = new ModelMesh();
    /** Of the light map, where it is full day. */
    private static final int BRIGHT = 240;
    private static DynamicTexture white;

    private final WorldRenderer out = Tessellator.getInstance().getWorldRenderer();

    private ModelMesh() {
    }

    /** Sides in plain colors, see {@link #colored}. */
    public static final class Colored {
        private int color = -1;
        private int block;
        private int sky;

        /** ARGB of the corners from now on. */
        public void color(int argb) {
            this.color = argb;
        }

        /** Whether the corners from now on shine by themselves. */
        public void glowing(boolean glowing) {
            this.block = glowing ? BRIGHT : (int) OpenGlHelper.lastBrightnessX;
            this.sky = glowing ? BRIGHT : (int) OpenGlHelper.lastBrightnessY;
        }

        /** Every four make a side, seen from both sides. */
        public void corner(double x, double y, double z) {
            MESH.out.pos(x, y, z).color(this.color >> 16 & 0xFF, this.color >> 8 & 0xFF, this.color & 0xFF, this.color >>> 24)
                    .tex(0.5D, 0.5D).lightmap(this.sky, this.block).endVertex();
        }
    }

    /** In the light of the place, but not shaded by which way they face: that has to be in their colors. */
    public static void colored(Consumer<Colored> sides) {
        float block = OpenGlHelper.lastBrightnessX;
        float sky = OpenGlHelper.lastBrightnessY;
        if (white == null) {
            white = new DynamicTexture(1, 1);
            white.getTextureData()[0] = -1;
            white.updateDynamicTexture();
        }
        // Shader packs read the texture even where there is none.
        GlStateManager.bindTexture(white.getGlTextureId());
        GlStateManager.disableLighting();
        GlStateManager.disableCull();
        MESH.out.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK);
        try {
            Colored to = new Colored();
            to.glowing(false);
            sides.accept(to);
        } finally {
            Tessellator.getInstance().draw();
            GlStateManager.enableCull();
            GlStateManager.enableLighting();
            GlStateManager.resetColor();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, block, sky);
        }
    }

    /** One that stays on the graphics card until it is deleted, for what is drawn often and never changes its shape. */
    public static final class Kept {
        private final int list = GLAllocation.generateDisplayLists(1);
        private final boolean empty;

        private Kept(Consumer<ModelMesh> sides) {
            GL11.glNewList(this.list, GL11.GL_COMPILE);
            try {
                this.empty = !ModelMesh.build(sides);
            } finally {
                GL11.glEndList();
            }
        }

        public boolean isEmpty() {
            return this.empty;
        }

        public void draw() {
            GlStateManager.callList(this.list);
        }

        public void delete() {
            GLAllocation.deleteDisplayLists(this.list);
        }
    }

    public static Kept keep(Consumer<ModelMesh> sides) {
        return new Kept(sides);
    }

    public static void draw(Consumer<ModelMesh> sides) {
        build(sides);
    }

    /**
     * Light on top of what was just drawn at the same place. Not with a shader pack, or while somebody draws all of it with a program
     * of their own, such as chams.
     *
     * @param shader puts it to use and tells whether it works
     */
    public static void shine(BooleanSupplier shader, Consumer<ModelMesh> sides) {
        if (PackBridge.isOn() || GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM) != 0 || !shader.getAsBoolean()) {
            return;
        }
        GlStateManager.depthMask(false);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ZERO, GL11.GL_ONE);
        GlStateManager.disableAlpha();
        build(sides);
        ShaderProgram.unbind();
        GlStateManager.enableAlpha();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableBlend();
        GlStateManager.depthMask(true);
    }

    /** @return whether there was anything */
    private static boolean build(Consumer<ModelMesh> sides) {
        MESH.out.begin(GL11.GL_QUADS, DefaultVertexFormats.OLDMODEL_POSITION_TEX_NORMAL);
        sides.accept(MESH);
        boolean any = MESH.out.getVertexCount() > 0;
        Tessellator.getInstance().draw();
        return any;
    }

    /** @param u where in the picture it is, from 0 to 1, also {@code v} */
    public ModelMesh corner(double x, double y, double z, double u, double v) {
        this.out.pos(x, y, z).tex(u, v).normal(0.0F, 0.0F, 0.0F).endVertex();
        return this;
    }

    /** After every four corners: which way they face, for the light. */
    public ModelMesh side(float x, float y, float z) {
        // normal() of the renderer would round it to whole numbers.
        this.out.putNormal(x, y, z);
        return this;
    }
}
