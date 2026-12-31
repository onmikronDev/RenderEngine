#version 330
// Down: half as large and softer, the first time only what is bright. Up: twice as large, on top of the larger one.

uniform sampler2D uPicture;
uniform bool uFirst;
uniform bool uUp;

in vec2 vUv;
out vec4 oColor;

vec3 at(float x, float y) {
    return texture(uPicture, vUv + vec2(x, y) / vec2(textureSize(uPicture, 0))).rgb;
}

void main() {
    vec3 color;
    if (uUp) {
        color = (at(0.0, 0.0) * 4.0 + (at(-1.0, 0.0) + at(1.0, 0.0) + at(0.0, -1.0) + at(0.0, 1.0)) * 2.0
                + at(-1.0, -1.0) + at(1.0, -1.0) + at(-1.0, 1.0) + at(1.0, 1.0)) / 16.0;
    } else {
        color = at(0.0, 0.0) * 0.5 + (at(-1.0, -1.0) + at(1.0, -1.0) + at(-1.0, 1.0) + at(1.0, 1.0)) * 0.125;
    }
    if (uFirst) {
        float bright = max(color.r, max(color.g, color.b));
        color *= smoothstep(0.55, 1.3, bright);
    }
    oColor = vec4(color, 1.0);
}
