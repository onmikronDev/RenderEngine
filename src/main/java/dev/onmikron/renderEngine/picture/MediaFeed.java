package dev.onmikron.renderEngine.picture;

import dev.onmikron.renderEngine.RenderEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/** Reads a {@link Media} ahead on a thread of its own, a few pictures at a time. */
final class MediaFeed {
    /** Enough for a game that is slower than the video. */
    private static final int AHEAD = 8;
    private static final int LARGEST_FILE = 64 << 20;
    private static final int PATIENCE_MILLIS = 10_000;
    /** Until there is a first picture. */
    private static final long PATIENCE_NANOS = 60_000_000_000L;
    private static final int HEAD = 12;

    private final Object source;
    private final boolean loops;
    private final BlockingQueue<MediaFrame> ready = new ArrayBlockingQueue<>(AHEAD);
    private final BlockingQueue<MediaFrame> spare = new ArrayBlockingQueue<>(AHEAD);
    private final Thread thread;
    private volatile boolean stopped;
    private volatile boolean done;
    private volatile boolean still;
    private volatile String error;
    private MediaReader reader;
    /** What a video was copied to that is in the game's files, which ffmpeg cannot read, or behind a link, which would be loaded again each time. */
    private Path copy;
    private final long begun = System.nanoTime();
    private volatile boolean hasBegun;

    MediaFeed(Object source, boolean loops) {
        this.source = source;
        this.loops = loops;
        this.thread = new Thread(this::run, "RenderEngine media");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    /** The last one that has begun by then, or null if nothing changes. */
    MediaFrame next(double seconds) {
        MediaFrame now = null;
        for (MediaFrame first = this.ready.peek(); first != null && first.from <= seconds; first = this.ready.peek()) {
            giveBack(now);
            now = this.ready.poll();
        }
        return now;
    }

    void giveBack(MediaFrame frame) {
        if (frame != null) {
            this.spare.offer(frame);
        }
    }

    /** Whether the next one should be there and is not. */
    boolean isLate() {
        return !this.done && this.ready.isEmpty();
    }

    boolean isOver() {
        return this.done && this.ready.isEmpty();
    }

    /** Whether it has only one picture. */
    boolean isStill() {
        return this.still;
    }

    String error() {
        if (!this.hasBegun && !this.done && System.nanoTime() - this.begun > PATIENCE_NANOS) {
            return "It takes too long";
        }
        return this.ready.isEmpty() ? this.error : null;
    }

    void stop() {
        this.stopped = true;
        this.thread.interrupt();
        synchronized (this) {
            close();
        }
    }

    private void run() {
        try {
            read();
        } catch (InterruptedException e) {
            // Nobody wants it any longer.
        } catch (FileNotFoundException | NoSuchFileException e) {
            this.error = "It is not there";
        } catch (Exception | OutOfMemoryError e) {
            if (!this.stopped) {
                this.error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
        } finally {
            this.done = true;
            synchronized (this) {
                close();
            }
            if (this.copy != null) {
                this.copy.toFile().delete();
            }
        }
    }

    private void read() throws IOException, InterruptedException {
        double begun = 0.0D;
        while (!this.stopped) {
            MediaReader now = open();
            synchronized (this) {
                this.reader = now;
                if (this.stopped) {
                    return;
                }
            }
            int count = 0;
            double end = begun;
            for (MediaFrame frame = now.next(this.spare.poll()); frame != null; frame = now.next(this.spare.poll())) {
                frame.from += begun;
                frame.until += begun;
                end = frame.until;
                count++;
                this.hasBegun = true;
                while (!this.ready.offer(frame, 1L, TimeUnit.SECONDS)) {
                    if (this.stopped) {
                        return;
                    }
                }
            }
            synchronized (this) {
                close();
            }
            if (count == 0 && !this.stopped) {
                throw new IOException("There is no picture in it");
            }
            if (count == 1) {
                this.still = true;
            }
            if (!this.loops || count <= 1) {
                return;
            }
            begun = end;
        }
    }

    private void close() {
        if (this.reader != null) {
            try {
                this.reader.close();
            } catch (IOException e) {
                // It is not needed any longer.
            }
            this.reader = null;
        }
    }

    // ---------------------------------------------------------------- what kind it is

    private MediaReader open() throws IOException {
        if (this.copy != null) {
            return new VideoReader(ffmpeg(), this.copy.toString(), false, this.loops);
        }
        URLConnection link = this.source instanceof String ? connect() : null;
        try (InputStream in = new BufferedInputStream(link != null ? link.getInputStream() : stream())) {
            in.mark(HEAD);
            byte[] head = new byte[HEAD];
            int size = 0;
            for (int more = in.read(head); more > 0 && size + more < HEAD; more = in.read(head, size, HEAD - size)) {
                size += more;
            }
            in.reset();
            if (is(head, 0, "GIF8")) {
                return new GifReader(all(in));
            }
            if (is(head, 0, "\u0089PNG") || is(head, 0, "\u00FF\u00D8") || is(head, 0, "BM")) {
                return new PictureReader(all(in));
            }
            // One that names others has to stay where it is, and one without an end or that is large is read on the way.
            boolean isWhole = link != null && link.getContentLengthLong() > 0L && link.getContentLengthLong() <= LARGEST_FILE && !is(head, 0, "#EXT") && !is(head, 0, "<");
            if (this.source instanceof ResourceLocation || isWhole) {
                this.copy = Files.createTempFile("renderengine", ".media");
                this.copy.toFile().deleteOnExit();
                Files.copy(in, this.copy, StandardCopyOption.REPLACE_EXISTING);
            }
            String place = this.copy != null ? this.copy.toString() : this.source.toString();
            boolean isLink = link != null && this.copy == null;
            return is(head, 0, "RIFF") && is(head, 8, "WEBP") ? new PictureReader(VideoReader.picture(ffmpeg(), place, isLink))
                    : new VideoReader(ffmpeg(), place, isLink, this.loops);
        }
    }

    private InputStream stream() throws IOException {
        if (this.source instanceof Path) {
            return Files.newInputStream((Path) this.source);
        }
        if (this.source instanceof ResourceLocation) {
            ResourceLocation place = (ResourceLocation) this.source;
            // The game only looks into folders that it knows, and a client may have one of its own.
            InputStream own = Media.class.getResourceAsStream("/assets/" + place.getResourceDomain() + "/" + place.getResourcePath());
            return own != null && !place.getResourceDomain().equals("minecraft") ? own
                    : Minecraft.getMinecraft().getResourceManager().getResource(place).getInputStream();
        }
        throw new IOException("Nothing can be read from " + this.source);
    }

    private URLConnection connect() throws IOException {
        URLConnection connection = new URL((String) this.source).openConnection();
        connection.setConnectTimeout(PATIENCE_MILLIS);
        connection.setReadTimeout(PATIENCE_MILLIS);
        // Many sites turn away what says that it is Java.
        connection.setRequestProperty("User-Agent", "Mozilla/5.0");
        return connection;
    }

    private static boolean is(byte[] head, int at, String begin) {
        for (int i = 0; i < begin.length(); i++) {
            if ((head[at + i] & 0xFF) != begin.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    static byte[] all(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 16);
        byte[] part = new byte[1 << 16];
        for (int size = in.read(part); size >= 0; size = in.read(part)) {
            out.write(part, 0, size);
            if (out.size() > LARGEST_FILE) {
                throw new IOException("It is larger than " + (LARGEST_FILE >> 20) + " MB");
            }
        }
        return out.toByteArray();
    }

    private static String ffmpeg() {
        String said = RenderEngine.host().ffmpeg();
        if (said != null) {
            return said;
        }
        for (String name : new String[]{"ffmpeg", "ffmpeg.exe"}) {
            File own = RenderEngine.host().dataFolder().resolve(name).toFile();
            if (own.isFile()) {
                return own.getPath();
            }
        }
        return "ffmpeg";
    }
}
