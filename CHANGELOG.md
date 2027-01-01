# Changelog

**English** | [Português](CHANGELOG.pt-BR.md)

This is the branch `java-8-lwjgl2`. It has the same as `main`, without the second graphics card.

## Not released yet

### New

- **`screen.group(..)` and `scene.group(..)`:** several things that move and look like one, with `.animation(..)`, `.effect(..)` and `.opacity(..)`. Light and outline go around all of it, also around an `animatedList`. See [Effects](docs/EFFECTS.md)
- **Pictures, GIFs and videos:** `Media.of(..)` from a file, a link or the game, with `screen.picture(..)`, `scene.picture(..)` and `panel.picture(..)`. Videos and WebP need ffmpeg and have no sound. See [Media](docs/MEDIA.md)
- **`.animation(..)`, `.effect(..)` and `.opacity(..)`** on `figures`, `ribbon`, `band`, `board` and `player` too. See [In the world](docs/SCENE.md)
- **Rings on the screen:** `screen.ring(..)` for progress, `arc(..)` and `circle(..)`, and `panel.ring(..)`. See [On the screen](docs/SCREEN.md)
- **`Notifications`:** short messages that come and go by themselves, with a `corner`, a `size` and a `look` of your own if you like. See [On the screen](docs/SCREEN.md#notifications)
- **`Corner`:** `screen.panel(Corner.TOP_RIGHT, 8, 8, ..)`, also for `screen.group(..)`, notifications and, as `.corner(..)`, texts and pictures in the world. See [On the screen](docs/SCREEN.md#in-a-corner-corner)
- **Examples:** `GroupExample`, `MediaExample`, `RingExample`, `NotificationsExample`, `NotificationLookExample`, `CornerExample`

### Changed: what to do in your code

- `screen.faded(opacity, drawing)` is gone: use `screen.group(x, y, w, h, drawing).opacity(opacity)`

### Fixed

- A panel that is the last thing within `screen.animated` fades with the rest
- A `board` right after a line or box is no longer white

## 1.0.1 (2027-01-01)

### New

- **Effects:** `Effects` says what something looks like: `blur`, `glow`, `shadow`, `outline`, `gradient`, `tint` and `opacity`, or a shader of your own. The same one is for panels, shapes, lights, texts and models, with `.effect(..)`. See [Effects](docs/EFFECTS.md)
- **Animations of your own:** extend `Animations` and override `apply`. New ready ones: `spin`, `pulse`, `shake`, `then` and `Easing.SPRING`. With `.animation(..)` on panels, shapes, lights, texts and models. See [Animations](docs/ANIMATIONS.md)
- **Panels** as large as what is in them, with `row`, `column`, `text`, `bar`, `item` and `entity`. See [Panels](docs/PANELS.md)
- **`movable("name")`:** the player drags a panel while the chat is open, and it stays there after a restart and in any window. `Host.movesPanels()` says when
- **`.opacity(..)`** on panels, shapes, lights, texts and models, all of it as one
- **Raytracing:** volumetric fog, footprints, light in the hand, automatic resolution, smooth edges of outlines, shaded corners, light through leaves, depth of water, splashes and waves
- **Examples:** `PanelsExample`, `EffectsExample`, `SwordSpin` and `Hologram`

### Better

- Raytracing takes about half the time at High and Ultra: at High 22.2 ms a picture instead of 50.0 (Radeon 680M, 1600x900)
- Puddles pour into holes and run down walls, and rain leaves rings
- Shadows follow the bodies of players and mobs
- Stained glass colors the light, and blocks of glass that touch look like one piece in reflections and shadows
- Blocks give their color to what is around them; metal and polished stone have a dull sheen
- The documentation has a page for each subject

### Changed: what to do in your code

- `Animation` is now **`Animations`**. Replace the name; everything else about it is the same
- `screen.panel(x, y, w, h)` gives back the panel instead of nothing. Calls do not have to change

### Fixed

- What fades or moves in no longer stays hidden when the game runs at less than 4 pictures a second
- Letters that the font lacks are shown without their accent instead of as `?`

## 1.0.0 (2026-12-31)

The first version: drawing in the world and on the screen, raytracing, animations, shaders of your own, and a guide for installing it.
