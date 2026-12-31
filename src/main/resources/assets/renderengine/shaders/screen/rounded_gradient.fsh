#version 120

uniform vec2 uSize;
uniform float uRadius;
uniform vec4 uColorTL;
uniform vec4 uColorTR;
uniform vec4 uColorBR;
uniform vec4 uColorBL;

varying vec2 vUv;

float sdRoundedBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

void main() {
    vec2 halfSize = uSize * 0.5;
    vec2 p = vUv * uSize - halfSize;
    float d = sdRoundedBox(p, halfSize, uRadius);
    float aa = max(fwidth(d) * 0.75, 0.0001);

    float alpha = 1.0 - smoothstep(-aa, aa, d);
    if (alpha <= 0.001) discard;

    vec4 top = mix(uColorTL, uColorTR, vUv.x);
    vec4 bottom = mix(uColorBL, uColorBR, vUv.x);
    vec4 col = mix(top, bottom, vUv.y);

    gl_FragColor = vec4(col.rgb, col.a * alpha);
}
