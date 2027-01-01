package dev.onmikron.renderEngine.picture;

import org.lwjgl.BufferUtils;

import java.nio.ByteBuffer;

/** One picture of a {@link Media} in memory, used again and again. */
final class MediaFrame {
    final int width;
    final int height;
    /** Whether {@link #data} has the three planes of a video, else it is ARGB as the processor keeps it, multiplied by its alpha. */
    final boolean isVideo;
    final ByteBuffer data;
    /** In seconds since the beginning. */
    double from;
    double until;

    MediaFrame(int width, int height, boolean isVideo) {
        this.width = width;
        this.height = height;
        this.isVideo = isVideo;
        this.data = BufferUtils.createByteBuffer(isVideo ? videoSize(width, height) : width * height * 4);
    }

    static int videoSize(int width, int height) {
        return width * height + (width + 1) / 2 * ((height + 1) / 2) * 2;
    }

    /** That one if it fits, or else a new one. */
    static MediaFrame like(MediaFrame spare, int width, int height, boolean isVideo) {
        return spare != null && spare.width == width && spare.height == height && spare.isVideo == isVideo ? spare : new MediaFrame(width, height, isVideo);
    }
}
