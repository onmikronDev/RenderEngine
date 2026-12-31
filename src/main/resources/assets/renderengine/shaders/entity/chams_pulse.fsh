#version 120

// Fills up and fades again.

uniform sampler2D uPicture;
uniform vec2 uPixel;
uniform float uTime;
uniform float uFill;
uniform float uOutline;

varying vec2 vUv;

/** 1 at the edge of a body, else 0. */
float edge() {
    float around = min(min(texture2D(uPicture, vUv + vec2(uPixel.x, 0.0)).a, texture2D(uPicture, vUv - vec2(uPixel.x, 0.0)).a),
                       min(texture2D(uPicture, vUv + vec2(0.0, uPixel.y)).a, texture2D(uPicture, vUv - vec2(0.0, uPixel.y)).a));
    return around == 0.0 ? 1.0 : 0.0;
}

void main() {
    vec4 body = texture2D(uPicture, vUv);
    if (body.a == 0.0) discard;
    float height = (body.a - 0.1) / 0.9;
    float wave = 0.5 + 0.5 * sin(uTime * 3.5);
    vec3 color = mix(body.rgb, vec3(1.0), wave * 0.2);
    gl_FragColor = vec4(color, max(uFill * (0.2 + 0.8 * wave), edge() * uOutline));
}
