# Instalar a RenderEngine em um MCP 1.8.9 com LWJGL 2

[English](INSTALL.md) | **Português** · [Todas as páginas](README.pt-BR.md)

Esta branch é para o MCP 1.8.9 clássico: Java 8, LWJGL 2 e os nomes de classes originais, com o OptiFine dentro.

Ela foi testada no jogo com o LWJGL 2.9.4 que vem no 1.8.9, em Linux com NVIDIA. A base do teste foi o [stripped-1.8.9](https://github.com/unleg1t/stripped-1.8.9) adaptado para o LWJGL 2, em Java 25. Ainda não foi testada em um MCP original.

Você precisa de:

- o seu MCP 1.8.9 com OptiFine que tenha `net.optifine.shaders.Shaders`. Em versões mais antigas esse pacote se chama `shadersmod.client`, e aí os imports de `shaderpack/PackBridge.java` precisam mudar
- JDK 8 para o jogo
- OpenGL 4.5, só para o raytracing

## 1. Library

A library usa as classes do jogo e o jogo chama a library. Por isso o mais simples é compilar os dois juntos.

**Sem Gradle** (MCP, Eclipse, IntelliJ): copie `src/main/java/dev` para a pasta de código do jogo e `src/main/resources/assets/renderengine` para onde fica `assets/minecraft` dele.

**Com Gradle**, no `build.gradle` do jogo:

```groovy
def renderEngine = file(findProperty('renderEngine') ?: '../RenderEngine')
sourceSets {
    main {
        java.srcDir "$renderEngine/src/main/java"
        resources.srcDir "$renderEngine/src/main/resources"
    }
}
```

**Como JAR**, com JDK 17 ou mais novo por causa do Gradle. `-Pgame` é a pasta ou o JAR com as classes do jogo, compiladas antes dos hooks:

```sh
./gradlew build -Pgame=/caminho/das/classes/do/jogo
```

O resultado é `build/libs/RenderEngine-1.1.0-java8-lwjgl2.jar`.

Se a sua base mudou as classes de pacote, ajuste estes imports: `gui.Gui`, `gui.FontRenderer`, `gui.ScaledResolution`, `enchantment.EnchantmentHelper` e `world.biome.BiomeGenBase`.

## 2. Hooks

O jogo precisa avisar a library em certos pontos. Nos trechos abaixo os nomes estão curtos: importe de `dev.onmikron.renderEngine`. As linhas citadas são do OptiFine e do 1.8.9; se alguma for um pouco diferente na sua base, use o mesmo lugar do método.

### Obrigatórios

**`Minecraft#startGame`**, depois de `this.ingameGUI = new GuiIngame(this);`

```java
RenderEngine.start(new Host() { });
```

**`Minecraft#runGameLoop`**, dentro do laço, depois de `this.runTick();`

```java
RenderEngine.tick();
```

**`Minecraft#runGameLoop`**, antes de `this.framebufferMc.unbindFramebuffer();`

```java
this.entityRenderer.setupOverlayRendering();
GlStateManager.clear(256);
GlStateManager.disableLighting();
RenderEngine.drawTop();
```

**`GuiIngame#renderGameOverlay`**, antes de `ScoreObjective scoreobjective = null;`

```java
RenderEngine.drawScreen();
GlStateManager.clear(256);
GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
GlStateManager.disableLighting();
```

**`ActiveRenderInfo#updateRenderInfo`**, depois dos dois `GlStateManager.getFloat`

```java
CameraMatrices.remember(MODELVIEW, PROJECTION);
```

**`EntityRenderer#updateCameraAndRender`**, antes de `if (this.mc.gameSettings.ofShowFps)`

```java
RenderEngine.drawFinished();
```

**`EntityRenderer#renderWorldPass`**, antes de `if (renderHand && !Shaders.isShadowPass)`

```java
RenderEngine.drawWorld(partialTicks);
```

e, logo dentro dele, depois de `Shaders.renderCompositeFinal();`

```java
RenderEngine.drawShaderPack();
```

### Neblina

Também é o que permite lâmpadas nos blocos e vento sem raytracing. Os quatro vão juntos. Para não usar, responda `false` em `Host#drawsFog`.

```java
// EntityRenderer#updateRenderer, antes de this.addRainParticles(). Sem ele a neblina fica preta.
RenderEngine.fog().tick(this.mc.theWorld, this.mc.getRenderViewEntity());

// EntityRenderer#updateFogColor, no começo
if (RenderEngine.fog().isOn()) {
    float boss = this.bossColorModifierPrev + (this.bossColorModifier - this.bossColorModifierPrev) * partialTicks;
    boolean night = this.mc.getRenderViewEntity() instanceof EntityLivingBase
            && ((EntityLivingBase)this.mc.getRenderViewEntity()).isPotionActive(Potion.nightVision);
    RenderEngine.fog().update(partialTicks, boss, night ? this.getNightVisionBrightness((EntityLivingBase)this.mc.getRenderViewEntity(), partialTicks) : 0.0F);
    return;
}

// EntityRenderer#setupFog, no começo
if (RenderEngine.fog().isOn()) {
    RenderEngine.fog().apply(startCoords == -1 ? FogRenderer.Target.SKY : FogRenderer.Target.WORLD);
    return;
}

// RenderGlobal#renderBlockLayer, em volta de renderChunkLayer
boolean fogged = RenderEngine.fog().isOn() && RenderEngine.fog().beginBlocks(blockLayerIn);
this.renderContainer.renderChunkLayer(blockLayerIn);
if (fogged) RenderEngine.fog().endBlocks(blockLayerIn);
```

### Um para cada recurso

| Onde | O que fazer | Para quê |
|---|---|---|
| `RenderGlobal#renderClouds` | não desenhar se `Visuals.hidesClouds()` | nuvens do raytracing no lugar das do jogo |
| `EntityRenderer#renderRainSnow`, no ramo da chuva | `if (Visuals.hidesRain()) continue;` | chuva do raytracing |
| `EntityRenderer#addRainParticles` | sem `WATER_DROP` se `Visuals.hidesSplashes()` | respingos do raytracing |
| `RenderChunk#rebuildChunk`, em volta de `renderBlock` | guardar `getVertexCount()` antes e chamar `BlockStyle.mark(iblockstate, worldrenderer, first, y)` depois | vento |
| `Render#renderLivingLabel` | não desenhar se `Screen.drawsEntity()` | `screen.entity` sem o nome em cima |
| `RenderItem` e `LayerArmorBase`, no brilho de encantado | não desenhar se `Figures.isDrawing()` | chams com itens encantados |

Estes são opcionais:

| Onde | O que fazer | Para quê |
|---|---|---|
| `Render#renderLivingLabel`, no lugar do fundo e dos dois textos | `NameTagCache.draw(fontrenderer, str)`, e `NameTagCache.clear()` em `FontRenderer#onResourceManagerReload` | name tags mais leves |
| `RenderManager`, onde a posição de uma entidade é calculada | `DrawnPosition.x`, `y` e `z(entity, valor)` | desenhar uma entidade em outro lugar |
| `Shaders`, onde os uniforms são enviados | `PackBridge.color()`, `target(...)` e `health()` | dar cor, alvo e vida a um shader pack |

## 3. Primeiro efeito

Crie `src/main/java/client/MyClient.java` no MCP:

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

    /** A cor de tudo que não diz outra. */
    @Override
    public int accent() {
        return 0xFF7AA2F7;
    }
}
```

Em `Minecraft#startGame`, troque a chamada de `RenderEngine.start` por `client.MyClient.start();`. Entre em um mundo e aperte F5: há um anel no chão e um painel no canto.

Guarde o efeito em uma variável para poder desligar com `RenderEngine.remove(effect)`. O resto está na [documentação](README.pt-BR.md).

## 4. Raytracing

Vem desligado. Para ligar e salvar:

```java
Visuals.ENABLED.setValue(true);
Visuals.QUALITY.setValue("High");   // Low, Medium, High, Ultra
VisualsFile.save();                 // visuals.json em Host#dataFolder
```

`Visuals.parts()` tem todas as opções com nome e descrição, prontas para o seu menu.

## Problemas

| O que acontece | Por quê |
|---|---|
| `Where is the game?` | build da library sem `-Pgame` |
| `package net.minecraft... does not exist` ao gerar o JAR | `-Pgame` aponta para uma pasta sem as classes; rode antes o `compileJava` do MCP |
| Neblina preta | falta `RenderEngine.fog().tick(...)` |
| O raytracing não aparece | `Visuals.getStatus()` diz o motivo: sem OpenGL 4.5, shader pack ligado, ou erro no log |
| Um efeito some | deu erro; está no log uma vez, como `Error in the effect` |
