#version 120

// For Effects, see Hologram in examples. What was drawn comes as uPicture, its colors multiplied by their alpha, and so they go out.

uniform sampler2D uPicture;
uniform vec2 uPixel;
uniform float uTime;
uniform vec4 uHologram;

varying vec2 vUv;

void main() {
    float row = vUv.y / uPixel.y;
    // A band runs down, where the picture is torn a little.
    float band = smoothstep(0.96, 1.0, sin(vUv.y * 9.0 + uTime * 2.0));
    vec4 was = texture2D(uPicture, vUv + vec2(band * 5.0 * uPixel.x, 0.0));
    float bright = dot(was.rgb, vec3(0.3, 0.6, 0.1));
    float lines = 0.75 + 0.25 * sin(row * 1.6 - uTime * 6.0);
    vec3 color = uHologram.rgb * (0.25 * was.a + bright * 1.2) * lines + band * 0.25 * was.a;
    gl_FragColor = vec4(color, was.a * 0.75);
}
