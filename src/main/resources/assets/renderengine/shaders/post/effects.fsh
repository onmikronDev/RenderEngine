#version 120

// Puts something that was drawn on a picture of its own over the rest, see EffectCanvas: from the back to the front its shadow, its
// light, its outline, what is behind it blurred, and itself. Colors are multiplied by their alpha.

uniform sampler2D uPicture;
uniform sampler2D uShadow;
uniform sampler2D uGlow;
uniform sampler2D uBehind;
uniform vec2 uPixel;
uniform vec4 uShadowColor;
uniform vec4 uGlowColor;
uniform float uLight;
uniform float uBlurred;
uniform vec4 uOutlineColor;
uniform float uOutline; // in pixels
uniform vec4 uTint;
uniform vec4 uTop;
uniform vec4 uBottom;
uniform vec2 uHeights; // where it begins and ends on the picture
uniform float uOpacity;

varying vec2 vUv;

// How much of a pixel belongs to it, however see-through it is.
float covered(float alpha) {
    return clamp(alpha * 5.0, 0.0, 1.0);
}

vec4 over(vec4 front, vec4 back) {
    return front + back * (1.0 - front.a);
}

// Another color, as bright as it was.
vec4 dyed(vec4 was, vec4 color) {
    return vec4(mix(was.rgb, color.rgb * max(was.r, max(was.g, was.b)), color.a), was.a);
}

void main() {
    vec4 self = texture2D(uPicture, vUv);
    float there = covered(self.a);
    vec4 gradient = mix(uBottom, uTop, clamp((vUv.y - uHeights.x) / (uHeights.y - uHeights.x), 0.0, 1.0));
    self = dyed(dyed(self, gradient), uTint);

    vec4 sum = vec4(0.0);
    if (uShadowColor.a > 0.0) {
        float alpha = uShadowColor.a * (1.0 - exp(-texture2D(uShadow, vUv).a * 2.5)) * (1.0 - there);
        sum = vec4(uShadowColor.rgb * alpha, alpha);
    }
    if (uGlowColor.a > 0.0) {
        float light = uGlowColor.a * (1.0 - exp(-texture2D(uGlow, vUv).a * 3.5 * uLight)) * (1.0 - there);
        // Half of it covers, so that it shows before a bright sky too.
        sum = over(vec4(uGlowColor.rgb * light, light * 0.5), sum);
    }
    if (uOutline > 0.0) {
        float near = 0.0;
        for (int i = 0; i < 16; i++) {
            float angle = float(i) * 0.3926991;
            vec2 way = vec2(cos(angle), sin(angle)) * uPixel;
            near = max(near, covered(texture2D(uPicture, vUv + way * uOutline).a));
            near = max(near, covered(texture2D(uPicture, vUv + way * uOutline * 0.5).a));
        }
        float line = uOutlineColor.a * near * (1.0 - there);
        sum = over(vec4(uOutlineColor.rgb * line, line), sum);
    }
    if (uBlurred > 0.5) {
        sum = over(vec4(texture2D(uBehind, vUv).rgb * there, there), sum);
    }
    gl_FragColor = over(self, sum) * uOpacity;
}
