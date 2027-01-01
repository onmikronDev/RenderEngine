package dev.onmikron.renderEngine.picture;

import java.io.Closeable;
import java.io.IOException;

/** Reads a {@link Media} picture by picture, on a thread of its own. Closing it may be done by another one. */
interface MediaReader extends Closeable {
    /** @param spare to be used again if it fits, may be null @return the next one, or null at the end */
    MediaFrame next(MediaFrame spare) throws IOException;
}
