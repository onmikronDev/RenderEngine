#version 450
// A drop is a small lens: it shows what is around it, brighter than it is.

uniform sampler2D uPicture;
uniform sampler2D uDepth;
uniform vec3 uSky;
uniform float uFlash;

in vec2 vAt;
in float vStrength;
flat in int vRound;
out vec4 oColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    if (vStrength <= 0.0 || gl_FragCoord.z > texelFetch(uDepth, pixel, 0).r) {
        discard;
    }
    float shape = vRound == 1 ? 1.0 - smoothstep(0.55, 1.0, length(vAt)) : (1.0 - vAt.x * vAt.x) * (1.0 - smoothstep(0.2, 1.0, abs(vAt.y)));
    vec2 uv = gl_FragCoord.xy / vec2(textureSize(uDepth, 0));
    vec3 seen = pow(textureLod(uPicture, clamp(uv + vec2(vAt.x * 0.035, 0.05), 0.0, 1.0), 0.0).rgb, vec3(2.2))
            + pow(textureLod(uPicture, clamp(uv + vec2(-vAt.x * 0.06, -0.03), 0.0, 1.0), 0.0).rgb, vec3(2.2));
    vec3 color = seen * 0.6 + uSky * 0.4 + vec3(0.62, 0.72, 1.0) * uFlash * 0.8;
    float alpha = shape * vStrength * 0.75;
    if (vRound == 2) {
        // Water that pours is full of air.
        color = seen * 0.7 + uSky * 0.9 + 0.006;
        alpha = shape * vStrength * 0.6;
    }
    oColor = vec4(color * alpha, alpha);
}
