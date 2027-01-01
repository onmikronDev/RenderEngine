# Mudanças

[English](CHANGELOG.md) | **Português**

Este é o branch `java-8-lwjgl2`. Ele tem o mesmo que o `main`, sem a segunda placa de vídeo.

## Ainda não lançado

### Novo

- **Exemplo:** `OwnAnimationExample`, uma animação sua em um modelo, uma forma e um painel
- **Exemplos:** `LandingExample`, `ShapesExample` e `ScreenExample`
- **Documentação:** mais completa, com imagens e GIFs em cada página

### Corrigido

- O exemplo de [Primeiro efeito](docs/START.pt-BR.md) nunca mostrava o anel, porque o jogo já esqueceu a queda quando chama o `tick`

## 1.1.0 (01/01/2027)

### Novo

- **`screen.group(..)` e `scene.group(..)`:** várias coisas que se movem e aparecem como uma só, com `.animation(..)`, `.effect(..)` e `.opacity(..)`. Luz e contorno ficam em volta do conjunto, também em volta de um `animatedList`. Veja [Efeitos](docs/EFFECTS.pt-BR.md)
- **Imagens, GIFs e vídeos:** `Media.of(..)` de um arquivo, um link ou do jogo, com `screen.picture(..)`, `scene.picture(..)` e `panel.picture(..)`. Vídeos e WebP precisam do ffmpeg e não têm som. Veja [Mídia](docs/MEDIA.pt-BR.md)
- **`.animation(..)`, `.effect(..)` e `.opacity(..)`** também em `figures`, `ribbon`, `band`, `board` e `player`. Veja [No mundo](docs/SCENE.pt-BR.md)
- **Anéis na tela:** `screen.ring(..)` para progresso, `arc(..)` e `circle(..)`, e `panel.ring(..)`. Veja [Na tela](docs/SCREEN.pt-BR.md)
- **`Notifications`:** avisos curtos que entram e somem sozinhos, com `corner`, `size` e `look` próprios se quiser. Veja [Na tela](docs/SCREEN.pt-BR.md#notificações)
- **`Corner`:** `screen.panel(Corner.TOP_RIGHT, 8, 8, ..)`, também para `screen.group(..)` e notificações. Veja [Na tela](docs/SCREEN.pt-BR.md#em-um-canto-corner)
- **Acentos:** o texto na tela tem ã, ç, é e os outros, e também grego e cirílico
- **`Text`:** texto que cabe no espaço, com `wrap`, `resize` e `autoResize`, em uma linha ou várias. Veja [Texto e fontes](docs/TEXT.pt-BR.md)
- **Qualquer fonte:** `TextFont.of(..)` de um arquivo, um link, do seu client ou do computador, para um texto ou, com `Host.font()`, para tudo. Veja [Texto e fontes](docs/TEXT.pt-BR.md#qualquer-fonte-textfont)
- **Configurações de cor, tecla e fonte:** `ColorSetting`, `KeySetting` e `FontSetting`, com `ColorPicker` em quatro estilos, `KeyPicker` em dois, e `ListPicker` para o seu menu. Toda configuração tem `write()` e `read(..)` para o seu arquivo. Veja [Configurações](docs/SETTINGS.pt-BR.md)
- **Exemplos:** `GroupExample`, `MediaExample`, `RingExample`, `NotificationsExample`, `NotificationLookExample`, `CornerExample`, `TextExample`, `PickersExample`

### Mudou: o que fazer no seu código

- `screen.faded(opacity, drawing)` saiu: use `screen.group(x, y, w, h, drawing).opacity(opacity)`

### Corrigido

- Um painel que é a última coisa dentro de `screen.animated` some junto com o resto
- Um `board` logo depois de uma linha ou caixa não sai mais branco

## 1.0.1 (01/01/2027)

### Novo

- **Efeitos:** `Effects` diz a aparência de algo: `blur`, `glow`, `shadow`, `outline`, `gradient`, `tint` e `opacity`, ou um shader seu. O mesmo serve para painéis, formas, luzes, textos e modelos, com `.effect(..)`. Veja [Efeitos](docs/EFFECTS.pt-BR.md)
- **Animações suas:** estenda `Animations` e sobrescreva `apply`. Prontas e novas: `spin`, `pulse`, `shake`, `then` e `Easing.SPRING`. Com `.animation(..)` em painéis, formas, luzes, textos e modelos. Veja [Animações](docs/ANIMATIONS.pt-BR.md)
- **Painéis** do tamanho do conteúdo, com `row`, `column`, `text`, `bar`, `item` e `entity`. Veja [Painéis](docs/PANELS.pt-BR.md)
- **`movable("nome")`:** o player arrasta um painel com o chat aberto, e ele fica ali depois de reiniciar e em qualquer janela. `Host.movesPanels()` diz quando
- **`.opacity(..)`** em painéis, formas, luzes, textos e modelos, tudo como uma coisa só
- **Raytracing:** neblina volumétrica, pegadas, luz na mão, resolução automática, bordas suaves nos contornos, cantos sombreados, luz pelas folhas, profundidade da água, respingos e ondas
- **Exemplos:** `PanelsExample`, `EffectsExample`, `SwordSpin` e `Hologram`

### Melhor

- O raytracing leva cerca de metade do tempo em High e Ultra: em High, 22,2 ms por quadro em vez de 50,0 (Radeon 680M, 1600x900)
- As poças caem nos buracos e escorrem pelas paredes, e a chuva deixa ondinhas
- As sombras seguem o corpo de players e mobs
- O vidro colorido tinge a luz, e blocos de vidro encostados parecem uma peça só nos reflexos e nas sombras
- Os blocos dão sua cor ao que está em volta; metal e pedra polida têm um brilho fosco
- A documentação tem uma página para cada assunto

### Mudou: o que fazer no seu código

- `Animation` agora é **`Animations`**. Troque o nome; o resto continua igual
- `screen.panel(x, y, w, h)` devolve o painel em vez de nada. As chamadas não precisam mudar

### Corrigido

- O que aparece com animação não fica mais escondido quando o jogo roda a menos de 4 quadros por segundo
- Letras que a fonte não tem aparecem sem o acento em vez de `?`

## 1.0.0 (31/12/2026)

A primeira versão: desenhar no mundo e na tela, raytracing, animações, shaders seus e um guia de instalação.
