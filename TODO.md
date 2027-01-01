# TODO

## Passar para a biblioteca

- [ ] Vidro e vidro fino virando uma peça só. Hoje está só no `stripped-1.8.9`: `joinGlass` e `mirrored` em `BlockModelRenderer.java`, e as texturas em `assets/minecraft/mcpatcher` e `assets/minecraft/textures/mcpatcher`
  - [ ] Lógica e texturas aqui, como opção
  - [ ] Uma chamada pequena no jogo, em `install/stripped-1.8.9.patch` e em `docs/INSTALL`

## HUD

- [ ] `movable()`: redimensionar com o mouse e alinhar com outros painéis
- [ ] Recorte (`within`) certo em painel girado

## Animações e efeitos

- [ ] Letras com acento na fonte (hoje "painéis" aparece como "paineis"; o atlas só tem ASCII)
- [ ] Animação e efeito na espada da mão (precisa de uma chamada nova no patch do jogo)
- [ ] Efeitos com shader pack ligado

## Formas na tela (`Screen`)

- [ ] Círculo, arco e anel de progresso
- [ ] `gradient()` com cantos redondos
- [ ] Gráfico de linha
- [ ] Imagem redonda
- [ ] Texto em várias linhas

## Peças prontas

- [ ] Notificações em fila
- [ ] Barra de vida com rastro do dano (hoje só em `TargetHudExample`)
- [ ] Número que rola quando muda
- [ ] Opções de cor e de tecla em `setting`

## Mundo

- [ ] Rastro que segue uma entidade
- [ ] Emissor de partículas

## Documentação

- [ ] Opções novas: resolução automática, luz e poças mais baratas, luz na mão, pegadas e fog
- [ ] Exemplos de Keystrokes e de anel de cooldown

## Testar

- [ ] Pegadas molhadas e na lama
- [ ] Luz na mão de outros jogadores
- [ ] Servidores, Windows e PC com duas placas de vídeo
- [ ] Pontinhos no vidro com a resolução automática em 50%
