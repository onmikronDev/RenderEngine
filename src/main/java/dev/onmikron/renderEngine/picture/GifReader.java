package dev.onmikron.renderEngine.picture;

import org.w3c.dom.Node;

import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;

/** The pictures of a GIF one after another. Each only has what changes, so they are put together here. */
final class GifReader implements MediaReader {
    private static final String STREAM = "javax_imageio_gif_stream_1.0";
    private static final String IMAGE = "javax_imageio_gif_image_1.0";
    /** As browsers do with those that want to be faster than that. */
    private static final int FASTEST = 2;
    private static final int USUAL = 10;

    private final ImageReader reader;
    private BufferedImage canvas;
    private int index;
    private double time;

    GifReader(byte[] file) throws IOException {
        this.reader = PictureReader.reader(file);
    }

    @Override
    public MediaFrame next(MediaFrame spare) throws IOException {
        BufferedImage part;
        Node about;
        try {
            about = this.reader.getImageMetadata(this.index).getAsTree(IMAGE);
            if (this.canvas == null) {
                this.canvas = screen(about);
            }
            part = this.reader.read(this.index);
        } catch (IndexOutOfBoundsException e) {
            return null;
        } catch (IOException | RuntimeException e) {
            // Many end in the middle of a picture.
            if (this.index > 0) {
                return null;
            }
            throw e;
        }
        int x = number(about, "ImageDescriptor", "imageLeftPosition", 0);
        int y = number(about, "ImageDescriptor", "imageTopPosition", 0);
        int delay = number(about, "GraphicControlExtension", "delayTime", USUAL);
        String after = text(about, "GraphicControlExtension", "disposalMethod");
        BufferedImage before = null;
        if ("restoreToPrevious".equals(after)) {
            before = PictureReader.canvas(this.canvas.getWidth(), this.canvas.getHeight());
            this.canvas.copyData(before.getRaster());
        }
        Graphics2D graphics = this.canvas.createGraphics();
        graphics.drawImage(part, x, y, null);
        MediaFrame frame = PictureReader.frame(spare, this.canvas);
        frame.from = this.time;
        this.time += (delay < FASTEST ? USUAL : delay) / 100.0D;
        frame.until = this.time;
        if ("restoreToBackgroundColor".equals(after)) {
            graphics.setComposite(AlphaComposite.Clear);
            graphics.fillRect(x, y, part.getWidth(), part.getHeight());
        }
        graphics.dispose();
        if (before != null) {
            this.canvas = before;
        }
        this.index++;
        return frame;
    }

    /** As large as the file says, or as the first picture if that is larger. */
    private BufferedImage screen(Node first) throws IOException {
        IIOMetadata stream = this.reader.getStreamMetadata();
        Node all = stream == null ? null : stream.getAsTree(STREAM);
        int width = Math.max(number(all, "LogicalScreenDescriptor", "logicalScreenWidth", 1), number(first, "ImageDescriptor", "imageWidth", 1));
        int height = Math.max(number(all, "LogicalScreenDescriptor", "logicalScreenHeight", 1), number(first, "ImageDescriptor", "imageHeight", 1));
        PictureReader.check(width, height);
        return PictureReader.canvas(width, height);
    }

    private static int number(Node tree, String part, String name, int otherwise) {
        String text = text(tree, part, name);
        return text == null ? otherwise : Integer.parseInt(text);
    }

    private static String text(Node tree, String part, String name) {
        for (Node node = tree == null ? null : tree.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node.getNodeName().equals(part)) {
                Node value = node.getAttributes().getNamedItem(name);
                return value == null ? null : value.getNodeValue();
            }
        }
        return null;
    }

    /** What it has is only memory, and another thread may be reading. */
    @Override
    public void close() {
    }
}
