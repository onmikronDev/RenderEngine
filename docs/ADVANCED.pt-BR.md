# Avançado

[English](ADVANCED.md) | **Português** · [Todas as páginas](README.pt-BR.md)

## O estilo

`fill()` e `outline(width)` sem cor, e luzes sem cor, usam a do client e mudam com ela. `RenderStyle` também tem o brilho do glow, a largura do blur e a velocidade das animações; são opções para o seu menu. Para o tempo use `move(seconds)`, `RenderStyle.nanos()` ou, para o que se move o tempo todo, `RenderStyle.seconds()`, nunca `System.nanoTime()`, exceto para o que o servidor decide ou o que segue um player (`Follow`, `Smooth.real`).

## Antes de desenhar: `prepare`

`prepare(Frame frame)` é chamado uma vez por quadro, quando a câmera já é conhecida e antes do raytracing e de todo o desenho. Serve para descobrir o que os outros precisam, como onde os players estão na tela, ou para preparar texturas, e não desenha nada. A ordem é aquela em que os efeitos foram ligados. `RenderEngine.start` adiciona o que lê a câmera, então ele vem antes de todos os seus.

## O que o jogo ilumina

Capas, skins em 3D e membros dobrados são desenhados dentro dos modelos do próprio jogo. `ModelMesh.draw(mesh -> mesh.corner(x, y, z, u, v)….side(nx, ny, nz))` desenha essas faces, `ModelMesh.keep` as deixa na placa de vídeo, `ModelMesh.shine` põe luz com um shader por cima, e `Space` diz onde. `Pixels.write` muda uma parte de uma textura, `Pixels.soften` suaviza uma para a distância.

## Shader packs e blocos

- `PackBridge` é a única classe que pergunta ao OptiFine sobre shader packs. Halo e figures comparam a profundidade com um pack também, desde que ele desenhe o mundo no tamanho da janela.
- Um pack pode usar `uniform vec3 engineColor` (a cor de destaque), `uniform vec3 engineTarget` (o alvo do `Host` a partir da câmera, 0 sem alvo) e `uniform float engineHealth` (0 a 1), se o jogo os enviar, veja [Instalação](INSTALL.pt-BR.md#um-para-cada-recurso).
- `BlockStyle` alimenta `world/terrain.vsh/.fsh`: até 16 lâmpadas de `scene.lamp` nos blocos, e vento. O que balança é marcado no alpha dos cantos (252, 250, 248) quando uma seção é montada. Vem desligado, e não funciona com um pack ou raytracing.
- `OwnSky` desenha um céu seu, não com um pack.

---

← [Raytracing](RAYTRACING.pt-BR.md) · [Exemplos](EXAMPLES.pt-BR.md) →
