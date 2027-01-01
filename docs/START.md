# First effect

**English** | [Português](START.pt-BR.md) · [All pages](README.md)

Everything that is shown is a `RenderEffect`. An effect says **what** it draws. `RenderEngine` does the rest: OpenGL, order, errors, reflections in water, Ghost Mode, another world, the menu preview and measuring.

![A ring where the player lands](images/start.gif)

On this page you first draw something in one line, and then make the ring of this GIF. The library has to be in your client already, see [Installation](INSTALL.md).

## 1. The shortest one

Something that is only drawn needs no class. Put this where your client starts, after `RenderEngine.start(..)`:

```java
RenderEngine.add(RenderEffect.screen(screen -> screen.text("Hello", 10, 10)));           // on the screen
RenderEngine.add(RenderEffect.world(scene -> scene.ring(x, y, z, 1).outline(2)));        // in the world
RenderEngine.add(RenderEffect.traced(rays -> rays.custom("my_rays.fsh").set("uSize", 2)));   // with raytracing
```

If you see "Hello" at the top left, all is set up.

## 2. One with a class

What notices something and moves needs a class. This one draws a ring where the player lands:

```java
public final class LandingExample extends RenderEffect {
    private boolean wasOnGround = true;
    private double x, y, z;
    private float age = 1;                    // 0 as it begins, 1 when it is over

    @Override
    public void tick() {
        boolean onGround = mc.thePlayer.onGround;
        if (onGround && !this.wasOnGround) {  // in the air before, on the ground now
            this.x = mc.thePlayer.posX;
            this.y = mc.thePlayer.posY;
            this.z = mc.thePlayer.posZ;
            this.age = 0;
        }
        this.wasOnGround = onGround;
    }

    @Override
    public void move(float seconds) {
        this.age = Math.min(1, this.age + seconds / 0.7F);   // over after 0.7 seconds
    }

    @Override
    public void draw3D(Scene scene) {
        if (this.age < 1) {
            scene.ring(this.x, this.y + 0.03, this.z, 2 * this.age)
                    .outline(3).glow(12).opacity(1 - this.age);
        }
    }

    @Override
    public void clear() {
        this.age = 1;
        this.wasOnGround = true;
    }
}
```

Turn it on with:

```java
RenderEngine.add(new LandingExample());
```

The file to copy is [`LandingExample.java`](../examples/LandingExample.java).

## 3. What happened there

An effect has a few methods that the engine calls. Override only those that you need:

| Method | When | In the example |
|---|---|---|
| `tick()` | every game tick, 20 times a second | notices that the player landed, and where |
| `move(seconds)` | once a picture, with the time since the last one | makes the ring older |
| `draw3D(scene)` | to draw in the [world](SCENE.md) | draws the ring as large as its age says |
| `draw2D(screen)` | to draw on the [screen](SCREEN.md) | not needed |
| `clear()` | turned on or off, or another world | forgets the ring |

So each has its own work: **notice** in `tick`, **move** in `move`, **draw** in `draw3D` and `draw2D`.

Do not count time in `draw3D`: with reflections it is called several times a picture, and your animation would run too fast. `move` is called once, and as it gets the seconds, it is as fast with 30 FPS as with 300.

## 4. Turning it on and off

```java
private final RenderEffect landing = new LandingExample();

RenderEngine.add(this.landing);       // in onEnable of your module
RenderEngine.remove(this.landing);    // in onDisable
```

Keep it in a field, as `remove` needs the same one that you added. `clear()` is called both times.

## 5. Make it nicer

The ring could do without `move` and `age`, with an [animation](ANIMATIONS.md) that comes and goes by itself:

```java
private final Animations ring = Animations.of(0.5F).fade().grow(0);

this.ring.play(new Vec3(x, y, z));    // in tick, when the player lands

scene.animated(this.ring, at -> scene.ring(at.x, at.y + 0.03, at.z, 2).outline(3).glow(12));   // in draw3D
```

Here several rings can be there at once, too. The same way you give things a look with [effects](EFFECTS.md).

## When nothing is shown

| Look at | Why |
|---|---|
| the log of the game | an error in an effect is there once; the other effects go on |
| `RenderEngine.add(..)` | was it called, after `RenderEngine.start(..)`? |
| [the hooks](INSTALL.md#3-hooks) | nothing in the world: the one of `drawWorld` is missing; nothing on the screen: that of the HUD |
| the color | it is `0xAARRGGBB`; `0x00FF0000` and `0xFF0000` are red, but fully see-through |
| the place | places are those of the world, such as `posX`; within a block nothing is seen without `.throughWalls()` |
| Ghost Mode | it hides effects, see below |

## Rules

- No OpenGL outside `custom`, and there only what shapes cannot do.
- What is collected in `Batch2D` is drawn with the matrix of the moment it is flushed: flush before changing the matrix and before putting it back, or use `scaled`.
- An effect with several parts that have nothing to do with each other uses `scene.part` and `screen.part`, so an error takes away only one of them.
- Ghost Mode hides effects. One that the player needs to see returns true from `showsInGhostMode()`; one that only draws is `RenderEffect.needed(this::draw)`.
- What an effect costs is in `Costs`: call `Costs.watch()` while it is shown and read `Costs.getShown()`, or `Costs.report(seconds, reader)`. The steps of the raytracing are there too, those of a second graphics card apart, as they do not hold up the game.

---

[In the world](SCENE.md) →
