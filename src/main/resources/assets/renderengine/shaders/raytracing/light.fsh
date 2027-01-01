// Light that comes from blocks around, from lamps and from what modules let glow, and the sun in the air. Mixed with the last pictures.

uniform sampler2D uLastLight;
uniform sampler2D uLastSurface;
uniform mat4 uLastView;
uniform vec3 uLastEye;
/** How far the viewer has moved since. */
uniform vec3 uMoved;
uniform bool uFirst;
uniform int uFrame;
/** Of this picture, which is smaller than the shot. */
uniform ivec3 uSize;
/** Rays for each pixel, 0 for no light from blocks. */
uniform int uRays;
/** Whether to rely more on the last pictures. */
uniform bool uThrifty;
uniform bool uAir;
uniform float uLavaLight;
uniform vec3 uSunLight;
uniform vec3 uSkyLight;
uniform vec3 uEdgeLight;
/** Lower corner and strength, upper corner, color: of each thing that glows. */
uniform vec4 uGlows[48];
uniform int uGlowCount;

in vec2 vUv;
/** 1 is what a place under the open sky has. In alpha the light in the air. */
layout(location = 0) out vec4 oLight;
/** Side, distance or -1 for the sky, and how many pictures are in it: the side as two numbers. */
layout(location = 1) out vec4 oSurface;

const float FAR = 96.0;
uint seed;

float random() {
    seed = seed * 747796405u + 2891336453u;
    uint word = ((seed >> ((seed >> 28u) + 4u)) ^ seed) * 277803737u;
    return float((word >> 22u) ^ word) / 4294967296.0;
}

vec3 around(vec3 n) {
    float z = random() * 2.0 - 1.0;
    float a = random() * 6.2831853;
    return normalize(n * 1.001 + vec3(sqrt(1.0 - z * z) * vec2(cos(a), sin(a)), z));
}

bool isFree(vec3 from, vec3 way, float longest) {
    float t;
    vec3 n;
    vec4 voxel;
    return !trace(from, way, longest, BLOCKS, t, n, voxel);
}

vec3 lightFrom(vec3 o, vec3 d) {
    float t;
    vec3 n;
    vec4 voxel;
    if (!trace(o, d, 64.0, BLOCKS, t, n, voxel)) {
        return mix(uEdgeLight, uSkyLight, smoothstep(0.0, 0.5, d.y)) * throughGlass(o, d, 64.0);
    }
    int kind = int(voxel.a * 255.0 + 0.5);
    if (kind == 14 || kind == 10) {
        // Lava is less red than it looks, or nothing blue would be left near it.
        return vec3(5.6, 1.9, 0.66) * uLavaLight;
    }
    vec3 color = pow(voxel.rgb, vec3(2.2));
    if (((kind - 1) & 8) != 0) {
        return color * 6.0;
    }
    vec3 light = mix(uEdgeLight, uSkyLight, 0.5) * (0.3 + 0.2 * n.y);
    float facing = dot(n, uSunDir);
    if (facing > 0.0 && uSunLight.r + uSunLight.b > 0.0 && isFree(o + d * t + n * 0.01, uSunDir, FAR)) {
        light += uSunLight * facing;
    }
    // Dark dyes give little light. More than real from what has a color, or white walls beside it would stay white.
    float most = max(color.r, max(color.g, color.b));
    float vivid = (most - min(color.r, min(color.g, color.b))) / max(most, 0.001);
    // But less from earth and wood, which are everywhere and would make all stone brown.
    float brown = color.r > color.g && color.g > color.b ? smoothstep(0.15, 0.4, color.g / color.r) : 0.0;
    // Gold, yellow and orange are far more vivid than those.
    brown *= 1.0 - smoothstep(0.84, 0.91, vivid);
    return color * light * (1.0 + 9.0 * smoothstep(0.6, 0.92, vivid) * (1.0 - 0.75 * brown));
}

/** What one of the glowing things, another one each time, gives to a place. */
vec3 glowAt(vec3 p, vec3 n) {
    if (uGlowCount == 0) {
        return vec3(0.0);
    }
    int i = min(int(random() * float(uGlowCount)), uGlowCount - 1) * 3;
    vec3 way = mix(uGlows[i].xyz, uGlows[i + 1].xyz, vec3(random(), random(), random())) - p;
    float d = length(way);
    if (d > 14.0) {
        return vec3(0.0);
    }
    way /= max(d, 0.001);
    float facing = max(dot(n, way) * 0.8 + 0.2, 0.0);
    if (facing <= 0.0 || d > 0.05 && !isFree(p, way, d - 0.03)) {
        return vec3(0.0);
    }
    float fade = 1.0 - d / 14.0;
    return uGlows[i + 2].rgb * uGlows[i].w * facing * fade * fade * 45.0 / (1.0 + d * d * 0.6) * float(uGlowCount);
}

vec2 folded(vec3 n) {
    n /= abs(n.x) + abs(n.y) + abs(n.z);
    return n.z >= 0.0 ? n.xy : (1.0 - abs(n.yx)) * vec2(n.x >= 0.0 ? 1.0 : -1.0, n.y >= 0.0 ? 1.0 : -1.0);
}

vec3 unfolded(vec2 p) {
    vec3 n = vec3(p, 1.0 - abs(p.x) - abs(p.y));
    float t = max(-n.z, 0.0);
    return normalize(n + vec3(n.x >= 0.0 ? -t : t, n.y >= 0.0 ? -t : t, 0.0));
}

void main() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    seed = uint(here.x) * 1973u + uint(here.y) * 9277u + uint(uFrame) * 26699u + 1u;
    ivec2 pixel = (here * 2 + 1) * textureSize(uDepth, 0) / (uSize.xy * 2);
    bool isSky = texelFetch(uDepth, pixel, 0).r >= 1.0;
    vec3 p = placeOf(pixel);
    vec3 way = normalize(p - uEye);
    float dist = isSky ? 1.0e4 : distance(p, uEye);
    vec3 n = isSky ? vec3(0.0, 1.0, 0.0) : sideAt(pixel, p);

    // The same place in the last picture.
    float frames = 1.0;
    vec4 old = vec4(0.0);
    vec4 before = uLastView * vec4(p + uMoved, 1.0);
    vec2 at = before.xy / before.w * 0.5 + 0.5;
    if (!uFirst && before.w > 0.0 && all(greaterThan(at, vec2(0.0))) && all(lessThan(at, vec2(1.0)))) {
        vec2 spot = at * vec2(uSize.xy) - 0.5;
        ivec2 corner = ivec2(floor(spot));
        vec2 part = spot - vec2(corner);
        float expected = distance(p + uMoved, uLastEye);
        float oldFrames = 0.0;
        float sum = 0.0;
        for (int i = 0; i < 4; i++) {
            ivec2 o = ivec2(i & 1, i >> 1);
            ivec2 tap = clamp(corner + o, ivec2(0), uSize.xy - 1);
            vec4 there = texelFetch(uLastSurface, tap, 0);
            bool same = isSky ? there.z < 0.0 : there.z > 0.0 && abs(there.z - expected) < 0.08 + expected * 0.03 && dot(unfolded(there.xy), n) > 0.8;
            if (same) {
                vec2 share = mix(1.0 - part, part, vec2(o));
                float weight = share.x * share.y + 0.0001;
                old += texelFetch(uLastLight, tap, 0) * weight;
                oldFrames += there.w * weight;
                sum += weight;
            }
        }
        if (sum > 0.001) {
            // Fewer while something glows, as that comes and goes.
            frames = min(oldFrames / sum + 1.0, uGlowCount > 0 ? 10.0 : uThrifty ? 48.0 : 32.0);
            old /= sum;
        }
    }
    int turn = uThrifty ? (here.x >> 3) + (here.y >> 3) * 2 + uFrame & 3 : (here.x >> 3) + (here.y >> 3) + uFrame & 1;
    if (frames > 8.0 && uGlowCount == 0 && (uThrifty ? turn != 0 : turn == 0)) {
        // Half of the picture, or more, rests in turns once there is enough to go by. In squares, as the card works on groups of pixels.
        oLight = old;
        oSurface = vec4(folded(n), isSky ? -1.0 : dist, frames);
        return;
    }

    vec3 light = vec3(1.0);
    if (!isSky && dist < FAR + 10.0) {
        vec3 from = p + uInBlock + n * (0.02 + dist * 0.0015);
        if (uRays > 0) {
            light = vec3(0.0);
            for (int i = 0; i < uRays; i++) {
                light += min(lightFrom(from, around(n)), vec3(8.0));
            }
            // Beside its own color of the sky, so that open places stay as they are.
            light /= float(uRays) * max(mix(uEdgeLight, uSkyLight, 0.8), vec3(0.05));
            // The game has lit what is around lamps already.
            light = min(light, vec3(2.6));
        }
        light += min(glowAt(from, n), vec3(120.0));
    }

    float air = 0.0;
    if (uAir) {
        float far = min(dist, 64.0);
        float shift = random();
        for (int i = 0; i < 6; i++) {
            air += isFree(uEye + uInBlock + way * far * (float(i) + shift) / 6.0, uSunDir, 72.0) ? 1.0 : 0.0;
        }
        air *= far / 64.0 / 12.0 * (0.12 + 0.32 / pow(1.36 - 1.2 * dot(way, uSunDir), 1.5));
    }

    if (frames > 1.0) {
        light = mix(old.rgb, light, 1.0 / frames);
        air = mix(old.a, air, max(1.0 / frames, 0.06));
    }
    oLight = vec4(light, air);
    oSurface = vec4(folded(n), isSky ? -1.0 : dist, frames);
}
