#version 120

// A step of the blur behind the HUD to a smaller picture, see Backdrop. Each sample lies between four pixels, so all
// sixteen around it count.

uniform sampler2D uPicture;
uniform vec2 uTexel; // of the larger picture

varying vec2 vUv;

void main() {
    gl_FragColor = vec4((texture2D(uPicture, vUv - uTexel).rgb
            + texture2D(uPicture, vUv + uTexel).rgb
            + texture2D(uPicture, vUv + vec2(uTexel.x, -uTexel.y)).rgb
            + texture2D(uPicture, vUv + vec2(-uTexel.x, uTexel.y)).rgb) * 0.25, 1.0);
}
