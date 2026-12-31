#version 120

// The picture from before something was drawn, see Fade. How much of it shows is up to the blending.

uniform sampler2D uPicture;

varying vec2 vUv;

void main() {
    gl_FragColor = vec4(texture2D(uPicture, vUv).rgb, 1.0);
}
