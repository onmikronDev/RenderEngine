# Code examples

**English** | [Português](EXAMPLES.pt-BR.md) · [All pages](README.md)

Copy a file from [`examples`](../examples) into your client and turn it on with the line below it. The code in the GIFs is shortened; the whole of it is behind the link.

[First effect](#first-effect) · [All shapes](#all-shapes) · [All of the screen](#all-of-the-screen) · [ESP](#esp) · [Chams](#chams) · [Target HUD](#target-hud) · [Animations](#animations) · [Animations of your own](#animations-of-your-own) · [Card](#card) · [Panels that can be moved](#panels-that-can-be-moved) · [Effects](#effects) · [List](#list) · [Hit marker](#hit-marker) · [Shader of your own](#shader-of-your-own) · [Raytracing of your own](#raytracing-of-your-own)

## First effect

A ring where the player lands, step by step in [First effect](START.md). [`LandingExample.java`](../examples/LandingExample.java)

![A ring where the player lands](images/start.gif)

```java
RenderEngine.add(new LandingExample());
```

## All shapes

What there is for the world, with its name. [`ShapesExample.java`](../examples/ShapesExample.java)

![All shapes](images/shapes.jpg)

```java
RenderEngine.add(new ShapesExample(x, y, z));
```

## All of the screen

What there is for the screen, with its name. [`ScreenExample.java`](../examples/ScreenExample.java)

![What the screen can draw](images/screen.jpg)

```java
RenderEngine.add(new ScreenExample());
```

## ESP

Boxes through walls, and a frame on the screen with name, health and distance. [`EspExample.java`](../examples/EspExample.java)

![ESP](images/esp.gif)

```java
RenderEngine.add(new EspExample());
```

## Chams

Players in plain colors: green where they can be seen, red behind walls. [`ChamsExample.java`](../examples/ChamsExample.java)

![Chams](images/chams.gif)

```java
RenderEngine.add(new ChamsExample());
```

## Target HUD

A panel about whom you fight, with model, armor and health. After a hit, the lost health fades slowly. [`TargetHudExample.java`](../examples/TargetHudExample.java)

![Target HUD](images/target-hud.gif)

```java
RenderEngine.add(new TargetHudExample());
```

## Animations

The ways to come and go, side by side. [`AnimationsExample.java`](../examples/AnimationsExample.java)

![Animations](images/animations.gif)

```java
RenderEngine.add(new AnimationsExample());
```

## Animations of your own

One class that turns and floats, on a model, a shape and a panel. Each line that is written moves all three. [`SwordSpin.java`](../examples/SwordSpin.java), [`OwnAnimationExample.java`](../examples/OwnAnimationExample.java)

![Animations of your own](images/own-animation.gif)

```java
RenderEngine.add(new OwnAnimationExample(x, y, z));
```

How it works is in [Animations](ANIMATIONS.md#3-one-of-your-own).

## Card

A small card about whom you look at, which comes and goes. [`CardExample.java`](../examples/CardExample.java)

![Card](images/card.gif)

```java
RenderEngine.add(new CardExample());
```

## Panels that can be moved

Four panels with effects and `opacity`. Open the chat and drag them; the right button puts one back. [`PanelsExample.java`](../examples/PanelsExample.java)

![Panels that can be moved](images/movable.gif)

```java
RenderEngine.add(new PanelsExample());
```

## Pictures, GIFs and videos

One on a panel that can be moved and as a screen in the world. [`MediaExample.java`](../examples/MediaExample.java)

![Pictures, GIFs and videos](images/media.gif)

```java
RenderEngine.add(new MediaExample(Media.of("https://example.com/cat.gif"), x, y, z));
```

## Rings

Health, food and experience as rings, and one that runs around the crosshair. [`RingExample.java`](../examples/RingExample.java)

```java
RenderEngine.add(new RingExample());
```

## Notifications

Says when another item is in the hand or the player is hurt. [`NotificationsExample.java`](../examples/NotificationsExample.java)

![Notifications](images/notifications.gif)

```java
RenderEngine.add(new NotificationsExample());
```

## Notifications of your own look

Round ones at the bottom left, with a ring for the time that is left. [`NotificationLookExample.java`](../examples/NotificationLookExample.java)

![Notifications of your own look](images/notification-look.gif)

```java
RenderEngine.add(new NotificationLookExample());
```

## In a corner

A panel in each corner of the screen, at each edge and in the middle. [`CornerExample.java`](../examples/CornerExample.java)

```java
RenderEngine.add(new CornerExample());
```

## Text and fonts

Text that fits into a box that changes its size, and other fonts. [`TextExample.java`](../examples/TextExample.java)

![Text that fits](images/text.gif)

```java
RenderEngine.add(new TextExample());
```

## Colors, keys and fonts to choose

A menu with all pickers. [`PickersExample.java`](../examples/PickersExample.java)

![All pickers](images/pickers.png)

```java
RenderEngine.add(PickersExample.effect());            // once
mc.displayGuiScreen(new PickersExample());            // opens it
```

## Several things with one effect

Rows and models whose light and outline go around all of them, with `group`. [`GroupExample.java`](../examples/GroupExample.java)

```java
RenderEngine.add(new GroupExample(x, y, z));
```

## Effects

Blur, glow, gradient, tint, `opacity`, and an animation and an effect of your own, on models and shapes. [`EffectsExample.java`](../examples/EffectsExample.java), [`SwordSpin.java`](../examples/SwordSpin.java), [`Hologram.java`](../examples/Hologram.java)

![Effects](images/effects.gif)

```java
RenderEngine.add(new EffectsExample(x, y, z));
```

## List

Rows that slide in, and close up when one of them goes. Fill `names` with what it shows. [`ListExample.java`](../examples/ListExample.java)

![List](images/list.gif)

```java
RenderEngine.add(new ListExample());
```

## Hit marker

A ring where something was hit. Call `at(place)` when it happens. [`HitExample.java`](../examples/HitExample.java)

![Hit marker](images/hit.gif)

```java
RenderEngine.add(new HitExample());
```

## Shader of your own

A portal with its own shader, `example/portal.fsh`. [`PortalExample.java`](../examples/PortalExample.java)

![Shader of your own](images/portal.gif)

```java
RenderEngine.add(new PortalExample(x, y, z));
```

## Raytracing of your own

A lamp that casts shadows, with `example/ray_lamp.fsh`. Needs the raytracing turned on. [`LampExample.java`](../examples/LampExample.java)

![Raytracing of your own](images/lamp.gif)

```java
RenderEngine.add(new LampExample(x, y, z));
```
