# Painéis

[English](PANELS.md) | **Português** · [Todas as páginas](README.pt-BR.md)

Diga o que tem dentro, e o painel fica do tamanho necessário. Com mais uma palavra, o player pode mover.

![Painéis sendo movidos](images/movable.gif)

O código completo está em [`PanelsExample.java`](../examples/PanelsExample.java).

## 1. Um painel

```java
@Override
public void draw2D(Screen screen) {
    screen.panel(10, 100, panel -> {
        panel.text(target.getName());
        panel.bar(target.getHealth() / target.getMaxHealth());
    });
}
```

## 2. Lado a lado

Um `row` coloca as coisas lado a lado, e um `column` uma abaixo da outra. Um pode ficar dentro do outro.

```java
screen.panel(10, 100, panel -> panel.row(row -> {
    row.entity(target, 42);
    row.column(column -> {
        column.text(target.getName());
        column.bar(health);
    });
}));
```

![O que pode ficar em um painel](images/panel-parts.jpg)

| Em um painel | |
|---|---|
| `text(text)`, `text(text, size, argb)` | uma linha |
| `text(Text.of(text).wrap(120))` | texto que cabe no espaço, veja [Texto](TEXT.pt-BR.md) |
| `bar(part)`, `bar(part, argb)` | de 0 a 1, da largura que houver |
| `ring(part, size)`, `ring(part, size, argb)` | o mesmo, como um anel |
| `item(stack)`, `item(stack, size)` | um item; nada se for null |
| `picture(media, w, h)` | uma imagem, GIF ou vídeo, veja [Mídia](MEDIA.pt-BR.md) |
| `entity(entity, high)` | o modelo de um player ou mob |
| `row(row -> ...)`, `column(column -> ...)` | lado a lado, um abaixo do outro |
| `space(size)` | um vazio desse tamanho |
| `custom(w, h, (screen, x, y, w, h) -> ...)` | qualquer outra coisa, desenhada naquele lugar |

## 3. Deixe o player mover: `movable`

```java
screen.panel(10, 100, panel -> panel.text("Combo 5")).movable("combo");
```

- **Mover:** abra o chat e arraste com o botão esquerdo. Perto de uma borda ou do meio ele gruda, e uma linha mostra o meio.
- **Voltar ao lugar:** o botão direito, para o `x, y` do código.
- **Ele fica ali**, também depois de reiniciar. Isso fica em `panels.json` na pasta do `Host`, com o nome que você deu, então cada painel precisa do seu.
- **Qualquer janela:** ele mantém a distância até a borda mais próxima ou o meio, então fica certo em qualquer tamanho.

Ele pode ser movido com o chat aberto. Para usar um menu seu no lugar, diga isso no seu `Host`:

```java
@Override
public boolean movesPanels() {
    return Minecraft.getMinecraft().currentScreen instanceof MyHudEditor;
}
```

## 4. Deixe bonito

```java
private final Animations card = Animations.of(0.3F).fade().slide(0, 8);
private final Effects glass = Effects.of().blur(12).glow(10);

screen.panel(10, 100, panel -> panel.text("Combo 5"))
        .movable("combo").animation(card).effect(glass).opacity(0.8F);
```

![Painéis com efeitos](images/panel-looks.jpg)

`opacity` deixa tudo transparente como uma coisa só, com o texto e os itens. Mais em [Animações](ANIMATIONS.pt-BR.md) e [Efeitos](EFFECTS.pt-BR.md).

## Bom saber

- `panel(Corner.TOP_RIGHT, 8, 8, panel -> ...)` fica em um canto da tela, veja [Na tela](SCREEN.pt-BR.md#em-um-canto-corner).
- `panel(x, y, w, h)` tem o tamanho que você quiser e também faz tudo isso. Só que o que você desenha por cima depois não se move junto, então coloque as coisas dentro com `panel -> ...`.
- Diga o que um painel faz logo depois de pedir, antes de desenhar outra coisa.

---

← [Na tela](SCREEN.pt-BR.md) · [Texto e fontes](TEXT.pt-BR.md) →
