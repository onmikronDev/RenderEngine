package dev.onmikron.renderEngine.text;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.RenderEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * The letters that text is drawn with: those of the engine, of the game, or any other font.
 *
 * <pre>
 * TextFont.of("Comic Sans MS")                  // installed on this computer
 * TextFont.of("fonts/mine.ttf")                 // a file, from the folder of the game on
 * TextFont.of("https://example.com/mine.otf")   // a link
 * </pre>
 *
 * {@link dev.onmikron.renderEngine.Host#font Host#font} says which one everything has, and {@link Text#font} that of one text. It is read on a
 * thread of its own from the first time on that it is used; until then, and if it cannot be read, the text has the engine's letters. Client thread.
 */
public final class TextFont {
    /** Google Sans, which comes with the engine. */
    public static final TextFont STANDARD = new TextFont("Google Sans", null);
    /** That of the game or the resource pack. In the world it is {@link #STANDARD}. */
    public static final TextFont MINECRAFT = new TextFont("Minecraft", null);

    private static final Logger LOGGER = LogManager.getLogger("RenderEngine/Fonts");
    /** What was not used for so long gives back its memory, once another one is read. */
    private static final long RESTS = 10_000_000_000L;
    private static final int TIMEOUT = 15_000;
    private static final Map<Object, TextFont> ALL = new HashMap<>();
    /** Made before the font is used, so that the game does not stand still for them. Others are made when they are needed. */
    private static final int FIRST = ' ';
    private static final int LAST = 0xFF;
    private static CompletableFuture<List<String>> installed;

    /** @param outlines for the letters that are needed later */
    private static final class Read {
        private final Outlines outlines;
        private final List<Outlines.Picture> pictures;

        private Read(Outlines outlines, List<Outlines.Picture> pictures) {
            this.outlines = outlines;
            this.pictures = pictures;
        }
    }

    private final String name;
    private final Object source;
    private CompletableFuture<Read> reading;
    private MsdfFont font;
    private String error;
    private long usedAt;

    private TextFont(String name, Object source) {
        this.name = name;
        this.source = source;
    }

    /**
     * From a link that begins with http, a file that ends with .ttf, .otf or .ttc, or by the name of an installed one. Files are looked for
     * in the folder of the game and in {@link #folder}. The same one each time, so it can be asked for in each picture.
     */
    public static TextFont of(String source) {
        if (source.equalsIgnoreCase(STANDARD.name)) {
            return STANDARD;
        }
        if (source.equalsIgnoreCase(MINECRAFT.name)) {
            return MINECRAFT;
        }
        if (source.startsWith("http://") || source.startsWith("https://") || !isFile(source)) {
            return ALL.computeIfAbsent(source, same -> new TextFont(source, source));
        }
        Path inGame = Minecraft.getMinecraft().mcDataDir.toPath().resolve(source);
        return of(Files.isRegularFile(inGame) ? inGame : folder().resolve(source));
    }

    public static TextFont of(Path file) {
        return ALL.computeIfAbsent(file.toAbsolutePath().normalize(), path -> new TextFont(file.getFileName().toString(), path));
    }

    /** From the client, in its assets. */
    public static TextFont of(ResourceLocation place) {
        return ALL.computeIfAbsent(place, same -> new TextFont(place.toString(), place));
    }

    private static boolean isFile(String source) {
        String end = source.toLowerCase(Locale.ROOT);
        return end.endsWith(".ttf") || end.endsWith(".otf") || end.endsWith(".ttc");
    }

    /** Where players put fonts of their own. */
    public static Path folder() {
        return RenderEngine.host().dataFolder().resolve("fonts");
    }

    /** The names of those to choose from, each for {@link #of}: the two that are always there, those in {@link #folder}, and once they are found those of this computer. */
    public static List<String> names() {
        List<String> names = new ArrayList<>(ImmutableList.of(STANDARD.name, MINECRAFT.name));
        if (Files.isDirectory(folder())) {
            try (Stream<Path> files = Files.list(folder())) {
                files.map(file -> file.getFileName().toString()).filter(TextFont::isFile).sorted(String.CASE_INSENSITIVE_ORDER).forEach(names::add);
            } catch (IOException e) {
                LOGGER.warn("Cannot look into {}", folder(), e);
            }
        }
        if (isSearched()) {
            installed.join().stream().filter(name -> !names.contains(name)).forEach(names::add);
        }
        return names;
    }

    /** Whether {@link #names} has all of them. Looking for those of the computer takes a while, and begins with the first call. */
    public static boolean isSearched() {
        if (installed == null) {
            installed = CompletableFuture.<List<String>>supplyAsync(() -> ImmutableList.copyOf(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()))
                    .exceptionally(e -> {
                        LOGGER.warn("Cannot look for the fonts of this computer", e);
                        return ImmutableList.of();
                    });
        }
        return installed.isDone();
    }

    public String name() {
        return this.name;
    }

    /** Whether text has it already. */
    public boolean isReady() {
        return this.source == null || glyphs() != null;
    }

    /** What went wrong, or null. It is in the log too. */
    public String error() {
        return this.error;
    }

    /** Its letters, or null for the standard ones. */
    MsdfFont glyphs() {
        if (this.source == null) {
            return null;
        }
        this.usedAt = System.nanoTime();
        if (this.font == null && this.error == null) {
            if (this.reading == null) {
                this.reading = CompletableFuture.supplyAsync(this::read);
            } else if (this.reading.isDone()) {
                take();
            }
        }
        return this.font;
    }

    private void take() {
        try {
            Read read = this.reading.join();
            this.font = new MsdfFont(read.outlines, read.pictures);
            for (TextFont other : ALL.values()) {
                if (other.font != null && this.usedAt - other.usedAt > RESTS) {
                    other.font.delete();
                    other.font = null;
                }
            }
        } catch (RuntimeException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            this.error = cause.getMessage() == null ? cause.toString() : cause.getMessage();
            LOGGER.warn("Cannot read the font {}: {}", this.name, this.error);
        }
        this.reading = null;
    }

    // ---------------------------------------------------------------- on a thread of its own

    private Read read() {
        Outlines outlines = new Outlines(find());
        List<Outlines.Picture> pictures = new ArrayList<>();
        for (int letter = FIRST; letter <= LAST; letter++) {
            Outlines.Picture picture = Character.isISOControl(letter) ? null : outlines.draw(letter);
            if (picture != null) {
                pictures.add(picture);
            }
        }
        if (pictures.isEmpty()) {
            throw new IllegalStateException("It has no letters");
        }
        return new Read(outlines, pictures);
    }

    private Font find() {
        try {
            if (this.source instanceof Path) {
                Path file = (Path) this.source;
                if (!Files.isRegularFile(file)) {
                    throw new IllegalStateException("It is not there: " + file);
                }
                return Font.createFont(Font.TRUETYPE_FONT, file.toFile());
            }
            if (this.source instanceof ResourceLocation) {
                ResourceLocation place = (ResourceLocation) this.source;
                try (InputStream in = TextFont.class.getResourceAsStream("/assets/" + place.getResourceDomain() + "/" + place.getResourcePath())) {
                    if (in == null) {
                        throw new IllegalStateException("It is not there: " + place);
                    }
                    return Font.createFont(Font.TRUETYPE_FONT, new BufferedInputStream(in));
                }
            }
            String text = (String) this.source;
            if (text.startsWith("http")) {
                URLConnection connection = URI.create(text).toURL().openConnection();
                connection.setConnectTimeout(TIMEOUT);
                connection.setReadTimeout(TIMEOUT);
                connection.setRequestProperty("User-Agent", "Mozilla/5.0");
                try (InputStream in = new BufferedInputStream(connection.getInputStream())) {
                    return Font.createFont(Font.TRUETYPE_FONT, in);
                }
            }
            // For a name that it does not know Java has another font.
            Font font = new Font(text, Font.PLAIN, Outlines.EM);
            if (!font.getFamily(Locale.ROOT).equalsIgnoreCase(text) && !font.getFontName(Locale.ROOT).equalsIgnoreCase(text)
                    && !font.getFamily().equalsIgnoreCase(text)) {
                throw new IllegalStateException("It is not installed");
            }
            return font;
        } catch (IOException | java.awt.FontFormatException e) {
            throw new IllegalStateException(e.getMessage() == null ? e.toString() : e.getMessage(), e);
        }
    }
}
