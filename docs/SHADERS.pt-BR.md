# Seus shaders

[English](SHADERS.md) | **Português** · [Todas as páginas](README.pt-BR.md)

Quatro lugares aceitam um shader seu. Os arquivos ficam em `assets/renderengine/shaders`, e um que não compila aparece no log e não é desenhado.

| Onde | Como |
|---|---|
| um quadrado no mundo ou na tela | `scene.shader`, `screen.shader`, abaixo |
| algo que foi desenhado | `surface.shader`, veja [Efeitos](EFFECTS.pt-BR.md#4-com-um-shader) |
| a imagem inteira | `post`, abaixo |
| com raios pelos blocos | `rays.custom`, veja [Raytracing](RAYTRACING.pt-BR.md) |

![Portal](images/portal.gif)

## No mundo e na tela

`scene.shader("example/portal.fsh", ...)` no mundo e `screen.shader("example/portal.fsh", x, y, w, h, shape -> shape.set(..))` na tela. O arquivo fica em `assets/renderengine/shaders` (GLSL 120) e recebe, se declarar, `varying vec2 vUv` (0 a 1), `uColor` e `uSecond` (vec4), `uTime` (segundos) e `uAspect`. Um que não compila aparece no log e não é desenhado. O exemplo completo é `PortalExample` em `examples`, com `example/portal.fsh`:

```java
scene.shader("example/portal.fsh", x, y + 0.02D, z, 1.5D).flat().set("uPower", 1.0F);
```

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

---

← [Efeitos](EFFECTS.pt-BR.md) · [Raytracing](RAYTRACING.pt-BR.md) →
