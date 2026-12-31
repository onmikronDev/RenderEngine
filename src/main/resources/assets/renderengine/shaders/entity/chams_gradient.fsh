#version 120

// From one color at the head to another at the feet.

uniform sampler2D uPicture;
uniform vec2 uPixel;
uniform float uTime;
uniform float uFill;
uniform float uOutline;
uniform vec4 uSecond;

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
    vec3 color = mix(uSecond.rgb, body.rgb, smoothstep(0.05, 0.95, height));
    gl_FragColor = vec4(color, max(uFill, edge() * uOutline));
}
