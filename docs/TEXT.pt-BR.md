# Texto e fontes

[English](TEXT.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`screen.text("Oi", x, y)` e `panel.text("Oi")` bastam para uma linha. `Text` é para o texto que precisa caber em um espaço, ter várias linhas ou uma fonte própria.

![Texto que cabe](images/text.gif)

## Texto que cabe: `Text`

O mesmo texto na mesma caixa, cada vez com uma chamada diferente:

![Texto que cabe na caixa](images/text-fit.jpg)

```java
panel.text(Text.of(mensagem).wrap(120));                  // continua na linha de baixo
panel.text(Text.of(nome).resize(80));                     // uma linha, menor se precisar
screen.text(Text.of(titulo).autoResize(160, 40), x, y);   // o maior que couber ali
```

| Chamada | O que faz |
|---|---|
| `wrap(largura)` | continua na linha de baixo; as letras mantêm o tamanho |
| `resize(largura)` | fica em uma linha e diminui até caber, nunca aumenta |
| `autoResize(largura, altura)` | o maior que couber ali, em quantas linhas precisar |
| `size(tamanho)`, `color(argb)` | sem eles, 10 e a cor do tema |
| `centered()`, `right()` | onde cada linha fica dentro da largura |
| `font(fonte)` | uma fonte só para ele, veja abaixo |
| `width()`, `height()`, `size()`, `lines()` | como ficou |

Ele também quebra em cada `\n`. As letras não ficam menores que 4; o que não couber nem assim termina com "...".

A fonte da própria engine tem acentos (ã, ç, é), grego e cirílico.

## Qualquer fonte: `TextFont`

![Qualquer fonte](images/fonts.jpg)

```java
TextFont.of("Comic Sans MS")                     // instalada neste computador
TextFont.of("fonts/minha.ttf")                   // um arquivo, a partir da pasta do jogo
TextFont.of("https://exemplo.com/minha.otf")     // um link
TextFont.of(new ResourceLocation("meuclient", "fonts/minha.ttf"))   // dentro do seu client
TextFont.MINECRAFT                               // a do jogo
TextFont.STANDARD                                // a da engine, Google Sans
```

Para um texto:

```java
screen.text(Text.of("Oi").font(TextFont.of("Serif")), x, y);
scene.text("KO!", x, y, z, 0.5).font(TextFont.of("Serif"));
```

Para tudo, no seu `Host`:

```java
@Override
public TextFont font() {
    return FONT.get();
}
```

`FONT` pode ser uma `FontSetting`, com a qual o player escolhe a fonte, veja [Configurações](SETTINGS.pt-BR.md#fonte). Painéis, listas e notificações acompanham sozinhos.

## Bom saber

- Funcionam `.ttf`, `.otf` e `.ttc`. `Serif`, `SansSerif` e `Monospaced` existem em todo computador.
- Os arquivos são procurados na pasta do jogo e depois em `renderengine/fonts`, onde o player pode pôr os dele.
- A fonte é lida em uma thread própria. Até chegar, ou se não der para ler, o texto usa a fonte da engine; `isReady()` e `error()` dizem o que houve.
- Uma letra que a fonte não tem vira "?" na tela; no mundo ela vem da fonte do jogo.
- No mundo, `TextFont.MINECRAFT` é a fonte da engine.
- Uma fonte distribuída junto com o seu client precisa de uma licença que permita isso.

O código inteiro está em [`TextExample.java`](../examples/TextExample.java).

---

← [Painéis](PANELS.pt-BR.md) · [Configurações](SETTINGS.pt-BR.md) →
