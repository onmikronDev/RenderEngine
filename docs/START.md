# First effect

**English** | [Português](START.pt-BR.md) · [All pages](README.md)

Everything that is shown is a `RenderEffect` (`dev.onmikron.renderEngine`). An effect says **what** it draws. `RenderEngine` does the rest: OpenGL, order, errors, reflections in water, Ghost Mode, another world, the menu preview and measuring.

## A new effect

```java
final class LandingRing extends RenderEffect {
    private double x, y, z;
    private float age = 1.0F;

    @Override
    public void tick() {                      // every game tick: notice what happens
        if (mc.thePlayer.onGround && mc.thePlayer.fallDistance > 1.0F) {
            this.x = mc.thePlayer.posX;
            this.y = mc.thePlayer.posY;
            this.z = mc.thePlayer.posZ;
            this.age = 0.0F;
        }
    }

    @Override
    public void move(float seconds) {         // once a picture: move
        this.age = Math.min(1.0F, this.age + seconds);
    }

    @Override
    public void draw3D(Scene scene) {         // draw, maybe several times a picture
        if (this.age < 1.0F) {
            scene.ring(this.x, this.y + 0.03D, this.z, 2.0D * this.age).outline(3.0F).glow(12.0F);
        }
    }

    @Override
    public void clear() {                     // turned on or off, or another world
        this.age = 1.0F;
    }
}
```

`RenderEngine.add(new LandingRing());` turns it on, `RenderEngine.remove(...)` off.

One that only draws needs no class:

```java
RenderEngine.add(RenderEffect.world(scene -> scene.ring(x, y, z, 1.0D).outline(2.0F)));
RenderEngine.add(RenderEffect.screen(screen -> screen.text("Combo 5", 16, 15)));
RenderEngine.add(RenderEffect.traced(rays -> rays.custom("my_rays.fsh").set("uSize", 2.0F)));
```

| Method | When |
|---|---|
| `tick()` | every game tick, to notice what happens |
| `move(seconds)` | once a picture, to move things |
| `draw3D(scene)` | to draw in the [world](SCENE.md) |
| `draw2D(screen)` | to draw on the [screen](SCREEN.md) |
| `clear()` | turned on or off, or another world: forget everything |

## Rules

- What is collected in `Batch2D` is drawn with the matrix of the moment it is flushed: flush before changing the matrix and before putting it back, or use `scaled`.
- No OpenGL outside `custom`, and there only what shapes cannot do: models, items, thousands of particles.
- An error in an effect is in the log once; the others go on. One with several parts uses `scene.part` and `screen.part`.
- Ghost Mode hides effects. One that the player needs to see returns true from `showsInGhostMode()`; one that only draws is `RenderEffect.needed(this::draw)`.
- What an effect costs is in `Costs`: call `Costs.watch()` while it is shown and read `Costs.getShown()`, or `Costs.report(seconds, reader)`. The steps of the raytracing are there too, those of a second graphics card apart, as they do not hold up the game.

---

[In the world](SCENE.md) →
