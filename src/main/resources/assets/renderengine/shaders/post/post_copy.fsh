#version 120

uniform sampler2D uPicture;

varying vec2 vUv;

void main() {
    gl_FragColor = texture2D(uPicture, vUv);
}
