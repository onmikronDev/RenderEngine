# Documentação

[English](README.md) | **Português**

Comece pelas duas primeiras. O resto está aqui para quando você precisar.

| Página | O que tem nela |
|---|---|
| [Instalação](INSTALL.pt-BR.md) | Colocar a biblioteca no seu client |
| [Primeiro efeito](START.pt-BR.md) | Um `RenderEffect` do zero, e as regras |
| [No mundo](SCENE.pt-BR.md) | Caixas, anéis, luz, texto, itens e players no mundo |
| [Na tela](SCREEN.pt-BR.md) | Texto, barras, itens e formas no HUD |
| [Painéis](PANELS.pt-BR.md) | Painéis do tamanho do conteúdo, que o player pode mover: `movable` |
| [Texto e fontes](TEXT.pt-BR.md) | Texto que cabe no espaço, várias linhas, e qualquer fonte |
| [Configurações](SETTINGS.pt-BR.md) | Cores, teclas e fontes para o player escolher, com seletores para o seu menu |
| [Imagens, GIFs e vídeos](MEDIA.pt-BR.md) | `Media` de um arquivo, um link ou do jogo, na tela e no mundo |
| [Animações](ANIMATIONS.pt-BR.md) | Entrar e sair, girar, e as suas próprias animações |
| [Efeitos](EFFECTS.pt-BR.md) | Blur, brilho, sombra, contorno, gradiente, cor, `opacity`, e os seus próprios efeitos |
| [Seus shaders](SHADERS.pt-BR.md) | GLSL seu no mundo, na tela e sobre a imagem inteira |
| [Raytracing](RAYTRACING.pt-BR.md) | Raios seus, e como é feito o da própria engine |
| [Avançado](ADVANCED.pt-BR.md) | Estilo, shader packs, e desenhar no meio do desenho do jogo |
| [Exemplos](EXAMPLES.pt-BR.md) | Classes prontas para copiar, cada uma com um GIF |

## O caminho mais curto

```java
private final Animations card = Animations.of(0.3F).fade().slide(0, 8);   // como se move
private final Effects glass = Effects.of().blur(12).glow(10);             // a aparência

screen.panel(10, 100, panel -> panel.text(name).bar(health))              // o que é
        .movable("target").animation(card).effect(glass).opacity(0.9F);
```

`.animation(..)`, `.effect(..)` e `.opacity(..)` são iguais em um painel, uma forma, uma luz, um texto e um modelo. `.movable(..)` é para painéis.
