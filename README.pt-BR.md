# RenderEngine

[English](README.md) | **Português**

Uma engine de renderização com raytracing para clientes de Minecraft 1.8.9. Você diz o que desenhar; ela cuida do OpenGL, da ordem, das animações, dos erros e dos reflexos.

![Raytracing sendo ligado](docs/images/raytracing.gif)

## Recursos

- **Mundo:** caixas, anéis, linhas, luzes, texto, itens, blocos, modelos, chams e contornos, com brilho e através das paredes
- **Tela:** painéis do tamanho do conteúdo que podem ser arrastados, blur, texto nítido em qualquer tamanho, barras, gradientes, itens e players em 3D
- **Raytracing:** sombras, lâmpadas, reflexos na água, no vidro e nas poças, nuvens, chuva e lava, também em uma segunda placa de vídeo
- **Animações:** fade, slide, grow, giro, listas que entram e saem, e as suas
- **Efeitos:** blur, brilho, sombra, contorno, opacidade e shaders seus, iguais em painéis, formas e modelos
- **Seus próprios shaders:** no mundo, na tela, sobre a imagem inteira ou com raios

## Exemplo

```java
RenderEngine.add(RenderEffect.world(scene ->
        scene.ring(x, y, z, 1.0D).outline(3.0F).glow(12.0F)));

RenderEngine.add(RenderEffect.screen(screen -> {
    screen.panel(8, 8, 110, 20);
    screen.text("Olá!", 14, 13);
}));
```

## Exemplos de código

Prontos para copiar para o seu client. Todos estão em [Exemplos](docs/EXAMPLES.pt-BR.md).

### Painéis que o player pode mover

![Painéis](docs/images/movable.gif)

[`PanelsExample.java`](examples/PanelsExample.java)

### Efeitos

![Efeitos](docs/images/effects.gif)

[`EffectsExample.java`](examples/EffectsExample.java)

### ESP

![ESP](docs/images/esp.gif)

[`EspExample.java`](examples/EspExample.java)

### Chams

![Chams](docs/images/chams.gif)

[`ChamsExample.java`](examples/ChamsExample.java)

### Target HUD

![Target HUD](docs/images/target-hud.gif)

[`TargetHudExample.java`](examples/TargetHudExample.java)

### Animações

![Animações](docs/images/animations.gif)

[`AnimationsExample.java`](examples/AnimationsExample.java)

## Requisitos

- Java 25
- Uma base de código do Minecraft 1.8.9 (MCP) com OptiFine e LWJGL 3, como o [stripped-1.8.9](https://github.com/unleg1t/stripped-1.8.9)
- OpenGL 4.5, só para o raytracing

Não é um mod de Forge nem de Fabric, e o jogo não está incluído.

## Instalação

Com `RenderEngine` e `stripped-1.8.9` lado a lado:

```sh
cd stripped-1.8.9
git checkout 740c260
git apply ../RenderEngine/install/stripped-1.8.9.patch
sh gradlew run
```

Para instalar à mão, como JAR ou em outra base, veja o [guia de instalação](docs/INSTALL.pt-BR.md).

## Documentação

Todas as páginas estão na **[documentação](docs/README.pt-BR.md)**.

- **Começar:** [Instalação](docs/INSTALL.pt-BR.md) · [Primeiro efeito](docs/START.pt-BR.md) · [Exemplos](docs/EXAMPLES.pt-BR.md)
- **Desenhar:** [No mundo](docs/SCENE.pt-BR.md) · [Na tela](docs/SCREEN.pt-BR.md) · [Painéis e `movable`](docs/PANELS.pt-BR.md) · [Texto e fontes](docs/TEXT.pt-BR.md) · [Configurações](docs/SETTINGS.pt-BR.md) · [Imagens, GIFs e vídeos](docs/MEDIA.pt-BR.md)
- **Deixar bonito:** [Animações](docs/ANIMATIONS.pt-BR.md) · [Efeitos e `opacity`](docs/EFFECTS.pt-BR.md)
- **Ir além:** [Shaders](docs/SHADERS.pt-BR.md) · [Raytracing](docs/RAYTRACING.pt-BR.md) · [Avançado](docs/ADVANCED.pt-BR.md)
- **O que mudou:** [Mudanças](CHANGELOG.pt-BR.md)

## Estrutura

Tudo fica em `dev.onmikron.renderEngine`:

| Pacote | O que tem |
|---|---|
| `effect` | `RenderEffect`, o que você estende |
| `scene`, `entity` | desenho no mundo, e players |
| `screen`, `text` | desenho na tela, e texto |
| `anim`, `post` | animações, e shaders sobre a imagem inteira |
| `raytracing` | `Visuals` com as opções, e `Rays` para os seus |
| `world`, `fog` | lâmpadas nos blocos, vento, céu e neblina |
| `style`, `setting` | cores, velocidade e opções para o seu menu |
| `camera`, `gl`, `picture`, `shaderpack`, `measure` | a base dos outros |

## Ainda não testado

Shader packs do OptiFine, e sistemas diferentes de Linux.

## Licença

O código está sob a [MIT License](LICENSE). A fonte Google Sans está sob a [SIL Open Font License](src/main/resources/assets/renderengine/fonts/OFL.txt).
