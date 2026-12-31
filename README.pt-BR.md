# RenderEngine

[English](README.md) | **Português**

Uma engine de renderização com raytracing para clientes de Minecraft 1.8.9. Você diz o que desenhar; ela cuida do OpenGL, da ordem, das animações, dos erros e dos reflexos.

![Raytracing com efeitos no mundo e na tela](docs/images/raytracing.png)

## Recursos

- **Mundo:** caixas, anéis, linhas, luzes, texto, itens, blocos, modelos, chams e contornos, com brilho e através das paredes
- **Tela:** painéis com blur, texto nítido em qualquer tamanho, barras, gradientes, itens e players em 3D
- **Raytracing:** sombras, lâmpadas, reflexos na água, no vidro e nas poças, nuvens, chuva e lava, também em uma segunda placa de vídeo
- **Animações:** fade, slide, grow e listas que entram e saem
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

![ESP, chams e target HUD](docs/images/examples.png)

Prontos para copiar para o seu client:

| Exemplo | O que mostra |
|---|---|
| [`EspExample`](examples/EspExample.java) | caixas através das paredes, e uma moldura com nome, vida e distância |
| [`ChamsExample`](examples/ChamsExample.java) | players em cores lisas, com outra cor atrás das paredes |
| [`TargetHudExample`](examples/TargetHudExample.java) | um painel sobre quem você enfrenta, com modelo, armadura e vida |
| [`CardExample`](examples/CardExample.java) | um cartão pequeno que entra e sai |
| [`ListExample`](examples/ListExample.java) | uma lista com linhas que deslizam |
| [`HitExample`](examples/HitExample.java) | um anel onde algo foi atingido |
| [`PortalExample`](examples/PortalExample.java) | um shader seu no mundo |
| [`LampExample`](examples/LampExample.java) | raios seus: uma lâmpada que faz sombra |

```java
RenderEngine.add(new EspExample());
RenderEngine.add(new ChamsExample());
RenderEngine.add(new TargetHudExample());
```

> Esta é a branch `java-8`: a mesma library, escrita para Java 8. A branch `main` precisa do Java 25.

## Requisitos

- Java 8 ou mais novo
- Uma base de código do Minecraft 1.8.9 (MCP) com OptiFine e LWJGL 3, como o [stripped-1.8.9](https://github.com/unleg1t/stripped-1.8.9)
- OpenGL 4.5, só para o raytracing

O LWJGL 2, que vem no MCP original de Java 8, não basta: o jogo precisa ser migrado antes para o LWJGL 3.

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

- [Instalação](docs/INSTALL.pt-BR.md)
- [Como criar efeitos](docs/RENDER.pt-BR.md)
- [Exemplos de código](#exemplos-de-código)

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
