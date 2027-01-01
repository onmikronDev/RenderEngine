# Efeitos

[English](EFFECTS.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`Effects` diz a aparência de algo. O mesmo serve para um painel, uma forma, uma luz, um texto e um modelo.

![Efeitos](images/effects.gif)

O código completo está em [`EffectsExample.java`](../examples/EffectsExample.java).

## 1. Um pronto

```java
private final Effects glass = Effects.of().blur(12).glow(10);

screen.panel(10, 100, panel -> panel.text("Combo 5")).effect(glass);
scene.box(box).fill(0x40FFFFFF).effect(glass);
scene.item(sword, x, y, z, 1).effect(glass);
```

| Chamada | O que faz |
|---|---|
| `blur(size)` | mostra borrado o que está atrás |
| `glow(size)`, `glow(argb, size)` | luz em volta, na cor do client se não houver outra |
| `shadow(size)`, `shadow(argb, size)` | uma sombra suave em volta |
| `outline(width)`, `outline(argb, width)` | uma linha em volta |
| `gradient(top, bottom)` | colore de cima a baixo; em um painel, só o fundo atrás do texto |
| `tint(argb)` | colore tudo, tanto quanto o alpha diz |
| `opacity(part)` | transparente, com a luz e o blur |

Os tamanhos são em pixels.

## 2. Transparente: `opacity`

```java
screen.panel(10, 100, panel -> panel.item(sword).text("HUD")).opacity(0.5F);
scene.cube(x, y, z, 1).fill().outline(2).glow(8).opacity(0.5F);
scene.text("KO!", x, y, z, 0.3).opacity(0.5F);
scene.item(sword, x, y, z, 1).opacity(0.5F);
```

![De 1 a 0.25](images/opacity.jpg)

De 0, que não aparece, a 1. Tudo fica transparente como uma coisa só, então o que se cobre ali dentro não aparece através. Soma com o fade de uma animação.

- `.opacity(..)` na própria coisa é o mais simples.
- `Effects.of().opacity(..)` é para uma aparência em muitas coisas.
- `surface.opacity(..)` em `apply` é para uma que muda o tempo todo.
- `pose.opacity(..)` é o mesmo em uma [animação](ANIMATIONS.pt-BR.md).

## 3. Várias coisas como uma só: `group`

Luz, sombra e contorno ficam em volta do conjunto, não de cada coisa. À esquerda, a linha passa também entre a espada e o bloco:

![Cada um com o seu, e como um grupo](images/group.jpg)

```java
screen.group(x, y, w, h, () -> {
    screen.rect(x, y, 60, 12, 0x90101218);
    screen.text("speed", x + 4, y + 1);
    screen.rect(x, y + 12, 40, 12, 0x90101218);
    screen.text("fly", x + 4, y + 13);
}).effect(glass).animation(anim).opacity(0.8F);

scene.group(x, y, z, 1.5, () -> {
    scene.block(state, x, y - 0.5, z, 0.7);
    scene.item(sword, x, y + 0.5, z, 1);
}).effect(glass);
```

- Na tela, diga onde fica o conjunto; no mundo, o meio dele e até onde ele vai a partir dali, em blocos. O que fica muito fora é cortado.
- Texto, imagem, item e barra não têm `.effect(..)` próprio: coloque-os em um grupo.
- Texto sobre um fundo não ganha contorno, pois não há nada livre em volta dele.
- Pode conter um `animatedList`, e o contorno acompanha as linhas. Um grupo pode ficar dentro de outro.

Código: [`GroupExample.java`](../examples/GroupExample.java)

## 4. Um seu

Estenda `Effects` e sobrescreva `apply`. O que nunca muda vai no construtor:

```java
public final class Hologram extends Effects {
    public Hologram() {
        glow(0xFF40E0FF, 10);
    }

    @Override
    protected void apply(Surface surface, Moment now) {
        surface.shader("example/hologram.fsh", values -> values.color("uHologram", 0xFF40E0FF));
        surface.opacity(0.85F + 0.15F * (float) Math.sin(now.seconds() * 3));
    }
}
```

```java
scene.item(sword, x, y, z, 1).effect(new Hologram());

Effects.of(new Hologram()).blur(12);      // o seu, e mais
Effects.of(glass, new Hologram());        // vários ao mesmo tempo; os últimos ganham
```

`surface` tem tudo que `Effects` tem, e `shader`.

## 5. Com um shader

Um arquivo em `assets/renderengine/shaders`. Ele recebe o que foi desenhado e devolve o que aparece:

```glsl
#version 120
uniform sampler2D uPicture;   // o que foi desenhado
uniform float uTime;          // segundos
varying vec2 vUv;             // 0 a 1

void main() {
    vec4 was = texture2D(uPicture, vUv);
    gl_FragColor = was * (0.8 + 0.2 * sin(vUv.y * 400.0 - uTime * 6.0));
}
```

- As cores vêm multiplicadas pelo alpha, na imagem e no que ele devolve.
- Ele também recebe `uPixel`, o tamanho de um pixel, e `uColor`, a cor do client, se declarar.
- Valores seus: `surface.shader("my.fsh", values -> values.set("uPower", 2))`.
- [`hologram.fsh`](../src/main/resources/assets/renderengine/shaders/example/hologram.fsh) é um mais longo.

## Bom saber

- Um efeito custa cerca de 0,1 ms de placa de vídeo por coisa pequena em 1600x900 (RTX 3060), e até uns 0,5 em uma grande. Atrás de quem vê, não custa nada ali.
- `.glow()` e `.outline()` da própria forma custam menos, e um efeito na cor do client usa esses.
- Nos reflexos nada é borrado. Com shader packs, tudo aparece como se não tivesse efeito.
- O que é cortado com `within` em um painel girado pode ficar cortado errado.

---

← [Animações](ANIMATIONS.pt-BR.md) · [Seus shaders](SHADERS.pt-BR.md) →
