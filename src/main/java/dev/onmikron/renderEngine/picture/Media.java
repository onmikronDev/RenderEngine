package dev.onmikron.renderEngine.picture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A picture, a GIF or a video from a file, a link or the game, all shown in the same way:
 *
 * <pre>
 * screen.picture(Media.of("https://example.com/cat.gif"), x, y, 120, 80);
 * scene.picture(Media.of(Path.of("intro.mp4")), x, y, z, 2).effect(light);
 * </pre>
 *
 * It is read on a thread of its own from the first time on that it is drawn, and nothing is there until then. PNG, JPEG, BMP and GIF
 * need nothing else; videos and WebP need ffmpeg, see {@link dev.onmikron.renderEngine.Host#ffmpeg Host#ffmpeg}. Videos have no sound.
 * It only runs while it is drawn. Client thread.
 */
public final class Media {
    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Media");
    /** What was not drawn for so long gives back its memory, and begins anew. */
    private static final long MOVING_RESTS = 5_000_000_000L;
    private static final long STILL_RESTS = 60_000_000_000L;
    /** The game stood still, which is not for the video to catch up with. */
    private static final double LONGEST_PICTURE = 0.5D;
    private static final Map<Object, Media> ALL = new HashMap<>();
    private static final List<Media> RUNNING = new ArrayList<>();

    private final Object source;
    private MediaFeed feed;
    /** For a video, else {@link #texture}. */
    private final VideoPicture video = new VideoPicture();
    private int texture;
    private int width;
    private int height;
    private boolean loops = true;
    private boolean paused;
    private boolean sharp;
    private String error;
    /** How far it is, and since when and how long what is shown counts, in seconds. */
    private double played;
    private double shownUntil;
    private long movedAt;
    private long usedAt;

    private Media(Object source) {
        this.source = source;
    }

    /** From a link that begins with http, or a file, from the folder of the game on. The same one each time, so it can be asked for in each picture. */
    public static Media of(String linkOrFile) {
        return linkOrFile.startsWith("http://") || linkOrFile.startsWith("https://") ? ALL.computeIfAbsent(linkOrFile, Media::new)
                : of(Minecraft.getMinecraft().mcDataDir.toPath().resolve(linkOrFile));
    }

    public static Media of(Path file) {
        return ALL.computeIfAbsent(file.toAbsolutePath().normalize(), Media::new);
    }

    /** From the game, a resource pack or the client. */
    public static Media of(ResourceLocation place) {
        return ALL.computeIfAbsent(place, Media::new);
    }

    /** Whether it begins again at its end, as it does unless told otherwise. */
    public Media loop(boolean loops) {
        if (this.loops != loops) {
            this.loops = loops;
            restart();
        }
        return this;
    }

    /** With hard edges when it is enlarged, for pixel art. Not for videos. */
    public Media sharp() {
        if (!this.sharp) {
            this.sharp = true;
            restart();
        }
        return this;
    }

    public void pause() {
        this.paused = true;
    }

    public void play() {
        this.paused = false;
    }

    public boolean isPaused() {
        return this.paused;
    }

    /** From the beginning, also after an error. */
    public void restart() {
        if (this.feed != null) {
            this.feed.stop();
            this.feed = null;
        }
        this.error = null;
    }

    /** In pixels, 0 until something is there. */
    public int width() {
        return this.width;
    }

    public int height() {
        return this.height;
    }

    /** Whether there is something to see. */
    public boolean isReady() {
        return this.width > 0;
    }

    /** Whether the last picture is shown and none follows. */
    public boolean isOver() {
        return this.feed != null && this.feed.isOver();
    }

    /** What went wrong, or null. It is in the log too. */
    public String error() {
        return this.error;
    }

    // ---------------------------------------------------------------- for the engine

    /** As large as fits, in the middle. */
    public void draw(float x, float y, float w, float h, float alpha) {
        move();
        if (!isReady() || w <= 0.0F || h <= 0.0F) {
            return;
        }
        float scale = Math.min(w / this.width, h / this.height);
        float wide = this.width * scale;
        float high = this.height * scale;
        float left = x + (w - wide) * 0.5F;
        float top = y + (h - high) * 0.5F;
        begin(alpha);
        GL11.glBegin(GL11.GL_QUADS);
        corner(0.0F, 0.0F, left, top, 0.0F);
        corner(0.0F, 1.0F, left, top + high, 0.0F);
        corner(1.0F, 1.0F, left + wide, top + high, 0.0F);
        corner(1.0F, 0.0F, left + wide, top, 0.0F);
        GL11.glEnd();
        end();
    }

    /** With these corners: from the top left on counterclockwise, three numbers for each. Call {@link #move} before. */
    public void draw(float[] corners, float alpha) {
        begin(alpha);
        GL11.glBegin(GL11.GL_QUADS);
        for (int i = 0; i < 4; i++) {
            corner(i / 2, (i + 1) / 2 % 2, corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]);
        }
        GL11.glEnd();
        end();
    }

    private static void corner(float u, float v, float x, float y, float z) {
        GL11.glTexCoord2f(u, v);
        GL11.glVertex3f(x, y, z);
    }

    private void begin(float alpha) {
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        if (this.texture == 0) {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            this.video.begin(alpha);
            return;
        }
        // Colors are multiplied by their alpha already, or edges would get a dark line.
        GlStateManager.tryBlendFuncSeparate(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(alpha, alpha, alpha, alpha);
        GlStateManager.bindTexture(this.texture);
    }

    private void end() {
        if (this.texture == 0) {
            this.video.end();
        }
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableBlend();
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Goes on to the picture that is to be seen now. Can be called several times for each picture of the game. */
    public void move() {
        long now = System.nanoTime();
        this.usedAt = now;
        if (this.error != null) {
            return;
        }
        if (this.feed == null) {
            this.feed = new MediaFeed(this.source, this.loops);
            this.played = 0.0D;
            this.shownUntil = 0.0D;
            this.movedAt = now;
            if (!RUNNING.contains(this)) {
                RUNNING.add(this);
            }
        }
        if (!this.paused) {
            this.played += Math.min((now - this.movedAt) / 1.0E9D, LONGEST_PICTURE);
        }
        this.movedAt = now;
        MediaFrame next = this.feed.next(this.played);
        if (next != null) {
            upload(next);
            this.shownUntil = next.until;
            this.feed.giveBack(next);
        } else if (this.feed.isLate()) {
            // It waits for what is not read yet.
            this.played = Math.min(this.played, this.shownUntil);
        }
        String wrong = this.feed.error();
        if (wrong != null) {
            LOGGER.error("Cannot show {}: {}", this.source, wrong);
            this.feed.stop();
            this.feed = null;
            this.error = wrong;
        }
    }

    private void upload(MediaFrame frame) {
        boolean fresh = frame.width != this.width || frame.height != this.height || frame.isVideo == (this.texture != 0);
        if (fresh) {
            delete();
            this.width = frame.width;
            this.height = frame.height;
        }
        frame.data.rewind();
        if (frame.isVideo) {
            this.video.upload(frame.width, frame.height, frame.data);
            return;
        }
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        if (fresh) {
            this.texture = GL11.glGenTextures();
        }
        GlStateManager.bindTexture(this.texture);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 4);
        if (!fresh) {
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, this.width, this.height, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, frame.data);
        } else {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, this.sharp ? GL11.GL_NEAREST : GL11.GL_LINEAR);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, this.width, this.height, 0, GL12.GL_BGRA, GL12.GL_UNSIGNED_INT_8_8_8_8_REV, frame.data);
        }
        GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
    }

    /** Once a picture: lets go of what is no longer drawn. */
    public static void rest() {
        long now = System.nanoTime();
        for (int i = RUNNING.size() - 1; i >= 0; i--) {
            Media media = RUNNING.get(i);
            if (now - media.usedAt > (media.feed != null && media.feed.isStill() ? STILL_RESTS : MOVING_RESTS)) {
                RUNNING.remove(i);
                media.restart();
                media.delete();
            }
        }
    }

    private void delete() {
        this.video.delete();
        if (this.texture != 0) {
            GlStateManager.deleteTexture(this.texture);
            this.texture = 0;
        }
        this.width = 0;
        this.height = 0;
    }
}
