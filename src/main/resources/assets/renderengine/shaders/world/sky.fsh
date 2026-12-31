#version 120

/** 1 is a gradient of the theme, 2 northern lights, 3 a galaxy. */
uniform int Kind;
uniform float Strength;
/** 0 by day, 1 at night. */
uniform float Night;
uniform float Seconds;
uniform vec4 First;
uniform vec4 Second;

varying vec3 Way;

float hash(vec3 at) {
    at = fract(at * vec3(0.1031, 0.1030, 0.0973));
    at += dot(at, at.yxz + 33.33);
    return fract((at.x + at.y) * at.z);
}

float noise(vec3 at) {
    vec3 cell = floor(at);
    vec3 part = fract(at);
    part = part * part * (3.0 - 2.0 * part);
    return mix(mix(mix(hash(cell), hash(cell + vec3(1, 0, 0)), part.x), mix(hash(cell + vec3(0, 1, 0)), hash(cell + vec3(1, 1, 0)), part.x), part.y),
            mix(mix(hash(cell + vec3(0, 0, 1)), hash(cell + vec3(1, 0, 1)), part.x), mix(hash(cell + vec3(0, 1, 1)), hash(cell + vec3(1, 1, 1)), part.x), part.y), part.z);
}

float clouds(vec3 at) {
    float sum = 0.0;
    float share = 0.5;
    for (int i = 0; i < 5; i++) {
        sum += noise(at) * share;
        at = at * 2.03 + 7.1;
        share *= 0.5;
    }
    return sum;
}

void main() {
    vec3 way = normalize(Way);
    // Below the horizon there is the fog's color.
    float up = smoothstep(-0.02, 0.25, way.y);
    float dim = mix(1.0, 0.35, Night);
    vec3 color;
    float cover;
    if (Kind == 1) {
        color = mix(Second.rgb, First.rgb, smoothstep(0.0, 0.8, way.y)) * dim;
        cover = up;
    } else if (Kind == 2) {
        float light = 0.0;
        float height = 0.0;
        for (int i = 0; i < 12; i++) {
            float layer = 0.6 + float(i) * 0.05;
            vec2 at = way.xz / max(way.y, 0.06) * layer;
            float band = noise(vec3(at * 0.7 + vec2(Seconds * 0.02, 0.0), Seconds * 0.03));
            float line = pow(1.0 - abs(band * 2.0 - 1.0), 14.0) * (0.5 + 0.5 * noise(vec3(at * 5.0, Seconds * 0.15)));
            light += line * (1.0 - float(i) / 12.0);
            height += line * float(i) / 12.0;
        }
        color = mix(First.rgb, Second.rgb, clamp(height / max(light, 0.001), 0.0, 1.0)) * 1.2;
        cover = clamp(light * 0.45, 0.0, 1.0) * smoothstep(0.04, 0.3, way.y) * mix(0.25, 1.0, Night);
    } else {
        // The band goes across the sky at a slant.
        vec3 axis = normalize(vec3(0.5, 0.45, 0.74));
        float away = dot(way, axis);
        float dust = clouds(way * 4.0 + 3.0);
        float band = exp(-away * away * 14.0) * (0.35 + dust);
        float dark = smoothstep(0.45, 0.7, clouds(way * 7.0 + 11.0)) * exp(-away * away * 40.0);
        color = mix(First.rgb, Second.rgb, smoothstep(0.3, 0.7, clouds(way * 2.5))) * band * 0.9 + vec3(0.9, 0.85, 1.0) * pow(band, 3.0) * 0.5;
        color *= 1.0 - 0.7 * dark;
        vec3 cell = floor(way * 160.0);
        float star = hash(cell);
        color += vec3(step(0.9975, star)) * (0.4 + 0.6 * sin(Seconds * 2.0 + star * 9000.0)) * 0.8;
        color += vec3(0.01, 0.01, 0.03);
        cover = up * mix(0.15, 1.0, Night);
    }
    gl_FragColor = vec4(color, cover * Strength);
}
