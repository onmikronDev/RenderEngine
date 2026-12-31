#version 120

uniform sampler2D uAtlas;
uniform vec2 uUnitRange; // distance range divided by the atlas size

varying vec2 vTexCoord;
varying vec4 vColor;

float median(float r, float g, float b) {
    return max(min(r, g), min(max(r, g), b));
}

void main() {
    vec3 msd = texture2D(uAtlas, vTexCoord).rgb;
    float sd = median(msd.r, msd.g, msd.b);
    vec2 screenTexSize = vec2(1.0) / max(fwidth(vTexCoord), vec2(1e-6));
    float screenPxRange = max(0.5 * dot(uUnitRange, screenTexSize), 1.0);
    float alpha = clamp(screenPxRange * (sd - 0.5) + 0.5, 0.0, 1.0);
    if (alpha <= 0.001) discard;
    gl_FragColor = vec4(vColor.rgb, vColor.a * alpha);
}
