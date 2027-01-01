# Raytracing

**English** | [Português](RAYTRACING.pt-BR.md) · [All pages](README.md)

![Raytracing](images/raytracing.gif)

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

## The engine's own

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

---

← [Shaders of your own](SHADERS.md) · [Advanced](ADVANCED.md) →
