# Como criar efeitos

[English](RENDER.md) | **Português**

Tudo o que aparece é um `RenderEffect` (`dev.onmikron.renderEngine`). Um efeito diz **o que** desenha. O `RenderEngine` faz o resto: OpenGL, ordem, erros, reflexos na água, Ghost Mode, troca de mundo, a prévia do menu e as medições.

## Um efeito novo

```java
final class LandingRing extends RenderEffect {
    private double x, y, z;
    private float age = 1.0F;

    @Override
    public void tick() {                      // a cada tick do jogo: perceber o que acontece
        if (mc.thePlayer.onGround && mc.thePlayer.fallDistance > 1.0F) {
            this.x = mc.thePlayer.posX;
            this.y = mc.thePlayer.posY;
            this.z = mc.thePlayer.posZ;
            this.age = 0.0F;
        }
    }

    @Override
    public void move(float seconds) {         // uma vez por quadro: mover
        this.age = Math.min(1.0F, this.age + seconds);
    }

    @Override
    public void draw3D(Scene scene) {         // desenhar, talvez várias vezes por quadro
        if (this.age < 1.0F) {
            scene.ring(this.x, this.y + 0.03D, this.z, 2.0D * this.age).outline(3.0F).glow(12.0F);
        }
    }

    @Override
    public void clear() {                     // ligado, desligado ou outro mundo
        this.age = 1.0F;
    }
}
```

`RenderEngine.add(new LandingRing());` liga, `RenderEngine.remove(...)` desliga.

Um efeito que só desenha não precisa de classe:

```java
RenderEngine.add(RenderEffect.world(scene -> scene.ring(x, y, z, 1.0D).outline(2.0F)));
RenderEngine.add(RenderEffect.screen(screen -> screen.text("Combo 5", 16, 15)));
RenderEngine.add(RenderEffect.traced(rays -> rays.custom("my_rays.fsh").set("uSize", 2.0F)));
```

## No mundo: `Scene`

| Forma | |
|---|---|
| `box`, `cube`, `ring`, `line`, `path`, `quad`, `square` (virado para quem vê) | `.fill(argb)`, `.outline(argb, width)`, `.throughWalls()`, `.light()`, `.glow(pixels)` |
| `light(Light.STAR, x, y, z, reach)` | `.colors(a, b)`, `.alpha(..)`, `.age(..)`, `.flat()`, `.turned(..)` |
| `light(Light.WAVE, a, b, c, d)`, `streak`, `ribbon`, `band` | luzes entre cantos, ao longo de uma linha, ou por muitos pontos sem falhas |
| `sides()`, `lines(width)` | cantos livres, cada um com sua cor |
| `text("KO!", x, y, z, size)` | virado para quem vê, ou deitado em um plano com `.facing(plane)`; `.color`, `.shadow(argb, away)`, `.turned`, `.stretched` |
| `player(...)` | o modelo de um player em uma cor só |
| `figures()`, depois `.player(player)` ou `.box(box)` | corpos em cores lisas, uma imagem para todos (chams, brilho): `.color(..)`, ou `.hidden(..)` e `.visible(..)` para atrás das paredes e à vista; veja abaixo |
| `lamp(x, y, z, rgb, strength)`, também com um `radius` antes de `rgb` | não aparece, mas ilumina os blocos com o raytracing; vale por um quadro, então peça sempre |
| `shader("example/portal.fsh", x, y, z, reach)`, também entre quatro cantos | um quadrado com um shader seu, veja abaixo; `.set(..)`, `.colors(a, b)`, `.flat()`, `.facing(plane)`, `.light()`, `.throughWalls()` |
| `item(stack, x, y, z, size)`, `block(state, x, y, z, size)`, `block(state, pos)` | um item ou bloco do jogo; `.color(argb)`, `.color()` para a cor do client, `.opacity(0.5F)`, `.turned(degrees)`, `.throughWalls()` |
| `model(texture, x, y, z, size, () -> model.renderAll())` | outro modelo do jogo, como um baú; fica pendurado a partir desse ponto, e tem os mesmos `.color`, `.opacity`, `.turned` |
| `textured().texture(t).color(argb).corner(x, y, z, u, v)` | faces com imagens, milhares se preciso (corpos que se desfazem); `.light(packed)`, `.onlyColor()`, `.nearer(distance)` |
| `aura(shape).corner(plane, right, up, out, along, across)` | uma forma de `aura.fsh` em faces que dobram (asas); `.colors`, `.alpha`, `.age` |
| `board(x, y, z, yaw, pitch, pixel, board -> ...)` | um menu do jogo parado no mundo: `board.picture`, `text`, `item`, `count`; `board.color(..)` e `board.opacity(..)` valem para o que vem depois |
| `sides().solid()`, também `.above(y)` e `.below(y)` | um corpo de muitas faces que esconde o próprio lado de trás, cortado em uma altura |
| `custom(() -> ...)` | OpenGL seu; pode deixar tudo como quiser. `WorldState.begin()` prepara o estado de sempre |

### A cor do client

Formas sem cor, e `.color()` de itens, blocos e boards, usam a cor que o `Host` diz: `accent()`, e `second()` para a outra ponta dos gradientes. Um visual com cor fixa a pega com `RenderStyle.color("Module/Visual", 0xFF7AA2F7)`, para que o client possa trocá-la pela cor de destaque.

Onde uma entidade é desenhada: `scene.getFrame().at(entity)` para os pés, `box(entity)` para a hitbox.

As posições são as do mundo. Uma forma é desenhada quando o efeito termina, na ordem em que foi pedida.

Um efeito que desenha várias coisas sem relação entre si desenha cada uma em `scene.part(owner, () -> ...)`: cada parte tem seu próprio custo, e um erro, mesmo durante o desenho, só tira aquela parte.

### Players em cores lisas

```java
Figures chams = scene.figures().armor().item().fill(0.5F).outline();
chams.player(player).hidden(0xFFFF5050).visible(0xFF50FF50).seen(canBeSeen);
```

Todos de um grupo são desenhados em uma imagem só, então partes que se cobrem não somam. `armor()` e `item()` incluem o que os players vestem e seguram. `halo(width, size, strength)` mostra uma linha com luz em volta. `shader("my_chams.fsh").set("uPower", 1.0F)` deixa isso para um shader seu (GLSL 120), que recebe a imagem como `uPicture`, `uPixel` (o tamanho de um pixel), `uTime` e `varying vec2 vUv`; onde `texture2D(uPicture, vUv).a` é 0 não há ninguém, senão é a altura no corpo, de 0.1 nos pés a 1 na cabeça. `entity/chams_gradient.fsh` é um exemplo curto. Sem cor, uma figura usa a do client e só aparece onde está à vista.

### Um shader seu

`scene.shader("example/portal.fsh", ...)` no mundo e `screen.shader("example/portal.fsh", x, y, w, h, shape -> shape.set(..))` na tela. O arquivo fica em `assets/renderengine/shaders` (GLSL 120) e recebe, se declarar, `varying vec2 vUv` (0 a 1), `uColor` e `uSecond` (vec4), `uTime` (segundos) e `uAspect`. Um que não compila aparece no log e não é desenhado. O exemplo completo é `PortalExample` em `examples`, com `example/portal.fsh`:

```java
scene.shader("example/portal.fsh", x, y + 0.02D, z, 1.5D).flat().set("uPower", 1.0F);
```

## Antes de desenhar: `prepare`

`prepare(Frame frame)` é chamado uma vez por quadro, quando a câmera já é conhecida e antes do raytracing e de todo o desenho. Serve para descobrir o que os outros precisam, como onde os players estão na tela, ou para preparar texturas, e não desenha nada. A ordem é aquela em que os efeitos foram ligados. `RenderEngine.start` adiciona o que lê a câmera, então ele vem antes de todos os seus.

## Na tela: `Screen`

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
| `panel`, `frame(x, y, w, h, color, border)`, `rect`, `gradient`, `strip` | fundos; `strip` é a barra no topo de um painel |
| `bar(x, y, w, h, part)`, também com uma cor | quanto algo está cheio, de 0 a 1 |
| `text`, `centered`, `textWidth` | texto |
| `item(stack, x, y, size)`, `picture(texture, x, y, w, h, alpha)` | itens e imagens, também uma parte de uma |
| `entity(entity, x, feet, size)` | o modelo 3D de um player ou mob, sem o nome; com mais dois números, para onde ele olha |
| `line`, `loop`, `triangle`, `turned`, `arrow` | linhas finas e formas |
| `within(x, y, w, h, () -> ...)`, `scaled`, `inGameUnits` | corta ou redimensiona o que é desenhado ali dentro |
| `moved(x, y, () -> ...)`, `raised(distance, () -> ...)` | o que está dentro começa naquele ponto, ou fica na frente dos itens |
| `inSpace(matrix, () -> ...)` | um painel parado no mundo |
| `overGame(() -> ...)`, `flat`, `withoutDepth`, `gameText`, `gameIcon` | no meio do desenho do próprio jogo: o que substitui uma parte do HUD, dentro dos menus, e com a fonte e os ícones dele |
| `shader`, `shaded`, `custom` | shaders e OpenGL seus |

`screen.at(x, y, z)` diz onde um lugar do mundo está na tela, ou null. `layer()` leva o efeito mais para trás ou para a frente: `HUD` é para janelas, `PICKING` fica acima delas, e `TOP` acima dos menus também, mesmo sem um mundo (notificações).

Um efeito que desenha várias coisas sem relação entre si desenha cada uma em `screen.part(owner, () -> ...)`: cada parte tem seu próprio custo, e um erro só tira aquela. Depois de um erro, `ScreenState` devolve matrizes, corte e opacidade.

### Entrar e sair: `Animation`

Desenhe como se estivesse parado, e `screen.animated` faz o resto. O exemplo completo é `CardExample` em `examples`:

```java
private final Animation card = Animation.of(0.25F).fade().slide(0, 8);
private final Smooth health = new Smooth(10);

screen.animated(card, target, x, y, 120, 32, t -> {      // null: ele sai
    screen.panel(x, y, 120, 32);
    screen.text(t.getName(), x + 6, y + 6);
    screen.bar(x + 6, y + 22, 88, 4, health.to(t.getHealth() / t.getMaxHealth()));
});
```

| Chamada | O que faz |
|---|---|
| `Animation.of(seconds)` | uma para cada coisa que entra e sai sozinha, guardada em um campo |
| `fade()`, `slide(x, y)`, `grow()`, `grow(from)`, `unfold()` | como entra, combinando à vontade; `unfold` abre a partir da borda de cima |
| `hold(seconds)` | quanto tempo o que foi tocado fica antes de sair |
| `ease(Easing)` | `OUT_CUBIC` se você não disser outra; `OUT_BACK` passa um pouco do ponto e volta |
| `out(seconds)` | o que vem depois vale só para a saída, que sem isso é a entrada ao contrário. Ali o easing corre de trás para a frente |
| `screen.animated(anim, what, x, y, w, h, t -> ...)` | mostra `what`; na saída `t` é o último, então nunca é null |
| `screen.animated(anim, true or false, x, y, w, h, () -> ...)` | o mesmo sem dados |
| `anim.play(what)`, depois `screen.animated(anim, x, y, w, h, t -> ...)` | mostra uma vez e sai sozinho; vários podem estar em andamento ao mesmo tempo (64) |
| `screen.animatedList(anim, list, x, y, w, rowHeight, t -> ...)` | linhas que entram e saem uma a uma e deslizam até o novo lugar, cada uma desenhada em 0, 0. Diferenciadas por `equals`. Devolve a altura atual da lista, para um painel em volta |
| `scene.animated(anim, what, t -> place, t -> ...)` | no mundo; `grow` é em torno desse lugar, `slide(x, y, z)` em blocos com y para cima |
| `scene.animated(anim, true or false, x, y, z, () -> ...)` | o mesmo sem dados |
| `scene.animated(anim, place -> ...)` | no mundo, todos os lugares que foram tocados; para outras coisas `(Hit hit) -> hit.place(), hit -> ...` |
| `show(boolean)`, `value()`, `mix(a, b)`, `isVisible()`, `finish()` | para mover outra coisa com ela, como um valor de um shader |
| `new Smooth(speed).to(value)` | um número que desliza até onde deve estar |
| `new Smooth(speed, start)`, `aim(value)` + `next()`, `jump(value)` | começa ali; define o alvo em um lugar e move em outro; chega na hora |
| `Smooth.real(speed, start)` | o mesmo para o que segue o jogo: não muda com a velocidade das animações |
| `Animation.smooth(speed)` | entra e sai rápido no começo e depois mais devagar, como um HUD |
| `.after(seconds)` | espera antes de começar, para partes em sequência; depois de `out`, para a saída |
| `.forward()` | começa a saída como a entrada em vez de ao contrário, e sempre leva o tempo todo |
| `value(later)` | o valor para uma parte que vem tantos segundos depois, como as linhas de uma lista |
| `at(age)` | a aparência de algo tocado com `play` nessa idade, para o que controla o próprio tempo, como partículas |
| `new Smooth(speed).back(other)` | outra velocidade quando o número diminui |
| `screen.faded(opacity, () -> …)` | transparente como uma coisa só, quando a opacidade já é conhecida |

- Chame `animated` em todo quadro, também quando nada é mostrado, ou ele não consegue sair.
- Ela inverte de onde está, controla o próprio tempo e segue a velocidade das animações do estilo. Uma pode ficar dentro de outra.
- Tudo fica transparente como uma coisa só, também luz, shaders, `custom` e o que o jogo desenha; não multiplique o alpha você mesmo. `Fade` guarda o que havia antes e o põe de volta sobre o desenho, no tanto que falta. É feito para valer também com shader packs, o que ainda não foi testado.
- No mundo, brilho, lâmpadas e reflexos acompanham. `unfold` não faz nada ali. Para `figures` use só `fade`, ou elas saem de cima dos players; `above` e `below` se movem com o resto.
- Durante o fade, um grupo no mundo custa cerca de 0,02 ms (RTX 3060); inteiro, nada.
- O que muda no próprio `t` durante a saída, como a vida de uma entidade, continua mudando: dê uma cópia se não deve mudar.
- `within` e `inGameUnits` funcionam dentro de `moved`, `scaled` e `animated`.

No mundo, `HitExample`; uma lista, `ListExample`:

```java
private final Animation hit = Animation.of(0.2F).fade().grow(0.3F).ease(Easing.OUT_BACK).out(0.4F).fade().slide(0, 0.6F);

hit.play(place);                                          // quando acontece
scene.animated(hit, at -> scene.ring(at.x, at.y, at.z, 0.8).outline(3).glow(10));   // em draw3D
```

### Partículas, idades e movimento

| | |
|---|---|
| `Life.of(seconds)`, `Life.after(delay, seconds)` | a idade de algo: `age()` e `left()` de 0 a 1, `isOver()` |
| `extends Particle` | um lugar, um movimento, um tamanho e uma vida; sobrescreva `fly` para um caminho próprio |
| `Particle.move(all, seconds, drag)` | move todas, igual em qualquer FPS, e tira as velhas |
| `Space.move`, `turn`, `turnAround`, `size` | para modelos que o jogo desenha; dentro de `Space.within(() -> …)` tudo volta ao lugar depois |
| `new StageView(turn, down, far, height).draw(x, y, w, h, scene)` | um pequeno mundo dentro de um menu |

## A imagem inteira: `Post`

`post(Post post)` muda a imagem pronta com shaders de `assets/renderengine/shaders`:

```java
@Override
public void post(Post post) {
    post.pass("grey.fsh").set("uStrength", 0.5F).draw();
}
```

- O shader recebe a imagem como `uPicture` e sua posição de 0 a 1 como `vUv` (GLSL 120). `depth("uDepth")` também dá a profundidade.
- Os passes seguem um ao outro, também entre efeitos. Um efeito que não pede nenhum quase não custa nada.
- `postStage()`: `AFTER_EFFECTS` (padrão) tem os efeitos na imagem, `BEFORE_EFFECTS` só o mundo, então o ESP continua nítido, `AFTER_HAND` tudo menos o HUD e os menus. Com um shader pack, os dois primeiros rodam na imagem pronta dele, que já tem a mão e os efeitos.
- `post.mix(kept, share)` mistura a imagem em outra que o efeito guarda (`Picture.exact()`), para rastros. Apague-a em `clear()`.

## Raytracing seu: `Rays`

`rays(Rays rays)` pede um shader que segue raios pelos blocos em volta de quem vê. O exemplo completo é `LampExample` em `examples`, com `example/ray_lamp.fsh`, uma lâmpada que faz sombra:

```java
@Override
public void rays(Rays rays) {
    rays.custom("example/ray_lamp.fsh").at("uLamp", x, y, z).color("uLampColor", 0xFFFFA040).set("uLampReach", 14.0F);
}
```

O arquivo fica em `assets/renderengine/shaders` (GLSL 450, sem `#version` e sem `main`). Ele tem seus uniforms e uma função, chamada para cada pixel:

```glsl
vec4 ray(vec3 hit, vec3 n, vec3 way, float dist)
```

- `hit` é o lugar visto ali, `n` a face em que ele está, `way` a direção do olho até ele, `dist` a distância. No céu, `n` é 0 e `dist` 10000. O olho é `uEye + uInBlock`. Lugares passados com `at` podem ser comparados com `hit`; `hit + vec3(uBase)` é o lugar no mundo.
- Ela devolve luz e, no alpha, quanto da imagem isso cobre: `vec4(light, 0.0)` só clareia, `vec4(color * 0.5, 0.5)` é meio transparente.
- A luz é linear: `here` é o que o jogo desenhou no pixel, já convertido, assim como as cores passadas com `color`.
- Para usar:

| | |
|---|---|
| `trace(from, way, longest, BLOCKS, t, side, block)` | se um raio acerta algo, a que distância e em que face; também `GLASSES` e `WATERS`, unidos com uma barra. Comece um pouco longe da face: `hit + n * 0.02` |
| `seenFrom(from, way, dist)` | a cor que um raio vê: blocos com texturas, luz e sombra, players e mobs como caixas, céu |
| `skyAt(way)`, `lightAt(place)` | o céu ali; a luz do céu e das lâmpadas, de 0 a 1 |
| `uSunDir`, `uPower`, `uTime` | direção do sol ou da lua, a força dele, segundos |
| `mirrorAt(way, n, 4.0)`, `clearAt(dist)` | mais forte de lado, como no vidro; o que a neblina deixa |
| `hash(vec2)`, `noise(vec2)` | acaso que continua igual |

- Nomes já usados (`uPower`, `uTime`, ...) não compilam nos seus uniforms, então comece os seus com o nome do efeito.
- Roda onde o raytracing do usuário roda, também na segunda placa de vídeo, e não mostra nada enquanto ele está desligado, sem OpenGL 4.5 ou com um shader pack. Em uma segunda placa, está alguns quadros atrasado e é movido para onde as coisas estão agora.
- Um erro no shader aparece no log com a linha do seu arquivo, e só ele fica de fora. Depois de uma mudança, desligue e ligue o Visuals. `Costs` tem o tempo de cada um com o nome do arquivo.
- Ele conhece blocos, não os modelos dos mobs, e roda para cada pixel: retorne cedo e use raios curtos.

## Raytracing: o da própria engine

Os gráficos novos (`raytracing`) são um renderizador à parte, em parte em outra placa de vídeo. A engine só fala com eles por `VisualsBridge`: `beforeEffects(frame, rays)` e `afterEffects(frame, lamps)`. Quem escreve um efeito nunca precisa disso: pede `scene.lamp` ou `rays.custom`. Mantenha OpenGL fora da ponte.

Uma **opção** é uma linha em um `VisualPart`, como `WaterPart`: o nome no arquivo, o padrão e a linha no menu. O menu, o `visuals.json` e o Reset saem disso.

```java
final class WaterPart extends VisualPart {
    final BooleanSetting on = toggle("Reflective water", true, "Water", "Lakes and rivers with small waves");
    final NumberSetting strength = percent("Water strength", 100, 200, "Water strength", "How much of what is around them they show");

    WaterPart() {
        super("Raytracing", Needs.RAYS);                                  // seção do menu
        when(this.on::get, "Water reflections are off", this.strength);   // cinza até lá
    }

    @Override
    public void reflect(Reflections to) {                                  // para reflect.fsh
        to.strength("uWater", to.hasGlass && this.on.get() ? share(this.strength) : 0.0F);
    }
}
```

Uma parte nova também entra na lista em `Visuals`. Uma **etapa** do raytracing com imagens próprias é um `TracePass` e entra na lista em `Tracer`; uma de que outras precisam na primeira placa também precisa de um número ali. `RayWorld` diz o que deve ser desenhado, `VisualRenderer` coloca na tela.

## No meio do desenho do jogo

`screen.gameRect`, `gameText` e `gameIcon` desenham nas unidades do jogo, dentro de `screen.overGame` quando substituem uma parte do HUD. Um efeito em `Layer.FINISHED` é chamado quando nada mais será desenhado. Não há eventos para desenhar.

## O que o jogo ilumina

Capas, skins em 3D e membros dobrados são desenhados dentro dos modelos do próprio jogo. `ModelMesh.draw(mesh -> mesh.corner(x, y, z, u, v)….side(nx, ny, nz))` desenha essas faces, `ModelMesh.keep` as deixa na placa de vídeo, `ModelMesh.shine` põe luz com um shader por cima, e `Space` diz onde. `Pixels.write` muda uma parte de uma textura, `Pixels.soften` suaviza uma para a distância.

## Shader packs e blocos

- `PackBridge` é a única classe que pergunta ao OptiFine sobre shader packs. Halo e figures comparam a profundidade com um pack também, desde que ele desenhe o mundo no tamanho da janela.
- Um pack pode usar `uniform vec3 engineColor` (a cor de destaque), `uniform vec3 engineTarget` (o alvo do `Host` a partir da câmera, 0 sem alvo) e `uniform float engineHealth` (0 a 1), se o jogo os enviar, veja [Instalação](INSTALL.pt-BR.md#um-para-cada-recurso).
- `BlockStyle` alimenta `world/terrain.vsh/.fsh`: até 16 lâmpadas de `scene.lamp` nos blocos, e vento. O que balança é marcado no alpha dos cantos (252, 250, 248) quando uma seção é montada. Vem desligado, e não funciona com um pack ou raytracing.
- `OwnSky` desenha um céu seu, não com um pack.

## O estilo

`fill()` e `outline(width)` sem cor, e luzes sem cor, usam a do client e mudam com ela. `RenderStyle` também tem o brilho do glow, a largura do blur e a velocidade das animações; são opções para o seu menu. Para o tempo use `move(seconds)`, `RenderStyle.nanos()` ou, para o que se move o tempo todo, `RenderStyle.seconds()`, nunca `System.nanoTime()`, exceto para o que o servidor decide ou o que segue um player (`Follow`, `Smooth.real`).

## Regras

- O que se junta em `Batch2D` é desenhado com a matriz do momento do flush: faça flush antes de mudar a matriz e antes de devolvê-la, ou use `scaled`.
- Nada de OpenGL fora de `custom`, e ali só o que as formas não fazem: modelos, itens, milhares de partículas.
- Um erro em um efeito aparece no log uma vez; os outros continuam. Um com várias partes usa `scene.part` e `screen.part`.
- O Ghost Mode esconde efeitos. Um que o jogador precisa ver devolve true em `showsInGhostMode()`; um que só desenha é `RenderEffect.needed(this::draw)`.
- O custo de um efeito está em `Costs`: chame `Costs.watch()` enquanto é mostrado e leia `Costs.getShown()`, ou `Costs.report(seconds, reader)`. As etapas do raytracing também estão ali, as da segunda placa de vídeo à parte, pois não atrasam o jogo.
