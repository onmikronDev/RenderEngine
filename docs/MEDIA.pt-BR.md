# Imagens, GIFs e vídeos

[English](MEDIA.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`Media` é uma imagem, um GIF ou um vídeo. Todos são mostrados do mesmo jeito, na tela e no mundo.

![Um vídeo e um GIF](images/media.gif)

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

O que acontece a partir daí:

1. **Pedido:** `Media.of(..)` só guarda o lugar. Nada é carregado ainda.
2. **Desenhado pela primeira vez:** agora ele é carregado. `isReady()` é false, e `width()` é 0.
3. **Chegou:** aparece e roda. Se não deu certo, `error()` diz por quê, e o log também.
4. **Um tempo sem ser desenhado:** devolve a memória, e é carregado de novo quando precisar.

Para avisar o player:

```java
String state = cat.error() != null ? "erro: " + cat.error() : cat.isReady() ? "" : "carregando...";
```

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

![No mundo](images/media-world.jpg)

| No mundo | |
|---|---|
| mais nada | vira para quem vê, onde quer que esteja |
| `.facing(plane)` | fica parado; `fromRotation(yaw, pitch)` diz para onde ele aponta |
| `.turned(degrees)` | girado, como um quadro torto na parede |
| `.effect(..)`, `.animation(..)`, `.opacity(..)` | como em tudo, veja [Efeitos](EFFECTS.pt-BR.md) e [Animações](ANIMATIONS.pt-BR.md) |
| `.throughWalls()` | aparece também atrás dos blocos |

Na tela e em um painel você diz quanto espaço existe; no mundo, só a altura. Fica do maior tamanho que couber, sem distorcer.

## 4. Controlando

| Chamada | O que faz |
|---|---|
| `loop(false)` | para no fim; sem isso, começa de novo |
| `pause()`, `play()`, `restart()` | pausa, continua, recomeça |
| `isReady()`, `isOver()`, `error()` | se já há algo para mostrar, se terminou, o que deu errado ou null |
| `width()`, `height()` | em pixels, 0 até chegar |
| `sharp()` | bordas duras quando ampliado, para pixel art |

Imagens pequenas ficam borradas quando ampliadas. `sharp()` mantém as bordas de pixel art:

![Sem e com sharp](images/sharp.jpg)

## 5. Dois exemplos inteiros

Um logo do seu client no canto, que o player pode mover:

```java
private final Media logo = Media.of(new ResourceLocation("client", "logo.png"));

@Override
public void draw2D(Screen screen) {
    screen.panel(Corner.TOP_LEFT, 8, 8, panel -> panel.picture(this.logo, 64, 32)).movable("logo");
}
```

Um vídeo que aparece uma vez na tela toda:

```java
private final Media intro = Media.of("renderengine/intro.mp4").loop(false);
private boolean over;

@Override
public void draw2D(Screen screen) {
    if (!this.over) {
        screen.rect(0, 0, screen.width(), screen.height(), 0xFF000000);
        screen.picture(this.intro, 0, 0, screen.width(), screen.height());
        this.over = this.intro.isOver() || this.intro.error() != null;
    }
}
```

O campo `over` é necessário, porque o vídeo esquece que terminou quando deixa de ser desenhado.

## Quando nada aparece

| O `error()` diz, ou você vê | O que fazer |
|---|---|
| algo sobre o ffmpeg | instale, ou coloque na pasta `renderengine`; só vídeos e WebP precisam dele |
| o arquivo não existe | os nomes começam na pasta do jogo, que é `run` na maioria dos MCPs |
| null, mas nada aparece | ainda está carregando, ou é desenhado com tamanho 0 |

## Bom saber

- Só roda enquanto é desenhado. Depois de 5 segundos sem isso, um GIF ou vídeo para, devolve a memória e recomeça na próxima vez; uma imagem, depois de um minuto.
- Mostrado em dois lugares, roda igual nos dois, pois é o mesmo.
- De um link, arquivos de até 64 MB são baixados uma vez. Vídeos maiores e transmissões são lidos aos poucos.
- Um link é baixado pelo computador do jogador. Não aceite links de outros jogadores: o dono do link vê o IP de todos que o carregam.

---

← [Configurações](SETTINGS.pt-BR.md) · [Animações](ANIMATIONS.pt-BR.md) →
