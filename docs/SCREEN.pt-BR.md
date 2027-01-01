# Na tela

[English](SCREEN.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`Screen` é tudo o que existe para desenhar na tela: os efeitos o recebem em `draw2D(Screen screen)`. Menus e classes auxiliares o guardam em um campo, `private static final Screen screen = Screen.get();`.

```java
@Override
public void draw2D(Screen screen) {
    screen.panel(x, y, w, h);
    screen.text(target.getName(), x + 40, y + 5);
    screen.bar(x + 40, y + 42, w - 44, 5, target.getHealth() / target.getMaxHealth());
    screen.entity(target, x + 20, y + 47, 21);
}
```

![O que dá para desenhar na tela](images/screen.jpg)

Esta imagem é o [`ScreenExample.java`](../examples/ScreenExample.java).

## Onde fica

`0, 0` é o canto superior esquerdo, `x` vai para a direita e `y` para baixo, até `screen.width()` e `screen.height()`. A unidade é a da interface, não o pixel: o que você desenha mantém o tamanho em qualquer janela e escala de GUI do player.

| Para | Chame |
|---|---|
| um canto, uma borda ou o meio | [`Corner`](#em-um-canto-corner), que faz a conta por você |
| o meio, na mão | `screen.width() / 2`, `screen.height() / 2` |
| acima de um player | `Screen.Spot at = screen.at(x, y, z)`; null quando está atrás de quem vê |
| a largura de um texto | `screen.textWidth(text, 10)` |

O que é desenhado depois fica na frente. Para várias coisas juntas, use um [painel](PANELS.pt-BR.md): ele sabe o próprio tamanho e coloca cada uma no lugar.

## Tudo o que existe

| Chamada | O que desenha |
|---|---|
| `panel(x, y, panel -> ...)` | um painel do tamanho do conteúdo, veja [Painéis](PANELS.pt-BR.md) |
| `panel(Corner.TOP_RIGHT, 8, 8, panel -> ...)` | o mesmo em um canto, veja [`Corner`](#em-um-canto-corner) |
| `panel`, `frame(x, y, w, h, color, border)`, `rect`, `gradient`, `strip` | fundos; `strip` é a barra no topo de um painel |
| `bar(x, y, w, h, part)`, também com uma cor | quanto algo está cheio, de 0 a 1 |
| `ring(x, y, radius, width, part)`, também com uma cor | o mesmo, como um anel em volta de `x, y`, por exemplo para um cooldown |
| `arc(x, y, radius, width, degrees, sweep, argb)` | uma parte de um anel com pontas redondas, a partir de `degrees` no sentido horário, contando do topo |
| `circle(x, y, radius, argb)` | um círculo cheio |
| `text`, `centered`, `textWidth` | texto |
| `text(Text.of(..), x, y)` | texto que cabe no espaço, em várias linhas ou em outra fonte, veja [Texto](TEXT.pt-BR.md) |
| `mouseX()`, `mouseY()` | onde está o mouse, para menus, veja [Configurações](SETTINGS.pt-BR.md) |
| `item(stack, x, y, size)`, `picture(texture, x, y, w, h, alpha)` | itens e imagens, também uma parte de uma |
| `picture(media, x, y, w, h)` | uma imagem, GIF ou vídeo de um arquivo ou link, veja [Mídia](MEDIA.pt-BR.md) |
| `group(x, y, w, h, () -> ...)` | várias coisas como uma só, com `.effect`, `.animation` e `.opacity`, veja [Efeitos](EFFECTS.pt-BR.md) |
| `entity(entity, x, feet, size)` | o modelo 3D de um player ou mob, sem o nome; com mais dois números, para onde ele olha |
| `line`, `loop`, `triangle`, `turned`, `arrow` | linhas finas e formas |
| `within(x, y, w, h, () -> ...)`, `scaled`, `inGameUnits` | corta ou redimensiona o que é desenhado ali dentro |
| `moved(x, y, () -> ...)`, `raised(distance, () -> ...)` | o que está dentro começa naquele ponto, ou fica na frente dos itens |
| `inSpace(matrix, () -> ...)` | um painel parado no mundo |
| `overGame(() -> ...)`, `flat`, `withoutDepth`, `gameText`, `gameIcon` | no meio do desenho do próprio jogo: o que substitui uma parte do HUD, dentro dos menus, e com a fonte e os ícones dele |
| `shader`, `shaded`, `custom` | shaders e OpenGL seus |

`screen.at(x, y, z)` diz onde um lugar do mundo está na tela, ou null. `layer()` leva o efeito mais para trás ou para a frente: `HUD` é para janelas, `PICKING` fica acima delas, e `TOP` acima dos menus também, mesmo sem um mundo (notificações).

Um efeito que desenha várias coisas sem relação entre si desenha cada uma em `screen.part(owner, () -> ...)`: cada parte tem seu próprio custo, e um erro só tira aquela. Depois de um erro, `ScreenState` devolve matrizes, corte e opacidade.

## Anéis

![Anéis](images/rings.gif)

```java
screen.ring(x, y, 14, 2, part);                            // em volta de x, y: raio 14, largura 2, cheio em 1
screen.arc(x, y, 18, 1, turning * 360, 90, 0x80FFFFFF);    // um quarto que corre em volta dele
panel.ring(health, 24, 0xFFFF5060);                        // em um painel, com tamanho 24
```

Servem para o que acaba ou enche: um cooldown, a vida, um combo. O código completo está em [`RingExample.java`](../examples/RingExample.java).

## Em um canto: `Corner`

![Todos os cantos](images/corners.jpg)

`Corner` mantém algo em um canto, em uma borda ou no meio, em qualquer tamanho de janela. A biblioteca sabe o tamanho final do painel, então ele também fica certo do lado direito.

```java
screen.panel(Corner.TOP_RIGHT, 8, 8, panel -> panel.text("120 FPS")).movable("fps");
screen.group(Corner.BOTTOM, 0, 30, 120, 40, (x, y) -> { ... });       // desenhado a partir de x, y
Screen.Spot spot = screen.at(Corner.CENTER, 0, 20, w, h);             // só o lugar, para qualquer outra coisa
notes.corner(Corner.TOP_LEFT);                                        // notificações
```

Existem `TOP_LEFT`, `TOP`, `TOP_RIGHT`, `LEFT`, `CENTER`, `RIGHT`, `BOTTOM_LEFT`, `BOTTOM` e `BOTTOM_RIGHT`. Os dois números são a distância das bordas; onde ele fica no meio, movem para a direita e para baixo. O código completo está em [`CornerExample.java`](../examples/CornerExample.java).

## Notificações

`Notifications` são avisos curtos no canto inferior direito, ou em outro. Eles somem sozinhos, e os outros abrem espaço para um novo.

![Notificações](images/notifications.gif)

```java
private final Notifications notes = new Notifications();

RenderEngine.add(this.notes);                            // uma vez
this.notes.show("Fly", "ligado");                        // por 3 segundos
this.notes.show("Dano", "4 HP", 0xFFFF5060, 2);          // com cor e segundos próprios
```

`.animation(..)` e `.effect(..)` dizem como cada um entra e a aparência dele. O código completo está em [`NotificationsExample.java`](../examples/NotificationsExample.java).

O lugar, o tamanho e o visual podem ser seus. O resto, como o tempo e a ordem na fila, continua com a biblioteca:

![Notificações com visual próprio](images/notification-look.gif)

```java
private final Notifications notes = new Notifications()
        .corner(Corner.TOP_RIGHT)
        .size(140, 30)                                                       // 0 na largura: do tamanho do texto
        .look((screen, note, x, y, w, h) -> {
            screen.frame(x, y, w, h, 8, 0xC0101218, 1, note.color());
            screen.ring(x + 15, y + 15, 9, 2, note.left(), note.color());    // o tempo que falta
            screen.text(note.title(), x + 30, y + 4);
            screen.text(note.text(), x + 30, y + 16, 8, 0xFFB8BCC8);
        });
```

Um `look` pode desenhar tudo o que o `screen` tem, como uma imagem, um item ou um shader. [`NotificationLookExample.java`](../examples/NotificationLookExample.java) tem um.

## No meio do desenho do jogo

`screen.gameRect`, `gameText` e `gameIcon` desenham nas unidades do jogo, dentro de `screen.overGame` quando substituem uma parte do HUD. Um efeito em `Layer.FINISHED` é chamado quando nada mais será desenhado. Não há eventos para desenhar.

---

← [No mundo](SCENE.pt-BR.md) · [Painéis](PANELS.pt-BR.md) →
