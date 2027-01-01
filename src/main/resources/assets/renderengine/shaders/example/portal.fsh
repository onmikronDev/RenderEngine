#version 120
// The example of docs/SHADERS.md: a turning portal, for scene.shader and screen.shader.

uniform vec4 uColor;
uniform vec4 uSecond;
uniform float uTime;
/** From 0 to 1. */
uniform float uPower;

varying vec2 vUv;

void main() {
    vec2 at = vUv * 2.0 - 1.0;
    float far = length(at);
    float arms = 0.5 + 0.5 * sin(atan(at.y, at.x) * 3.0 + far * 9.0 - uTime * 3.0);
    float edge = smoothstep(1.0, 0.85, far);
    float rim = smoothstep(0.7, 0.9, far) * edge;
    vec3 color = mix(uColor.rgb, uSecond.rgb, arms);
    gl_FragColor = vec4(color + rim * 0.4, edge * mix(arms * 0.6 + 0.2, 1.0, rim) * uPower);
}
