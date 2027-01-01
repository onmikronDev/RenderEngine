#version 450
// The water that rain leaves on the ground: where it stands, how high, and the rings of drops on it.

uniform float uTime;
/** How much water has gathered in puddles, which takes longer to come and to go. */
uniform float uPool;
/** How much it rains or snows now, while the ground can be wet for longer. */
uniform float uFalling;
/** Waves of what moves in water: where from the block of the viewer and how old, how strong. See Splashes. */
uniform vec4 uWaves[48];
uniform int uWaveCount;

/** Whether water can stand on the block here, at the height that is looked at. Each shader has its own way to know. */
bool holdsWater(ivec2 cell);
/** Whether the ground there is lower, so that water runs down instead of ending before it. */
bool fallsOff(ivec2 cell);
/** The block that places are counted from. */
ivec2 blockOf();

/** How far a place is from ground that has no water, as that of a step or below a roof. */
float roomAt(vec2 at) {
    ivec2 cell = ivec2(floor(at));
    if (!holdsWater(cell)) {
        return 0.0;
    }
    vec2 f = at - vec2(cell);
    const float SHORE = 0.24;
    float room = 1.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            if (x == 0 && y == 0) {
                continue;
            }
            vec2 away = vec2(x == 0 ? 0.0 : x < 0 ? f.x : 1.0 - f.x, y == 0 ? 0.0 : y < 0 ? f.y : 1.0 - f.y);
            float far = length(away);
            if (far < SHORE && !holdsWater(cell + ivec2(x, y))) {
                // Over an edge it bends down and goes on along the wall.
                room = min(room, fallsOff(cell + ivec2(x, y)) ? 0.4 + 0.6 * far / SHORE : far / SHORE);
            }
        }
    }
    return room;
}

/**
 * Noise of num / den cells a block. Its cells are counted in whole numbers from the middle of the world, so a place has
 * the same one from wherever it is seen, and it stays exact far out.
 */
float worldNoise(vec2 at, int num, int den, int other) {
    ivec2 far = blockOf() * num;
    ivec2 whole = far / den - ivec2(lessThan(far % den, ivec2(0)));
    vec2 p = (vec2(far - whole * den) + at * float(num)) / float(den);
    vec2 cell = floor(p);
    vec2 f = p - cell;
    f = f * f * (3.0 - 2.0 * f);
    ivec2 c = whole + ivec2(cell) + other;
    return mix(mix(hash(vec2(c & 1023)), hash(vec2((c + ivec2(1, 0)) & 1023)), f.x),
            mix(hash(vec2((c + ivec2(0, 1)) & 1023)), hash(vec2((c + 1) & 1023)), f.x), f.y);
}

/** From below 0 on dry ground to 1 in the middle of a puddle. They begin small in the lowest places and grow together. */
float gathered(vec2 at) {
    float low = worldNoise(at, 7, 20, 0) * 0.65 + worldNoise(at, 11, 10, 31) * 0.35;
    float edge = mix(0.86, 0.53, min(uPool, 1.0));
    return (low - edge) / 0.09;
}

/**
 * How high the water stands, from 0 to 1. Its edge is round, as that of a drop.
 *
 * @param at from the block of the viewer
 */
float waterAt(vec2 at) {
    float there = min(gathered(at), 1.0);
    if (there <= 0.0 || uPool <= 0.0) {
        return 0.0;
    }
    float dry = 1.0 - there * roomAt(at);
    return (1.0 - dry * dry * dry) * smoothstep(0.0, 0.1, uPool);
}

/** Waves from players, mobs and what has poured down: how the water is tilted, and how much foam there is. */
vec3 wakes(vec3 at) {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < uWaveCount; i++) {
        vec4 wave = uWaves[i * 2];
        float power = uWaves[i * 2 + 1].x;
        vec2 away = at.xz - wave.xz;
        float d = length(away);
        if (wave.w <= 0.0 || abs(at.y - wave.y) > 0.3 || d > wave.w * 1.7 + 0.6) {
            continue;
        }
        float left = max(1.0 - wave.w / 2.2, 0.0);
        float ring = d - wave.w * 1.5;
        float there = exp(-ring * ring * 9.0) * left * left * power / (1.0 + d * 0.7);
        sum.xy += away / max(d, 0.001) * sin(ring * 20.0) * there;
        sum.z += (1.0 - smoothstep(0.0, 0.09, abs(ring + 0.04))) * there * max(1.0 - wave.w * 1.3, 0.0);
    }
    return sum;
}

/** Rings where drops have fallen: how the water is tilted, and how much of a splash there is. */
vec3 rings(vec2 p) {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        vec2 q = p * float[3](1.1, 1.8, 2.9)[i] + float(i) * 17.3;
        vec2 cell = floor(q);
        // Large and small ones, each in its own time
        float own = hash(cell + 7.7);
        float clock = uTime * (1.1 + 0.9 * own) + own * 7.0;
        float age = fract(clock);
        float turn = mod(floor(clock), 512.0);
        if (hash(cell + turn * 1.7 + 3.0) > 0.3 + 0.6 * uFalling) {
            continue;
        }
        vec2 middle = 0.32 + 0.36 * vec2(hash(cell + turn * 3.1), hash(cell + turn * 5.3 + 40.0));
        vec2 away = q - cell - middle;
        float d = length(away);
        float big = 0.45 + 0.75 * hash(cell + turn * 9.1);
        float ring = d - age * 0.36 * big;
        sum.xy += away / max(d, 0.001) * sin(ring * 42.0 / big) * exp(-ring * ring * 260.0 / (big * big)) * (1.0 - age) * (1.0 - age) * big * 1.35;
        // The drop itself, and the crown it throws up.
        sum.z += (1.0 - smoothstep(0.0, 0.035, abs(d - age * 0.36 * big))) * (1.0 - smoothstep(0.05, 0.25, age)) * 0.5;
    }
    return sum * uFalling;
}
