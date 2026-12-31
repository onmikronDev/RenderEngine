#version 120

uniform sampler2D uLight;
uniform sampler2D uBlue;
uniform sampler2D uRed;
uniform float uAlpha;

varying vec2 vUv;

// BT.709 with the limited range of videos, as the Recorder writes them.
void main() {
    float y = 1.16438 * (texture2D(uLight, vUv).r - 0.06275);
    float u = texture2D(uBlue, vUv).r - 0.50196;
    float v = texture2D(uRed, vUv).r - 0.50196;
    gl_FragColor = vec4(clamp(vec3(y + 1.79274 * v, y - 0.21325 * u - 0.53291 * v, y + 2.11240 * u), 0.0, 1.0), uAlpha);
}
