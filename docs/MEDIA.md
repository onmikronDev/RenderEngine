# Pictures, GIFs and videos

**English** | [Português](MEDIA.pt-BR.md) · [All pages](README.md)

`Media` is a picture, a GIF or a video. All of them are shown in the same way, on the screen and in the world.

![A video and a GIF](images/media.gif)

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

What happens from there on:

1. **Asked for:** `Media.of(..)` only remembers the place. Nothing is loaded yet.
2. **Drawn for the first time:** now it is loaded. `isReady()` is false, and `width()` is 0.
3. **There:** it is shown and runs. If it did not work, `error()` says why, and the log too.
4. **Not drawn for a while:** it gives its memory back, and is loaded again when it is needed.

To tell the player about it:

```java
String state = cat.error() != null ? "error: " + cat.error() : cat.isReady() ? "" : "loading...";
```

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

![In the world](images/media-world.jpg)

| In the world | |
|---|---|
| nothing more | faces the viewer, wherever they go |
| `.facing(plane)` | stands still; `fromRotation(yaw, pitch)` says to where it faces |
| `.turned(degrees)` | turned like a picture on a wall that hangs askew |
| `.effect(..)`, `.animation(..)`, `.opacity(..)` | as for everything, see [Effects](EFFECTS.md) and [Animations](ANIMATIONS.md) |
| `.throughWalls()` | also seen behind blocks |

On the screen and in a panel you say how much room there is; in the world only how high it is. It is as large as fits and never distorted.

## 4. Running it

| Call | What it does |
|---|---|
| `loop(false)` | stops at its end; it begins again unless told otherwise |
| `pause()`, `play()`, `restart()` | as they say |
| `isReady()`, `isOver()`, `error()` | whether something is there, whether it has ended, what went wrong or null |
| `width()`, `height()` | in pixels, 0 until it is there |
| `sharp()` | hard edges when enlarged, for pixel art |

Small pictures get soft when enlarged. `sharp()` keeps the edges of pixel art:

![Without and with sharp](images/sharp.jpg)

## 5. Two whole examples

A logo of your client in the corner, which the player can move:

```java
private final Media logo = Media.of(new ResourceLocation("client", "logo.png"));

@Override
public void draw2D(Screen screen) {
    screen.panel(Corner.TOP_LEFT, 8, 8, panel -> panel.picture(this.logo, 64, 32)).movable("logo");
}
```

A video that is shown once over all of the screen:

```java
private final Media intro = Media.of("renderengine/intro.mp4").loop(false);
private boolean over;

@Override
public void draw2D(Screen screen) {
    if (!this.over) {
        screen.rect(0, 0, screen.width(), screen.height(), 0xFF000000);
        screen.picture(this.intro, 0, 0, screen.width(), screen.height());
        this.over = this.intro.isOver() || this.intro.error() != null;
    }
}
```

The field `over` is needed, as the video forgets that it has ended once it is not drawn any more.

## When nothing is shown

| `error()` says or you see | What to do |
|---|---|
| something about ffmpeg | install it, or put it into the `renderengine` folder; only videos and WebP need it |
| the file is not there | names begin in the folder of the game, which is `run` in most MCPs |
| null, but nothing is there | it is still loading, or it is drawn with a size of 0 |

## Good to know

- It only runs while it is drawn. After 5 seconds without that, a GIF or video stops, gives back its memory and begins anew the next time; a picture after a minute.
- Shown in two places it runs the same in both, as it is the same one.
- From a link, files up to 64 MB are loaded once. Longer videos and streams are read on the way.
- A link is loaded by the computer of the player. Do not take links from other players: who owns the link sees the address of everybody who loads it.

---

← [Settings](SETTINGS.md) · [Animations](ANIMATIONS.md) →
