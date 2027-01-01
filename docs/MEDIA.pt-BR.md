# Imagens, GIFs e vídeos

[English](MEDIA.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`Media` é uma imagem, um GIF ou um vídeo. Todos são mostrados do mesmo jeito, na tela e no mundo.

```java
private final Media cat = Media.of("https://example.com/cat.gif");

screen.picture(cat, x, y, 120, 80);
scene.picture(cat, x, y, z, 2);
```

O código completo está em [`MediaExample.java`](../examples/MediaExample.java).

## 1. De onde vem

| Chamada | De onde |
|---|---|
| `Media.of("https://...")` | um link |
| `Media.of("renderengine/intro.mp4")`, `Media.of(path)` | um arquivo; um nome é procurado a partir da pasta do jogo |
| `Media.of(new ResourceLocation("client", "logo.png"))` | `assets/client/logo.png` do seu client ou de um resource pack |

É lido em uma thread própria, então o jogo não espera. Até chegar, nada é desenhado. O mesmo lugar devolve o mesmo `Media`, então pode ser pedido em todo quadro.

## 2. O que ele lê

| Tipo | Precisa de |
|---|---|
| PNG, JPEG, BMP, GIF | nada |
| MP4, WebM, MKV, MOV e outros vídeos, WebP | [ffmpeg](https://ffmpeg.org) no computador do jogador |

O ffmpeg vem de `Host#ffmpeg()`, se você disser onde está; senão, da pasta `renderengine` do jogo; senão, do computador. Sem ele, `error()` avisa e o resto continua funcionando.

Vídeos **não têm som**. São mostrados com no máximo 1920 de largura e 60 quadros por segundo.

## 3. Mostrando

```java
screen.picture(cat, x, y, w, h).effect(glass).animation(anim).opacity(0.8F);
screen.panel(10, 10, panel -> panel.picture(cat, 96, 54).text("cat")).movable("cat");

scene.picture(cat, x, y, z, 2).effect(glass);                          // de frente para quem vê, com 2 blocos de altura
scene.picture(cat, x, y, z, 2).facing(WorldPlane.fromRotation(90, 0)); // parado, como uma televisão
```

Fica do maior tamanho que couber, sem distorcer. `.turned(degrees)` e `.throughWalls()` são para o mundo, e `.corner(Corner.BOTTOM)` deixa a imagem em pé no lugar, em vez de em volta dele.

## 4. Controlando

| Chamada | O que faz |
|---|---|
| `loop(false)` | para no fim; sem isso, começa de novo |
| `pause()`, `play()`, `restart()` | pausa, continua, recomeça |
| `isReady()`, `isOver()`, `error()` | se já há algo para mostrar, se terminou, o que deu errado ou null |
| `width()`, `height()` | em pixels, 0 até chegar |
| `sharp()` | bordas duras quando ampliado, para pixel art |

## Bom saber

- Só roda enquanto é desenhado. Depois de 5 segundos sem isso, um GIF ou vídeo para, devolve a memória e recomeça na próxima vez; uma imagem, depois de um minuto.
- Mostrado em dois lugares, roda igual nos dois, pois é o mesmo.
- De um link, arquivos de até 64 MB são baixados uma vez. Vídeos maiores e transmissões são lidos aos poucos.
- Um link é baixado pelo computador do jogador. Não aceite links de outros jogadores: o dono do link vê o IP de todos que o carregam.

---

← [Painéis](PANELS.pt-BR.md) · [Animações](ANIMATIONS.pt-BR.md) →
