# Na tela

[English](SCREEN.md) | **Português** · [Todas as páginas](README.pt-BR.md)

`Screen` é tudo o que existe para desenhar na tela: os efeitos o recebem em `draw2D(Screen screen)`. Menus e classes auxiliares o guardam em um campo, `private static final Screen screen = Screen.get();`.

```java
@Override
public void draw2D(Screen screen) {
    screen.panel(x, y, w, h);
    screen.text(target.getName(), x + 40, y + 5);
    screen.bar(x + 40, y + 42, w - 44, 5, target.getHealth() / target.getMaxHealth());
    screen.entity(target, x + 20, y + 47, 21);
}
```

| Chamada | O que desenha |
|---|---|
| `panel(x, y, panel -> ...)` | um painel do tamanho do conteúdo, veja [Painéis](PANELS.pt-BR.md) |
| `panel`, `frame(x, y, w, h, color, border)`, `rect`, `gradient`, `strip` | fundos; `strip` é a barra no topo de um painel |
| `bar(x, y, w, h, part)`, também com uma cor | quanto algo está cheio, de 0 a 1 |
| `text`, `centered`, `textWidth` | texto |
| `item(stack, x, y, size)`, `picture(texture, x, y, w, h, alpha)` | itens e imagens, também uma parte de uma |
| `picture(media, x, y, w, h)` | uma imagem, GIF ou vídeo de um arquivo ou link, veja [Mídia](MEDIA.pt-BR.md) |
| `group(x, y, w, h, () -> ...)` | várias coisas como uma só, com `.effect`, `.animation` e `.opacity`, veja [Efeitos](EFFECTS.pt-BR.md) |
| `entity(entity, x, feet, size)` | o modelo 3D de um player ou mob, sem o nome; com mais dois números, para onde ele olha |
| `line`, `loop`, `triangle`, `turned`, `arrow` | linhas finas e formas |
| `within(x, y, w, h, () -> ...)`, `scaled`, `inGameUnits` | corta ou redimensiona o que é desenhado ali dentro |
| `moved(x, y, () -> ...)`, `raised(distance, () -> ...)` | o que está dentro começa naquele ponto, ou fica na frente dos itens |
| `inSpace(matrix, () -> ...)` | um painel parado no mundo |
| `overGame(() -> ...)`, `flat`, `withoutDepth`, `gameText`, `gameIcon` | no meio do desenho do próprio jogo: o que substitui uma parte do HUD, dentro dos menus, e com a fonte e os ícones dele |
| `shader`, `shaded`, `custom` | shaders e OpenGL seus |

`screen.at(x, y, z)` diz onde um lugar do mundo está na tela, ou null. `layer()` leva o efeito mais para trás ou para a frente: `HUD` é para janelas, `PICKING` fica acima delas, e `TOP` acima dos menus também, mesmo sem um mundo (notificações).

Um efeito que desenha várias coisas sem relação entre si desenha cada uma em `screen.part(owner, () -> ...)`: cada parte tem seu próprio custo, e um erro só tira aquela. Depois de um erro, `ScreenState` devolve matrizes, corte e opacidade.

## No meio do desenho do jogo

`screen.gameRect`, `gameText` e `gameIcon` desenham nas unidades do jogo, dentro de `screen.overGame` quando substituem uma parte do HUD. Um efeito em `Layer.FINISHED` é chamado quando nada mais será desenhado. Não há eventos para desenhar.

---

← [No mundo](SCENE.pt-BR.md) · [Painéis](PANELS.pt-BR.md) →
