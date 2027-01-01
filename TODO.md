# TODO

## Passar para a biblioteca

- [ ] Vidro e vidro fino virando uma peça só. Hoje está só no `stripped-1.8.9`: `joinGlass` e `mirrored` em `BlockModelRenderer.java`, e as texturas em `assets/minecraft/mcpatcher` e `assets/minecraft/textures/mcpatcher`
  - [ ] Lógica e texturas aqui, como opção
  - [ ] Uma chamada pequena no jogo, em `install/stripped-1.8.9.patch` e em `docs/INSTALL`

## HUD

- [ ] `movable()`: redimensionar com o mouse e alinhar com outros painéis
- [ ] Recorte (`within`) certo em painel girado

## Animações e efeitos

- [ ] Animação e efeito na espada da mão (precisa de uma chamada nova no patch do jogo)
- [ ] Efeitos com shader pack ligado

## Formas na tela (`Screen`)

- [ ] `gradient()` com cantos redondos
- [ ] Gráfico de linha
- [ ] Imagem redonda

## Peças prontas

- [ ] Barra de vida com rastro do dano (hoje só em `TargetHudExample`)
- [ ] Número que rola quando muda

## Mundo

- [ ] Rastro que segue uma entidade
- [ ] Emissor de partículas

## Documentação

- [ ] Opções novas: resolução automática, luz e poças mais baratas, luz na mão, pegadas e fog
- [ ] Exemplo de Keystrokes

## Testar

- [ ] Pegadas molhadas e na lama
- [ ] Luz na mão de outros jogadores
- [ ] Servidores, Windows e PC com duas placas de vídeo
- [ ] Pontinhos no vidro com a resolução automática em 50%
