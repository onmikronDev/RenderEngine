# Primeiro efeito

[English](START.md) | **Português** · [Todas as páginas](README.pt-BR.md)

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

| Método | Quando |
|---|---|
| `tick()` | a cada tick do jogo, para perceber o que acontece |
| `move(seconds)` | uma vez por quadro, para mover |
| `draw3D(scene)` | para desenhar no [mundo](SCENE.pt-BR.md) |
| `draw2D(screen)` | para desenhar na [tela](SCREEN.pt-BR.md) |
| `clear()` | ligado, desligado ou outro mundo: esquecer tudo |

## Regras

- O que se junta em `Batch2D` é desenhado com a matriz do momento do flush: faça flush antes de mudar a matriz e antes de devolvê-la, ou use `scaled`.
- Nada de OpenGL fora de `custom`, e ali só o que as formas não fazem: modelos, itens, milhares de partículas.
- Um erro em um efeito aparece no log uma vez; os outros continuam. Um com várias partes usa `scene.part` e `screen.part`.
- O Ghost Mode esconde efeitos. Um que o jogador precisa ver devolve true em `showsInGhostMode()`; um que só desenha é `RenderEffect.needed(this::draw)`.
- O custo de um efeito está em `Costs`: chame `Costs.watch()` enquanto é mostrado e leia `Costs.getShown()`, ou `Costs.report(seconds, reader)`. As etapas do raytracing também estão ali, as da segunda placa de vídeo à parte, pois não atrasam o jogo.

---

[No mundo](SCENE.pt-BR.md) →
