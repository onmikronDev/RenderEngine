package dev.onmikron.renderEngine.text;

import com.google.common.collect.ImmutableList;
import dev.onmikron.renderEngine.RenderEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Text that fits into the room there is, and can have several lines:
 *
 * <pre>
 * panel.text(Text.of(message).wrap(120));              // goes on in the next line
 * panel.text(Text.of(name).resize(80));                // one line, smaller if it has to be
 * screen.text(Text.of(title).autoResize(160, 40), x, y);   // as large as fits in there
 * </pre>
 *
 * It breaks at each {@code \n} too. {@link #width} and {@link #height} say how large it came out.
 */
public final class Text {
    private static final float STANDARD_SIZE = 10.0F;
    private static final float SMALLEST = 4.0F;
    private static final String CUT = "...";
    private static final int TRIES = 12;

    private enum Fit {
        NONE,
        WRAP,
        RESIZE,
        AUTO_RESIZE
    }

    private final String text;
    private float asked = STANDARD_SIZE;
    private Integer color;
    private TextFont font;
    private Fit fit = Fit.NONE;
    private float w;
    private float h;
    /** 0 left, 0.5 in the middle, 1 right. */
    private float side;

    /** How it came out, until something changes. */
    private List<String> lines;
    private float size;
    private float widest;
    /** What it was laid out with: a font may only be there later. */
    private Object laidOutWith;

    private Text(String text) {
        this.text = text;
    }

    public static Text of(String text) {
        return new Text(text == null ? "" : text);
    }

    /** 10 unless told otherwise. Not for {@link #autoResize}, which finds its own. */
    public Text size(float size) {
        this.asked = size;
        return change();
    }

    /** ARGB, or that of the theme. */
    public Text color(int argb) {
        this.color = argb;
        return this;
    }

    /** Or that of the {@link dev.onmikron.renderEngine.Host#font Host}. */
    public Text font(TextFont font) {
        this.font = font;
        return change();
    }

    /** Goes on in the next line where it would get wider. The letters keep their size. */
    public Text wrap(float w) {
        return fit(Fit.WRAP, w, 0.0F);
    }

    /** Stays in one line and gets smaller until it is no wider, but never larger. What does not fit even then ends with dots. */
    public Text resize(float w) {
        return fit(Fit.RESIZE, w, 0.0F);
    }

    /** As large as fits in there, in as many lines as it takes. What does not fit at the smallest size ends with dots. */
    public Text autoResize(float w, float h) {
        return fit(Fit.AUTO_RESIZE, w, h);
    }

    /** Each line in the middle of its width. */
    public Text centered() {
        this.side = 0.5F;
        return this;
    }

    /** Each line at the right end of its width. */
    public Text right() {
        this.side = 1.0F;
        return this;
    }

    private Text fit(Fit fit, float w, float h) {
        this.fit = fit;
        this.w = Math.max(1.0F, w);
        this.h = h;
        return change();
    }

    private Text change() {
        this.lines = null;
        return this;
    }

    /** The width it was given, or that of its longest line for one that is not in the middle or at the right. */
    public float width() {
        layOut();
        return this.side > 0.0F ? Math.max(this.w, this.widest) : this.widest;
    }

    public float height() {
        layOut();
        return with(() -> FontManager.getHeight(this.size)) * this.lines.size();
    }

    /** That of its letters, as it came out. */
    public float size() {
        layOut();
        return this.size;
    }

    public List<String> lines() {
        layOut();
        return this.lines;
    }

    /** For the engine: {@link dev.onmikron.renderEngine.screen.Screen#text(Text, float, float) Screen#text} does this. */
    public void draw(float x, float y) {
        layOut();
        int argb = this.color == null ? RenderEngine.host().theme().text : this.color;
        float all = width();
        with(() -> {
            float high = FontManager.getHeight(this.size);
            for (int i = 0; i < this.lines.size(); i++) {
                String line = this.lines.get(i);
                float left = this.side == 0.0F ? 0.0F : (all - FontManager.getStringWidth(line, this.size)) * this.side;
                FontManager.drawStringWithShadow(line, x + left, y + high * i, this.size, argb);
            }
            return high;
        });
    }

    private float with(FontManager.Measure measure) {
        return FontManager.with(this.font, measure);
    }

    // ---------------------------------------------------------------- where the lines end

    private void layOut() {
        with(() -> {
            Object letters = FontManager.letters();
            if (this.lines == null || !Objects.equals(this.laidOutWith, letters)) {
                this.laidOutWith = letters;
                fit();
                this.widest = 0.0F;
                for (String line : this.lines) {
                    this.widest = Math.max(this.widest, FontManager.getStringWidth(line, this.size));
                }
            }
            return 0.0F;
        });
    }

    private void fit() {
        this.size = this.asked;
        switch (this.fit) {
            case NONE:
                this.lines = split();
                break;
            case WRAP:
                this.lines = wrapped(this.size);
                break;
            case RESIZE:
                String line = this.text.replace('\n', ' ');
                this.size = Math.max(Math.min(SMALLEST, this.asked), Math.min(this.asked, this.asked * this.w / Math.max(0.01F, FontManager.getStringWidth(line, this.asked))));
                this.lines = ImmutableList.of(FontManager.truncate(line, this.w + 0.01F, this.size, CUT));
                break;
            default:
                autoResize();
        }
    }

    private void autoResize() {
        float low = SMALLEST;
        float high = Math.max(SMALLEST, this.h / FontManager.getHeight(1.0F));
        if (fits(high)) {
            low = high;
        }
        for (int i = 0; i < TRIES && high - low > 0.05F; i++) {
            float middle = (low + high) * 0.5F;
            if (fits(middle)) {
                low = middle;
            } else {
                high = middle;
            }
        }
        this.size = low;
        List<String> all = wrapped(low);
        int most = Math.max(1, (int) (this.h / FontManager.getHeight(low) + 0.01F));
        if (all.size() > most) {
            all = new ArrayList<>(all.subList(0, most));
            all.set(most - 1, FontManager.truncate(all.get(most - 1) + "     ", this.w, low, CUT).replace("     ", CUT));
        }
        this.lines = all;
    }

    private boolean fits(float size) {
        for (String word : this.text.split("[ \n]")) {
            if (FontManager.getStringWidth(word, size) > this.w) {
                return false;
            }
        }
        return wrapped(size).size() * FontManager.getHeight(size) <= this.h + 0.01F;
    }

    private List<String> split() {
        return ImmutableList.copyOf(this.text.split("\n", -1));
    }

    private List<String> wrapped(float size) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : split()) {
            String line = null;
            for (String word : paragraph.split(" ")) {
                String longer = line == null ? word : line + " " + word;
                if (FontManager.getStringWidth(longer, size) <= this.w) {
                    line = longer;
                    continue;
                }
                if (line != null) {
                    lines.add(line);
                }
                // A word that is wider than all of a line goes on in the next one.
                int from = 0;
                for (int i = 1; i < word.length(); i++) {
                    if (i > from && FontManager.getStringWidth(word.substring(from, i + 1), size) > this.w) {
                        lines.add(word.substring(from, i));
                        from = i;
                    }
                }
                line = word.substring(from);
            }
            lines.add(line == null ? "" : line);
        }
        return lines;
    }
}
