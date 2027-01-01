package dev.onmikron.renderEngine.picture;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

/** One picture, of the kinds that Java knows. */
final class PictureReader implements MediaReader {
    /** More than that in one direction is made smaller, as not every graphics card has room for it. */
    private static final int LARGEST_SIDE = 4096;
    private static final long MOST_PIXELS = 100_000_000L;

    private byte[] file;

    PictureReader(byte[] file) {
        this.file = file;
    }

    @Override
    public MediaFrame next(MediaFrame spare) throws IOException {
        if (this.file == null) {
            return null;
        }
        BufferedImage read;
        ImageReader reader = reader(this.file);
        try {
            check(reader.getWidth(0), reader.getHeight(0));
            read = reader.read(0);
        } finally {
            dispose(reader);
        }
        this.file = null;
        float scale = Math.min(1.0F, (float) LARGEST_SIDE / Math.max(read.getWidth(), read.getHeight()));
        BufferedImage picture = canvas(Math.max(1, Math.round(read.getWidth() * scale)), Math.max(1, Math.round(read.getHeight() * scale)));
        Graphics2D graphics = picture.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(read, 0, 0, picture.getWidth(), picture.getHeight(), null);
        graphics.dispose();
        return frame(spare, picture);
    }

    @Override
    public void close() {
    }

    static ImageReader reader(byte[] file) throws IOException {
        ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(file));
        Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
        if (!readers.hasNext()) {
            throw new IOException("It is not a picture that can be read");
        }
        ImageReader reader = readers.next();
        reader.setInput(in);
        return reader;
    }

    static void dispose(ImageReader reader) throws IOException {
        Object in = reader.getInput();
        reader.dispose();
        if (in instanceof ImageInputStream) {
            ((ImageInputStream) in).close();
        }
    }

    static void check(int width, int height) throws IOException {
        if ((long) width * height > MOST_PIXELS) {
            throw new IOException("It is too large, with " + width + "x" + height + " pixels");
        }
    }

    static BufferedImage canvas(int width, int height) {
        return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB_PRE);
    }

    static MediaFrame frame(MediaFrame spare, BufferedImage canvas) {
        MediaFrame frame = MediaFrame.like(spare, canvas.getWidth(), canvas.getHeight(), false);
        frame.data.clear();
        frame.data.asIntBuffer().put(((DataBufferInt) canvas.getRaster().getDataBuffer()).getData());
        frame.from = 0.0D;
        frame.until = 0.0D;
        return frame;
    }
}
