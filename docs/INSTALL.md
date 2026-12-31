# Installing RenderEngine in an MCP 1.8.9

**English** | [Português](INSTALL.pt-BR.md)

Reference: [unleg1t/stripped-1.8.9](https://github.com/unleg1t/stripped-1.8.9), commit `740c260`. These steps were tested on it. Another base works if it has OptiFine, LWJGL 3 and the same package names; there you add the hooks by hand ([step 3](#3-hooks)).

You need:

- For your own base with Java 8: JDK 8 for the game, and JDK 17 or newer only if you build the library as a JAR (Gradle needs it)
- For `stripped-1.8.9`, whose own code needs it: JDK 25, with `JAVA_HOME` set to it
- the assets of Minecraft 1.8 (start version 1.8.9 once in the official launcher)
- OpenGL 4.5, for the raytracing only

## Quick way

Put both folders next to each other:

```
projects/
├── RenderEngine/
└── stripped-1.8.9/
```

```sh
git clone https://github.com/unleg1t/stripped-1.8.9
cd stripped-1.8.9
git checkout 740c260
git apply ../RenderEngine/install/stripped-1.8.9.patch
sh gradlew run
```

The patch does steps 1, 2 and 3 below. After it, go on with the [first effect](#4-first-effect).

- `sh gradlew`, because `gradlew` is not executable in that repository. On Windows it is `gradlew.bat run`.
- Library in another folder: `sh gradlew run -PrenderEngine=/path/to/RenderEngine`.
- Assets in another folder: `-PassetsDir=/path/to/.minecraft/assets`.
- If the MCP has changed since that commit and the patch does not apply, try `git apply --3way`, or do it by hand.

## 1. Library

The library uses the classes of the game, and the game calls the library. So the easiest way is to compile both together.

### As source code (recommended)

In the MCP's `build.gradle`, before `application {`:

```groovy
def renderEngine = file(findProperty('renderEngine') ?: '../RenderEngine')
sourceSets {
    main {
        java.srcDir "$renderEngine/src/main/java"
        resources.srcDir "$renderEngine/src/main/resources"
    }
}
```

### As a JAR

The order matters: first the game **without** the hooks, then the library, then the hooks.

```sh
cd stripped-1.8.9
sh gradlew compileJava
cd ../RenderEngine
./gradlew build -Pgame=../stripped-1.8.9/build/classes/java/main
mkdir -p ../stripped-1.8.9/libs
cp build/libs/RenderEngine-1.0.0-java8.jar ../stripped-1.8.9/libs/
cd ../stripped-1.8.9
git apply --exclude=build.gradle ../RenderEngine/install/stripped-1.8.9.patch
```

And in the MCP's `dependencies`:

```groovy
implementation files('libs/RenderEngine-1.0.0-java8.jar')
```

## 2. LWJGL EGL

The library uses `lwjgl-egl` for raytracing on a second graphics card, and the MCP does not have this module. In the `dependencies`:

```groovy
implementation 'org.lwjgl:lwjgl-egl'
```

It is needed for compiling even with only one card.

## 3. Hooks

The game has to call the library in certain places. In the patch each is marked with `// RenderEngine`. The names below are short: import them from `dev.onmikron.renderEngine`, or write them in full as the patch does.

### Required

**`Minecraft#startGame`**, after `this.ingameGUI = new GuiIngame(this);`

```java
RenderEngine.start(new Host() { });
```

**`Minecraft#runGameLoop`**, inside the loop, after `this.runTick();`

```java
RenderEngine.tick();
```

**`Minecraft#runGameLoop`**, before `this.framebufferMc.unbindFramebuffer();`

```java
this.entityRenderer.setupOverlayRendering();
GlStateManager.clear(256);
GlStateManager.disableLighting();
RenderEngine.drawTop();
```

**`GuiIngame#renderGameOverlay`**, before `ScoreObjective scoreobjective = null;`

```java
RenderEngine.drawScreen();
GlStateManager.clear(256);
GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
GlStateManager.disableLighting();
```

**`ActiveRenderInfo#updateRenderInfo`**, after both `GlStateManager.getFloat`

```java
CameraMatrices.remember(MODELVIEW, PROJECTION);
```

**`EntityRenderer#updateCameraAndRender`**, before `if (this.mc.gameSettings.ofShowFps)`

```java
RenderEngine.drawFinished();
```

**`EntityRenderer#renderWorldPass`**, before `if (renderHand && !Shaders.isShadowPass)`

```java
RenderEngine.drawWorld(partialTicks);
```

and inside of that, after `Shaders.renderCompositeFinal();`

```java
RenderEngine.drawShaderPack();
```

### Fog

It is also what makes lamps on blocks and wind possible without raytracing. All four go together. To leave it out, return `false` from `Host#drawsFog`.

```java
// EntityRenderer#updateRenderer, before this.addRainParticles(). Without it the fog is black.
RenderEngine.fog().tick(this.mc.theWorld, this.mc.getRenderViewEntity());

// EntityRenderer#updateFogColor, at the start
if (RenderEngine.fog().isOn()) {
    float boss = this.bossColorModifierPrev + (this.bossColorModifier - this.bossColorModifierPrev) * partialTicks;
    boolean night = this.mc.getRenderViewEntity() instanceof EntityLivingBase
            && ((EntityLivingBase)this.mc.getRenderViewEntity()).isPotionActive(Potion.nightVision);
    RenderEngine.fog().update(partialTicks, boss, night ? this.getNightVisionBrightness((EntityLivingBase)this.mc.getRenderViewEntity(), partialTicks) : 0.0F);
    return;
}

// EntityRenderer#setupFog, at the start
if (RenderEngine.fog().isOn()) {
    RenderEngine.fog().apply(startCoords == -1 ? FogRenderer.Target.SKY : FogRenderer.Target.WORLD);
    return;
}

// RenderGlobal#renderBlockLayer, around renderChunkLayer
boolean fogged = RenderEngine.fog().isOn() && RenderEngine.fog().beginBlocks(blockLayerIn);
this.renderContainer.renderChunkLayer(blockLayerIn);
if (fogged) RenderEngine.fog().endBlocks(blockLayerIn);
```

### One for each feature

| Where | What to do | What for |
|---|---|---|
| `Display#create`, before `glfwInit` | `CardLibrary.allowTwo();` | second card on Linux |
| `RenderGlobal#renderClouds` | do not draw if `Visuals.hidesClouds()` | clouds of the raytracing instead of the game's |
| `EntityRenderer#renderRainSnow`, in the branch for rain | `if (Visuals.hidesRain()) continue;` | rain of the raytracing |
| `EntityRenderer#addRainParticles` | no `WATER_DROP` if `Visuals.hidesSplashes()` | splashes of the raytracing |
| `RenderChunk#rebuildChunk`, around `renderBlock` | keep `getVertexCount()` before and call `BlockStyle.mark(iblockstate, worldrenderer, first, y)` after | wind |
| `Render#renderLivingLabel` | do not draw if `Screen.drawsEntity()` | `screen.entity` without a name above |
| `RenderItem` and `LayerArmorBase`, at the enchantment glint | do not draw if `Figures.isDrawing()` | chams with enchanted items |

These are optional and not in the patch:

| Where | What to do | What for |
|---|---|---|
| `Render#renderLivingLabel`, instead of the background and both texts | `NameTagCache.draw(fontrenderer, str)`, and `NameTagCache.clear()` in `FontRenderer#onResourceManagerReload` | cheaper name tags |
| `RenderManager`, where the place of an entity is worked out | `DrawnPosition.x`, `y` and `z(entity, value)` | drawing an entity somewhere else |
| `Shaders`, where uniforms are sent | `PackBridge.color()`, `target(...)` and `health()` | giving color, target and health to a shader pack |

## 4. First effect

Create `src/main/java/client/MyClient.java` in the MCP:

```java
package client;

import dev.onmikron.renderEngine.Host;
import dev.onmikron.renderEngine.RenderEngine;
import dev.onmikron.renderEngine.effect.RenderEffect;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Vec3;

public final class MyClient implements Host {
    public static void start() {
        RenderEngine.start(new MyClient());
        RenderEngine.add(RenderEffect.world(scene -> {
            Vec3 feet = scene.getFrame().at(Minecraft.getMinecraft().thePlayer);
            scene.ring(feet.x, feet.y + 0.03D, feet.z, 1.0D).outline(3.0F).glow(12.0F);
        }));
        RenderEngine.add(RenderEffect.screen(screen -> {
            screen.panel(8, 8, 110, 20);
            screen.text("RenderEngine", 14, 13);
        }));
    }

    /** The color of everything that does not say another. */
    @Override
    public int accent() {
        return 0xFF7AA2F7;
    }
}
```

In `Minecraft#startGame`, replace the call of `RenderEngine.start` with `client.MyClient.start();`. Enter a world and press F5: there is a ring on the ground and a panel in the corner.

Keep the effect in a variable to turn it off with `RenderEngine.remove(effect)`. The rest is in [How to make effects](RENDER.md).

## 5. Raytracing

It is off at first. To turn it on and save that:

```java
Visuals.ENABLED.setValue(true);
Visuals.QUALITY.setValue("High");   // Low, Medium, High, Ultra
VisualsFile.save();                 // visuals.json in Host#dataFolder
```

`Visuals.parts()` has all options with a name and a description, ready for your menu.

## Problems

| What happens | Why |
|---|---|
| `Permission denied` for `gradlew` | use `sh gradlew` or `chmod +x gradlew` |
| `package org.lwjgl.egl does not exist` | [step 2](#2-lwjgl-egl) is missing |
| `Where is the game?` | the library was built without `-Pgame` |
| `package net.minecraft... does not exist` when making the JAR | `-Pgame` is a folder without the classes; run the MCP's `compileJava` first |
| `No Minecraft 1.8 assets` | pass `-PassetsDir` |
| Black fog | `RenderEngine.fog().tick(...)` is missing |
| No raytracing | `Visuals.getStatus()` says why: no OpenGL 4.5, a shader pack, or an error in the log |
| An effect is gone | it had an error, which is in the log once as `Error in the effect` |
| `mcpatcher/ctm/default/empty.png` in the log | comes from the MCP itself, not from the library |
