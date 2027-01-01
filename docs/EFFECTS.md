# Effects

**English** | [Português](EFFECTS.pt-BR.md) · [All pages](README.md)

`Effects` says what something looks like. The same one is for a panel, a shape, a light, a text and a model.

![Effects](images/effects.gif)

The whole code is in [`EffectsExample.java`](../examples/EffectsExample.java).

## 1. A ready one

```java
private final Effects glass = Effects.of().blur(12).glow(10);

screen.panel(10, 100, panel -> panel.text("Combo 5")).effect(glass);
scene.box(box).fill(0x40FFFFFF).effect(glass);
scene.item(sword, x, y, z, 1).effect(glass);
```

| Call | What it does |
|---|---|
| `blur(size)` | shows what is behind it blurred |
| `glow(size)`, `glow(argb, size)` | light around it, in the color of the client unless told otherwise |
| `shadow(size)`, `shadow(argb, size)` | a soft shadow around it |
| `outline(width)`, `outline(argb, width)` | a line around it |
| `gradient(top, bottom)` | colors it from top to bottom; of a panel only what is behind the text |
| `tint(argb)` | colors all of it, as much as the alpha says |
| `opacity(part)` | see-through, with its light and blur |

Sizes are in pixels.

## 2. See-through: `opacity`

```java
screen.panel(10, 100, panel -> panel.item(sword).text("HUD")).opacity(0.5F);
scene.cube(x, y, z, 1).fill().outline(2).glow(8).opacity(0.5F);
scene.text("KO!", x, y, z, 0.3).opacity(0.5F);
scene.item(sword, x, y, z, 1).opacity(0.5F);
```

![From 1 to 0.25](images/opacity.jpg)

From 0, which is not there at all, to 1. All of it becomes see-through as one, so what overlaps in it does not show through. It adds up with the fading of an animation.

- `.opacity(..)` on the thing itself is the simplest.
- `Effects.of().opacity(..)` is for one look on many things.
- `surface.opacity(..)` in `apply` is for one that changes all the time.
- `pose.opacity(..)` is the same in an [animation](ANIMATIONS.md).

## 3. Several things as one: `group`

Light, shadow and outline go around all of it, not around each. At the left the line also runs between the sword and the block:

![Each its own, and as a group](images/group.jpg)

```java
screen.group(x, y, w, h, () -> {
    screen.rect(x, y, 60, 12, 0x90101218);
    screen.text("speed", x + 4, y + 1);
    screen.rect(x, y + 12, 40, 12, 0x90101218);
    screen.text("fly", x + 4, y + 13);
}).effect(glass).animation(anim).opacity(0.8F);

scene.group(x, y, z, 1.5, () -> {
    scene.block(state, x, y - 0.5, z, 0.7);
    scene.item(sword, x, y + 0.5, z, 1);
}).effect(glass);
```

- On the screen say where all of it is; in the world its middle and how far it reaches from there, in blocks. What is far outside is cut off.
- Text, pictures, items and bars have no `.effect(..)` of their own: put them into a group.
- Text on a background gets no outline, as there is nothing free around it.
- It can hold an `animatedList`, and the outline follows its rows. It can be within another group.

Code: [`GroupExample.java`](../examples/GroupExample.java)

## 4. One of your own

Extend `Effects` and override `apply`. What never changes goes into the constructor:

```java
public final class Hologram extends Effects {
    public Hologram() {
        glow(0xFF40E0FF, 10);
    }

    @Override
    protected void apply(Surface surface, Moment now) {
        surface.shader("example/hologram.fsh", values -> values.color("uHologram", 0xFF40E0FF));
        surface.opacity(0.85F + 0.15F * (float) Math.sin(now.seconds() * 3));
    }
}
```

```java
scene.item(sword, x, y, z, 1).effect(new Hologram());

Effects.of(new Hologram()).blur(12);      // yours, and more
Effects.of(glass, new Hologram());        // several at once; the later ones win
```

`surface` has all that `Effects` has, and `shader`.

## 5. With a shader

A file in `assets/renderengine/shaders`. It gets what was drawn and gives back what is shown:

```glsl
#version 120
uniform sampler2D uPicture;   // what was drawn
uniform float uTime;          // seconds
varying vec2 vUv;             // 0 to 1

void main() {
    vec4 was = texture2D(uPicture, vUv);
    gl_FragColor = was * (0.8 + 0.2 * sin(vUv.y * 400.0 - uTime * 6.0));
}
```

- Colors are multiplied by their alpha, in the picture and in what it gives back.
- It also gets `uPixel`, the size of a pixel, and `uColor`, the color of the client, if it names them.
- Values of your own: `surface.shader("my.fsh", values -> values.set("uPower", 2))`.
- [`hologram.fsh`](../src/main/resources/assets/renderengine/shaders/example/hologram.fsh) is a longer one.

## Good to know

- An effect costs about 0.1 ms of the graphics card for each small thing at 1600x900 (RTX 3060), and up to about 0.5 for a large one. Behind the viewer it costs nothing there.
- `.glow()` and `.outline()` of a shape itself cost less, and an effect in the color of the client uses those.
- In reflections nothing is blurred. With shader packs things look as they would without an effect.
- What is clipped with `within` in a turned panel may be cut wrongly.

---

← [Animations](ANIMATIONS.md) · [Shaders of your own](SHADERS.md) →
