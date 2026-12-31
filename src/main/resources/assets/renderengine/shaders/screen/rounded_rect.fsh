#version 120

uniform vec2 uSize;
uniform vec4 uRadii; // (topLeft, topRight, bottomRight, bottomLeft)
uniform vec4 uFillColor;
uniform vec4 uBorderColor;
uniform float uBorderWidth;

varying vec2 vUv;

float sdRoundedBox(vec2 p, vec2 b, vec4 r) {
    float rad = (p.x > 0.0) ? ((p.y > 0.0) ? r.z : r.y) : ((p.y > 0.0) ? r.w : r.x);
    vec2 q = abs(p) - b + rad;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

void main() {
    vec2 halfSize = uSize * 0.5;
    vec2 p = vUv * uSize - halfSize;
    float d = sdRoundedBox(p, halfSize, uRadii);
    float aa = max(fwidth(d) * 0.75, 0.0001);

    float outerAlpha = 1.0 - smoothstep(-aa, aa, d);
    if (outerAlpha <= 0.001) discard;

    vec4 col = uFillColor;
    if (uBorderWidth > 0.0) {
        float borderMix = smoothstep(-uBorderWidth - aa, -uBorderWidth + aa, d);
        col = mix(uFillColor, uBorderColor, borderMix);
    }

    gl_FragColor = vec4(col.rgb, col.a * outerAlpha);
}
