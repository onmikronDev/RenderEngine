package dev.onmikron.renderEngine.style;

import dev.onmikron.renderEngine.util.Numbers;

public final class Theme {
    public final String name;
    public final int panel;
    public final int header;
    public final int recessed;
    public final int hover;
    public final int border;
    public final int track;
    public final int accent;
    public final int accentDim;
    public final int text;
    public final int textOff;
    public final int muted;
    /** The other end of gradients, and what some visuals go by; 0 if the theme only has its accent. */
    public final int second;

    public Theme(String name,
                 int panel, int header, int recessed, int hover,
                 int border, int track, int accent, int accentDim,
                 int text, int textOff, int muted) {
        this(name, panel, header, recessed, hover, border, track, accent, accentDim, text, textOff, muted, 0);
    }

    public Theme(String name,
                 int panel, int header, int recessed, int hover,
                 int border, int track, int accent, int accentDim,
                 int text, int textOff, int muted, int second) {
        this.name = name;
        this.panel = panel;
        this.header = header;
        this.recessed = recessed;
        this.hover = hover;
        this.border = border;
        this.track = track;
        this.accent = accent;
        this.accentDim = accentDim;
        this.text = text;
        this.textOff = textOff;
        this.muted = muted;
        this.second = second;
    }

    /** The same with other colors for what stands out. */
    public Theme with(int accent, int second) {
        return new Theme(this.name, this.panel, this.header, this.recessed, this.hover, this.border, this.track,
                accent, withAlpha(accent, this.accentDim >>> 24), this.text, this.textOff, this.muted, second);
    }

    public static int withAlpha(int argb, int alpha) {
        return Numbers.clamp(alpha, 0, 255) << 24 | argb & 0x00FFFFFF;
    }

    /** With {@code amount} of the opacity it has. */
    public static int fade(int argb, float amount) {
        return withAlpha(argb, Math.round((argb >>> 24) * amount));
    }
}
