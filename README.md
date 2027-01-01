# RenderEngine

**English** | [Português](README.pt-BR.md)

A render engine with raytracing for Minecraft 1.8.9 clients. You say what to draw; it takes care of OpenGL, order, animation, errors and reflections.

![Turning on the raytracing](docs/images/raytracing.gif)

## Features

- **World:** boxes, rings, lines, lights, text, items, blocks, models, chams and outlines, with glow and through walls
- **Screen:** panels that fit their content and can be dragged, blur, sharp text at any size, bars, gradients, items and 3D players
- **Raytracing:** shadows, lamps, reflections in water, glass and puddles, clouds, rain and lava
- **Animations:** fade, slide, grow, spin, lists that come and go, and your own
- **Effects:** blur, glow, shadow, outline, opacity and your own shaders, the same on panels, shapes and models
- **Your own shaders:** in the world, on the screen, over the whole picture, or with rays

## Example

```java
RenderEngine.add(RenderEffect.world(scene ->
        scene.ring(x, y, z, 1.0D).outline(3.0F).glow(12.0F)));

RenderEngine.add(RenderEffect.screen(screen -> {
    screen.panel(8, 8, 110, 20);
    screen.text("Hello!", 14, 13);
}));
```

## Code examples

Ready to copy into your client. All of them are in [Examples](docs/EXAMPLES.md).

### Panels that the player can move

![Panels](docs/images/movable.gif)

[`PanelsExample.java`](examples/PanelsExample.java)

### Effects

![Effects](docs/images/effects.gif)

[`EffectsExample.java`](examples/EffectsExample.java)

### ESP

![ESP](docs/images/esp.gif)

[`EspExample.java`](examples/EspExample.java)

### Chams

![Chams](docs/images/chams.gif)

[`ChamsExample.java`](examples/ChamsExample.java)

### Target HUD

![Target HUD](docs/images/target-hud.gif)

[`TargetHudExample.java`](examples/TargetHudExample.java)

### Animations

![Animations](docs/images/animations.gif)

[`AnimationsExample.java`](examples/AnimationsExample.java)

> This is the `java-8-lwjgl2` branch, for the classic MCP. `main` is for Java 25 with LWJGL 3, and only that one can do the raytracing on a second graphics card.

## Requirements

- Java 8 or newer
- A Minecraft 1.8.9 source base (MCP) with OptiFine and the LWJGL 2 that comes with the game
- OpenGL 4.5, for the raytracing only

It is not a Forge or Fabric mod, and the game is not included.

## Installation

Copy `src/main/java/dev` and `src/main/resources/assets/renderengine` into your MCP and add the hooks to the game. The [installation guide](docs/INSTALL.md) shows each of them.

## Documentation

All pages are in the **[documentation](docs/README.md)**.

- **Begin:** [Installation](docs/INSTALL.md) · [First effect](docs/START.md) · [Examples](docs/EXAMPLES.md)
- **Draw:** [In the world](docs/SCENE.md) · [On the screen](docs/SCREEN.md) · [Panels and `movable`](docs/PANELS.md) · [Text and fonts](docs/TEXT.md) · [Settings](docs/SETTINGS.md) · [Pictures, GIFs and videos](docs/MEDIA.md)
- **Make it nice:** [Animations](docs/ANIMATIONS.md) · [Effects and `opacity`](docs/EFFECTS.md)
- **Go further:** [Shaders](docs/SHADERS.md) · [Raytracing](docs/RAYTRACING.md) · [Advanced](docs/ADVANCED.md)
- **What is new:** [Changelog](CHANGELOG.md)

## Structure

Everything is in `dev.onmikron.renderEngine`:

| Package | What it has |
|---|---|
| `effect` | `RenderEffect`, what you extend |
| `scene`, `entity` | drawing in the world, and players |
| `screen`, `text` | drawing on the screen, and text |
| `anim`, `post` | animations, and shaders over the whole picture |
| `raytracing` | `Visuals` with its options, and `Rays` for your own |
| `world`, `fog` | lamps on blocks, wind, sky and fog |
| `style`, `setting` | colors, speed and settings for your menu |
| `camera`, `gl`, `picture`, `shaderpack`, `measure` | what the others are built on |

## Not tested yet

OptiFine shader packs, systems other than Linux, and an original MCP on Java 8. What was tested is in the [installation guide](docs/INSTALL.md).

## License

The code is under the [MIT License](LICENSE). The Google Sans font is under the [SIL Open Font License](src/main/resources/assets/renderengine/fonts/OFL.txt).
