# Text and fonts

**English** | [Português](TEXT.pt-BR.md) · [All pages](README.md)

`screen.text("Hi", x, y)` and `panel.text("Hi")` are enough for a line. `Text` is for text that has to fit into some room, has several lines or a font of its own.

![Text that fits](images/text.gif)

## Text that fits: `Text`

The same text in the same box, each time told something else:

![Text that fits into its box](images/text-fit.jpg)

```java
panel.text(Text.of(message).wrap(120));                  // goes on in the next line
panel.text(Text.of(name).resize(80));                    // one line, smaller if it has to be
screen.text(Text.of(title).autoResize(160, 40), x, y);   // as large as fits in there
```

| Call | What it does |
|---|---|
| `wrap(width)` | goes on in the next line; the letters keep their size |
| `resize(width)` | stays in one line and gets smaller until it fits, never larger |
| `autoResize(width, height)` | as large as fits in there, in as many lines as it takes |
| `size(size)`, `color(argb)` | 10 and the color of the theme without them |
| `centered()`, `right()` | where each line is within the width |
| `font(font)` | a font of its own, see below |
| `width()`, `height()`, `size()`, `lines()` | how it came out |

It breaks at each `\n` too. Letters do not get smaller than 4; what does not fit even then ends with "...".

Accents (ã, ç, é), Greek and Cyrillic are in the engine's own font.

## Any font: `TextFont`

![Any font](images/fonts.jpg)

```java
TextFont.of("Comic Sans MS")                  // installed on this computer
TextFont.of("fonts/mine.ttf")                 // a file, from the folder of the game on
TextFont.of("https://example.com/mine.otf")   // a link
TextFont.of(new ResourceLocation("myclient", "fonts/mine.ttf"))   // in your client
TextFont.MINECRAFT                            // the one of the game
TextFont.STANDARD                             // the one of the engine, Google Sans
```

For one text:

```java
screen.text(Text.of("Hi").font(TextFont.of("Serif")), x, y);
scene.text("KO!", x, y, z, 0.5).font(TextFont.of("Serif"));
```

For everything, in your `Host`:

```java
@Override
public TextFont font() {
    return FONT.get();
}
```

`FONT` can be a `FontSetting`, with which the player chooses one, see [Settings](SETTINGS.md#font). Panels, lists and notifications follow by themselves.

## Good to know

- `.ttf`, `.otf` and `.ttc` work. `Serif`, `SansSerif` and `Monospaced` are there on every computer.
- Files are looked for in the folder of the game, and then in `renderengine/fonts`, where players can put their own.
- A font is read on a thread of its own. Until it is there, and if it cannot be read, the text has the engine's font; `isReady()` and `error()` tell.
- A letter that a font lacks is a "?" on the screen; in the world it comes from the game's font.
- In the world `TextFont.MINECRAFT` is the engine's font.
- A font that you ship with your client needs a license that allows it.

The whole code is in [`TextExample.java`](../examples/TextExample.java).

---

← [Panels](PANELS.md) · [Settings](SETTINGS.md) →
