# Primeiro efeito

[English](START.md) | **Português** · [Todas as páginas](README.pt-BR.md)

Tudo o que aparece é um `RenderEffect`. Um efeito diz **o que** desenha. O `RenderEngine` faz o resto: OpenGL, ordem, erros, reflexos na água, Ghost Mode, troca de mundo, a prévia do menu e as medições.

![Um anel onde o player cai](images/start.gif)

Nesta página você primeiro desenha algo em uma linha, e depois faz o anel deste GIF. A biblioteca já precisa estar no seu client, veja [Instalação](INSTALL.pt-BR.md).

## 1. O mais curto

O que só é desenhado não precisa de classe. Coloque isto onde o seu client inicia, depois de `RenderEngine.start(..)`:

```java
RenderEngine.add(RenderEffect.screen(screen -> screen.text("Hello", 10, 10)));           // na tela
RenderEngine.add(RenderEffect.world(scene -> scene.ring(x, y, z, 1).outline(2)));        // no mundo
RenderEngine.add(RenderEffect.traced(rays -> rays.custom("my_rays.fsh").set("uSize", 2)));   // com raytracing
```

Se aparecer "Hello" no canto superior esquerdo, está tudo instalado.

## 2. Um com classe

O que percebe algo e se move precisa de uma classe. Esta desenha um anel onde o player cai:

```java
public final class LandingExample extends RenderEffect {
    private boolean wasOnGround = true;
    private double x, y, z;
    private float age = 1;                    // 0 no começo, 1 quando acabou

    @Override
    public void tick() {
        boolean onGround = mc.thePlayer.onGround;
        if (onGround && !this.wasOnGround) {  // antes no ar, agora no chão
            this.x = mc.thePlayer.posX;
            this.y = mc.thePlayer.posY;
            this.z = mc.thePlayer.posZ;
            this.age = 0;
        }
        this.wasOnGround = onGround;
    }

    @Override
    public void move(float seconds) {
        this.age = Math.min(1, this.age + seconds / 0.7F);   // acaba depois de 0,7 segundo
    }

    @Override
    public void draw3D(Scene scene) {
        if (this.age < 1) {
            scene.ring(this.x, this.y + 0.03, this.z, 2 * this.age)
                    .outline(3).glow(12).opacity(1 - this.age);
        }
    }

    @Override
    public void clear() {
        this.age = 1;
        this.wasOnGround = true;
    }
}
```

Ligue com:

```java
RenderEngine.add(new LandingExample());
```

O arquivo para copiar é [`LandingExample.java`](../examples/LandingExample.java).

## 3. O que aconteceu ali

Um efeito tem alguns métodos que a engine chama. Sobrescreva só os que precisar:

| Método | Quando | No exemplo |
|---|---|---|
| `tick()` | a cada tick do jogo, 20 vezes por segundo | percebe que o player caiu, e onde |
| `move(seconds)` | uma vez por quadro, com o tempo desde o anterior | deixa o anel mais velho |
| `draw3D(scene)` | para desenhar no [mundo](SCENE.pt-BR.md) | desenha o anel do tamanho que a idade diz |
| `draw2D(screen)` | para desenhar na [tela](SCREEN.pt-BR.md) | não precisa |
| `clear()` | ligado, desligado ou outro mundo | esquece o anel |

Cada um tem seu trabalho: **perceber** no `tick`, **mover** no `move`, **desenhar** no `draw3D` e no `draw2D`.

Não conte tempo no `draw3D`: com reflexos ele é chamado várias vezes por quadro, e a sua animação ficaria rápida demais. O `move` é chamado uma vez e recebe os segundos, então a velocidade é a mesma com 30 ou com 300 FPS.

## 4. Ligar e desligar

```java
private final RenderEffect landing = new LandingExample();

RenderEngine.add(this.landing);       // no onEnable do seu módulo
RenderEngine.remove(this.landing);    // no onDisable
```

Guarde em um campo, porque o `remove` precisa do mesmo que você adicionou. O `clear()` é chamado nas duas vezes.

## 5. Deixe mais bonito

O anel poderia ficar sem `move` e `age`, com uma [animação](ANIMATIONS.pt-BR.md) que entra e sai sozinha:

```java
private final Animations ring = Animations.of(0.5F).fade().grow(0);

this.ring.play(new Vec3(x, y, z));    // no tick, quando o player cai

scene.animated(this.ring, at -> scene.ring(at.x, at.y + 0.03, at.z, 2).outline(3).glow(12));   // no draw3D
```

Assim também podem existir vários anéis ao mesmo tempo. Do mesmo jeito, os [efeitos](EFFECTS.pt-BR.md) mudam a aparência das coisas.

## Quando nada aparece

| Olhe | Por quê |
|---|---|
| o log do jogo | um erro em um efeito aparece lá uma vez; os outros efeitos continuam |
| `RenderEngine.add(..)` | foi chamado, e depois de `RenderEngine.start(..)`? |
| [os hooks](INSTALL.pt-BR.md#3-hooks) | nada no mundo: falta o do `drawWorld`; nada na tela: falta o do HUD |
| a cor | é `0xAARRGGBB`; `0x00FF0000` e `0xFF0000` são vermelho, mas totalmente transparente |
| o lugar | as posições são as do mundo, como `posX`; dentro de um bloco nada aparece sem `.throughWalls()` |
| o Ghost Mode | ele esconde efeitos, veja abaixo |

## Regras

- Nada de OpenGL fora de `custom`, e ali só o que as formas não fazem.
- O que se junta em `Batch2D` é desenhado com a matriz do momento do flush: faça flush antes de mudar a matriz e antes de devolvê-la, ou use `scaled`.
- Um efeito com várias partes sem relação entre si usa `scene.part` e `screen.part`, para um erro tirar só uma delas.
- O Ghost Mode esconde efeitos. Um que o player precisa ver devolve true em `showsInGhostMode()`; um que só desenha é `RenderEffect.needed(this::draw)`.
- O custo de um efeito está em `Costs`: chame `Costs.watch()` enquanto é mostrado e leia `Costs.getShown()`, ou `Costs.report(seconds, reader)`. As etapas do raytracing também estão ali, as da segunda placa de vídeo à parte, pois não atrasam o jogo.

---

[No mundo](SCENE.pt-BR.md) →
