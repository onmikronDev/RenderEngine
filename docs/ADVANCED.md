# Advanced

**English** | [Português](ADVANCED.pt-BR.md) · [All pages](README.md)

## The style

`fill()` and `outline(width)` without a color, and lights without one, have the color of the client and change with it. `RenderStyle` also has the brightness of glow, the width of blur and the speed of animations; they are settings for your menu. For time use `move(seconds)`, `RenderStyle.nanos()` or, for what moves all the time, `RenderStyle.seconds()`, never `System.nanoTime()`, except for what the server decides or what follows a player (`Follow`, `Smooth.real`).

## Before drawing: `prepare`

`prepare(Frame frame)` is called once a picture, when the camera is known and before the raytracing and all drawing. It is for finding out what others need, such as where players are on the screen, or for getting textures ready, and draws nothing. The order is that in which effects were turned on. `RenderEngine.start` adds the one that reads the camera, so it comes before all of yours.

## Things the game lights

Capes, skins in 3D and bent limbs are drawn within the game's own models. `ModelMesh.draw(mesh -> mesh.corner(x, y, z, u, v)….side(nx, ny, nz))` draws such sides, `ModelMesh.keep` leaves them on the graphics card, `ModelMesh.shine` puts light with a shader on top, and `Space` says where. `Pixels.write` changes a part of a texture, `Pixels.soften` smooths one for the distance.

## Shader packs and blocks

- `PackBridge` is the only class that asks OptiFine about shader packs. Halo and figures compare depth with a pack too, as long as it draws the world in the window's size.
- A pack can use `uniform vec3 engineColor` (the accent), `uniform vec3 engineTarget` (the `Host`'s target from the camera, 0 without one) and `uniform float engineHealth` (0 to 1), if the game sends them, see [Installation](INSTALL.md#one-for-each-feature).
- `BlockStyle` feeds `world/terrain.vsh/.fsh`: up to 16 lamps of `scene.lamp` on blocks, and wind. What sways is marked in the alpha of its corners (252, 250, 248) when a section is built. Off by default, and not with a pack or raytracing.
- `OwnSky` draws a sky of your own, not with a pack.

---

← [Raytracing](RAYTRACING.md) · [Examples](EXAMPLES.md) →
