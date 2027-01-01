# Settings: colors, keys and fonts

**English** | [Português](SETTINGS.pt-BR.md) · [All pages](README.md)

A setting keeps a value that the player chooses. A picker shows it in your menu.

![All pickers](images/pickers.png)

| Setting | What it keeps | Picker |
|---|---|---|
| `BooleanSetting`, `NumberSetting`, `ModeSetting` | on or off, a number, one of several names | `ListPicker` for modes |
| `ColorSetting` | a color, which can be a rainbow | `ColorPicker` |
| `KeySetting` | a key or mouse button | `KeyPicker` |
| `FontSetting` | a font | `ListPicker` |

## Color

```java
private final ColorSetting color = new ColorSetting("Color", 0xFF7AA2F7);   // .opaque() for one without alpha

screen.rect(x, y, 20, 20, this.color.get());   // ask in each picture, as a rainbow moves
```

`new ColorPicker(color, ColorPicker.Style.WHEEL)` has four styles:

| Style | What it is |
|---|---|
| `SQUARE` | an area from pale to strong and bright to dark, and a bar with all colors |
| `WHEEL` | the same area within a ring of colors |
| `SLIDERS` | a bar each for red, green and blue |
| `PALETTE` | 96 colors to click on |

All of them have a bar for the alpha, the code of the color, which can be typed after a click on it, and a switch for the rainbow. A right click takes the color back to the one it began with.

## Key

```java
private final KeySetting key = new KeySetting("Key", Keyboard.KEY_R);   // KeySetting.NONE for none

if (this.key.is(pressed)) { toggle(); }   // where the game tells which key was pressed
if (this.key.isDown()) { zoom(); }        // while it is held
```

`new KeyPicker(key)` is a field that takes the next key or mouse button after a click. `KeyPicker.Style.KEYBOARD` has a keyboard to click on below it. Escape or a right click takes the key away.

## Font

```java
private static final FontSetting FONT = new FontSetting("Font");

@Override
public TextFont font() {   // in your Host: everything is in that font
    return FONT.get();
}
```

`new ListPicker(FONT)` lists the engine's font, the game's, those in `renderengine/fonts` and those of the computer. After a click on "Search..." it only lists what has the typed letters in it. More in [Text and fonts](TEXT.md).

## A picker in your menu

Keep it in a field, draw it in `draw2D`, and hand it what the player does:

```java
private final ColorPicker picker = new ColorPicker(color);

picker.draw(screen, x, y, 120, screen.mouseX(), screen.mouseY());   // 120 wide; picker.height(120) says how high
picker.press(screen.mouseX(), screen.mouseY(), button);             // mouseClicked
picker.release();                                                   // mouseReleased
picker.wheel(screen.mouseX(), screen.mouseY(), 1);                  // up, or -1 down
if (picker.type(typed, key)) { return; }                            // keyTyped, before your menu closes at escape
```

Places are in interface units, as everywhere on the `Screen`; `screen.mouseX()` and `mouseY()` are too. Extend `Picker` for one of your own.

## Save

Every setting writes and reads itself:

```java
json.add(setting.getName(), setting.write());
setting.read(json.get(setting.getName()));   // throws a RuntimeException for what it cannot read
```

The whole code of a menu is in [`PickersExample.java`](../examples/PickersExample.java).

---

← [Text and fonts](TEXT.md) · [Media](MEDIA.md) →
