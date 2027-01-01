# Panels

**English** | [Português](PANELS.pt-BR.md) · [All pages](README.md)

Say what is in it, and the panel gets as large as that needs. One more word and the player can move it.

![Panels being moved](images/movable.gif)

The whole code is in [`PanelsExample.java`](../examples/PanelsExample.java).

## 1. A panel

```java
@Override
public void draw2D(Screen screen) {
    screen.panel(10, 100, panel -> {
        panel.text(target.getName());
        panel.bar(target.getHealth() / target.getMaxHealth());
    });
}
```

## 2. Side by side

A `row` puts things beside each other, a `column` below each other. They can be within one another.

```java
screen.panel(10, 100, panel -> panel.row(row -> {
    row.entity(target, 42);
    row.column(column -> {
        column.text(target.getName());
        column.bar(health);
    });
}));
```

![What can be in a panel](images/panel-parts.jpg)

| In a panel | |
|---|---|
| `text(text)`, `text(text, size, argb)` | a line |
| `text(Text.of(text).wrap(120))` | text that fits into its room, see [Text](TEXT.md) |
| `bar(part)`, `bar(part, argb)` | from 0 to 1, as wide as there is room |
| `ring(part, size)`, `ring(part, size, argb)` | the same as a ring |
| `item(stack)`, `item(stack, size)` | an item; nothing for null |
| `picture(media, w, h)` | a picture, GIF or video, see [Media](MEDIA.md) |
| `entity(entity, high)` | the model of a player or mob |
| `row(row -> ...)`, `column(column -> ...)` | side by side, below each other |
| `space(size)` | nothing, that large |
| `custom(w, h, (screen, x, y, w, h) -> ...)` | anything else, drawn in that place |

## 3. Let the player move it: `movable`

```java
screen.panel(10, 100, panel -> panel.text("Combo 5")).movable("combo");
```

- **Moving:** open the chat and drag it with the left button. Near an edge or the middle it jumps there, and a line shows the middle.
- **Putting it back:** the right button, to the `x, y` in the code.
- **It stays there**, also after a restart. That is in `panels.json` in the folder of the `Host`, under the name you gave, so each panel needs its own.
- **Any window:** it keeps its distance to the nearest edge or the middle, so it is right at any size.

It can be moved while the chat is open. For a menu of your own instead, say so in your `Host`:

```java
@Override
public boolean movesPanels() {
    return Minecraft.getMinecraft().currentScreen instanceof MyHudEditor;
}
```

## 4. Make it nice

```java
private final Animations card = Animations.of(0.3F).fade().slide(0, 8);
private final Effects glass = Effects.of().blur(12).glow(10);

screen.panel(10, 100, panel -> panel.text("Combo 5"))
        .movable("combo").animation(card).effect(glass).opacity(0.8F);
```

![Panels with effects](images/panel-looks.jpg)

`opacity` makes all of it see-through as one, with the text and the items. More in [Animations](ANIMATIONS.md) and [Effects](EFFECTS.md).

## Good to know

- `panel(Corner.TOP_RIGHT, 8, 8, panel -> ...)` is in a corner of the screen, see [On the screen](SCREEN.md#in-a-corner-corner).
- `panel(x, y, w, h)` has a size of your own and can do all of this too. Only what you draw over it afterwards does not move along, so put things in with `panel -> ...`.
- Say what a panel does right after asking for it, before anything else is drawn.

---

← [On the screen](SCREEN.md) · [Text and fonts](TEXT.md) →
