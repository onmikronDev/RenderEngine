#version 120

uniform sampler2D Texture;
uniform sampler2D Lightmap;
/** Start, end, density, and 1 if the fog must not set in slowly. */
uniform vec4 Range;
/** Where blocks begin to give way to the sky, and where they are gone. */
uniform vec4 Fade;
/** The least alpha that is drawn, and 1 for blocks that one can see through. */
uniform vec4 Layer;

/** Those of the effects: how many, where they are for the eye, and their color times their strength. */
uniform int Lamps;
uniform vec3 LampAt[16];
uniform vec3 LampColor[16];

varying vec3 View;

const float REACH = 9.0;

vec3 lampLight() {
    vec3 normal = normalize(cross(dFdx(View), dFdy(View)));
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 16; i++) {
        if (i >= Lamps) break;
        vec3 way = LampAt[i] - View;
        float far = length(way);
        float left = max(0.0, 1.0 - far / REACH);
        sum += LampColor[i] * left * left * (0.35 + 0.65 * max(0.0, dot(normal, way) / max(far, 0.01))) / (0.4 + 0.25 * far * far);
    }
    return sum * 3.0;
}

void main() {
    vec4 light = texture2D(Lightmap, gl_TexCoord[1].st);
    if (Lamps > 0) light.rgb += lampLight();
    vec4 color = texture2D(Texture, gl_TexCoord[0].st) * gl_Color * light;
    float distance = length(View);
    float t = clamp((distance - Range.x) / (Range.y - Range.x), 0.0, 1.0);
    float soft = t * t * (3.0 - 2.0 * t);
    float fog = mix(soft, max(t, soft), Range.w);
    float clear = (1.0 - fog) * exp(-Range.z * distance);
    float stay = 1.0 - smoothstep(Fade.x, Fade.y, distance);
    float alpha = color.a > Layer.x ? mix(1.0, color.a, Layer.y) * stay : 0.0;
    gl_FragColor = vec4(mix(gl_Fog.color.rgb, color.rgb, clear), alpha);
}
