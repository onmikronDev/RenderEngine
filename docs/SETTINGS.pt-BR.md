# Configurações: cores, teclas e fontes

[English](SETTINGS.md) | **Português** · [Todas as páginas](README.pt-BR.md)

Uma configuração guarda um valor que o player escolhe. Um seletor (`Picker`) mostra esse valor no seu menu.

![Todos os seletores](images/pickers.png)

| Configuração | O que guarda | Seletor |
|---|---|---|
| `BooleanSetting`, `NumberSetting`, `ModeSetting` | ligado ou desligado, um número, um de vários nomes | `ListPicker` para os modos |
| `ColorSetting` | uma cor, que pode ser arco-íris | `ColorPicker` |
| `KeySetting` | uma tecla ou botão do mouse | `KeyPicker` |
| `FontSetting` | uma fonte | `ListPicker` |

## Cor

```java
private final ColorSetting color = new ColorSetting("Color", 0xFF7AA2F7);   // .opaque() para uma sem transparência

screen.rect(x, y, 20, 20, this.color.get());   // peça em todo quadro, porque o arco-íris se move
```

`new ColorPicker(color, ColorPicker.Style.WHEEL)` tem quatro estilos:

| Estilo | O que é |
|---|---|
| `SQUARE` | uma área de pálido a forte e de claro a escuro, e uma barra com todas as cores |
| `WHEEL` | a mesma área dentro de um anel de cores |
| `SLIDERS` | uma barra para vermelho, uma para verde e uma para azul |
| `PALETTE` | 96 cores para clicar |

Todos têm a barra de transparência, o código da cor, que dá para digitar depois de clicar nele, e a chave do arco-íris. O botão direito volta para a cor inicial.

## Tecla

```java
private final KeySetting key = new KeySetting("Key", Keyboard.KEY_R);   // KeySetting.NONE para nenhuma

if (this.key.is(apertada)) { toggle(); }   // onde o jogo diz qual tecla foi apertada
if (this.key.isDown()) { zoom(); }         // enquanto está apertada
```

`new KeyPicker(key)` é um campo que, depois de um clique, pega a próxima tecla ou botão do mouse. `KeyPicker.Style.KEYBOARD` tem embaixo um teclado para clicar. Esc ou o botão direito tira a tecla.

## Fonte

```java
private static final FontSetting FONT = new FontSetting("Font");

@Override
public TextFont font() {   // no seu Host: tudo fica nessa fonte
    return FONT.get();
}
```

`new ListPicker(FONT)` lista a fonte da engine, a do jogo, as que estão em `renderengine/fonts` e as do computador. Depois de um clique em "Search...", só aparece o que tem as letras digitadas. Mais em [Texto e fontes](TEXT.pt-BR.md).

## Um seletor no seu menu

Guarde em um campo, desenhe no `draw2D` e passe o que o player faz:

```java
private final ColorPicker picker = new ColorPicker(color);

picker.draw(screen, x, y, 120, screen.mouseX(), screen.mouseY());   // 120 de largura; picker.height(120) diz a altura
picker.press(screen.mouseX(), screen.mouseY(), button);             // mouseClicked
picker.release();                                                   // mouseReleased
picker.wheel(screen.mouseX(), screen.mouseY(), 1);                  // para cima, ou -1 para baixo
if (picker.type(typed, key)) { return; }                            // keyTyped, antes de o Esc fechar o menu
```

As posições são nas unidades da interface, como em todo o `Screen`; `screen.mouseX()` e `mouseY()` também. Para um seletor seu, estenda `Picker`.

## Salvar

Toda configuração sabe se escrever e se ler:

```java
json.add(setting.getName(), setting.write());
setting.read(json.get(setting.getName()));   // lança uma RuntimeException para o que não der para ler
```

O código inteiro de um menu está em [`PickersExample.java`](../examples/PickersExample.java).

---

← [Texto e fontes](TEXT.pt-BR.md) · [Mídia](MEDIA.pt-BR.md) →
