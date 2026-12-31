# Instalar a RenderEngine em um MCP 1.8.9

[English](INSTALL.md) | **Português**

Referência: [unleg1t/stripped-1.8.9](https://github.com/unleg1t/stripped-1.8.9), commit `740c260`. Foi nele que estes passos foram testados. Outra base serve se tiver OptiFine, LWJGL 3 e os mesmos nomes de pacotes; nela os hooks entram à mão ([passo 3](#3-hooks)).

Você precisa de:

- Para a sua base em Java 8: JDK 8 para o jogo, e JDK 17 ou mais novo só se for gerar a library como JAR (o Gradle precisa dele)
- Para o `stripped-1.8.9`, cujo próprio código precisa disso: JDK 25, com `JAVA_HOME` apontando para ele
- os assets do Minecraft 1.8 (abra a versão 1.8.9 uma vez no launcher oficial)
- OpenGL 4.5, só para o raytracing

## Jeito rápido

As duas pastas ficam lado a lado:

```
projetos/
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

O patch faz os passos 1, 2 e 3 abaixo. Depois dele, vá para [Primeiro efeito](#4-primeiro-efeito).

- `sh gradlew`, porque nesse repositório o `gradlew` vem sem permissão de execução. No Windows é `gradlew.bat run`.
- Library em outra pasta: `sh gradlew run -PrenderEngine=/caminho/da/RenderEngine`.
- Assets em outra pasta: `-PassetsDir=/caminho/.minecraft/assets`.
- Se o MCP mudou desde esse commit e o patch não entrar, tente `git apply --3way`, ou faça à mão.

## 1. Library

A library usa as classes do jogo e o jogo chama a library. Por isso o mais simples é compilar os dois juntos.

### Como código-fonte (recomendado)

No `build.gradle` do MCP, antes de `application {`:

```groovy
def renderEngine = file(findProperty('renderEngine') ?: '../RenderEngine')
sourceSets {
    main {
        java.srcDir "$renderEngine/src/main/java"
        resources.srcDir "$renderEngine/src/main/resources"
    }
}
```

### Como JAR

A ordem importa: primeiro o jogo **sem** os hooks, depois a library, depois os hooks.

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

E nas `dependencies` do MCP:

```groovy
implementation files('libs/RenderEngine-1.0.0-java8.jar')
```

## 2. LWJGL EGL

A library usa `lwjgl-egl` para fazer o raytracing em uma segunda placa de vídeo, e o MCP não traz esse módulo. Nas `dependencies`:

```groovy
implementation 'org.lwjgl:lwjgl-egl'
```

Ele é necessário para compilar mesmo com uma placa só.

## 3. Hooks

O jogo precisa avisar a library em certos pontos. No patch cada um está marcado com `// RenderEngine`. Nos trechos abaixo os nomes estão curtos: importe de `dev.onmikron.renderEngine` ou escreva o nome completo, como o patch faz.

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
| `Display#create`, antes de `glfwInit` | `CardLibrary.allowTwo();` | segunda placa no Linux |
| `RenderGlobal#renderClouds` | não desenhar se `Visuals.hidesClouds()` | nuvens do raytracing no lugar das do jogo |
| `EntityRenderer#renderRainSnow`, no ramo da chuva | `if (Visuals.hidesRain()) continue;` | chuva do raytracing |
| `EntityRenderer#addRainParticles` | sem `WATER_DROP` se `Visuals.hidesSplashes()` | respingos do raytracing |
| `RenderChunk#rebuildChunk`, em volta de `renderBlock` | guardar `getVertexCount()` antes e chamar `BlockStyle.mark(iblockstate, worldrenderer, first, y)` depois | vento |
| `Render#renderLivingLabel` | não desenhar se `Screen.drawsEntity()` | `screen.entity` sem o nome em cima |
| `RenderItem` e `LayerArmorBase`, no brilho de encantado | não desenhar se `Figures.isDrawing()` | chams com itens encantados |

Estes são opcionais e não estão no patch:

| Onde | O que fazer | Para quê |
|---|---|---|
| `Render#renderLivingLabel`, no lugar do fundo e dos dois textos | `NameTagCache.draw(fontrenderer, str)`, e `NameTagCache.clear()` em `FontRenderer#onResourceManagerReload` | name tags mais leves |
| `RenderManager`, onde a posição de uma entidade é calculada | `DrawnPosition.x`, `y` e `z(entity, valor)` | desenhar uma entidade em outro lugar |
| `Shaders`, onde os uniforms são enviados | `PackBridge.color()`, `target(...)` e `health()` | dar cor, alvo e vida a um shader pack |

## 4. Primeiro efeito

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

Guarde o efeito em uma variável para poder desligar com `RenderEngine.remove(effect)`. O resto está em [Como criar efeitos](RENDER.pt-BR.md).

## 5. Raytracing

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
| `Permission denied` no `gradlew` | use `sh gradlew` ou `chmod +x gradlew` |
| `package org.lwjgl.egl does not exist` | falta o [passo 2](#2-lwjgl-egl) |
| `Where is the game?` | build da library sem `-Pgame` |
| `package net.minecraft... does not exist` ao gerar o JAR | `-Pgame` aponta para uma pasta sem as classes; rode antes o `compileJava` do MCP |
| `No Minecraft 1.8 assets` | passe `-PassetsDir` |
| Neblina preta | falta `RenderEngine.fog().tick(...)` |
| O raytracing não aparece | `Visuals.getStatus()` diz o motivo: sem OpenGL 4.5, shader pack ligado, ou erro no log |
| Um efeito some | deu erro; está no log uma vez, como `Error in the effect` |
| `mcpatcher/ctm/default/empty.png` no log | é do próprio MCP, sem relação com a library |
