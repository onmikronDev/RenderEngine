#version 330
// Molten rock: plates of dark crust that drift on it, with bright cracks between them.

uniform bool uLava;
uniform float uLavaGlow;

float lavaHash(ivec2 p) {
    uvec2 q = uvec2(p) * uvec2(1597334673u, 3812015801u);
    uint n = (q.x ^ q.y) * 1597334673u;
    return float((n ^ (n >> 15u)) >> 8u) / 16777216.0;
}

float lavaNoise(vec2 p) {
    ivec2 cell = ivec2(floor(p));
    vec2 f = p - vec2(cell);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(lavaHash(cell), lavaHash(cell + ivec2(1, 0)), f.x),
            mix(lavaHash(cell + ivec2(0, 1)), lavaHash(cell + ivec2(1, 1)), f.x), f.y);
}

float lavaRough(vec2 p) {
    return lavaNoise(p) * 0.55 + lavaNoise(p * 2.1 + 17.0) * 0.3 + lavaNoise(p * 4.3 + 41.0) * 0.15;
}

/** How far it is to the edge of a plate, and a number of its own for each plate. */
vec2 lavaPlate(vec2 p, float time) {
    ivec2 cell = ivec2(floor(p));
    vec2 f = p - vec2(cell);
    float nearest = 9.0;
    float second = 9.0;
    float own = 0.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            ivec2 o = ivec2(x, y);
            float a = lavaHash(cell + o);
            float b = lavaHash(cell + o + 57);
            vec2 middle = vec2(o) + 0.5 + 0.38 * vec2(sin(time * 0.23 + a * 6.28), cos(time * 0.19 + b * 6.28));
            float d = length(middle - f);
            if (d < nearest) {
                second = nearest;
                nearest = d;
                own = a;
            } else if (d < second) {
                second = d;
            }
        }
    }
    return vec2(second - nearest, own);
}

/** @param size of a pixel there, in blocks; finer things than that are left out
    @return heat from 0 to 1, how rough the crust is, and how much it is tilted along both ways */
vec4 lavaAt(vec2 p, float time, float size) {
    p += vec2(0.05, 0.03) * time;
    vec2 warp = vec2(lavaNoise(p * 0.45 + time * 0.03), lavaNoise(p * 0.45 + 31.0 - time * 0.03));
    vec2 bent = p + (warp - 0.5) * 1.8 + (vec2(lavaNoise(p * 2.3), lavaNoise(p * 2.3 + 63.0)) - 0.5) * 0.35;
    float region = smoothstep(0.25, 0.75, lavaNoise(p * 0.21 + 9.0 - time * 0.02) * 0.65 + warp.x * 0.35);
    vec2 plate = lavaPlate(bent * 0.62, time);
    float wide = mix(0.07, 0.42, region) + size * 0.6;
    float crack = 1.0 - smoothstep(0.0, wide, plate.x);
    float around = exp(-plate.x * mix(6.0, 2.2, region)) * mix(0.5, 0.75, region);
    float fine = 0.0;
    float detail = 1.0 - smoothstep(0.04, 0.25, size);
    if (detail > 0.0) {
        float vein = lavaPlate(bent * 1.9 + 23.0, time * 1.4).x;
        fine = (1.0 - smoothstep(0.0, 0.08 + 0.12 * region + size, vein)) * (0.12 + 0.35 * region) * detail;
    }
    float crust = mix(0.5, lavaRough(bent * 3.5), detail);
    float heat = clamp(max(crack, around + fine) * (0.72 + 0.5 * crust) + region * 0.2 * crust, 0.0, 1.0);
    // From far away only the middle of it all is left.
    heat = mix(heat, 0.3 + 0.25 * region, smoothstep(0.4, 2.5, size));
    vec2 tilt = vec2(fract(plate.y * 13.7), fract(plate.y * 57.3)) - 0.5;
    tilt = tilt * 0.07 + (vec2(lavaNoise(bent * 2.6 + 5.0), lavaNoise(bent * 2.6 + 81.0)) - 0.5) * 0.1;
    return vec4(heat, crust, tilt * (1.0 - smoothstep(0.1, 1.0, size)));
}

/** What it shines by itself. */
vec3 lavaShine(float heat) {
    return vec3(1.7, 0.27, 0.012) * pow(heat, 2.0) + vec3(1.3, 0.85, 0.12) * pow(heat, 7.0) + vec3(0.035, 0.0025, 0.0);
}

vec3 lavaCrust(float crust) {
    return vec3(0.03, 0.016, 0.012) * (0.1 + crust * crust * 2.6);
}

/** On a side it runs down, on a slope along it, and still lava only drifts.
    @param p in the world, @param n its side */
vec4 lavaOn(vec3 p, vec3 n, float time, float size) {
    if (abs(n.y) < 0.5) {
        return lavaAt(vec2(p.x + p.z, p.y * 0.55 + time * 0.55), time, size);
    }
    vec2 slope = n.xz / max(abs(n.y), 0.1);
    if (dot(slope, slope) < 0.0009) {
        return lavaAt(p.xz, time, size);
    }
    // Two that run a short way and start again in turns, as each block runs its own way.
    vec2 way = normalize(slope) * 0.9;
    float phase = fract(time * 0.3);
    float other = fract(time * 0.3 + 0.5);
    vec4 one = lavaAt(p.xz - way * (phase - 0.5), time, size);
    vec4 two = lavaAt(p.xz - way * (other - 0.5), time, size);
    return mix(one, two, abs(phase * 2.0 - 1.0));
}

/** How much of what is around shows on it. */
float lavaMirror(float facing, float heat) {
    return (0.035 + 0.965 * pow(1.0 - clamp(facing, 0.0, 1.0), 4.5)) * (1.0 - 0.55 * heat);
}
