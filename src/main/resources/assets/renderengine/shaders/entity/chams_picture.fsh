#version 120

uniform sampler2D uPicture;
uniform vec2 uPixel;
uniform float uFill;
uniform float uOutline;

varying vec2 vUv;

void main() {
    vec4 color = texture2D(uPicture, vUv);
    if (color.a == 0.0) discard;
    float around = min(min(texture2D(uPicture, vUv + vec2(uPixel.x, 0.0)).a, texture2D(uPicture, vUv - vec2(uPixel.x, 0.0)).a),
                       min(texture2D(uPicture, vUv + vec2(0.0, uPixel.y)).a, texture2D(uPicture, vUv - vec2(0.0, uPixel.y)).a));
    float edge = around == 0.0 ? uOutline : 0.0;
    gl_FragColor = vec4(color.rgb, color.a * max(uFill, edge));
}
