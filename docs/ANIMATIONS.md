# Animations

**English** | [Português](ANIMATIONS.pt-BR.md) · [All pages](README.md)

`Animations` says how something moves. Keep one in a field for each thing that comes and goes by itself.

![Animations](images/animations.gif)

## 1. Something comes

```java
private final Animations card = Animations.of(0.3F).fade().slide(0, 8);   // 0.3 seconds

screen.panel(10, 100, panel -> panel.text("Combo 5")).animation(card);
scene.box(box).fill().animation(card);
scene.item(sword, x, y, z, 1).animation(card);
```

It comes when it is drawn for the first time.

## 2. And goes

Say with `show` whether it should be there, and keep drawing it until it is gone. `show(what)` gives back what to draw, on the way out the last one:

```java
EntityLivingBase shown = card.show(target);   // null: it goes
if (shown != null) {
    screen.panel(10, 100, panel -> panel.text(shown.getName())).animation(card);
}
```

![Card](images/card.gif)

The whole code is in [`CardExample.java`](../examples/CardExample.java).

## 3. One of your own

Extend `Animations` and override `apply`. The same class turns a model, a shape and a panel:

![An animation of your own](images/own-animation.gif)

```java
public final class SwordSpin extends Animations {
    public SwordSpin() {
        super(0.3F);      // the way in and out
        fade();
    }

    @Override
    protected void apply(Pose pose, Moment now) {
        pose.turnY(now.seconds() * 120);
        pose.move(0, (float) Math.sin(now.seconds() * 2.5F) * 0.1F);
    }
}
```

```java
scene.item(sword, x, y, z, 1).animation(new SwordSpin());
screen.panel(10, 100, panel -> panel.item(sword)).animation(new SwordSpin());

Animations.of(new SwordSpin()).slide(0, 8);      // yours, and more
Animations.of(card, new SwordSpin());            // several at once
```

| In `apply` | |
|---|---|
| `pose.move(x, y)`, `move(x, y, z)` | on the screen in interface units with y down, in the world in blocks with y up |
| `pose.turn(degrees)` | clockwise on the screen, like a carousel in the world |
| `pose.turnX`, `turnY`, `turnZ` | around one axis |
| `pose.size(times)`, `size(x, y, z)`, `opacity(times)` | larger or smaller, see-through |
| `pose.around(x, y, z)` | the place that it turns around, seen from its middle, such as the grip of a sword |
| `now.seconds()`, `now.value()` | the time since it came, and how far it has come, from 0 to 1 |

Keep nothing in fields: `apply` is called for each picture and each thing, and all that it needs is in `now`. An error in it turns off only the effect that uses it, and is in the log.

## All there is

**How it comes and goes**

| Call | What it does |
|---|---|
| `fade()`, `slide(x, y)`, `grow()`, `grow(from)`, `unfold()` | how it comes, together as you like; `unfold` opens from the top edge |
| `ease(Easing)` | `OUT_CUBIC` unless told otherwise; `OUT_BACK` goes a little too far and back |
| `out(seconds)` | what follows is only about the way out, which otherwise is the way in backwards. The easing runs backwards there |
| `hold(seconds)` | how long what was played stays before it goes |
| `.after(seconds)` | waits before it sets off, for parts that follow one another; after `out` for the way out |
| `.forward()` | begins the way out like the way in instead of backwards, and always takes the whole time |
| `Animations.smooth(speed)` | comes and goes quick at first and then slower, as the HUD does |
| `ease(Easing.SPRING)` | swings around the goal |

**What it does meanwhile**

| Call | What it does |
|---|---|
| `spin(degrees)` | turns all the time, that much a second |
| `pulse(amount, seconds)` | grows and shrinks all the time; `0.1F` is a tenth |
| `shake(far, seconds)` | trembles when it comes, less and less |
| `then(next)` | that one after this one has come and its `hold` is over: `Animations.of(0.3F).grow().then(Animations.of(1).spin(90))` |

**Several things, lists and places**

`.animation(..)` is for one thing. For several that move as one, for lists and for what is shown once:

| Call | What it does |
|---|---|
| `screen.animated(anim, what, x, y, w, h, t -> ...)` | shows `what`; on the way out `t` is the last one, so it is never null |
| `screen.animated(anim, true or false, x, y, w, h, () -> ...)` | the same without data |
| `screen.animatedList(anim, list, x, y, w, rowHeight, t -> ...)` | rows that come and go one by one and glide to their new place, each drawn at 0, 0. Told apart by `equals`. Returns how high the list is now, for a panel around it |
| `anim.play(what)`, then `screen.animated(anim, x, y, w, h, t -> ...)` | shows it once, it goes by itself; several can be on their way at once (64) |
| `scene.animated(anim, what, t -> place, t -> ...)` | in the world; `grow` is around that place, `slide(x, y, z)` in blocks with y up |
| `scene.animated(anim, true or false, x, y, z, () -> ...)` | the same without data |
| `scene.animated(anim, place -> ...)` | in the world, all places that were played; for other things `(Hit hit) -> hit.place(), hit -> ...` |
| `screen.group(x, y, w, h, () -> ...)`, `scene.group(x, y, z, reach, () -> ...)` | several things as one that comes by itself when it is drawn, with `.animation`, `.effect` and `.opacity`; see [Effects](EFFECTS.md#3-several-things-as-one-group) |

![List](images/list.gif)

![Hit marker](images/hit.gif)

Code: [`ListExample.java`](../examples/ListExample.java), [`HitExample.java`](../examples/HitExample.java).

**Moving something else with it**

| Call | What it does |
|---|---|
| `show(boolean)`, `value()`, `mix(a, b)`, `isVisible()`, `finish()` | to move something else with it, such as a value of a shader |
| `value(later)` | the value for a part that follows that many seconds later, such as the rows of a list |
| `at(age)` | the look of a `play`ed one at that age, for what keeps its own time, such as particles |

**Numbers that glide: `Smooth`**

| Call | What it does |
|---|---|
| `new Smooth(speed).to(value)` | a number that glides to where it should be |
| `new Smooth(speed, start)`, `aim(value)` + `next()`, `jump(value)` | begins there; sets the goal in one place and moves in another; there at once |
| `new Smooth(speed).back(other)` | another speed where the number gets smaller |
| `Smooth.real(speed, start)` | the same for what follows the game: not changed by the animation speed |

## Good to know

- Call `animated` in every picture, also while nothing is shown, or it cannot go.
- It turns around where it is, keeps its own time and follows the animation speed of the style. One can be within another.
- Everything becomes see-through as one, also light, shaders, `custom` and what the game draws; do not multiply the alpha yourself. `Fade` keeps what was there before and puts it back over the drawing, as much as is missing. It is made to work with shader packs too, which is not tested yet.
- In the world glow, lamps and reflections go along. `unfold` does nothing there. For `figures` only use `fade`, or they leave their players; `above` and `below` move along with the rest.
- While it fades, a group in the world costs about 0.02 ms (RTX 3060); whole, nothing.
- What changes on `t` itself while it goes, such as the health of an entity, still changes: give it a copy if it must not.
- `within` and `inGameUnits` work inside of `moved`, `scaled` and `animated`.

---

← [Media](MEDIA.md) · [Effects](EFFECTS.md) →
