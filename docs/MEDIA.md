# Pictures, GIFs and videos

**English** | [Português](MEDIA.pt-BR.md) · [All pages](README.md)

`Media` is a picture, a GIF or a video. All of them are shown in the same way, on the screen and in the world.

```java
private final Media cat = Media.of("https://example.com/cat.gif");

screen.picture(cat, x, y, 120, 80);
scene.picture(cat, x, y, z, 2);
```

The whole code is in [`MediaExample.java`](../examples/MediaExample.java).

## 1. Where it comes from

| Call | From |
|---|---|
| `Media.of("https://...")` | a link |
| `Media.of("renderengine/intro.mp4")`, `Media.of(path)` | a file; a name is looked for from the folder of the game on |
| `Media.of(new ResourceLocation("client", "logo.png"))` | `assets/client/logo.png` in your client or a resource pack |

It is read on a thread of its own, so the game does not wait. Until it is there, nothing is drawn. The same place gives the same `Media`, so it may be asked for in each picture.

## 2. What it can read

| Kind | Needs |
|---|---|
| PNG, JPEG, BMP, GIF | nothing |
| MP4, WebM, MKV, MOV and other videos, WebP | [ffmpeg](https://ffmpeg.org) on the computer of the player |

ffmpeg is taken from `Host#ffmpeg()` if you say where it is, else from the `renderengine` folder of the game, else from the computer. Without it `error()` says so and everything else goes on.

Videos have **no sound**. They are shown at most 1920 wide and with 60 pictures a second.

## 3. Showing it

```java
screen.picture(cat, x, y, w, h).effect(glass).animation(anim).opacity(0.8F);
screen.panel(10, 10, panel -> panel.picture(cat, 96, 54).text("cat")).movable("cat");

scene.picture(cat, x, y, z, 2).effect(glass);                          // faces the viewer, 2 blocks high
scene.picture(cat, x, y, z, 2).facing(WorldPlane.fromRotation(90, 0)); // stands still, like a television
```

It is as large as fits and never distorted. `.turned(degrees)` and `.throughWalls()` are for the world, and `.corner(Corner.BOTTOM)` lets it stand on its place instead of being around it.

## 4. Running it

| Call | What it does |
|---|---|
| `loop(false)` | stops at its end; it begins again unless told otherwise |
| `pause()`, `play()`, `restart()` | as they say |
| `isReady()`, `isOver()`, `error()` | whether something is there, whether it has ended, what went wrong or null |
| `width()`, `height()` | in pixels, 0 until it is there |
| `sharp()` | hard edges when enlarged, for pixel art |

## Good to know

- It only runs while it is drawn. After 5 seconds without that, a GIF or video stops, gives back its memory and begins anew the next time; a picture after a minute.
- Shown in two places it runs the same in both, as it is the same one.
- From a link, files up to 64 MB are loaded once. Longer videos and streams are read on the way.
- A link is loaded by the computer of the player. Do not take links from other players: who owns the link sees the address of everybody who loads it.

---

← [Panels](PANELS.md) · [Animations](ANIMATIONS.md) →
