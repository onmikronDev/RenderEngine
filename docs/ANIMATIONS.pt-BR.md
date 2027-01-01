# Animações

[English](ANIMATIONS.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`Animations` diz como algo se move. Guarde uma em um campo para cada coisa que entra e sai sozinha.

![Animações](images/animations.gif)

## 1. Algo entra

```java
private final Animations card = Animations.of(0.3F).fade().slide(0, 8);   // 0,3 segundos

screen.panel(10, 100, panel -> panel.text("Combo 5")).animation(card);
scene.box(box).fill().animation(card);
scene.item(sword, x, y, z, 1).animation(card);
```

A coisa entra quando é desenhada pela primeira vez.

## 2. E sai

Diga com `show` se ela deve estar ali, e continue desenhando até sumir. `show(what)` devolve o que desenhar, e na saída é o último:

```java
EntityLivingBase shown = card.show(target);   // null: sai
if (shown != null) {
    screen.panel(10, 100, panel -> panel.text(shown.getName())).animation(card);
}
```

![Cartão](images/card.gif)

O código completo está em [`CardExample.java`](../examples/CardExample.java).

## 3. Uma sua

Estenda `Animations` e sobrescreva `apply`. A mesma classe gira um modelo, uma forma e um painel:

![Uma animação sua](images/own-animation.gif)

```java
public final class SwordSpin extends Animations {
    public SwordSpin() {
        super(0.3F);      // a entrada e a saída
        fade();
    }

    @Override
    protected void apply(Pose pose, Moment now) {
        pose.turnY(now.seconds() * 120);
        pose.move(0, (float) Math.sin(now.seconds() * 2.5F) * 0.1F);
    }
}
```

```java
scene.item(sword, x, y, z, 1).animation(new SwordSpin());
screen.panel(10, 100, panel -> panel.item(sword)).animation(new SwordSpin());

Animations.of(new SwordSpin()).slide(0, 8);      // a sua, e mais
Animations.of(card, new SwordSpin());            // várias ao mesmo tempo
```

| Em `apply` | |
|---|---|
| `pose.move(x, y)`, `move(x, y, z)` | na tela em unidades da interface com y para baixo, no mundo em blocos com y para cima |
| `pose.turn(degrees)` | sentido horário na tela, como um carrossel no mundo |
| `pose.turnX`, `turnY`, `turnZ` | em volta de um eixo |
| `pose.size(times)`, `size(x, y, z)`, `opacity(times)` | maior ou menor, transparente |
| `pose.around(x, y, z)` | o ponto em volta do qual gira, visto do meio, como o cabo de uma espada |
| `now.seconds()`, `now.value()` | o tempo desde que entrou, e quanto já entrou, de 0 a 1 |

Não guarde nada em campos: `apply` é chamado em cada quadro e para cada coisa, e tudo que ele precisa está em `now`. Um erro nele desliga só o efeito que o usa, e fica no log.

## Tudo o que existe

**Como entra e sai**

| Chamada | O que faz |
|---|---|
| `fade()`, `slide(x, y)`, `grow()`, `grow(from)`, `unfold()` | como entra, combinando à vontade; `unfold` abre a partir da borda de cima |
| `ease(Easing)` | `OUT_CUBIC` se você não disser outra; `OUT_BACK` passa um pouco do ponto e volta |
| `out(seconds)` | o que vem depois vale só para a saída, que sem isso é a entrada ao contrário. Ali o easing corre de trás para a frente |
| `hold(seconds)` | quanto tempo o que foi tocado fica antes de sair |
| `.after(seconds)` | espera antes de começar, para partes em sequência; depois de `out`, para a saída |
| `.forward()` | começa a saída como a entrada em vez de ao contrário, e sempre leva o tempo todo |
| `Animations.smooth(speed)` | entra e sai rápido no começo e depois mais devagar, como um HUD |
| `ease(Easing.SPRING)` | balança em volta do destino |

**O que faz enquanto está ali**

| Chamada | O que faz |
|---|---|
| `spin(degrees)` | gira o tempo todo, esse tanto por segundo |
| `pulse(amount, seconds)` | cresce e diminui o tempo todo; `0.1F` é um décimo |
| `shake(far, seconds)` | treme ao entrar, cada vez menos |
| `then(next)` | aquela depois que esta entrou e o `hold` dela acabou: `Animations.of(0.3F).grow().then(Animations.of(1).spin(90))` |

**Várias coisas, listas e lugares**

`.animation(..)` é para uma coisa. Para várias que se movem como uma só, para listas e para o que aparece uma vez:

| Chamada | O que faz |
|---|---|
| `screen.animated(anim, what, x, y, w, h, t -> ...)` | mostra `what`; na saída `t` é o último, então nunca é null |
| `screen.animated(anim, true or false, x, y, w, h, () -> ...)` | o mesmo sem dados |
| `screen.animatedList(anim, list, x, y, w, rowHeight, t -> ...)` | linhas que entram e saem uma a uma e deslizam até o novo lugar, cada uma desenhada em 0, 0. Diferenciadas por `equals`. Devolve a altura atual da lista, para um painel em volta |
| `anim.play(what)`, depois `screen.animated(anim, x, y, w, h, t -> ...)` | mostra uma vez e sai sozinho; vários podem estar em andamento ao mesmo tempo (64) |
| `scene.animated(anim, what, t -> place, t -> ...)` | no mundo; `grow` é em torno desse lugar, `slide(x, y, z)` em blocos com y para cima |
| `scene.animated(anim, true or false, x, y, z, () -> ...)` | o mesmo sem dados |
| `scene.animated(anim, place -> ...)` | no mundo, todos os lugares que foram tocados; para outras coisas `(Hit hit) -> hit.place(), hit -> ...` |
| `screen.group(x, y, w, h, () -> ...)`, `scene.group(x, y, z, reach, () -> ...)` | várias coisas como uma só, que entra sozinha quando é desenhada, com `.animation`, `.effect` e `.opacity`; veja [Efeitos](EFFECTS.pt-BR.md#3-várias-coisas-como-uma-só-group) |

![Lista](images/list.gif)

![Marca de acerto](images/hit.gif)

Código: [`ListExample.java`](../examples/ListExample.java), [`HitExample.java`](../examples/HitExample.java).

**Mover outra coisa junto**

| Chamada | O que faz |
|---|---|
| `show(boolean)`, `value()`, `mix(a, b)`, `isVisible()`, `finish()` | para mover outra coisa com ela, como um valor de um shader |
| `value(later)` | o valor para uma parte que vem tantos segundos depois, como as linhas de uma lista |
| `at(age)` | a aparência de algo tocado com `play` nessa idade, para o que controla o próprio tempo, como partículas |

**Números que deslizam: `Smooth`**

| Chamada | O que faz |
|---|---|
| `new Smooth(speed).to(value)` | um número que desliza até onde deve estar |
| `new Smooth(speed, start)`, `aim(value)` + `next()`, `jump(value)` | começa ali; define o alvo em um lugar e move em outro; chega na hora |
| `new Smooth(speed).back(other)` | outra velocidade quando o número diminui |
| `Smooth.real(speed, start)` | o mesmo para o que segue o jogo: não muda com a velocidade das animações |

## Bom saber

- Chame `animated` em todo quadro, também quando nada é mostrado, ou ele não consegue sair.
- Ela inverte de onde está, controla o próprio tempo e segue a velocidade das animações do estilo. Uma pode ficar dentro de outra.
- Tudo fica transparente como uma coisa só, também luz, shaders, `custom` e o que o jogo desenha; não multiplique o alpha você mesmo. `Fade` guarda o que havia antes e o põe de volta sobre o desenho, no tanto que falta. É feito para valer também com shader packs, o que ainda não foi testado.
- No mundo, brilho, lâmpadas e reflexos acompanham. `unfold` não faz nada ali. Para `figures` use só `fade`, ou elas saem de cima dos players; `above` e `below` se movem com o resto.
- Durante o fade, um grupo no mundo custa cerca de 0,02 ms (RTX 3060); inteiro, nada.
- O que muda no próprio `t` durante a saída, como a vida de uma entidade, continua mudando: dê uma cópia se não deve mudar.
- `within` e `inGameUnits` funcionam dentro de `moved`, `scaled` e `animated`.

---

← [Mídia](MEDIA.pt-BR.md) · [Efeitos](EFFECTS.pt-BR.md) →
