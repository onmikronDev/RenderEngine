# Raytracing

[English](RAYTRACING.md) | **Português** · [Todas as páginas](README.pt-BR.md)

![Raytracing](images/raytracing.gif)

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

## O da própria engine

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

---

← [Seus shaders](SHADERS.pt-BR.md) · [Avançado](ADVANCED.pt-BR.md) →
