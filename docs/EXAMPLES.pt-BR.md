# Exemplos de código

[English](EXAMPLES.md) | **Português** · [Todas as páginas](README.pt-BR.md)

Copie um arquivo de [`examples`](../examples) para o seu client e ligue com a linha abaixo dele. O código nos GIFs está encurtado; o completo está no link.

[Primeiro efeito](#primeiro-efeito) · [Todas as formas](#todas-as-formas) · [Tudo da tela](#tudo-da-tela) · [ESP](#esp) · [Chams](#chams) · [Target HUD](#target-hud) · [Animações](#animações) · [Animações suas](#animações-suas) · [Cartão](#cartão) · [Painéis que podem ser movidos](#painéis-que-podem-ser-movidos) · [Efeitos](#efeitos) · [Lista](#lista) · [Marcador de golpe](#marcador-de-golpe) · [Shader seu](#shader-seu) · [Raytracing seu](#raytracing-seu)

## Primeiro efeito

Um anel onde o player cai, passo a passo em [Primeiro efeito](START.pt-BR.md). [`LandingExample.java`](../examples/LandingExample.java)

![Um anel onde o player cai](images/start.gif)

```java
RenderEngine.add(new LandingExample());
```

## Todas as formas

O que existe para o mundo, com o nome. [`ShapesExample.java`](../examples/ShapesExample.java)

![Todas as formas](images/shapes.jpg)

```java
RenderEngine.add(new ShapesExample(x, y, z));
```

## Tudo da tela

O que existe para a tela, com o nome. [`ScreenExample.java`](../examples/ScreenExample.java)

![O que dá para desenhar na tela](images/screen.jpg)

```java
RenderEngine.add(new ScreenExample());
```

## ESP

Caixas através das paredes, e uma moldura na tela com nome, vida e distância. [`EspExample.java`](../examples/EspExample.java)

![ESP](images/esp.gif)

```java
RenderEngine.add(new EspExample());
```

## Chams

Players em cores lisas: verde à vista, vermelho atrás das paredes. [`ChamsExample.java`](../examples/ChamsExample.java)

![Chams](images/chams.gif)

```java
RenderEngine.add(new ChamsExample());
```

## Target HUD

Um painel sobre quem você enfrenta, com modelo, armadura e vida. Depois de um golpe, a vida perdida some devagar. [`TargetHudExample.java`](../examples/TargetHudExample.java)

![Target HUD](images/target-hud.gif)

```java
RenderEngine.add(new TargetHudExample());
```

## Animações

As formas de entrar e sair, lado a lado. [`AnimationsExample.java`](../examples/AnimationsExample.java)

![Animações](images/animations.gif)

```java
RenderEngine.add(new AnimationsExample());
```

## Animações suas

Uma classe que gira e flutua, em um modelo, uma forma e um painel. Cada linha escrita move os três. [`SwordSpin.java`](../examples/SwordSpin.java), [`OwnAnimationExample.java`](../examples/OwnAnimationExample.java)

![Animações suas](images/own-animation.gif)

```java
RenderEngine.add(new OwnAnimationExample(x, y, z));
```

Como funciona está em [Animações](ANIMATIONS.pt-BR.md#3-uma-sua).

## Cartão

Um cartão pequeno sobre quem você olha, que entra e sai. [`CardExample.java`](../examples/CardExample.java)

![Cartão](images/card.gif)

```java
RenderEngine.add(new CardExample());
```

## Painéis que podem ser movidos

Quatro painéis com efeitos e `opacity`. Abra o chat e arraste; o botão direito devolve um ao lugar. [`PanelsExample.java`](../examples/PanelsExample.java)

![Painéis que podem ser movidos](images/movable.gif)

```java
RenderEngine.add(new PanelsExample());
```

## Imagens, GIFs e vídeos

Um em um painel que pode ser movido e como uma tela no mundo. [`MediaExample.java`](../examples/MediaExample.java)

![Imagens, GIFs e vídeos](images/media.gif)

```java
RenderEngine.add(new MediaExample(Media.of("https://example.com/cat.gif"), x, y, z));
```

## Anéis

Vida, fome e experiência como anéis, e um que corre em volta da mira. [`RingExample.java`](../examples/RingExample.java)

```java
RenderEngine.add(new RingExample());
```

## Notificações

Avisa quando o item da mão muda ou o player leva dano. [`NotificationsExample.java`](../examples/NotificationsExample.java)

![Notificações](images/notifications.gif)

```java
RenderEngine.add(new NotificationsExample());
```

## Notificações com visual próprio

Redondas, no canto inferior esquerdo, com um anel para o tempo que falta. [`NotificationLookExample.java`](../examples/NotificationLookExample.java)

![Notificações com visual próprio](images/notification-look.gif)

```java
RenderEngine.add(new NotificationLookExample());
```

## Em um canto

Um painel em cada canto da tela, em cada borda e no meio. [`CornerExample.java`](../examples/CornerExample.java)

```java
RenderEngine.add(new CornerExample());
```

## Texto e fontes

Texto que cabe em uma caixa que muda de tamanho, e outras fontes. [`TextExample.java`](../examples/TextExample.java)

![Texto que cabe](images/text.gif)

```java
RenderEngine.add(new TextExample());
```

## Cores, teclas e fontes para escolher

Um menu com todos os seletores. [`PickersExample.java`](../examples/PickersExample.java)

![Todos os seletores](images/pickers.png)

```java
RenderEngine.add(PickersExample.effect());            // uma vez
mc.displayGuiScreen(new PickersExample());            // abre
```

## Várias coisas com um efeito

Linhas e modelos com luz e contorno em volta do conjunto, com `group`. [`GroupExample.java`](../examples/GroupExample.java)

```java
RenderEngine.add(new GroupExample(x, y, z));
```

## Efeitos

Blur, brilho, gradiente, cor, `opacity`, e uma animação e um efeito próprios, em modelos e formas. [`EffectsExample.java`](../examples/EffectsExample.java), [`SwordSpin.java`](../examples/SwordSpin.java), [`Hologram.java`](../examples/Hologram.java)

![Efeitos](images/effects.gif)

```java
RenderEngine.add(new EffectsExample(x, y, z));
```

## Lista

Linhas que entram deslizando e se juntam quando uma sai. Preencha `names` com o que ela mostra. [`ListExample.java`](../examples/ListExample.java)

![Lista](images/list.gif)

```java
RenderEngine.add(new ListExample());
```

## Marcador de golpe

Um anel onde algo foi atingido. Chame `at(place)` quando acontecer. [`HitExample.java`](../examples/HitExample.java)

![Marcador de golpe](images/hit.gif)

```java
RenderEngine.add(new HitExample());
```

## Shader seu

Um portal com seu próprio shader, `example/portal.fsh`. [`PortalExample.java`](../examples/PortalExample.java)

![Shader seu](images/portal.gif)

```java
RenderEngine.add(new PortalExample(x, y, z));
```

## Raytracing seu

Uma lâmpada que faz sombra, com `example/ray_lamp.fsh`. Precisa do raytracing ligado. [`LampExample.java`](../examples/LampExample.java)

![Raytracing seu](images/lamp.gif)

```java
RenderEngine.add(new LampExample(x, y, z));
```
