# Installing RenderEngine in an MCP 1.8.9 with LWJGL 2

**English** | [Português](INSTALL.pt-BR.md) · [All pages](README.md)

This branch is for the classic MCP 1.8.9: Java 8, LWJGL 2 and the original names of classes, with OptiFine in it.

It was tested in the game with the LWJGL 2.9.4 that comes with 1.8.9, on Linux with NVIDIA. The base of that test was [stripped-1.8.9](https://github.com/unleg1t/stripped-1.8.9) changed to LWJGL 2, on Java 25. It has not been tested in an original MCP yet.

You need:

- your MCP 1.8.9 with an OptiFine that has `net.optifine.shaders.Shaders`. In older versions that package is `shadersmod.client`, and then the imports of `shaderpack/PackBridge.java` have to change
- JDK 8 for the game
- OpenGL 4.5, for the raytracing only

## 1. Library

The library uses the classes of the game, and the game calls the library. So the easiest way is to compile both together.

**Without Gradle** (MCP, Eclipse, IntelliJ): copy `src/main/java/dev` into the source folder of the game, and `src/main/resources/assets/renderengine` to where its `assets/minecraft` is.

**With Gradle**, in the `build.gradle` of the game:

```groovy
def renderEngine = file(findProperty('renderEngine') ?: '../RenderEngine')
sourceSets {
    main {
        java.srcDir "$renderEngine/src/main/java"
        resources.srcDir "$renderEngine/src/main/resources"
    }
}
```

**As a JAR**, with JDK 17 or newer as Gradle needs it. `-Pgame` is the folder or JAR with the classes of the game, compiled before the hooks:

```sh
./gradlew build -Pgame=/path/to/the/classes/of/the/game
```

The result is `build/libs/RenderEngine-1.1.0-java8-lwjgl2.jar`.

If your base has moved classes to other packages, change these imports: `gui.Gui`, `gui.FontRenderer`, `gui.ScaledResolution`, `enchantment.EnchantmentHelper` and `world.biome.BiomeGenBase`.

## 2. Hooks

The game has to call the library in certain places. The names below are short: import them from `dev.onmikron.renderEngine`. The lines named are those of OptiFine and 1.8.9; if one is a little different in your base, use the same place in the method.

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
| `RenderGlobal#renderClouds` | do not draw if `Visuals.hidesClouds()` | clouds of the raytracing instead of the game's |
| `EntityRenderer#renderRainSnow`, in the branch for rain | `if (Visuals.hidesRain()) continue;` | rain of the raytracing |
| `EntityRenderer#addRainParticles` | no `WATER_DROP` if `Visuals.hidesSplashes()` | splashes of the raytracing |
| `RenderChunk#rebuildChunk`, around `renderBlock` | keep `getVertexCount()` before and call `BlockStyle.mark(iblockstate, worldrenderer, first, y)` after | wind |
| `Render#renderLivingLabel` | do not draw if `Screen.drawsEntity()` | `screen.entity` without a name above |
| `RenderItem` and `LayerArmorBase`, at the enchantment glint | do not draw if `Figures.isDrawing()` | chams with enchanted items |

These are optional:

| Where | What to do | What for |
|---|---|---|
| `Render#renderLivingLabel`, instead of the background and both texts | `NameTagCache.draw(fontrenderer, str)`, and `NameTagCache.clear()` in `FontRenderer#onResourceManagerReload` | cheaper name tags |
| `RenderManager`, where the place of an entity is worked out | `DrawnPosition.x`, `y` and `z(entity, value)` | drawing an entity somewhere else |
| `Shaders`, where uniforms are sent | `PackBridge.color()`, `target(...)` and `health()` | giving color, target and health to a shader pack |

## 3. First effect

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

Keep the effect in a variable to turn it off with `RenderEngine.remove(effect)`. The rest is in the [documentation](README.md).

## 4. Raytracing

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
| `Where is the game?` | the library was built without `-Pgame` |
| `package net.minecraft... does not exist` when making the JAR | `-Pgame` is a folder without the classes; run the MCP's `compileJava` first |
| Black fog | `RenderEngine.fog().tick(...)` is missing |
| No raytracing | `Visuals.getStatus()` says why: no OpenGL 4.5, a shader pack, or an error in the log |
| An effect is gone | it had an error, which is in the log once as `Error in the effect` |
