# In the world

**English** | [Português](SCENE.pt-BR.md) · [All pages](README.md)

`draw3D(Scene scene)` gets all there is for drawing in the world. Ask for a shape and say how it looks:

```java
@Override
public void draw3D(Scene scene) {
    scene.box(box).fill(0x40FF5050).outline(2);
    scene.ring(x, y, z, 1).outline(3).glow(12);
    scene.item(sword, x, y + 2, z, 1).animation(spin).opacity(0.6F);
}
```

All shapes, lights, texts and models also have [`.animation(..)`](ANIMATIONS.md), [`.effect(..)`](EFFECTS.md) and `.opacity(..)`.

![All shapes](images/shapes.jpg)

This picture is [`ShapesExample.java`](../examples/ShapesExample.java): turn it on, look at it, and copy the line that you need.

## Where something is

Places are those of the world, as in F3: `x` to the east, `y` up, `z` to the south. Sizes are in blocks, widths of lines and light in pixels.

| For | Call |
|---|---|
| a place that you know | `scene.cube(x, y, z, 1)`; most things are **around** their place, so a cube of 1 on the ground is at `y + 0.5` |
| a player or mob | `scene.getFrame().at(entity)` for its feet, `box(entity)` for its hitbox |
| a block | `scene.block(state, pos)`, or `new AxisAlignedBB(pos, pos.add(1, 1, 1))` for a box around it |

Do not take `entity.posX` for what follows an entity: it only changes 20 times a second, so the box would tremble. `getFrame()` has the place where it is drawn right now.

```java
scene.box(scene.getFrame().box(target)).fill(0x407AA2F7).outline(2);
scene.text(target.getName(), at.x, at.y + 2.3, at.z, 0.25);   // Vec3 at = scene.getFrame().at(target)
```

## What a shape looks like

![fill, outline, glow, light and opacity](images/looks.jpg)

| Call | What it does |
|---|---|
| `.fill(argb)`, `.fill()` | its sides; without a color in that of the client |
| `.outline(argb, width)`, `.outline(width)` | its edges, in pixels, so as wide from afar |
| `.glow(pixels)` | light around its edges |
| `.light()` | shines instead of covering, as a lamp does |
| `.throughWalls()` | also seen behind blocks |
| `.opacity(part)` | all of it see-through, from 0 to 1 |

A shape without `fill` and `outline` is not seen. Together they do all of that at once: `scene.cube(x, y, z, 1).fill(0x607AA2F7).outline(2).glow(10).throughWalls()`.

## All there is

| Shape | |
|---|---|
| `box`, `cube`, `ring`, `line`, `path`, `quad`, `square` (faces the viewer) | `.fill(argb)`, `.outline(argb, width)`, `.throughWalls()`, `.light()`, `.glow(pixels)` |
| `light(Light.STAR, x, y, z, reach)` | `.colors(a, b)`, `.alpha(..)`, `.age(..)`, `.flat()`, `.turned(..)` |
| `light(Light.WAVE, a, b, c, d)`, `streak`, `ribbon`, `band` | lights between corners, along a line, or along many points without gaps |
| `sides()`, `lines(width)` | free corners, each with its own color |
| `text("KO!", x, y, z, size)` | faces the viewer, or lies in a plane with `.facing(plane)`; `.color`, `.shadow(argb, away)`, `.turned`, `.stretched`, [`.font`](TEXT.md) |
| `player(...)` | the model of a player in one color |
| `figures()`, then `.player(player)` or `.box(box)` | bodies in plain colors, one picture for all of them (chams, glow): `.color(..)`, or `.hidden(..)` and `.visible(..)` for behind walls and not; see below |
| `lamp(x, y, z, rgb, strength)`, also with a `radius` before `rgb` | not seen itself, lights blocks with raytracing; for one picture, so ask every time |
| `shader("example/portal.fsh", x, y, z, reach)`, also between four corners | a square with a [shader of your own](SHADERS.md); `.set(..)`, `.colors(a, b)`, `.flat()`, `.facing(plane)`, `.light()`, `.throughWalls()` |
| `item(stack, x, y, z, size)`, `block(state, x, y, z, size)`, `block(state, pos)` | an item or block of the game; `.color(argb)`, `.color()` for the client's color, `.opacity(0.5F)`, `.turned(degrees)`, `.throughWalls()` |
| `model(texture, x, y, z, size, () -> model.renderAll())` | another model of the game, such as a chest; hangs down from that place, and has the same `.color`, `.opacity`, `.turned` |
| `textured().texture(t).color(argb).corner(x, y, z, u, v)` | sides with pictures, thousands if need be (bodies that fall apart); `.light(packed)`, `.onlyColor()`, `.nearer(distance)` |
| `aura(shape).corner(plane, right, up, out, along, across)` | a shape of `aura.fsh` on sides that bend (wings); `.colors`, `.alpha`, `.age` |
| `board(x, y, z, yaw, pitch, pixel, board -> ...)` | a menu of the game that stands in the world: `board.picture`, `text`, `item`, `count`; `board.color(..)` and `board.opacity(..)` count for what comes after them |
| `picture(media, x, y, z, high)` | a picture, GIF or video, see [Media](MEDIA.md) |
| `group(x, y, z, reach, () -> ...)` | several things as one, with `.effect`, `.animation` and `.opacity`, see [Effects](EFFECTS.md) |
| `sides().solid()`, also `.above(y)` and `.below(y)` | a body of many sides that hides its own far side, cut at a height |
| `custom(() -> ...)` | own OpenGL; may leave everything as it likes. `WorldState.begin()` sets up the usual |

Everything that is seen has `.animation`, `.effect` and `.opacity`, except `textured`, `aura` and `custom`: put those into a `group`. A `lamp` in a `group` follows its animation and opacity.

## The color of the client

Shapes without a color, and `.color()` of items, blocks and boards, have the color that the `Host` says: `accent()`, and `second()` for the other end of gradients. A visual with a fixed color takes it as `RenderStyle.color("Module/Visual", 0xFF7AA2F7)`, so that the client can give it the accent instead.

A shape is drawn when the effect is done, in the order asked for.

An effect that draws several things that have nothing to do with each other draws each in `scene.part(owner, () -> ...)`: costs of its own, and an error, also one while it is drawn, only takes away that one.

## Players in plain colors

![Chams](images/chams.gif)

```java
Figures chams = scene.figures().armor().item().fill(0.5F).outline();
chams.player(player).hidden(0xFFFF5050).visible(0xFF50FF50).seen(canBeSeen);
```

All of one group are drawn on one picture, so parts that cover each other do not add up. `armor()` and `item()` add what players wear and hold. `halo(width, size, strength)` shows a line with light around it instead. `shader("my_chams.fsh").set("uPower", 1.0F)` leaves it to a shader of your own (GLSL 120), which gets the picture as `uPicture`, `uPixel` (the size of a pixel), `uTime` and `varying vec2 vUv`; where `texture2D(uPicture, vUv).a` is 0 there is nobody, else it is the height on the body, from 0.1 at the feet to 1 at the head. `entity/chams_gradient.fsh` is a short example. Without a color a figure has that of the client and shows only where it can be seen.

## Particles, ages and moving things about

| | |
|---|---|
| `Life.of(seconds)`, `Life.after(delay, seconds)` | how old something is: `age()` and `left()` from 0 to 1, `isOver()` |
| `extends Particle` | a place, a motion, a size and a life; override `fly` for a way of its own |
| `Particle.move(all, seconds, drag)` | moves them, the same at any frame rate, and takes out the old ones |
| `Space.move`, `turn`, `turnAround`, `size` | for models that the game draws; within `Space.within(() -> …)` it is put back afterwards |
| `new StageView(turn, down, far, height).draw(x, y, w, h, scene)` | a little world within a menu |

---

← [First effect](START.md) · [On the screen](SCREEN.md) →
