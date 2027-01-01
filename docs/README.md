# Documentation

**English** | [Português](README.pt-BR.md)

Start with the first two. The rest is there for when you need it.

| Page | What is in it |
|---|---|
| [Installation](INSTALL.md) | Putting the library into your client |
| [First effect](START.md) | A `RenderEffect` from nothing, and the rules |
| [In the world](SCENE.md) | Boxes, rings, light, text, items and players in the world |
| [On the screen](SCREEN.md) | Text, bars, items and shapes on the HUD |
| [Panels](PANELS.md) | Panels that fit what is in them and that the player can move: `movable` |
| [Text and fonts](TEXT.md) | Text that fits into its room, several lines, and any font |
| [Settings](SETTINGS.md) | Colors, keys and fonts for the player to choose, with pickers for your menu |
| [Pictures, GIFs and videos](MEDIA.md) | `Media` from a file, a link or the game, on the screen and in the world |
| [Animations](ANIMATIONS.md) | Coming and going, turning, and animations of your own |
| [Effects](EFFECTS.md) | Blur, glow, shadow, outline, gradient, tint, `opacity`, and effects of your own |
| [Shaders of your own](SHADERS.md) | GLSL of your own in the world, on the screen and over the whole picture |
| [Raytracing](RAYTRACING.md) | Rays of your own, and how the engine's own is built |
| [Advanced](ADVANCED.md) | Style, shader packs, and drawing in between the game's own |
| [Examples](EXAMPLES.md) | Ready classes to copy, each with a GIF |

## The shortest way through

```java
private final Animations card = Animations.of(0.3F).fade().slide(0, 8);   // how it moves
private final Effects glass = Effects.of().blur(12).glow(10);             // what it looks like

screen.panel(10, 100, panel -> panel.text(name).bar(health))              // what it is
        .movable("target").animation(card).effect(glass).opacity(0.9F);
```

`.animation(..)`, `.effect(..)` and `.opacity(..)` are the same on a panel, a shape, a light, a text and a model. `.movable(..)` is for panels.
