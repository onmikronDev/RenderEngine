#version 120

// Glowing wings, bubbles and rings around who moves. vSpot: the place, which shape, and its age or the open part of a
// wing, from 0 to 1. vSecond: the second color and the time in seconds. The result covers a little of what is behind it.

varying vec4 vSpot;
varying vec4 vColor;
varying vec4 vSecond;

const float TAU = 6.2831853;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

/** x: how far along from a to b, y: the distance to that line. */
vec2 line(vec2 p, vec2 a, vec2 b) {
    vec2 way = b - a;
    float h = clamp(dot(p - a, way) / dot(way, way), 0.0, 1.0);
    return vec2(h, length(p - a - way * h));
}

float glow;
float core;
float cover;

/** The upper edge of a feathered wing. */
vec2 arm(float t) {
    return t < 0.45 ? mix(vec2(0.0), vec2(0.62, 0.66), sin(t / 0.45 * 1.5708)) : mix(vec2(0.62, 0.66), vec2(1.12, 0.6), (t - 0.45) / 0.55);
}

void feathers(vec2 p, bool burning, float time) {
    float nearest = 9.0;
    if (burning) {
        float up = noise(p * 5.0 + vec2(-time * 2.6, time * 1.2)) - 0.5;
        p += vec2(up, noise(p * 6.0 + vec2(time * 2.2, 7.0)) - 0.5) * (0.08 + 0.16 * clamp(p.x, 0.0, 1.5));
    }
    // Long ones behind, short ones in front.
    for (int row = 0; row < 3; row++) {
        float part = float(row);
        for (int i = 0; i < 11; i++) {
            float t = (float(i) + 0.5 * part) / 10.0;
            if (t > 1.0) continue;
            vec2 from = arm(t);
            float angle = mix(-1.75, 0.02, pow(t, 1.35)) + 0.05 * part;
            float size = mix(0.62, 1.0, t) * (1.0 - 0.3 * part) * (burning ? 0.85 + 0.25 * noise(vec2(float(i) * 3.1, time * 3.0)) : 1.0) * 0.78;
            vec2 l = line(p, from, from + vec2(cos(angle), sin(angle)) * size);
            float width = 0.072 * (0.35 + 0.65 * sin(3.1416 * pow(l.x, 0.62))) * (1.0 - 0.6 * smoothstep(0.8, 1.0, l.x));
            float d = l.y - width;
            nearest = min(nearest, d);
            float inside = 1.0 - smoothstep(-0.008, 0.008, d);
            float shade = 0.20 + 0.22 * l.x + 0.10 * part;
            float edge = exp(-abs(d) * 95.0);
            float spine = burning ? 0.0 : exp(-l.y * 240.0) * 0.45 * (1.0 - l.x);
            glow = mix(glow, shade + spine, inside) + edge * 0.34 * (1.0 - 0.4 * part);
            core = mix(core, spine, inside) + edge * 0.16;
            cover = max(cover, inside);
        }
    }
    float bone = 9.0;
    for (int i = 0; i < 6; i++) bone = min(bone, line(p, arm(float(i) / 6.0), arm(float(i + 1) / 6.0)).y);
    float top = exp(-bone * bone * 900.0);
    glow += top * 0.7;
    core += top * 0.6;
    glow += exp(-max(nearest, 0.0) * 13.0) * 0.26;
    if (burning) {
        glow *= 0.8 + 0.6 * noise(p * 7.0 - vec2(time * 4.0, 0.0));
        cover *= 0.4;
    }
}

vec2 finger(int i) {
    if (i == 0) return vec2(1.72, 0.42);
    if (i == 1) return vec2(1.62, -0.28);
    if (i == 2) return vec2(1.22, -0.78);
    if (i == 3) return vec2(0.68, -0.92);
    if (i == 4) return vec2(0.16, -0.70);
    return vec2(0.0, 0.0);
}

void membrane(vec2 p, float time) {
    vec2 wrist = vec2(0.56, 0.78);
    vec2 q = p - wrist;
    float r = length(q);
    // Downwards from the first finger, all the way around.
    float at = mod(-atan(q.y, q.x) + 0.3, TAU);
    float nearest = 9.0;
    for (int i = 0; i < 5; i++) {
        vec2 a = finger(i) - wrist;
        vec2 b = finger(i + 1) - wrist;
        float from = mod(-atan(a.y, a.x) + 0.3, TAU);
        float to = mod(-atan(b.y, b.x) + 0.3, TAU);
        if (at >= from && at < to) {
            float k = (at - from) / (to - from);
            float edge = mix(length(a), length(b), k) * (1.0 - (i == 4 ? 0.06 : 0.24) * sin(3.1416 * k));
            float d = r - edge;
            nearest = d;
            float inside = 1.0 - smoothstep(-0.01, 0.01, d);
            float veins = pow(1.0 - abs(noise(vec2(k * 7.0, r * 5.0) + float(i) * 9.0) * 2.0 - 1.0), 7.0);
            glow += inside * (0.16 + 0.26 * smoothstep(0.35, 1.0, r / edge) + 0.16 * veins + 0.05 * sin(r * 9.0 - time * 3.0));
            cover = inside;
            float rim = exp(-abs(d) * 60.0);
            glow += rim * 0.55;
            core += rim * 0.3;
        }
    }
    float bone = min(line(p, vec2(0.0), wrist).y * 0.8, line(p, wrist, wrist + vec2(-0.05, 0.2)).y * 1.3);
    for (int i = 0; i < 5; i++) {
        vec2 l = line(p, wrist, finger(i));
        bone = min(bone, l.y * (1.0 + l.x * 1.4));
    }
    float bones = exp(-bone * bone * 1700.0);
    glow += bones * 0.95 + exp(-bone * 18.0) * 0.22;
    core += bones * 0.8;
    cover = max(cover, bones);
    glow += exp(-max(min(nearest, bone), 0.0) * 13.0) * 0.18;
}

void lobe(vec2 p, float middle, float spread, float size, float time) {
    float r = length(p);
    float a = (atan(p.y, p.x) - middle) / spread;
    if (abs(a) >= 1.0) {
        return;
    }
    float edge = size * pow(cos(a * 1.5708), 0.42) * (1.0 + 0.035 * sin(a * 16.0));
    float d = r - edge;
    float inside = 1.0 - smoothstep(-0.012, 0.012, d);
    float along = r / max(edge, 0.01);
    float veins = pow(abs(cos(a * 9.4)), 26.0) * smoothstep(0.1, 0.4, along);
    float band = smoothstep(0.76, 0.8, along);
    float spots = exp(-pow(length(vec2(fract(a * 4.5) - 0.5, (along - 0.88) * 6.0)), 2.0) * 22.0);
    float cells = exp(-pow((along - 0.52 - 0.06 * cos(a * 9.4)) * 26.0, 2.0));
    float shine = 0.5 + 0.5 * sin(along * 7.0 - time * 2.4 + a * 2.0);
    glow += inside * (0.18 + 0.16 * shine + veins * 0.4 + cells * 0.3 - band * 0.12 + spots * 0.9);
    core += inside * (spots * 0.8 + veins * 0.12);
    cover = max(cover, inside);
    float rim = exp(-abs(d) * 60.0) * smoothstep(1.0, 0.94, abs(a));
    glow += rim * 0.75 + exp(-max(d, 0.0) * 12.0) * 0.25 * smoothstep(1.0, 0.7, abs(a));
    core += rim * 0.4;
}

void blades(vec2 p, float time) {
    for (int i = 0; i < 7; i++) {
        float k = float(i) / 6.0;
        float angle = mix(0.72, -1.05, k);
        float size = mix(1.62, 0.72, abs(k - 0.18) * 1.15);
        vec2 way = vec2(cos(angle), sin(angle));
        float start = 0.2 + 0.05 * sin(time * 2.0 + float(i));
        vec2 l = line(p, way * start, way * size);
        // Widest near the body, a point at the end.
        float width = 0.062 * min(l.x * 7.0, 1.0) * (1.0 - l.x);
        float d = l.y - width;
        float inside = 1.0 - smoothstep(-0.006, 0.006, d);
        float runs = pow(0.5 + 0.5 * sin(l.x * 8.0 - time * 6.0 + float(i) * 0.7), 6.0);
        glow += inside * (0.35 + 0.5 * runs) + exp(-abs(d) * 75.0) * 0.6 + exp(-max(d, 0.0) * 17.0) * 0.26;
        core += inside * (0.2 + 0.6 * runs) + exp(-abs(d) * 75.0) * 0.35;
        cover = max(cover, inside * 0.7);
    }
}

/** Metal arms, each with a straight plate of light in three pieces. */
void machine(vec2 p, float time) {
    for (int i = 3; i >= 0; i--) {
        float n = float(i);
        float angle = 0.80 - n * 0.47;
        float size = 1.72 - 0.20 * n;
        vec2 way = vec2(cos(angle), sin(angle));
        vec2 q = p - vec2(0.02, 0.10 - 0.07 * n);
        q = vec2(dot(q, way), dot(q, vec2(-way.y, way.x)));
        float start = 0.36 * size;
        // The arm, with a joint where the plate begins.
        float metal = max(abs(q.y) - 0.026, max(-q.x, q.x - start - 0.10));
        metal = min(metal, max(abs(q.x - start) - 0.055, abs(q.y) - 0.06));
        float solid = 1.0 - smoothstep(-0.006, 0.006, metal);
        // The plate: cut off at an angle, narrower towards the end.
        float x = q.x + q.y * 1.1;
        float along = clamp((x - start) / (size - start), 0.0, 1.0);
        float plate = max(abs(q.y) - mix(0.085, 0.052, along), max(start + 0.09 - x, x - size));
        float gap = abs(fract(along * 3.0 + 0.5) - 0.5) * (size - start) / 3.0;
        if (along > 0.17 && along < 0.83) plate = max(plate, 0.018 - gap);
        float lit = 1.0 - smoothstep(-0.006, 0.006, plate);
        float runs = pow(0.5 + 0.5 * sin(along * 5.0 - time * 5.0 + n * 0.8), 8.0);
        float middle = exp(-q.y * q.y * 900.0);
        glow = mix(glow, 0.62 + 0.3 * middle + 0.3 * runs, lit) + exp(-abs(plate) * 90.0) * 0.45 + exp(-max(plate, 0.0) * 15.0) * 0.2;
        core = mix(core, 0.75 * middle + 0.35 * runs, lit) + exp(-abs(plate) * 90.0) * 0.3;
        cover = max(cover, lit * 0.9);
        float shine = exp(-abs(metal) * 160.0) * 0.3 + 0.06;
        glow = mix(glow, shine, solid);
        core = mix(core, shine * 2.0, solid);
        cover = mix(cover, 1.7, solid);
    }
}

void main() {
    vec2 p = vSpot.xy;
    float shape = floor(vSpot.z + 0.5);
    float age = clamp(vSpot.w, 0.0, 1.0);
    float time = vSecond.a;
    float r = length(p);
    float mixed;
    vec3 tint = vec3(0.0);
    glow = 0.0;
    core = 0.0;
    cover = 0.0;
    if (shape < 4.5 || shape > 7.5) {
        if (shape > 7.5) machine(p, time);
        else if (shape < 0.5) feathers(p, false, time);
        else if (shape < 1.5) membrane(p, time);
        else if (shape < 2.5) {
            lobe(p, 0.55, 0.78, 1.6, time);
            lobe(p, -0.86, 0.68, 1.12, time);
        } else if (shape < 3.5) blades(p, time);
        else feathers(p, true, time);
        mixed = clamp(length(p) / 1.6, 0.0, 1.0);
        // While it opens, light runs out along it.
        float front = age * 2.4;
        float shown = 1.0 - smoothstep(front - 0.25, front, length(p) - 0.1);
        glow = glow * shown + shown * (1.0 - age) * exp(-abs(length(p) + 0.2 - front) * 7.0) * step(0.02, glow);
        cover *= shown;
        // Never a visible end of what it is drawn on.
        float border = smoothstep(-0.12, 0.0, p.x) * smoothstep(1.9, 1.75, p.x) * smoothstep(1.15, 1.02, abs(p.y));
        glow *= border;
        cover *= border;
    } else if (shape < 5.5) {
        // A soap bubble that wobbles, and bursts in the end.
        float angle = atan(p.y, p.x);
        float calm = 1.0 - age;
        float edge = 0.86 + 0.035 * (0.4 + calm) * sin(angle * 2.0 + time * 5.0) + 0.02 * sin(angle * 3.0 - time * 6.5);
        float in01 = r / edge;
        float pop = smoothstep(0.82, 1.0, age);
        float inside = 1.0 - smoothstep(0.985, 1.01, in01);
        float film = pow(clamp(in01, 0.0, 1.0), 5.0);
        float swirl = noise(p * 2.6 + vec2(time * 0.5, -time * 0.35)) + 0.5 * noise(p * 5.5 - time * 0.4);
        glow = inside * (0.05 + film * 0.6) + exp(-abs(r - edge) * 55.0) * 0.8 + exp(-max(r - edge, 0.0) * 16.0) * 0.22 * step(edge, r);
        core = exp(-abs(r - edge) * 80.0) * 0.5;
        float shine = exp(-pow(length((p - vec2(-0.36, 0.42)) * vec2(1.0, 1.5)) * 6.5, 2.0));
        float back = exp(-pow(length(p - vec2(0.42, -0.44)) * 11.0, 2.0));
        glow += (shine * 0.9 + back * 0.4) * inside;
        core += (shine * 1.4 + back * 0.5) * inside;
        tint = (0.5 + 0.5 * cos(TAU * (swirl * 1.1 + film * 0.8 + vec3(0.0, 0.33, 0.67)))) * inside * (0.12 + 0.4 * film);
        float torn = mix(1.0, smoothstep(pop * 1.1 - 0.08, pop * 1.1 + 0.05, noise(p * 7.0 + 3.0)), step(0.001, pop));
        glow *= torn;
        core *= torn;
        tint *= torn;
        cover = inside * 0.12 * torn;
        mixed = clamp(p.y * 0.5 + 0.5, 0.0, 1.0);
    } else if (shape < 6.5) {
        // A circle of signs on the ground, turning.
        float angle = atan(p.y, p.x);
        float turn = angle + time * 0.7;
        float rings = exp(-abs(r - 0.9) * 55.0) + exp(-abs(r - 0.72) * 65.0) * 0.8 + exp(-abs(r - 0.36) * 65.0) * 0.6;
        float cell = turn / TAU * 18.0;
        vec2 sign = vec2(fract(cell) - 0.5, (r - 0.81) * 7.0);
        float kind = floor(mod(cell, 18.0));
        float strokes = 0.0;
        for (int i = 0; i < 3; i++) {
            float n = float(i);
            vec2 a = vec2(hash(vec2(kind, n)) - 0.5, hash(vec2(kind, n + 4.0)) - 0.5) * vec2(0.55, 0.75);
            vec2 b = vec2(hash(vec2(kind, n + 8.0)) - 0.5, hash(vec2(kind, n + 12.0)) - 0.5) * vec2(0.55, 0.75);
            strokes += exp(-line(sign, a, b + vec2(0.001)).y * 17.0);
        }
        // Two triangles against each other.
        float star = 0.0;
        for (int i = 0; i < 2; i++) {
            float side = mod(angle - time * 0.9 + float(i) * TAU / 6.0, TAU / 3.0) - TAU / 6.0;
            star += exp(-abs(r * cos(side) - 0.36) * 60.0) * step(r, 0.725);
        }
        glow = rings + strokes * 0.95 + star * 0.95 + exp(-abs(r - 0.81) * 7.0) * 0.32;
        core = rings * 0.4 + strokes * 0.35 + star * 0.3;
        glow *= 1.0 - smoothstep(0.93, 1.0, r);
        mixed = r;
    } else {
        // A thin ring of light.
        float width = mix(14.0, 34.0, age);
        float d = abs(r - 0.82);
        float runs = 0.65 + 0.35 * sin(atan(p.y, p.x) * 3.0 + time * 5.0);
        glow = (exp(-d * width * 1.6) + exp(-d * 9.0) * 0.5) * runs * (1.0 - smoothstep(0.9, 1.0, r));
        core = exp(-d * width * 2.0) * 0.7 * runs;
        mixed = 0.5 + 0.5 * sin(atan(p.y, p.x) + time * 2.0);
    }
    vec3 color = mix(vColor.rgb, vSecond.rgb, mixed);
    color = mix(color, vec3(1.0), clamp(core * 0.55, 0.0, 0.75)) * min(glow, 1.4) + tint;
    float alpha = clamp(max(cover * 0.55, max(color.r, max(color.g, color.b)) * 0.6), 0.0, 1.0);
    if (alpha * vColor.a < 0.003) discard;
    gl_FragColor = vec4(color, alpha) * vColor.a;
}
