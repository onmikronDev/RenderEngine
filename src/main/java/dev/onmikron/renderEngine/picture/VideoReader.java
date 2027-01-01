package dev.onmikron.renderEngine.picture;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The pictures of a video, which ffmpeg reads in a process of its own, as Java has nothing for that. */
final class VideoReader implements MediaReader {
    private static final int LONGEST_LINE = 1024;
    /**
     * At most 60 a second and 1920 wide, in the colors that {@link VideoPicture} knows. Video with pixels that are not square is
     * stretched to how it is meant.
     */
    private static final String FILTER = "fps=min(source_fps\\,60),scale=trunc(iw*sar/2)*2:trunc(ih/2)*2,setsar=1,"
            + "scale=w=min(1920\\,iw):h=-2:out_color_matrix=bt709:out_range=tv,format=yuv420p";

    private final Process process;
    private final InputStream in;
    private final byte[] part = new byte[1 << 16];
    private volatile String said;
    private int width;
    private int height;
    private double seconds;
    private long index;

    /** @param isLink whether that is a link and not a file @param loops without an end */
    VideoReader(String ffmpeg, String place, boolean isLink, boolean loops) throws IOException {
        List<String> more = new ArrayList<>();
        if (loops) {
            more.add("-stream_loop");
            more.add("-1");
        }
        this.process = start(ffmpeg, place, isLink, more, "-vf", FILTER, "-f", "yuv4mpegpipe");
        this.in = new BufferedInputStream(this.process.getInputStream(), 1 << 16);
        Thread errors = new Thread(this::listen, "RenderEngine media errors");
        errors.setDaemon(true);
        errors.start();
    }

    /** A picture of a kind that Java does not know, as a PNG. */
    static byte[] picture(String ffmpeg, String place, boolean isLink) throws IOException {
        Process process = start(ffmpeg, place, isLink, new ArrayList<>(), "-frames:v", "1", "-c:v", "png", "-f", "image2pipe");
        process.getErrorStream().close();
        try (InputStream in = process.getInputStream()) {
            byte[] file = MediaFeed.all(in);
            if (file.length == 0) {
                throw new IOException("ffmpeg cannot read it");
            }
            return file;
        } finally {
            process.destroy();
        }
    }

    private static Process start(String ffmpeg, String place, boolean isLink, List<String> before, String... how) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(ffmpeg);
        command.add("-nostdin");
        command.add("-v");
        command.add("error");
        command.addAll(before);
        // A list of videos from the internet may not name files of this computer.
        command.add("-protocol_whitelist");
        command.add(isLink ? "http,https,httpproxy,tcp,tls,crypto" : "file");
        command.add("-i");
        command.add(isLink ? place : "file:" + place);
        command.add("-an");
        command.add("-sn");
        command.add("-dn");
        for (String each : how) {
            command.add(each);
        }
        command.add("-");
        try {
            return new ProcessBuilder(command).start();
        } catch (IOException e) {
            throw new IOException("Videos and WebP need ffmpeg, which is not there: install it, put it into the folder of Host#dataFolder, or say in Host#ffmpeg where it is", e);
        }
    }

    /** Or it would stand still once it has said much. */
    private void listen() {
        byte[] text = new byte[LONGEST_LINE];
        try (InputStream errors = this.process.getErrorStream()) {
            for (int size = errors.read(text); size >= 0; size = errors.read(text)) {
                if (this.said == null && size > 0) {
                    this.said = new String(text, 0, size, StandardCharsets.UTF_8).trim();
                }
            }
        } catch (IOException e) {
            // It has been closed.
        }
    }

    @Override
    public MediaFrame next(MediaFrame spare) throws IOException {
        if (this.width == 0) {
            begin();
        }
        if (line() == null) {
            return null;
        }
        MediaFrame frame = MediaFrame.like(spare, this.width, this.height, true);
        frame.data.clear();
        while (frame.data.hasRemaining()) {
            int size = this.in.read(this.part, 0, Math.min(this.part.length, frame.data.remaining()));
            if (size < 0) {
                return null;
            }
            frame.data.put(this.part, 0, size);
        }
        frame.from = this.index * this.seconds;
        frame.until = ++this.index * this.seconds;
        return frame;
    }

    /** What it says at first, such as {@code YUV4MPEG2 W1280 H720 F30:1}. */
    private void begin() throws IOException {
        String head = line();
        if (head == null || !head.startsWith("YUV4MPEG2")) {
            waitForErrors();
            throw new IOException("ffmpeg cannot read it" + (this.said == null ? "" : ": " + this.said));
        }
        for (String word : head.split(" ")) {
            switch (word.isEmpty() ? ' ' : word.charAt(0)) {
                case 'W':
                    this.width = Integer.parseInt(word.substring(1));
                    break;
                case 'H':
                    this.height = Integer.parseInt(word.substring(1));
                    break;
                case 'F':
                    String[] rate = word.substring(1).split(":");
                    this.seconds = Double.parseDouble(rate[1]) / Double.parseDouble(rate[0]);
                    break;
                default:
                    break;
            }
        }
        if (this.width <= 0 || this.height <= 0 || !(this.seconds > 0.0D)) {
            throw new IOException("ffmpeg says nothing about its size: " + head);
        }
    }

    private void waitForErrors() {
        try {
            for (int i = 0; i < 20 && this.said == null; i++) {
                Thread.sleep(10L);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Null at the end. */
    private String line() throws IOException {
        StringBuilder line = new StringBuilder();
        for (int letter = this.in.read(); letter != '\n'; letter = this.in.read()) {
            if (letter < 0) {
                return null;
            }
            line.append((char) letter);
            if (line.length() > LONGEST_LINE) {
                throw new EOFException("ffmpeg says something that is not a video");
            }
        }
        return line.toString();
    }

    @Override
    public void close() {
        this.process.destroy();
    }
}
