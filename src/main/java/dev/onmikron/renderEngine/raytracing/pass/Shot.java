package dev.onmikron.renderEngine.raytracing.pass;

import com.google.common.collect.ImmutableList;
import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

/** All that a {@link Tracer} needs for one frame: the camera, what is switched on, and blocks that have changed. */
public final class Shot {
    public static final int MAX_SECTIONS = 96;
    public static final int COLORS = 4096 * 4;
    public static final int IDS = 4096 * 2;
    public static final int LIGHT = 4096;
    public static final int BRICKS = 64;
    public static final int SECTION_BYTES = COLORS + IDS + LIGHT + BRICKS;
    /** Floats of a {@link Skin}: where the picture of each side is, and the tint. */
    public static final int SKIN_TEXELS = 7;

    /** What a state of a block looks like. */
    public static final class Skin {
        private final int id;
        private final float[] values;

        public Skin(int id, float[] values) {
            this.id = id;
            this.values = values;
        }

        public int id() {
            return this.id;
        }

        public float[] values() {
            return this.values;
        }
    }

    /** From which height on it rains or snows in a chunk, and which of them. */
    public static final class Falls {
        private final int chunkX;
        private final int chunkZ;
        private final byte[] values;

        public Falls(int chunkX, int chunkZ, byte[] values) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.values = values;
        }

        public int chunkX() {
            return this.chunkX;
        }

        public int chunkZ() {
            return this.chunkZ;
        }

        public byte[] values() {
            return this.values;
        }
    }

    /** The pictures of all blocks, when a resource pack has made new ones. */
    public static final class Atlas {
        private final ByteBuffer pixels;
        private final int width;
        private final int height;

        public Atlas(ByteBuffer pixels, int width, int height) {
            this.pixels = pixels;
            this.width = width;
            this.height = height;
        }

        public ByteBuffer pixels() {
            return this.pixels;
        }

        public int width() {
            return this.width;
        }

        public int height() {
            return this.height;
        }
    }

    /** A shader of an effect. */
    public static final class Own {
        private final String shader;
        private final Uniforms values;

        public Own(String shader, Uniforms values) {
            this.shader = shader;
            this.values = values;
        }

        public String shader() {
            return this.shader;
        }

        public Uniforms values() {
            return this.values;
        }
    }

    /** Of the pictures that are made, with their border. */
    public int width;
    public int height;
    /** How far they go on beyond the screen, both sides together: what comes into view until they are shown is in there. */
    public int borderX;
    public int borderY;
    /** How much of that is left of the screen, and below it. */
    int left;
    int below;
    /** Of the clouds and the light from around, which are softer and need less. */
    public int skyWidth;
    public int skyHeight;
    /** Of the screen. */
    public int fullWidth;
    public int fullHeight;
    /** From around the viewer to the screen, and back. */
    public final float[] view = new float[16];
    public final float[] toWorld = new float[16];
    public final double[] viewer = new double[3];
    /** The camera, seen from the viewer: in third person it is behind them. */
    public final float[] eye = new float[3];
    /** Counts up when the world is another one, whose old pictures are of no use. */
    public int world;
    /** Null for those that are off. */
    public Uniforms clouds;
    public Uniforms shadows;
    public Uniforms reflections;
    public Uniforms light;
    public Uniforms fog;
    /** What rays need to know of the world to see it. Null while nothing needs it. */
    public Uniforms seen;
    /** Shaders of effects. */
    public List<Own> own = ImmutableList.of();
    /** Whether there were any since the start, so that there is a picture for them. Coming and going would make all of them anew. */
    public boolean hasOwn;

    /** Places in the grid, see {@link dev.onmikron.renderEngine.raytracing.world.BlockGrid BlockGrid}, whose blocks follow in {@link #blocks}, and those that are empty now. */
    public final int[] filled = new int[MAX_SECTIONS];
    public int filledCount;
    public final int[] emptied = new int[4096];
    public int emptiedCount;
    /** Made with the first of them, as many shots have none. */
    public ByteBuffer blocks;
    public final List<Skin> skins = new ArrayList<>();
    public final List<Falls> falls = new ArrayList<>();
    /** Null if it is still the same. */
    public Atlas atlas;

    public void clearBlocks() {
        if (this.blocks == null) {
            this.blocks = BufferUtils.createByteBuffer(MAX_SECTIONS * SECTION_BYTES).order(ByteOrder.LITTLE_ENDIAN);
        }
        this.filledCount = 0;
        this.emptiedCount = 0;
        this.skins.clear();
        this.falls.clear();
        this.atlas = null;
    }

    /** Of depth and colors, which there are only on the screen. */
    public int innerWidth() {
        return this.width - this.borderX;
    }

    public int innerHeight() {
        return this.height - this.borderY;
    }

    /** Which share of the pictures is the screen, in x and y. */
    private float innerX() {
        return (float) innerWidth() / this.width;
    }

    private float innerY() {
        return (float) innerHeight() / this.height;
    }

    /** For place.glsl and those that use these pictures. */
    public Pass tellBorder(Pass pass) {
        return pass.set("uBorder", new int[]{this.left, this.below, 0}).set("uBeyond", new int[]{this.borderX, this.borderY, 0})
                .set("uInner", innerX(), innerY()).set("uStart", (float) this.left / this.width, (float) this.below / this.height);
    }

    /**
     * Lets the camera see the border too. Once, after {@link #copyFrame}.
     *
     * @param right how much of it is on the right and above, from 0 to 1: where the camera turns to
     */
    public void widen(float right, float above) {
        this.left = Math.round(this.borderX * (1.0F - right));
        this.below = Math.round(this.borderY * (1.0F - above));
        float x = innerX();
        float y = innerY();
        float moveX = x + 2.0F * this.left / this.width - 1.0F;
        float moveY = y + 2.0F * this.below / this.height - 1.0F;
        for (int i = 0; i < 16; i += 4) {
            this.view[i] = this.view[i] * x + this.view[i + 3] * moveX;
            this.view[i + 1] = this.view[i + 1] * y + this.view[i + 3] * moveY;
        }
        for (int i = 0; i < 4; i++) {
            this.toWorld[i] /= x;
            this.toWorld[4 + i] /= y;
            this.toWorld[12 + i] -= this.toWorld[i] * moveX + this.toWorld[4 + i] * moveY;
        }
    }

    public float[] movedSince(Shot older) {
        return new float[]{(float) (this.viewer[0] - older.viewer[0]), (float) (this.viewer[1] - older.viewer[1]),
                (float) (this.viewer[2] - older.viewer[2])};
    }

    public boolean hasSizeOf(Shot other) {
        return this.width == other.width && this.height == other.height && this.skyWidth == other.skyWidth && this.skyHeight == other.skyHeight
                && this.borderX == other.borderX && this.borderY == other.borderY && this.hasOwn == other.hasOwn;
    }

    /** Without the blocks. */
    public void copyFrame(Shot from) {
        this.width = from.width;
        this.height = from.height;
        this.borderX = from.borderX;
        this.borderY = from.borderY;
        this.left = from.left;
        this.below = from.below;
        this.skyWidth = from.skyWidth;
        this.skyHeight = from.skyHeight;
        this.fullWidth = from.fullWidth;
        this.fullHeight = from.fullHeight;
        System.arraycopy(from.view, 0, this.view, 0, 16);
        System.arraycopy(from.toWorld, 0, this.toWorld, 0, 16);
        System.arraycopy(from.viewer, 0, this.viewer, 0, 3);
        System.arraycopy(from.eye, 0, this.eye, 0, 3);
        this.world = from.world;
        this.clouds = from.clouds;
        this.shadows = from.shadows;
        this.reflections = from.reflections;
        this.light = from.light;
        this.fog = from.fog;
        this.seen = from.seen;
        this.own = from.own;
        this.hasOwn = from.hasOwn;
    }
}
