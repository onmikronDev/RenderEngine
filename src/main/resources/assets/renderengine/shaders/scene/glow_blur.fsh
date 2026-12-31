#version 120

uniform sampler2D uPicture;
/** From one sample to the next, along one side of the picture. */
uniform vec2 uStep;

varying vec2 vUv;

void main() {
    vec4 sum = vec4(0.0);
    float weights = 0.0;
    for (int i = -8; i <= 8; i++) {
        float weight = exp(-float(i * i) / 22.0);
        sum += texture2D(uPicture, vUv + uStep * float(i)) * weight;
        weights += weight;
    }
    gl_FragColor = sum / weights;
}
