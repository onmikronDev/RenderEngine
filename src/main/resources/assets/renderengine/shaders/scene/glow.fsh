#version 120

// A line around what is on the picture, and light that fades away from it. What is inside stays as it is.

uniform sampler2D uPicture;
uniform sampler2D uSoft;
uniform vec2 uPixel;
uniform float uWidth;
uniform float uStrength;

varying vec2 vUv;

void main() {
    if (texture2D(uPicture, vUv).a > 0.0) discard;
    vec4 line = vec4(0.0);
    for (int i = 0; i < 16; i++) {
        float angle = float(i) * 0.3926991;
        vec2 way = vec2(cos(angle), sin(angle)) * uPixel * uWidth;
        line = max(line, max(texture2D(uPicture, vUv + way), texture2D(uPicture, vUv + way * 0.5)));
    }
    vec4 soft = texture2D(uSoft, vUv);
    float glow = min(1.0, soft.a * 1.8 * uStrength);
    vec3 color = line.a > 0.0 ? line.rgb : soft.rgb / max(soft.a, 0.001);
    float alpha = max(line.a, glow);
    if (alpha < 0.004) discard;
    gl_FragColor = vec4(color, alpha);
}
