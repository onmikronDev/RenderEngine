#version 120

// Light where someone was hit, added to the picture. vSpot: place from -1 to 1, which shape, and its age from 0 to 1.

varying vec4 vSpot;
varying vec4 vColor;

float hash(float n) {
    return fract(sin(n) * 43758.5453);
}

/** Goes around without a seam. */
float around(float angle, float count, float seed) {
    float x = (angle / 6.2831853 + 0.5) * count;
    float i = floor(x);
    return mix(hash(i + seed), hash(mod(i + 1.0, count) + seed), smoothstep(0.0, 1.0, x - i));
}

void main() {
    vec2 p = vSpot.xy;
    float age = clamp(vSpot.w, 0.0, 1.0);
    float r = length(p);
    // It may come a little below what was given.
    float kind = floor(vSpot.z + 0.5);
    float seed = floor(kind / 8.0);
    float shape = kind - seed * 8.0;
    float light;
    float core;
    if (shape < 0.5) {
        // A flash with rays of different lengths.
        float rays = pow(around(atan(p.y, p.x), 22.0, seed), 3.0);
        float soft = exp(-r * r * 9.0) * 0.8;
        core = exp(-r * r * 90.0) * 1.6 + exp(-r * (5.0 + 9.0 * (1.0 - rays))) * 0.7;
        light = soft + core;
    } else if (shape < 1.5) {
        // A spark: bright at the head, gone at the tail.
        float along = p.x * 0.5 + 0.5;
        float width = mix(0.12, 0.5, along);
        core = exp(-p.y * p.y / (width * width * 0.16)) * along * along * (1.0 - smoothstep(0.86, 1.0, along));
        light = core + 0.35 * exp(-p.y * p.y / (width * width)) * along * (1.0 - smoothstep(0.8, 1.0, along));
    } else if (shape < 2.5) {
        // A wave that thins out and tears.
        float at = 0.82 + 0.05 * (around(atan(p.y, p.x), 26.0, seed) - 0.5);
        float width = mix(0.16, 0.025, age);
        float d = (r - at) / width;
        core = exp(-d * d * 6.0);
        light = core * 0.8 + (r < at ? exp(d * 0.55) * 0.3 : 0.0);
        light *= mix(1.0, smoothstep(age * 0.9 - 0.25, age * 0.9 + 0.15, around(atan(p.y, p.x), 34.0, seed + 9.0)), smoothstep(0.3, 0.9, age));
        core *= 1.0 - age;
    } else if (shape < 3.5) {
        // A cut: thin at both ends, drawn from one to the other.
        float arc = p.y - 0.22 * (1.0 - p.x * p.x) + 0.11;
        float ends = max(0.0, 1.0 - p.x * p.x);
        float head = age * 3.4 - 0.9;
        // To a point where it is being drawn.
        float tip = clamp((head - p.x) / 0.6, 0.0, 1.0);
        float width = (0.012 + 0.085 * ends * ends * (1.0 - age * 0.7)) * max(tip, 0.02);
        float drawn = tip * smoothstep(head - 3.0, head - 1.6, p.x);
        core = exp(-arc * arc / (width * width) * 2.2) * ends * drawn * 1.5;
        light = core + 0.35 * exp(-abs(arc) / (width * 1.7)) * ends * drawn;
    } else if (shape > 5.5) {
        // A piece of a band, bright in the middle. With an age of 1 it is only the glow around one.
        core = exp(-p.y * p.y * 60.0) * (1.0 - age);
        light = core * 0.9 + mix(0.35, 0.75, age) * exp(-p.y * p.y * 7.0) * (1.0 - smoothstep(0.7, 1.0, abs(p.y)));
    } else if (shape > 4.5) {
        // A star, for particles.
        vec2 q = abs(p);
        core = exp(-r * r * 40.0) + exp(-q.x * 5.0 - q.y * 34.0) * 0.7 + exp(-q.y * 5.0 - q.x * 34.0) * 0.7;
        light = core + 0.4 * exp(-r * r * 7.0);
    } else {
        // A pillar.
        float up = p.y * 0.5 + 0.5;
        float width = mix(0.55, 0.12, age);
        core = exp(-p.x * p.x / (width * width * 0.08)) * (1.0 - up) * 0.8;
        light = core + 0.6 * exp(-p.x * p.x / (width * width * 0.6)) * (1.0 - up) * (1.0 - up);
        light *= smoothstep(0.0, 0.04, up) * (1.0 - smoothstep(0.75, 1.0, abs(p.x)));
    }
    if (shape < 0.5 || shape > 4.5 && shape < 5.5 || shape > 1.5 && shape < 2.5) {
        light *= (1.0 - smoothstep(0.8, 1.0, r));
    }
    light *= vColor.a;
    if (light < 0.003) discard;
    // The hottest part is paler, but keeps its color.
    vec3 color = mix(vColor.rgb, vec3(1.0), clamp(core * 0.4, 0.0, 0.5));
    gl_FragColor = vec4(color * min(light, 1.0), 1.0);
}
