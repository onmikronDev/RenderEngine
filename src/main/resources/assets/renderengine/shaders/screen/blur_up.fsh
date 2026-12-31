#version 120

// A step back to a larger picture: a ring of samples, so that the pixels of the smaller one do not show.

uniform sampler2D uPicture;
uniform vec2 uTexel; // of the smaller picture

varying vec2 vUv;

void main() {
    vec2 near = uTexel * 0.5;
    vec3 straight = texture2D(uPicture, vUv + vec2(uTexel.x, 0.0)).rgb
            + texture2D(uPicture, vUv - vec2(uTexel.x, 0.0)).rgb
            + texture2D(uPicture, vUv + vec2(0.0, uTexel.y)).rgb
            + texture2D(uPicture, vUv - vec2(0.0, uTexel.y)).rgb;
    vec3 diagonal = texture2D(uPicture, vUv + near).rgb
            + texture2D(uPicture, vUv - near).rgb
            + texture2D(uPicture, vUv + vec2(near.x, -near.y)).rgb
            + texture2D(uPicture, vUv + vec2(-near.x, near.y)).rgb;
    gl_FragColor = vec4((straight + diagonal * 2.0) / 12.0, 1.0);
}
