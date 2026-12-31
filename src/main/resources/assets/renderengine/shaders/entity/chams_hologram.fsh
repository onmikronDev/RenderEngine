#version 120

// Lines that rise along the body, and a bright band that passes now and then.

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
    float line = smoothstep(0.35, 0.65, abs(fract(height * 22.0 - uTime * 1.2) * 2.0 - 1.0));
    float band = exp(-pow((fract(uTime * 0.35) * 1.6 - 0.3 - height) * 9.0, 2.0));
    float alpha = uFill * (0.25 + 0.75 * line) + band * 0.5;
    vec3 color = mix(body.rgb, vec3(1.0), band * 0.5 + line * 0.12);
    gl_FragColor = vec4(color, min(1.0, max(alpha, edge() * uOutline)));
}
