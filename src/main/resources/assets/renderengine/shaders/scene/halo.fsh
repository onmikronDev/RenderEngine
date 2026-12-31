#version 120

// The light around shapes, from their blurred picture. Lines are thin, so little is left of them after the blur.

uniform sampler2D uSoft;
uniform float uStrength;

varying vec2 vUv;

void main() {
    vec4 soft = texture2D(uSoft, vUv);
    gl_FragColor = vec4(1.0 - exp(-soft.rgb * 3.5 * uStrength), 1.0);
}
