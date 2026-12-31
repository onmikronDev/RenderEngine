# RenderEngine

**English** | [Português](README.pt-BR.md)

A render engine with raytracing for Minecraft 1.8.9 clients. You say what to draw; it takes care of OpenGL, order, animation, errors and reflections.

![Raytracing with effects in the world and on the screen](docs/images/raytracing.png)

## Features

- **World:** boxes, rings, lines, lights, text, items, blocks, models, chams and outlines, with glow and through walls
- **Screen:** panels with blur, sharp text at any size, bars, gradients, items and 3D players
- **Raytracing:** shadows, lamps, reflections in water, glass and puddles, clouds, rain and lava
- **Animations:** fade, slide, grow, and lists that come and go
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

![ESP, chams and target HUD](docs/images/examples.png)

Ready to copy into your client:

| Example | What it shows |
|---|---|
| [`EspExample`](examples/EspExample.java) | boxes through walls, and a frame with name, health and distance |
| [`ChamsExample`](examples/ChamsExample.java) | players in plain colors, another one behind walls |
| [`TargetHudExample`](examples/TargetHudExample.java) | a panel about whom you fight, with model, armor and health |
| [`CardExample`](examples/CardExample.java) | a small card that comes and goes |
| [`ListExample`](examples/ListExample.java) | a list whose rows glide |
| [`HitExample`](examples/HitExample.java) | a ring where something was hit |
| [`PortalExample`](examples/PortalExample.java) | a shader of your own in the world |
| [`LampExample`](examples/LampExample.java) | rays of your own: a lamp that casts shadows |

```java
RenderEngine.add(new EspExample());
RenderEngine.add(new ChamsExample());
RenderEngine.add(new TargetHudExample());
```

> This is the `java-8-lwjgl2` branch, for the classic MCP. `main` is for Java 25 with LWJGL 3, and only that one can do the raytracing on a second graphics card.

## Requirements

- Java 8 or newer
- A Minecraft 1.8.9 source base (MCP) with OptiFine and the LWJGL 2 that comes with the game
- OpenGL 4.5, for the raytracing only

It is not a Forge or Fabric mod, and the game is not included.

## Installation

Copy `src/main/java/dev` and `src/main/resources/assets/renderengine` into your MCP and add the hooks to the game. The [installation guide](docs/INSTALL.md) shows each of them.

## Documentation

- [Installation](docs/INSTALL.md)
- [How to make effects](docs/RENDER.md)
- [Code examples](#code-examples)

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
