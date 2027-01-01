# No mundo

[English](SCENE.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`draw3D(Scene scene)` recebe tudo o que existe para desenhar no mundo. Peça uma forma e diga como ela é:

```java
@Override
public void draw3D(Scene scene) {
    scene.box(box).fill(0x40FF5050).outline(2);
    scene.ring(x, y, z, 1).outline(3).glow(12);
    scene.item(sword, x, y + 2, z, 1).animation(spin).opacity(0.6F);
}
```

Todas as formas, luzes, textos e modelos também têm [`.animation(..)`](ANIMATIONS.pt-BR.md), [`.effect(..)`](EFFECTS.pt-BR.md) e `.opacity(..)`.

![Todas as formas](images/shapes.jpg)

Esta imagem é o [`ShapesExample.java`](../examples/ShapesExample.java): ligue, olhe e copie a linha de que precisar.

## Onde fica

As posições são as do mundo, como no F3: `x` para o leste, `y` para cima, `z` para o sul. Os tamanhos são em blocos, e a largura das linhas e da luz em pixels.

| Para | Chame |
|---|---|
| um lugar que você conhece | `scene.cube(x, y, z, 1)`; quase tudo fica **em volta** do lugar, então um cubo de 1 no chão fica em `y + 0.5` |
| um player ou mob | `scene.getFrame().at(entity)` para os pés, `box(entity)` para a hitbox |
| um bloco | `scene.block(state, pos)`, ou `new AxisAlignedBB(pos, pos.add(1, 1, 1))` para uma caixa em volta dele |

Não use `entity.posX` no que acompanha uma entidade: ele só muda 20 vezes por segundo, e a caixa ficaria tremendo. O `getFrame()` tem o lugar onde ela é desenhada agora.

```java
scene.box(scene.getFrame().box(target)).fill(0x407AA2F7).outline(2);
scene.text(target.getName(), at.x, at.y + 2.3, at.z, 0.25);   // Vec3 at = scene.getFrame().at(target)
```

## A aparência de uma forma

![fill, outline, glow, light e opacity](images/looks.jpg)

| Chamada | O que faz |
|---|---|
| `.fill(argb)`, `.fill()` | os lados; sem cor, na do client |
| `.outline(argb, width)`, `.outline(width)` | as bordas, em pixels, então com a mesma largura de longe |
| `.glow(pixels)` | luz em volta das bordas |
| `.light()` | brilha em vez de cobrir, como uma lâmpada |
| `.throughWalls()` | aparece também atrás dos blocos |
| `.opacity(part)` | tudo transparente, de 0 a 1 |

Uma forma sem `fill` e sem `outline` não aparece. Juntos, fazem tudo de uma vez: `scene.cube(x, y, z, 1).fill(0x607AA2F7).outline(2).glow(10).throughWalls()`.

## Tudo o que existe

| Forma | |
|---|---|
| `box`, `cube`, `ring`, `line`, `path`, `quad`, `square` (virado para quem vê) | `.fill(argb)`, `.outline(argb, width)`, `.throughWalls()`, `.light()`, `.glow(pixels)` |
| `light(Light.STAR, x, y, z, reach)` | `.colors(a, b)`, `.alpha(..)`, `.age(..)`, `.flat()`, `.turned(..)` |
| `light(Light.WAVE, a, b, c, d)`, `streak`, `ribbon`, `band` | luzes entre cantos, ao longo de uma linha, ou por muitos pontos sem falhas |
| `sides()`, `lines(width)` | cantos livres, cada um com sua cor |
| `text("KO!", x, y, z, size)` | virado para quem vê, ou deitado em um plano com `.facing(plane)`; `.color`, `.shadow(argb, away)`, `.turned`, `.stretched`, [`.font`](TEXT.pt-BR.md) |
| `player(...)` | o modelo de um player em uma cor só |
| `figures()`, depois `.player(player)` ou `.box(box)` | corpos em cores lisas, uma imagem para todos (chams, brilho): `.color(..)`, ou `.hidden(..)` e `.visible(..)` para atrás das paredes e à vista; veja abaixo |
| `lamp(x, y, z, rgb, strength)`, também com um `radius` antes de `rgb` | não aparece, mas ilumina os blocos com o raytracing; vale por um quadro, então peça sempre |
| `shader("example/portal.fsh", x, y, z, reach)`, também entre quatro cantos | um quadrado com um [shader seu](SHADERS.pt-BR.md); `.set(..)`, `.colors(a, b)`, `.flat()`, `.facing(plane)`, `.light()`, `.throughWalls()` |
| `item(stack, x, y, z, size)`, `block(state, x, y, z, size)`, `block(state, pos)` | um item ou bloco do jogo; `.color(argb)`, `.color()` para a cor do client, `.opacity(0.5F)`, `.turned(degrees)`, `.throughWalls()` |
| `model(texture, x, y, z, size, () -> model.renderAll())` | outro modelo do jogo, como um baú; fica pendurado a partir desse ponto, e tem os mesmos `.color`, `.opacity`, `.turned` |
| `textured().texture(t).color(argb).corner(x, y, z, u, v)` | faces com imagens, milhares se preciso (corpos que se desfazem); `.light(packed)`, `.onlyColor()`, `.nearer(distance)` |
| `aura(shape).corner(plane, right, up, out, along, across)` | uma forma de `aura.fsh` em faces que dobram (asas); `.colors`, `.alpha`, `.age` |
| `board(x, y, z, yaw, pitch, pixel, board -> ...)` | um menu do jogo parado no mundo: `board.picture`, `text`, `item`, `count`; `board.color(..)` e `board.opacity(..)` valem para o que vem depois |
| `picture(media, x, y, z, high)` | uma imagem, GIF ou vídeo, veja [Mídia](MEDIA.pt-BR.md) |
| `group(x, y, z, reach, () -> ...)` | várias coisas como uma só, com `.effect`, `.animation` e `.opacity`, veja [Efeitos](EFFECTS.pt-BR.md) |
| `sides().solid()`, também `.above(y)` e `.below(y)` | um corpo de muitas faces que esconde o próprio lado de trás, cortado em uma altura |
| `custom(() -> ...)` | OpenGL seu; pode deixar tudo como quiser. `WorldState.begin()` prepara o estado de sempre |

Tudo o que aparece tem `.animation`, `.effect` e `.opacity`, menos `textured`, `aura` e `custom`: ponha esses em um `group`. Uma `lamp` dentro de um `group` acompanha a animação e a opacidade dele.

## A cor do client

Formas sem cor, e `.color()` de itens, blocos e boards, usam a cor que o `Host` diz: `accent()`, e `second()` para a outra ponta dos gradientes. Um visual com cor fixa a pega com `RenderStyle.color("Module/Visual", 0xFF7AA2F7)`, para que o client possa trocá-la pela cor de destaque.

Uma forma é desenhada quando o efeito termina, na ordem em que foi pedida.

Um efeito que desenha várias coisas sem relação entre si desenha cada uma em `scene.part(owner, () -> ...)`: cada parte tem seu próprio custo, e um erro, mesmo durante o desenho, só tira aquela parte.

## Players em cores lisas

![Chams](images/chams.gif)

```java
Figures chams = scene.figures().armor().item().fill(0.5F).outline();
chams.player(player).hidden(0xFFFF5050).visible(0xFF50FF50).seen(canBeSeen);
```

Todos de um grupo são desenhados em uma imagem só, então partes que se cobrem não somam. `armor()` e `item()` incluem o que os players vestem e seguram. `halo(width, size, strength)` mostra uma linha com luz em volta. `shader("my_chams.fsh").set("uPower", 1.0F)` deixa isso para um shader seu (GLSL 120), que recebe a imagem como `uPicture`, `uPixel` (o tamanho de um pixel), `uTime` e `varying vec2 vUv`; onde `texture2D(uPicture, vUv).a` é 0 não há ninguém, senão é a altura no corpo, de 0.1 nos pés a 1 na cabeça. `entity/chams_gradient.fsh` é um exemplo curto. Sem cor, uma figura usa a do client e só aparece onde está à vista.

## Partículas, idades e movimento

| | |
|---|---|
| `Life.of(seconds)`, `Life.after(delay, seconds)` | a idade de algo: `age()` e `left()` de 0 a 1, `isOver()` |
| `extends Particle` | um lugar, um movimento, um tamanho e uma vida; sobrescreva `fly` para um caminho próprio |
| `Particle.move(all, seconds, drag)` | move todas, igual em qualquer FPS, e tira as velhas |
| `Space.move`, `turn`, `turnAround`, `size` | para modelos que o jogo desenha; dentro de `Space.within(() -> …)` tudo volta ao lugar depois |
| `new StageView(turn, down, far, height).draw(x, y, w, h, scene)` | um pequeno mundo dentro de um menu |

---

← [Primeiro efeito](START.pt-BR.md) · [Na tela](SCREEN.pt-BR.md) →
