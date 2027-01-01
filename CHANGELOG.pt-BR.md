# Mudanças

[English](CHANGELOG.md) | **Português**

Este é o branch `java-8-lwjgl2`. Ele tem o mesmo que o `main`, sem a segunda placa de vídeo.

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
