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

![What the screen can draw](images/screen.jpg)

This picture is [`ScreenExample.java`](../examples/ScreenExample.java).

## Where something is

`0, 0` is at the top left, `x` goes to the right and `y` down, up to `screen.width()` and `screen.height()`. The unit is that of the interface, not a pixel: what you draw is as large with any window and GUI scale that the player has.

| For | Call |
|---|---|
| a corner, an edge or the middle | [`Corner`](#in-a-corner-corner), which reckons for you |
| the middle by hand | `screen.width() / 2`, `screen.height() / 2` |
| above a player | `Screen.Spot at = screen.at(x, y, z)`; null when it is behind the viewer |
| how wide a text gets | `screen.textWidth(text, 10)` |

What is drawn later is in front. For more than a few things that belong together take a [panel](PANELS.md): it knows its size and puts them where they belong.

## All there is

| Call | What it draws |
|---|---|
| `panel(x, y, panel -> ...)` | a panel as large as what is in it, see [Panels](PANELS.md) |
| `panel(Corner.TOP_RIGHT, 8, 8, panel -> ...)` | the same in a corner, see [`Corner`](#in-a-corner-corner) |
| `panel`, `frame(x, y, w, h, color, border)`, `rect`, `gradient`, `strip` | backgrounds; `strip` is the bar along the top of a panel |
| `bar(x, y, w, h, part)`, also with a color | how full something is, from 0 to 1 |
| `ring(x, y, radius, width, part)`, also with a color | the same as a ring around `x, y`, such as for a cooldown |
| `arc(x, y, radius, width, degrees, sweep, argb)` | a part of a ring with round ends, from `degrees` clockwise from the top on |
| `circle(x, y, radius, argb)` | a filled circle |
| `text`, `centered`, `textWidth` | text |
| `text(Text.of(..), x, y)` | text that fits into its room, in several lines or in another font, see [Text](TEXT.md) |
| `mouseX()`, `mouseY()` | where the mouse is, for menus, see [Settings](SETTINGS.md) |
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

## Rings

![Rings](images/rings.gif)

```java
screen.ring(x, y, 14, 2, part);                            // around x, y: radius 14, 2 wide, full at 1
screen.arc(x, y, 18, 1, turning * 360, 90, 0x80FFFFFF);    // a quarter that runs around it
panel.ring(health, 24, 0xFFFF5060);                        // in a panel, 24 large
```

They are for what runs out or fills up: a cooldown, health, a combo. The whole code is in [`RingExample.java`](../examples/RingExample.java).

## In a corner: `Corner`

![All corners](images/corners.jpg)

`Corner` keeps something in a corner, at an edge or in the middle, at any size of the window. The library knows how large a panel gets, so it is also right at the right side.

```java
screen.panel(Corner.TOP_RIGHT, 8, 8, panel -> panel.text("120 FPS")).movable("fps");
screen.group(Corner.BOTTOM, 0, 30, 120, 40, (x, y) -> { ... });       // drawn from x, y on
Screen.Spot spot = screen.at(Corner.CENTER, 0, 20, w, h);             // only the place, for anything else
notes.corner(Corner.TOP_LEFT);                                        // notifications
```

There are `TOP_LEFT`, `TOP`, `TOP_RIGHT`, `LEFT`, `CENTER`, `RIGHT`, `BOTTOM_LEFT`, `BOTTOM` and `BOTTOM_RIGHT`. The two numbers say how far it is from the edges; where it is in the middle, they move it to the right and down. The whole code is in [`CornerExample.java`](../examples/CornerExample.java).

## Notifications

`Notifications` are short messages at the bottom right, or in another corner. They go by themselves, and the others make room for a new one.

![Notifications](images/notifications.gif)

```java
private final Notifications notes = new Notifications();

RenderEngine.add(this.notes);                            // once
this.notes.show("Fly", "enabled");                       // for 3 seconds
this.notes.show("Hurt", "4 HP left", 0xFFFF5060, 2);     // with a color and seconds of its own
```

`.animation(..)` and `.effect(..)` say how each of them comes and looks. The whole code is in [`NotificationsExample.java`](../examples/NotificationsExample.java).

Where they are, how large and what they look like can be your own. The rest, such as the time and who makes room for whom, stays with the library:

![Notifications of your own look](images/notification-look.gif)

```java
private final Notifications notes = new Notifications()
        .corner(Corner.TOP_RIGHT)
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
