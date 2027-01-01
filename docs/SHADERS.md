# Shaders of your own

**English** | [Português](SHADERS.pt-BR.md) · [All pages](README.md)

Four places take a shader of yours. The files are in `assets/renderengine/shaders`, and one that does not compile is in the log and not drawn.

| Where | How |
|---|---|
| a square in the world or on the screen | `scene.shader`, `screen.shader`, below |
| something that was drawn | `surface.shader`, see [Effects](EFFECTS.md#4-with-a-shader) |
| the whole picture | `post`, below |
| with rays through the blocks | `rays.custom`, see [Raytracing](RAYTRACING.md) |

![Portal](images/portal.gif)

## In the world and on the screen

`scene.shader("example/portal.fsh", ...)` in the world and `screen.shader("example/portal.fsh", x, y, w, h, shape -> shape.set(..))` on the screen. The file is in `assets/renderengine/shaders` (GLSL 120) and gets, if it names them, `varying vec2 vUv` (0 to 1), `uColor` and `uSecond` (vec4), `uTime` (seconds) and `uAspect`. One that does not compile is in the log and not drawn. The whole example is `PortalExample` in `examples` with `example/portal.fsh`:

```java
scene.shader("example/portal.fsh", x, y + 0.02D, z, 1.5D).flat().set("uPower", 1.0F);
```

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

---

← [Effects](EFFECTS.md) · [Raytracing](RAYTRACING.md) →
