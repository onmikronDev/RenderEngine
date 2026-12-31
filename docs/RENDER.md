# How to make effects

**English** | [Português](RENDER.pt-BR.md)

Everything that is shown is a `RenderEffect` (`dev.onmikron.renderEngine`). An effect says **what** it draws. `RenderEngine` does the rest: OpenGL, order, errors, reflections in water, Ghost Mode, another world, the menu preview and measuring.

## A new effect

```java
final class LandingRing extends RenderEffect {
    private double x, y, z;
    private float age = 1.0F;

    @Override
    public void tick() {                      // every game tick: notice what happens
        if (mc.thePlayer.onGround && mc.thePlayer.fallDistance > 1.0F) {
            this.x = mc.thePlayer.posX;
            this.y = mc.thePlayer.posY;
            this.z = mc.thePlayer.posZ;
            this.age = 0.0F;
        }
    }

    @Override
    public void move(float seconds) {         // once a picture: move
        this.age = Math.min(1.0F, this.age + seconds);
    }

    @Override
    public void draw3D(Scene scene) {         // draw, maybe several times a picture
        if (this.age < 1.0F) {
            scene.ring(this.x, this.y + 0.03D, this.z, 2.0D * this.age).outline(3.0F).glow(12.0F);
        }
    }

    @Override
    public void clear() {                     // turned on or off, or another world
        this.age = 1.0F;
    }
}
```

`RenderEngine.add(new LandingRing());` turns it on, `RenderEngine.remove(...)` off.

One that only draws needs no class:

```java
RenderEngine.add(RenderEffect.world(scene -> scene.ring(x, y, z, 1.0D).outline(2.0F)));
RenderEngine.add(RenderEffect.screen(screen -> screen.text("Combo 5", 16, 15)));
RenderEngine.add(RenderEffect.traced(rays -> rays.custom("my_rays.fsh").set("uSize", 2.0F)));
```

## In the world: `Scene`

| Shape | |
|---|---|
| `box`, `cube`, `ring`, `line`, `path`, `quad`, `square` (faces the viewer) | `.fill(argb)`, `.outline(argb, width)`, `.throughWalls()`, `.light()`, `.glow(pixels)` |
| `light(Light.STAR, x, y, z, reach)` | `.colors(a, b)`, `.alpha(..)`, `.age(..)`, `.flat()`, `.turned(..)` |
| `light(Light.WAVE, a, b, c, d)`, `streak`, `ribbon`, `band` | lights between corners, along a line, or along many points without gaps |
| `sides()`, `lines(width)` | free corners, each with its own color |
| `text("KO!", x, y, z, size)` | faces the viewer, or lies in a plane with `.facing(plane)`; `.color`, `.shadow(argb, away)`, `.turned`, `.stretched` |
| `player(...)` | the model of a player in one color |
| `figures()`, then `.player(player)` or `.box(box)` | bodies in plain colors, one picture for all of them (chams, glow): `.color(..)`, or `.hidden(..)` and `.visible(..)` for behind walls and not; see below |
| `lamp(x, y, z, rgb, strength)`, also with a `radius` before `rgb` | not seen itself, lights blocks with raytracing; for one picture, so ask every time |
| `shader("example/portal.fsh", x, y, z, reach)`, also between four corners | a square with a shader of your own, see below; `.set(..)`, `.colors(a, b)`, `.flat()`, `.facing(plane)`, `.light()`, `.throughWalls()` |
| `item(stack, x, y, z, size)`, `block(state, x, y, z, size)`, `block(state, pos)` | an item or block of the game; `.color(argb)`, `.color()` for the client's color, `.opacity(0.5F)`, `.turned(degrees)`, `.throughWalls()` |
| `model(texture, x, y, z, size, () -> model.renderAll())` | another model of the game, such as a chest; hangs down from that place, and has the same `.color`, `.opacity`, `.turned` |
| `textured().texture(t).color(argb).corner(x, y, z, u, v)` | sides with pictures, thousands if need be (bodies that fall apart); `.light(packed)`, `.onlyColor()`, `.nearer(distance)` |
| `aura(shape).corner(plane, right, up, out, along, across)` | a shape of `aura.fsh` on sides that bend (wings); `.colors`, `.alpha`, `.age` |
| `board(x, y, z, yaw, pitch, pixel, board -> ...)` | a menu of the game that stands in the world: `board.picture`, `text`, `item`, `count`; `board.color(..)` and `board.opacity(..)` count for what comes after them |
| `sides().solid()`, also `.above(y)` and `.below(y)` | a body of many sides that hides its own far side, cut at a height |
| `custom(() -> ...)` | own OpenGL; may leave everything as it likes. `WorldState.begin()` sets up the usual |

### The color of the client

Shapes without a color, and `.color()` of items, blocks and boards, have the color that the `Host` says: `accent()`, and `second()` for the other end of gradients. A visual with a fixed color takes it as `RenderStyle.color("Module/Visual", 0xFF7AA2F7)`, so that the client can give it the accent instead.

Where an entity is drawn: `scene.getFrame().at(entity)` for its feet, `box(entity)` for its hitbox.

Places are those of the world. A shape is drawn when the effect is done, in the order asked for.

An effect that draws several things that have nothing to do with each other draws each in `scene.part(owner, () -> ...)`: costs of its own, and an error, also one while it is drawn, only takes away that one.

### Players in plain colors

```java
Figures chams = scene.figures().armor().item().fill(0.5F).outline();
chams.player(player).hidden(0xFFFF5050).visible(0xFF50FF50).seen(canBeSeen);
```

All of one group are drawn on one picture, so parts that cover each other do not add up. `armor()` and `item()` add what players wear and hold. `halo(width, size, strength)` shows a line with light around it instead. `shader("my_chams.fsh").set("uPower", 1.0F)` leaves it to a shader of your own (GLSL 120), which gets the picture as `uPicture`, `uPixel` (the size of a pixel), `uTime` and `varying vec2 vUv`; where `texture2D(uPicture, vUv).a` is 0 there is nobody, else it is the height on the body, from 0.1 at the feet to 1 at the head. `entity/chams_gradient.fsh` is a short example. Without a color a figure has that of the client and shows only where it can be seen.

### A shader of your own

`scene.shader("example/portal.fsh", ...)` in the world and `screen.shader("example/portal.fsh", x, y, w, h, shape -> shape.set(..))` on the screen. The file is in `assets/renderengine/shaders` (GLSL 120) and gets, if it names them, `varying vec2 vUv` (0 to 1), `uColor` and `uSecond` (vec4), `uTime` (seconds) and `uAspect`. One that does not compile is in the log and not drawn. The whole example is `PortalExample` in `examples` with `example/portal.fsh`:

```java
scene.shader("example/portal.fsh", x, y + 0.02D, z, 1.5D).flat().set("uPower", 1.0F);
```

## Before drawing: `prepare`

`prepare(Frame frame)` is called once a picture, when the camera is known and before the raytracing and all drawing. It is for finding out what others need, such as where players are on the screen, or for getting textures ready, and draws nothing. The order is that in which effects were turned on. `RenderEngine.start` adds the one that reads the camera, so it comes before all of yours.

## On the screen: `Screen`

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
| `panel`, `frame(x, y, w, h, color, border)`, `rect`, `gradient`, `strip` | backgrounds; `strip` is the bar along the top of a panel |
| `bar(x, y, w, h, part)`, also with a color | how full something is, from 0 to 1 |
| `text`, `centered`, `textWidth` | text |
| `item(stack, x, y, size)`, `picture(texture, x, y, w, h, alpha)` | items and pictures, also a part of one |
| `entity(entity, x, feet, size)` | the 3D model of a player or mob without its name; with two more numbers, where it looks |
| `line`, `loop`, `triangle`, `turned`, `arrow` | thin lines and shapes |
| `within(x, y, w, h, () -> ...)`, `scaled`, `inGameUnits` | clips or resizes what is drawn in there |
| `moved(x, y, () -> ...)`, `raised(distance, () -> ...)` | what is in there starts at that place, or is in front of items |
| `inSpace(matrix, () -> ...)` | a panel that stands in the world |
| `overGame(() -> ...)`, `flat`, `withoutDepth`, `gameText`, `gameIcon` | in between the game's own drawing: what replaces a part of its HUD, inside of its menus, and in its font and icons |
| `shader`, `shaded`, `custom` | shaders and OpenGL of your own |

`screen.at(x, y, z)` tells where a place in the world is on the screen, or null. `layer()` moves the effect further back or forward: `HUD` is for windows, `PICKING` is above those, and `TOP` above menus too, also without a world (notifications).

An effect that draws several things that have nothing to do with each other draws each in `screen.part(owner, () -> ...)`: costs of its own, and an error only takes away that one. After an error `ScreenState` puts matrices, clipping and opacity back.

### Coming and going: `Animation`

Draw it as if it stood still, `screen.animated` does the rest. The whole example is `CardExample` in `examples`:

```java
private final Animation card = Animation.of(0.25F).fade().slide(0, 8);
private final Smooth health = new Smooth(10);

screen.animated(card, target, x, y, 120, 32, t -> {      // null: it goes
    screen.panel(x, y, 120, 32);
    screen.text(t.getName(), x + 6, y + 6);
    screen.bar(x + 6, y + 22, 88, 4, health.to(t.getHealth() / t.getMaxHealth()));
});
```

| Call | What it does |
|---|---|
| `Animation.of(seconds)` | one for each thing that comes and goes by itself, kept in a field |
| `fade()`, `slide(x, y)`, `grow()`, `grow(from)`, `unfold()` | how it comes, together as you like; `unfold` opens from the top edge |
| `hold(seconds)` | how long what was played stays before it goes |
| `ease(Easing)` | `OUT_CUBIC` unless told otherwise; `OUT_BACK` goes a little too far and back |
| `out(seconds)` | what follows is only about the way out, which otherwise is the way in backwards. The easing runs backwards there |
| `screen.animated(anim, what, x, y, w, h, t -> ...)` | shows `what`; on the way out `t` is the last one, so it is never null |
| `screen.animated(anim, true or false, x, y, w, h, () -> ...)` | the same without data |
| `anim.play(what)`, then `screen.animated(anim, x, y, w, h, t -> ...)` | shows it once, it goes by itself; several can be on their way at once (64) |
| `screen.animatedList(anim, list, x, y, w, rowHeight, t -> ...)` | rows that come and go one by one and glide to their new place, each drawn at 0, 0. Told apart by `equals`. Returns how high the list is now, for a panel around it |
| `scene.animated(anim, what, t -> place, t -> ...)` | in the world; `grow` is around that place, `slide(x, y, z)` in blocks with y up |
| `scene.animated(anim, true or false, x, y, z, () -> ...)` | the same without data |
| `scene.animated(anim, place -> ...)` | in the world, all places that were played; for other things `(Hit hit) -> hit.place(), hit -> ...` |
| `show(boolean)`, `value()`, `mix(a, b)`, `isVisible()`, `finish()` | to move something else with it, such as a value of a shader |
| `new Smooth(speed).to(value)` | a number that glides to where it should be |
| `new Smooth(speed, start)`, `aim(value)` + `next()`, `jump(value)` | begins there; sets the goal in one place and moves in another; there at once |
| `Smooth.real(speed, start)` | the same for what follows the game: not changed by the animation speed |
| `Animation.smooth(speed)` | comes and goes quick at first and then slower, as the HUD does |
| `.after(seconds)` | waits before it sets off, for parts that follow one another; after `out` for the way out |
| `.forward()` | begins the way out like the way in instead of backwards, and always takes the whole time |
| `value(later)` | the value for a part that follows that many seconds later, such as the rows of a list |
| `at(age)` | the look of a `play`ed one at that age, for what keeps its own time, such as particles |
| `new Smooth(speed).back(other)` | another speed where the number gets smaller |
| `screen.faded(opacity, () -> …)` | see-through as one, where the opacity is known already |

- Call `animated` in every picture, also while nothing is shown, or it cannot go.
- It turns around where it is, keeps its own time and follows the animation speed of the style. One can be within another.
- Everything becomes see-through as one, also light, shaders, `custom` and what the game draws; do not multiply the alpha yourself. `Fade` keeps what was there before and puts it back over the drawing, as much as is missing. It is made to work with shader packs too, which is not tested yet.
- In the world glow, lamps and reflections go along. `unfold` does nothing there. For `figures` only use `fade`, or they leave their players; `above` and `below` move along with the rest.
- While it fades, a group in the world costs about 0.02 ms (RTX 3060); whole, nothing.
- What changes on `t` itself while it goes, such as the health of an entity, still changes: give it a copy if it must not.
- `within` and `inGameUnits` work inside of `moved`, `scaled` and `animated`.

In the world, `HitExample`; a list, `ListExample`:

```java
private final Animation hit = Animation.of(0.2F).fade().grow(0.3F).ease(Easing.OUT_BACK).out(0.4F).fade().slide(0, 0.6F);

hit.play(place);                                          // when it happens
scene.animated(hit, at -> scene.ring(at.x, at.y, at.z, 0.8).outline(3).glow(10));   // in draw3D
```

### Particles, ages and moving things about

| | |
|---|---|
| `Life.of(seconds)`, `Life.after(delay, seconds)` | how old something is: `age()` and `left()` from 0 to 1, `isOver()` |
| `extends Particle` | a place, a motion, a size and a life; override `fly` for a way of its own |
| `Particle.move(all, seconds, drag)` | moves them, the same at any frame rate, and takes out the old ones |
| `Space.move`, `turn`, `turnAround`, `size` | for models that the game draws; within `Space.within(() -> …)` it is put back afterwards |
| `new StageView(turn, down, far, height).draw(x, y, w, h, scene)` | a little world within a menu |

## The whole picture: `Post`

`post(Post post)` changes the finished picture with shaders from `assets/renderengine/shaders`:

```java
@Override
public void post(Post post) {
    post.pass("grey.fsh").set("uStrength", 0.5F).draw();
}
```

- The shader gets the picture as `uPicture` and its place from 0 to 1 as `vUv` (GLSL 120). `depth("uDepth")` also gives it the depth.
- Passes follow each other, also across effects. An effect that asks for no pass costs next to nothing.
- `postStage()`: `AFTER_EFFECTS` (default) has effects in the picture, `BEFORE_EFFECTS` only the world, so ESP stays sharp, `AFTER_HAND` everything but the HUD and menus. With a shader pack the first two run on its finished picture, which has the hand and effects.
- `post.mix(kept, share)` mixes the picture into one that the effect keeps (`Picture.exact()`), for trails. Delete it in `clear()`.

## Raytracing of your own: `Rays`

`rays(Rays rays)` asks for a shader that follows rays through the blocks around the viewer. The whole example is `LampExample` in `examples` with `example/ray_lamp.fsh`, a lamp that casts shadows:

```java
@Override
public void rays(Rays rays) {
    rays.custom("example/ray_lamp.fsh").at("uLamp", x, y, z).color("uLampColor", 0xFFFFA040).set("uLampReach", 14.0F);
}
```

The file is in `assets/renderengine/shaders` (GLSL 450, without `#version` and `main`). It has its uniforms and one function, called for each pixel:

```glsl
vec4 ray(vec3 hit, vec3 n, vec3 way, float dist)
```

- `hit` is the place that is seen there, `n` the side it is on, `way` from the eye to it, `dist` how far. For the sky `n` is 0 and `dist` 10000. The eye is `uEye + uInBlock`. Places given with `at` can be compared with `hit`; `hit + vec3(uBase)` is the place in the world.
- It returns light, and in alpha how much of the picture that covers: `vec4(light, 0.0)` only makes it brighter, `vec4(color * 0.5, 0.5)` is half see-through.
- Light is linear: `here` is what the game has drawn at the pixel, already converted, and so are colors given with `color`.
- To use:

| | |
|---|---|
| `trace(from, way, longest, BLOCKS, t, side, block)` | whether a ray hits something, how far away and on which side; also `GLASSES` and `WATERS`, joined with a bar. Start a little away from a side: `hit + n * 0.02` |
| `seenFrom(from, way, dist)` | the color that a ray sees: blocks with their textures, light and shadow, players and mobs as boxes, sky |
| `skyAt(way)`, `lightAt(place)` | the sky there; light of the sky and of lamps, 0 to 1 |
| `uSunDir`, `uPower`, `uTime` | to the sun or moon, how strong it is, seconds |
| `mirrorAt(way, n, 4.0)`, `clearAt(dist)` | more from the side, as on glass; what fog leaves |
| `hash(vec2)`, `noise(vec2)` | chance that stays the same |

- Names that are taken (`uPower`, `uTime`, ...) do not compile in your own uniforms, so begin them with the name of the effect.
- It runs where the user's raytracing does, also on the second graphics card, and shows nothing while that is off, without OpenGL 4.5 or with a shader pack. On a second card it is some pictures old and moved to where things are now.
- An error in the shader is in the log with the line in your file, and only that one is left out. After a change switch Visuals off and on. `Costs` has the time of each under its file name.
- It knows blocks, not the models of mobs, and runs for every pixel: return early, and keep rays short.

## Raytracing: the engine's own

The new graphics (`raytracing`) are a renderer of their own, partly on another graphics card. The engine only talks to them through `VisualsBridge`: `beforeEffects(frame, rays)` and `afterEffects(frame, lamps)`. Who writes an effect never needs it: they ask for `scene.lamp` or `rays.custom`. Keep OpenGL out of the bridge.

An **option** is a line in a `VisualPart`, such as `WaterPart`: its name in the file, its standard, its row in the menu. The menu, `visuals.json` and Reset follow from that.

```java
final class WaterPart extends VisualPart {
    final BooleanSetting on = toggle("Reflective water", true, "Water", "Lakes and rivers with small waves");
    final NumberSetting strength = percent("Water strength", 100, 200, "Water strength", "How much of what is around them they show");

    WaterPart() {
        super("Raytracing", Needs.RAYS);                                  // section of the menu
        when(this.on::get, "Water reflections are off", this.strength);   // grey until then
    }

    @Override
    public void reflect(Reflections to) {                                  // for reflect.fsh
        to.strength("uWater", to.hasGlass && this.on.get() ? share(this.strength) : 0.0F);
    }
}
```

A new part also goes into the list in `Visuals`. A **step** of the raytracing with pictures of its own is a `TracePass` and goes into the list in `Tracer`; one that others need on the first card also needs a number there. `RayWorld` says what is to be drawn, `VisualRenderer` puts it on the screen.

## Between the game's own drawing

`screen.gameRect`, `gameText` and `gameIcon` draw in the game's units, inside `screen.overGame` where they replace a part of its HUD. An effect in `Layer.FINISHED` is called when nothing is drawn any more. There are no events for drawing.

## Things the game lights

Capes, skins in 3D and bent limbs are drawn within the game's own models. `ModelMesh.draw(mesh -> mesh.corner(x, y, z, u, v)….side(nx, ny, nz))` draws such sides, `ModelMesh.keep` leaves them on the graphics card, `ModelMesh.shine` puts light with a shader on top, and `Space` says where. `Pixels.write` changes a part of a texture, `Pixels.soften` smooths one for the distance.

## Shader packs and blocks

- `PackBridge` is the only class that asks OptiFine about shader packs. Halo and figures compare depth with a pack too, as long as it draws the world in the window's size.
- A pack can use `uniform vec3 engineColor` (the accent), `uniform vec3 engineTarget` (the `Host`'s target from the camera, 0 without one) and `uniform float engineHealth` (0 to 1), if the game sends them, see [Installation](INSTALL.md#one-for-each-feature).
- `BlockStyle` feeds `world/terrain.vsh/.fsh`: up to 16 lamps of `scene.lamp` on blocks, and wind. What sways is marked in the alpha of its corners (252, 250, 248) when a section is built. Off by default, and not with a pack or raytracing.
- `OwnSky` draws a sky of your own, not with a pack.

## The style

`fill()` and `outline(width)` without a color, and lights without one, have the color of the client and change with it. `RenderStyle` also has the brightness of glow, the width of blur and the speed of animations; they are settings for your menu. For time use `move(seconds)`, `RenderStyle.nanos()` or, for what moves all the time, `RenderStyle.seconds()`, never `System.nanoTime()`, except for what the server decides or what follows a player (`Follow`, `Smooth.real`).

## Rules

- What is collected in `Batch2D` is drawn with the matrix of the moment it is flushed: flush before changing the matrix and before putting it back, or use `scaled`.
- No OpenGL outside `custom`, and there only what shapes cannot do: models, items, thousands of particles.
- An error in an effect is in the log once; the others go on. One with several parts uses `scene.part` and `screen.part`.
- Ghost Mode hides effects. One that the player needs to see returns true from `showsInGhostMode()`; one that only draws is `RenderEffect.needed(this::draw)`.
- What an effect costs is in `Costs`: call `Costs.watch()` while it is shown and read `Costs.getShown()`, or `Costs.report(seconds, reader)`. The steps of the raytracing are there too, those of a second graphics card apart, as they do not hold up the game.
