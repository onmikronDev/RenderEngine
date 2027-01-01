# On the screen

**English** | [Português](SCREEN.pt-BR.md) · [All pages](README.md)

`Screen` is all there is for drawing on the screen: effects get it in `draw2D(Screen screen)`. Menus and helpers have it in a field, `private static final Screen screen = Screen.get();`.

```java
@Override
public void draw2D(Screen screen) {
    screen.panel(x, y, w, h);
    screen.text(target.getName(), x + 40, y + 5);
    screen.bar(x + 40, y + 42, w - 44, 5, target.getHealth() / target.getMaxHealth());
    screen.entity(target, x + 20, y + 47, 21);
}
```

| Call | What it draws |
|---|---|
| `panel(x, y, panel -> ...)` | a panel as large as what is in it, see [Panels](PANELS.md) |
| `panel`, `frame(x, y, w, h, color, border)`, `rect`, `gradient`, `strip` | backgrounds; `strip` is the bar along the top of a panel |
| `bar(x, y, w, h, part)`, also with a color | how full something is, from 0 to 1 |
| `ring(x, y, radius, width, part)`, also with a color | the same as a ring around `x, y`, such as for a cooldown |
| `arc(x, y, radius, width, degrees, sweep, argb)` | a part of a ring with round ends, from `degrees` clockwise from the top on |
| `circle(x, y, radius, argb)` | a filled circle |
| `text`, `centered`, `textWidth` | text |
| `item(stack, x, y, size)`, `picture(texture, x, y, w, h, alpha)` | items and pictures, also a part of one |
| `picture(media, x, y, w, h)` | a picture, GIF or video from a file or link, see [Media](MEDIA.md) |
| `group(x, y, w, h, () -> ...)` | several things as one, with `.effect`, `.animation` and `.opacity`, see [Effects](EFFECTS.md) |
| `entity(entity, x, feet, size)` | the 3D model of a player or mob without its name; with two more numbers, where it looks |
| `line`, `loop`, `triangle`, `turned`, `arrow` | thin lines and shapes |
| `within(x, y, w, h, () -> ...)`, `scaled`, `inGameUnits` | clips or resizes what is drawn in there |
| `moved(x, y, () -> ...)`, `raised(distance, () -> ...)` | what is in there starts at that place, or is in front of items |
| `inSpace(matrix, () -> ...)` | a panel that stands in the world |
| `overGame(() -> ...)`, `flat`, `withoutDepth`, `gameText`, `gameIcon` | in between the game's own drawing: what replaces a part of its HUD, inside of its menus, and in its font and icons |
| `shader`, `shaded`, `custom` | shaders and OpenGL of your own |

`screen.at(x, y, z)` tells where a place in the world is on the screen, or null. `layer()` moves the effect further back or forward: `HUD` is for windows, `PICKING` is above those, and `TOP` above menus too, also without a world (notifications).

An effect that draws several things that have nothing to do with each other draws each in `screen.part(owner, () -> ...)`: costs of its own, and an error only takes away that one. After an error `ScreenState` puts matrices, clipping and opacity back.

## Notifications

`Notifications` are short messages at the bottom right, or in another corner. They go by themselves, and the others make room for a new one.

```java
private final Notifications notes = new Notifications();

RenderEngine.add(this.notes);                            // once
this.notes.show("Fly", "enabled");                       // for 3 seconds
this.notes.show("Hurt", "4 HP left", 0xFFFF5060, 2);     // with a color and seconds of its own
```

`.animation(..)` and `.effect(..)` say how each of them comes and looks. The whole code is in [`NotificationsExample.java`](../examples/NotificationsExample.java).

Where they are, how large and what they look like can be your own. The rest, such as the time and who makes room for whom, stays with the library:

```java
private final Notifications notes = new Notifications()
        .corner(Notifications.Corner.TOP_RIGHT)
        .size(140, 30)                                                       // 0 as the width: as wide as the text
        .look((screen, note, x, y, w, h) -> {
            screen.frame(x, y, w, h, 8, 0xC0101218, 1, note.color());
            screen.ring(x + 15, y + 15, 9, 2, note.left(), note.color());    // the time that is left
            screen.text(note.title(), x + 30, y + 4);
            screen.text(note.text(), x + 30, y + 16, 8, 0xFFB8BCC8);
        });
```

A look can draw all that the `screen` has, such as a picture, an item or a shader. [`NotificationLookExample.java`](../examples/NotificationLookExample.java) has one.

## Between the game's own drawing

`screen.gameRect`, `gameText` and `gameIcon` draw in the game's units, inside `screen.overGame` where they replace a part of its HUD. An effect in `Layer.FINISHED` is called when nothing is drawn any more. There are no events for drawing.

---

← [In the world](SCENE.md) · [Panels](PANELS.md) →
