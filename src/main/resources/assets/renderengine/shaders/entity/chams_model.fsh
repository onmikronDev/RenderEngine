#version 120

uniform sampler2D uWorldDepth;
uniform vec2 uSize;
uniform vec4 uHidden;
uniform vec4 uVisible;
/** 1 to leave out where uTexture is see-through. */
uniform sampler2D uTexture;
uniform float uTextured;
/** 1 for one even color. */
uniform float uFlat;

varying float vLight;
varying vec2 vTexture;
varying float vHeight;
/** 1 to give the height as alpha, for the shader of a style: 0.1 at the feet, 1 at the top. */
uniform float uHeights;

// In blocks. Less than this behind something is not hidden: armor, or the player's own arm.
const float MARGIN = 0.6;

float blocks(float depth) {
    return gl_ProjectionMatrix[3][2] / (depth * 2.0 - 1.0 + gl_ProjectionMatrix[2][2]);
}

void main() {
    if (uTextured > 0.5 && texture2D(uTexture, vTexture).a < 0.1) discard;
    float world = texture2D(uWorldDepth, gl_FragCoord.xy / uSize).r;
    vec4 color = blocks(gl_FragCoord.z) - blocks(world) > MARGIN ? uHidden : uVisible;
    if (color.a == 0.0) discard;
    float alpha = uHeights > 0.5 ? 0.1 + 0.9 * clamp(vHeight, 0.0, 1.0) : color.a;
    gl_FragColor = vec4(color.rgb * mix(vLight, 1.0, uFlat), alpha);
}
