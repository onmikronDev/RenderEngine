// What water, glass, wet ground and snow show of what is around them, and the drops on them.

/** From which height on something falls from the sky, and what: 1 rain, 2 snow. */
uniform usampler2D uFalls;
/** How strong each is, 0 for off. Rain and snow also as far as the ground is wet already. */
uniform float uGlass;
uniform float uWater;
/** How much deep water hides what is in it. */
uniform float uMurky;
/** Polished blocks as mirrors, and those that show only lamps. */
uniform float uBlocks;
uniform float uLights;
uniform float uRain;
uniform bool uStreams;
uniform float uSnow;
uniform bool uDrops;
/** How much molten lava shows of what is around it, 0 for not at all. */
uniform float uLavaMirror;
/** Water and the like that gets real models from mirror.fsh: the axis, where on it, and which way they look. */
uniform vec4 uMirrors[4];
uniform int uMirrorCount;
/** How high puddles are, 1 as they are meant to be. */
uniform float uDeep;
/** Cheaper wet ground and puddles. */
uniform bool uThrifty;

in vec2 vUv;
out vec4 oColor;

const float GROUND_FAR = 72.0;

/** Whether real models are drawn where this is. */
bool hasMirror(vec3 hit, vec3 n) {
    for (int i = 0; i < uMirrorCount; i++) {
        int axis = int(uMirrors[i].x);
        if (n[axis] * uMirrors[i].z > 0.9 && abs(hit[axis] - uMirrors[i].y) < 0.12) {
            return true;
        }
    }
    return false;
}

bool isOpen(vec3 p, out uint what) {
    ivec3 cell = ivec3(floor(p)) + uBase;
    uvec2 falls = texelFetch(uFalls, cell.xz & 255, 0).rg;
    what = falls.g;
    // Slabs count as a whole block there.
    return what != 0u && p.y + float(uBase.y) >= float(falls.r) - 0.6;
}

/** Grass, earth, sand, leaves, wool and snow, on which no drop makes rings. */
bool isSoft(ivec3 cell) {
    uint id = texelFetch(uIds, cell & 255, 0).r >> 4u;
    return id == 2u || id == 3u || id == 12u || id == 18u || id == 19u || id == 35u || id == 60u || id == 78u || id == 80u || id == 110u || id == 161u
            || id == 170u || id == 171u;
}

/** Water that runs down a wall. @return how far it is tilted to the side, and how much of it there is */
vec2 streamsAt(vec2 on) {
    vec2 sum = vec2(0.0);
    for (int i = 0; i < 2; i++) {
        float x = on.x * (i == 0 ? 2.3 : 4.1) + float(i) * 13.1;
        float column = floor(x);
        float seed = hash(vec2(column, 5.0 + float(i) * 9.0));
        float y = on.y * 0.45 + uTime * (0.25 + 0.35 * seed) + seed * 40.0;
        y += 0.1 * sin(y * 4.0 + seed * 20.0);
        if (hash(vec2(column, mod(floor(y), 1024.0)) + 70.0) > 0.5 * max(uFalling, uPool * 0.6)) {
            continue;
        }
        float bend = 0.5 + 0.22 * sin(on.y * 2.3 + seed * 30.0) + 0.07 * sin(on.y * 9.0 + seed * 9.0);
        float side = x - column - bend;
        float wide = 0.07 * (1.0 - fract(y)) + 0.02;
        float there = (1.0 - smoothstep(wide * 0.5, wide, abs(side))) * smoothstep(0.0, 0.05, fract(y));
        sum = mix(sum, vec2(side / wide, 1.0), there);
    }
    return sum;
}

/** The height of the ground that puddles are looked for on. */
int groundLevel = 0;

bool holdsWater(ivec2 at) {
    ivec3 cell = ivec3(at.x, groundLevel - 1, at.y) + ivec3(uBase.x, 0, uBase.z);
    uvec2 falls = texelFetch(uFalls, cell.xz & 255, 0).rg;
    int kind = kindAt(cell);
    return falls.g == 1u && int(falls.r) == groundLevel && kind != 0 && kind <= WATER && ((kind - 1) & 7) == 0;
}

bool fallsOff(ivec2 at) {
    uvec2 falls = texelFetch(uFalls, (at + uBase.xz) & 255, 0).rg;
    return falls.g != 0u && int(falls.r) < groundLevel;
}

ivec2 blockOf() {
    return uBase.xz;
}

/** Water adds its own blue to all it mirrors, so colors have to be stronger to look the same. */
vec3 vivid(vec3 color) {
    return max(mix(vec3(dot(color, vec3(0.2126, 0.7152, 0.0722))), color, 1.3), vec3(0.0));
}

/** How bright the side of a small wave is that faces the light. */
float crest(vec2 tilt) {
    return clamp(dot(tilt, vec2(0.8, 0.6)), 0.0, 1.0) * 0.5;
}

float heightAt(vec3 p) {
    return waterAt(p.xz);
}

/**
 * What runs over the edge of a puddle and down the wall below: closed at the top, then torn into streams.
 *
 * @return how it is tilted to the side, and how much of it there is
 */
vec2 sheetAt(vec3 hit, vec3 n, vec3 right) {
    ivec3 cell = ivec3(floor(hit - n * 0.05));
    groundLevel = int(texelFetch(uFalls, (cell.xz + uBase.xz) & 255, 0).r);
    float below = float(groundLevel - uBase.y) - hit.y;
    vec2 edge = hit.xz - n.xz * 0.04;
    if (uPool <= 0.0 || below < -0.01 || below > 7.0 || !holdsWater(cell.xz)) {
        return vec2(0.0);
    }
    float full = clamp(gathered(edge) * 1.5, 0.0, 1.0) * smoothstep(0.0, 0.12, uPool) * clamp(max(uFalling, uPool * 0.8) * 1.4, 0.0, 1.0);
    if (full <= 0.0) {
        return vec2(0.0);
    }
    float along = dot(hit + vec3(uBase & 1023), right);
    // Faster the farther it has fallen, so it gets thin.
    float run = sqrt(below + 0.05) * 2.6 - uTime * 2.1;
    float torn = noise(vec2(along * 7.0, run)) * 0.6 + noise(vec2(along * 17.0 + 9.0, run * 1.7)) * 0.4;
    float aside = noise(vec2(along * 7.0 + 0.35, run)) * 0.6 + noise(vec2(along * 17.0 + 9.85, run * 1.7)) * 0.4;
    float needs = mix(0.05, 0.62, smoothstep(0.0, 1.4, below)) + 0.05 * below;
    float there = smoothstep(needs, needs + 0.16, torn) * full;
    return vec2((torn - aside) * 3.0, there);
}

vec4 onWall(vec3 hit, vec3 n, vec3 way, float dist) {
    uint what;
    if (!uStreams || dist > 32.0 || uRain + uPool <= 0.0 || !isOpen(hit + n * 0.3, what) || what != 1u) {
        return vec4(0.0);
    }
    int kind = kindAt(ivec3(floor(hit - n * 0.05)) + uBase);
    if (kind == 0 || kind > WATER || ((kind - 1) & 8) != 0) {
        return vec4(0.0);
    }
    vec3 right = abs(n.x) > 0.5 ? vec3(0.0, 0.0, 1.0) : vec3(1.0, 0.0, 0.0);
    vec2 stream = streamsAt(vec2(dot(hit + vec3(uBase & 1023), right), hit.y + float(uBase.y)));
    vec2 sheet = sheetAt(hit, n, right);
    stream = sheet.y > stream.y ? sheet : stream;
    float fade = (1.0 - smoothstep(16.0, 32.0, dist)) * clearAt(dist) * min(uRain + uPool, 1.0);
    float dark = 1.0 - (0.1 + 0.12 * stream.y) * fade;
    if (stream.y <= 0.0) {
        return vec4(0.0, 0.0, 0.0, 1.0 - dark);
    }
    vec3 bent = normalize(n + right * stream.x * 0.6 + vec3(0.0, 0.25, 0.0));
    float share = (0.08 + 0.6 * mirrorAt(way, bent, 3.0)) * stream.y * fade;
    // Running water is white where it is torn.
    vec3 foam = (uSkyTop + uHorizon) * sheet.y * (0.14 + 0.38 * smoothstep(0.2, 0.9, abs(sheet.x))) * fade;
    return vec4(seenFrom(hit + n * 0.03, reflect(way, bent), dist) * share + foam, 1.0 - (1.0 - share) * dark);
}

/** Water with a height of its own. @param hit on the ground. @param cover how much of the ground is below it */
vec4 onPuddle(vec3 hit, vec3 way, float dist, float fade, out float cover) {
    cover = 0.0;
    const float DEEP = 0.1;
    float deep = max(DEEP * uDeep, 0.002);
    vec2 base = vec2(uBase.xz & 1023);
    // The way passes above the ground before it gets there, so water nearer to the viewer can be in between.
    float before = min(deep / max(-way.y, 0.001), 1.1);
    vec3 above = hit - way * before;
    float here = gathered(hit.xz);
    float there = gathered(above.xz);
    if (here < -1.5 && there < -1.5) {
        return vec4(0.0);
    }
    // Most of a puddle is flat, and needs no search.
    bool flat_ = before < 0.5 && min(here, there) > 1.8 && uPool > 0.1 && roomAt(hit.xz) >= 1.0 && roomAt(above.xz) >= 1.0;
    float t = 0.0;
    float height = heightAt(hit);
    if (flat_) {
        t = before;
    } else if (dist < 36.0 && uDeep > 0.0) {
        const int STEPS = 14;
        for (int i = STEPS; i > 0; i--) {
            float from = before * float(i) / float(STEPS);
            if (heightAt(hit - way * from) * deep >= -way.y * from) {
                float in_ = from;
                float out_ = min(before, before * float(i + 1) / float(STEPS));
                for (int j = 0; j < 5; j++) {
                    float middle = (in_ + out_) * 0.5;
                    if (heightAt(hit - way * middle) * deep >= -way.y * middle) {
                        in_ = middle;
                    } else {
                        out_ = middle;
                    }
                }
                t = in_;
                break;
            }
        }
    }
    vec3 water = hit - way * t;
    height = flat_ ? 1.0 : heightAt(water);
    if (height <= 0.0) {
        return vec4(0.0);
    }
    vec2 place = water.xz + base;
    const float NEAR = 0.015;
    vec2 slope = flat_ ? vec2(0.0) : vec2(heightAt(water + vec3(NEAR, 0.0, 0.0)) - heightAt(water - vec3(NEAR, 0.0, 0.0)),
            heightAt(water + vec3(0.0, 0.0, NEAR)) - heightAt(water - vec3(0.0, 0.0, NEAR))) * deep / (2.0 * NEAR);
    vec3 ring = uDrops ? rings(place) * (1.0 - smoothstep(14.0, 34.0, dist)) * min(uRain, 1.0) * height : vec3(0.0);
    vec3 wake = wakes(vec3(water.x, hit.y, water.z)) * height;
    // Rings are waves, and wind is on the water too.
    vec2 tilt = ring.xy * 0.42 + wake.xy * 0.7 - slope;
    tilt += (vec2(noise(place * 5.0 + uTime * 1.1), noise(place * 5.0 - uTime * 0.9 + 50.0)) - 0.5) * 0.02;
    vec3 n = normalize(vec3(tilt.x, 1.0, tilt.y));
    if (dot(n, way) > -0.02) {
        n = normalize(n - way * (dot(n, way) + 0.02));
    }

    // The ground itself is not in here: this picture is some frames old when it is shown, that would smear.
    vec3 down = refract(way, n, 0.75);
    float under = height * deep * 2.4;
    float left = exp(-1.9 * (0.10 + under / max(-down.y, 0.2)));

    vec3 back = reflect(way, n);
    back.y = abs(back.y);
    float share = clamp((0.13 + 0.84 * mirrorAt(way, n, 4.0)) * min(max(uRain, uPool * 3.0), 1.0) * fade, 0.0, 0.95);
    isMirrored = hasMirror(vec3(hit.x, hit.y, hit.z), vec3(0.0, 1.0, 0.0));
    wantsFigures = !isMirrored;
    vec3 seen = vivid(seenFrom(water + vec3(0.0, 0.02 + dist * 0.001, 0.0), normalize(back), dist));
    isMirrored = false;
    wantsFigures = true;
    // Its round edge gathers the light of the sky.
    float rim = clamp(length(slope) * 1.6, 0.0, 1.0);
    vec3 shine = (uSkyTop + uHorizon) * (ring.z * 0.34 + rim * 0.24 + wake.z * 0.9 + crest(ring.xy + wake.xy * 1.3)) * fade;
    // Water takes red first.
    vec3 blue = (uSkyTop + uHorizon) * vec3(0.006, 0.050, 0.085) * (1.0 - left) * (1.0 - share);
    cover = smoothstep(0.0, 0.12, height) * fade;
    return vec4(seen * share + shine + blue, 1.0 - (1.0 - share) * left) * cover;
}

vec4 onGround(ivec2 pixel, vec3 p, vec3 way, float dist) {
    vec3 n = sideAt(pixel, p);
    vec3 hit = p + uInBlock;
    uint what;
    if (abs(n.y) < 0.2) {
        return onWall(hit, n, way, dist);
    }
    if (n.y < 0.9 || !isOpen(hit, what)) {
        return vec4(0.0);
    }
    // Not on players and items, below whose top there is no block.
    int kind = max(kindAt(ivec3(floor(hit - vec3(0.0, 0.05, 0.0))) + uBase), kindAt(ivec3(floor(hit - vec3(0.0, 0.2, 0.0))) + uBase));
    if (kind == 0 || kind > WATER || ((kind - 1) & 8) != 0) {
        return vec4(0.0);
    }
    float fade = (1.0 - smoothstep(GROUND_FAR * 0.6, GROUND_FAR, dist)) * clearAt(dist);
    vec2 place = hit.xz + vec2(uBase.xz & 1023);
    vec3 from = hit + vec3(0.0, 0.02 + dist * 0.001, 0.0);
    if (what == 1u) {
        if (uRain + uPool <= 0.0) {
            return vec4(0.0);
        }
        bool soft = isSoft(ivec3(floor(hit - vec3(0.0, 0.05, 0.0))) + uBase);
        groundLevel = int(floor(hit.y + 0.5)) + uBase.y;
        bool full = holdsWater(ivec2(floor(hit.xz)));
        float cover = 0.0;
        vec4 water = full && uPool > 0.0 ? onPuddle(hit, way, dist, fade, cover) : vec4(0.0);
        if (cover > 0.99) {
            return water;
        }
        // Slabs and the like only shine.
        float puddle = full ? 0.0 : clamp(gathered(hit.xz) * 0.75, 0.0, 1.0) * smoothstep(0.0, 0.1, uPool);
        puddle *= soft ? 0.7 : 1.0;
        vec3 ring = uDrops ? rings(place) * (1.0 - smoothstep(14.0, 34.0, dist)) * min(uRain, 1.0) * mix(soft ? 0.0 : 0.3, 1.0, puddle) : vec3(0.0);
        // Wind on the water, and stones under it where it is thin.
        vec2 tilt = ring.xy * mix(0.1, 0.34, puddle);
        tilt += (vec2(noise(place * 5.0 + uTime * 1.1), noise(place * 5.0 - uTime * 0.9 + 50.0)) - 0.5) * mix(0.09, 0.018, puddle);
        n = normalize(vec3(tilt.x, 1.0, tilt.y));
        vec3 back = reflect(way, n);
        back.y = abs(back.y);
        float mirror = mirrorAt(way, n, 5.0);
        float share = clamp(mix((0.03 + 0.35 * mirror) * uRain, (0.14 + 0.72 * mirror) * max(uRain, min(uPool * 3.0, 1.0)), puddle) * fade, 0.0, 0.95);
        // Wet things are darker.
        float dark = 1.0 - mix(0.12 * min(uRain, 1.0), 0.3, puddle) * fade;
        vec3 splash = (uSkyTop + uHorizon) * ring.z * mix(0.16, 0.3, puddle) * fade;
        // Hardly anyone can tell what a wet stone shows.
        vec3 seen = uThrifty && share < 0.2 ? skyAt(normalize(back)) * lightAt(from).x : seenFrom(from, normalize(back), dist);
        vec4 wet = vec4(seen * share + splash, 1.0 - (1.0 - share) * dark);
        return water + wet * (1.0 - cover);
    }
    if (uSnow <= 0.0) {
        return vec4(0.0);
    }
    // Ice crystals, one for each pixel of the texture.
    vec2 crystal = floor(place * 16.0);
    vec2 tilt = vec2(hash(crystal), hash(crystal + 91.0)) - 0.5;
    float near = 1.0 - smoothstep(10.0, 26.0, dist);
    n = normalize(vec3(tilt.x * 0.22 * near, 1.0, tilt.y * 0.22 * near));
    vec3 back = reflect(way, n);
    back.y = abs(back.y);
    float share = clamp((0.05 + 0.4 * mirrorAt(way, n, 4.0)) * uSnow * fade, 0.0, 0.8);
    vec3 seen = seenFrom(from, normalize(back), dist) * vec3(0.92, 0.98, 1.08);
    // A few of them glitter as the viewer moves.
    float glint = pow(max(0.0, sin(hash(crystal + 13.0) * 40.0 + dot(way.xz, vec2(37.0, 29.0)) + uTime * 0.6)), 24.0) * step(0.93, hash(crystal + 57.0));
    vec3 glitter = (uSkyTop + uHorizon) * glint * near * 0.8 * uSnow * fade;
    return vec4(seen * share + glitter, share);
}

/** Drops on glass. @param on along it and up, in blocks. @return how the water is tilted there, and how much of it there is */
vec3 dropsAt(vec2 on, bool runs) {
    vec3 sum = vec3(0.0);
    // Small ones that stay until they dry or are washed away
    for (int i = 0; i < 2; i++) {
        vec2 q = on * (i == 0 ? 5.0 : 10.0) + float(i) * 31.7;
        vec2 cell = floor(q);
        float clock = uTime * 0.09 + hash(cell + 11.0);
        float age = fract(clock);
        float turn = mod(floor(clock), 512.0);
        if (hash(cell + turn * 2.3 + 5.0) > (i == 0 ? 0.55 : 0.4) * min(uRain, 1.0)) {
            continue;
        }
        vec2 away = q - cell - 0.3 - 0.4 * vec2(hash(cell + turn * 1.9), hash(cell + turn * 4.1 + 20.0));
        float size = (0.09 + 0.17 * hash(cell + turn * 6.7 + 60.0)) * smoothstep(0.0, 0.04, age) * (1.0 - smoothstep(0.75, 1.0, age));
        float there = 1.0 - smoothstep(size * 0.75, size + 0.001, length(away));
        sum = mix(sum, vec3(away / max(size, 0.001), 1.0), there);
    }
    if (!runs) {
        return sum;
    }
    // Large ones that run down and leave a wet trail
    for (int i = 0; i < 2; i++) {
        float columns = i == 0 ? 3.0 : 5.0;
        float x = on.x * columns + float(i) * 13.1;
        float column = floor(x);
        float seed = hash(vec2(column, 3.0 + float(i) * 9.0));
        float y = on.y * 0.7 + uTime * (0.18 + 0.3 * seed) + seed * 40.0;
        // They stop and go on.
        y += 0.12 * sin(y * 5.0 + seed * 20.0);
        float row = floor(y);
        if (hash(vec2(column, mod(row, 1024.0)) + 70.0) > 0.55 * uFalling * min(uRain, 1.0)) {
            continue;
        }
        float bend = 0.5 + 0.2 * sin(on.y * 7.0 + seed * 30.0) + 0.08 * sin(on.y * 19.0 + seed * 9.0);
        float side = (x - column - bend) / columns;
        float above = y - row - 0.12;
        vec2 away = vec2(side, above / 0.7 * (above > 0.0 ? 0.6 : 1.0));
        float size = 0.026 + 0.018 * seed;
        float head = 1.0 - smoothstep(size * 0.8, size, length(away));
        float width = 0.012 * (1.0 - clamp(above / 0.8, 0.0, 1.0));
        float trail = above > 0.0 && above < 0.8 ? (1.0 - smoothstep(width * 0.6, width + 0.0005, abs(side))) * 0.55 : 0.0;
        sum = mix(sum, vec3(side / max(width, 0.001) * 0.6, 0.0, 1.0), trail);
        sum = mix(sum, vec3(away / size, 1.0), head);
    }
    return sum;
}

vec4 onGlass(vec3 way, vec3 hit, vec3 n, float t, float thick, vec3 tint) {
    // Along the glass
    vec3 right = abs(n.x) > 0.5 ? vec3(0.0, 0.0, 1.0) : vec3(1.0, 0.0, 0.0);
    vec3 up = abs(n.y) > 0.5 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
    vec3 drop = vec3(0.0);
    uint what;
    // Outside, or seen through it from the inside
    if (uDrops && uRain > 0.0 && t < 24.0 && (isOpen(hit + n * 0.05, what) || isOpen(hit - n * (thick + 0.05), what)) && what == 1u) {
        vec2 on = vec2(dot(hit, right) + dot(vec3(uBase & 1023), right), dot(hit, up) + dot(vec3(uBase & 1023), up));
        drop = dropsAt(on, abs(n.y) < 0.5);
        drop.z *= 1.0 - smoothstep(12.0, 24.0, t);
    }
    vec3 back = reflect(way, n);
    float share = 0.05 + 0.12 * (1.0 - uPower * 0.4) + 0.75 * mirrorAt(way, n, 4.0);
    share = clamp(share * uGlass * (1.0 - smoothstep(FAR * 0.7, FAR, t)) * clearAt(t), 0.0, 0.95);
    isMirrored = hasMirror(hit, n);
    wantsFigures = !isMirrored;
    vec4 color = share > 0.0 ? vec4(seenFrom(hit + n * 0.01, back, t) * mix(vec3(1.0), tint, 0.6) * share, share) : vec4(0.0);
    isMirrored = false;
    wantsFigures = true;
    if (drop.z > 0.0) {
        // A drop is a small lens: what is behind it is in there upside down, and its rim is dark.
        vec3 bent = hit + way * 3.0 - (right * drop.x + up * drop.y) * 1.1;
        vec2 uv;
        vec3 inside = onScreen(bent - uInBlock, uv) ? pictureAt(uv) : mix(uHorizon, uSkyTop, 0.5);
        float rim = dot(drop.xy, drop.xy);
        inside *= 1.12 - 0.5 * rim * rim;
        // The sky glints in its upper part.
        inside += (uSkyTop + uHorizon + LIGHTNING * uFlash) * 0.8 * (1.0 - smoothstep(0.1, 0.32, distance(drop.xy, vec2(-0.3, 0.42))));
        color = mix(color, vec4(inside, 1.0), drop.z * 0.9 * clearAt(t));
    }
    return color;
}

/** Light that waves gather on the ground, as thin bright lines. */
float caustics(vec2 at) {
    vec2 a = at * 1.1 + vec2(uTime * 0.21, uTime * 0.13);
    vec2 b = at * 1.7 - vec2(uTime * 0.17, uTime * 0.24) + 31.0;
    float one = 1.0 - abs(noise(a) * 2.0 - 1.0);
    float two = 1.0 - abs(noise(b) * 2.0 - 1.0);
    return pow(one * two, 5.0);
}

/** @param behind how far the way goes on until the ground below the water */
vec4 onWater(vec3 way, vec3 hit, vec3 n, float t, float behind) {
    if (n.y < 0.5) {
        return vec4(0.0);
    }
    vec2 place = hit.xz + vec2(uBase.xz & 1023);
    // Waves, wider ones farther away, as small ones only flicker there
    float near = 1.0 - smoothstep(10.0, 50.0, t);
    vec2 a = place * 0.9 + vec2(uTime * 0.35, uTime * 0.22);
    vec2 b = place * 2.7 - vec2(uTime * 0.5, -uTime * 0.41);
    vec2 tilt = (vec2(noise(a), noise(a + 37.0)) - 0.5) * 0.05 + (vec2(noise(b), noise(b + 71.0)) - 0.5) * 0.035 * near;
    uint what;
    vec3 ring = vec3(0.0);
    if (uDrops && uRain > 0.0 && isOpen(hit + 0.05, what) && what == 1u) {
        ring = rings(place) * (1.0 - smoothstep(14.0, 34.0, t)) * min(uRain, 1.0);
        tilt += ring.xy * 0.45;
    }
    vec3 wake = wakes(hit);
    tilt += wake.xy * 0.6;
    vec3 side = normalize(vec3(tilt.x, 1.0, tilt.y));
    vec3 back = reflect(way, side);
    back.y = max(abs(back.y), 0.01);
    float share = clamp((0.12 + 0.84 * mirrorAt(way, side, 3.3)) * uWater * (1.0 - smoothstep(FAR * 0.7, FAR, t)) * clearAt(t), 0.0, 0.96);
    vec3 seen = vivid(seenFrom(hit + vec3(0.0, 0.01, 0.0), normalize(back), t)) * share;
    vec3 sky = uSkyTop + uHorizon;
    vec3 shine = sky * (ring.z * 0.3 + wake.z * 0.8 + crest(ring.xy + wake.xy * 1.3)) * clearAt(t);
    // Deep water keeps more of the light, red first. The ground below is still to be seen where it is shallow.
    float light = brightness(lightAt(hit + vec3(0.0, 0.1, 0.0)), vec3(0.0, 1.0, 0.0));
    float murky = (1.0 - exp(-0.32 * min(behind, 40.0))) * uMurky * 0.9 * clearAt(t) * min(uWater, 1.0);
    vec3 deep = (sky * vec3(0.012, 0.085, 0.115) + vec3(0.001, 0.007, 0.010)) * light * light;
    vec3 ground = hit + way * behind;
    float lines = behind < 12.0 && t < 40.0 ? caustics(ground.xz + vec2(uBase.xz & 1023) + ground.y * 0.4) * uSun * exp(-0.3 * behind) * smoothstep(0.05, 0.5, behind) : 0.0;
    vec3 under = mix(vec3(0.20, 0.34, 0.30) * lines * uMurky, deep, murky);
    return vec4(seen + shine + under * (1.0 - share), 1.0 - (1.0 - share) * (1.0 - murky));
}

vec4 onLava(ivec2 pixel, vec3 p, vec3 way, float dist) {
    vec3 hit = p + uInBlock;
    if (!isMolten(kindAt(ivec3(floor(hit + way * (0.004 + dist * 0.0003))) + uBase))) {
        return vec4(0.0);
    }
    // As in compose.fsh: entities can stand in the same block.
    vec2 on = toScreen(pixelAt(pixel));
    vec3 seen = pow(textureLod(uPicture, on, 0.0).rgb, vec3(2.2));
    float orange = on == clamp(on, vec2(0.0), vec2(1.0)) ? smoothstep(0.35, 0.6, (seen.r - seen.b) / max(seen.r, 0.01)) : 1.0;
    float lava = orange * (1.0 - smoothstep(FAR * 0.7, FAR * 0.9, dist));
    if (lava <= 0.0) {
        return vec4(0.0);
    }
    vec3 n = sideAt(pixel, p);
    vec4 rock = lavaOn(hit + vec3(uBase & 1023), n, uTime, dist * uPixel / max(dot(-way, n), 0.05));
    vec3 across = abs(n.y) > 0.5 ? vec3(1.0, 0.0, 0.0) : vec3(abs(n.z), 0.0, abs(n.x));
    vec3 along = abs(n.y) > 0.5 ? vec3(0.0, 0.0, 1.0) : vec3(0.0, 1.0, 0.0);
    vec3 bent = normalize(n + across * rock.z + along * rock.w);
    vec3 back = reflect(way, bent);
    // Never into the lava itself.
    back = normalize(back + n * max(0.02 - dot(back, n), 0.0));
    if (n.y > 0.5) {
        // Rays know all lava as high as still one, so they start above that.
        hit.y = max(hit.y, floor(hit.y - 0.004) + 0.9);
    }
    float share = clamp(lavaMirror(dot(-way, bent), rock.x) * uLavaMirror * lava * clearAt(dist), 0.0, 0.95);
    return vec4(min(seenFrom(hit + n * 0.02, back, dist), vec3(12.0)) * vec3(1.0, 0.86, 0.74) * share, share);
}

/** Lamps alone, as they shine on something polished. */
vec3 lampFrom(vec3 o, vec3 d, float dist) {
    float t;
    vec3 n;
    vec4 voxel;
    if (!trace(o, d, 32.0, BLOCKS, t, n, voxel)) {
        return vec3(0.0);
    }
    int kind = int(voxel.a * 255.0 + 0.5);
    if (((kind - 1) & 8) == 0) {
        return vec3(0.0);
    }
    vec3 hit = o + d * t;
    vec3 color = uLava && isMolten(kind) ? lavaShine(lavaOn(hit + vec3(uBase & 1023), n, uTime, 0.05 + t * 0.004).x) * uLavaGlow
            : pow(skinAt(hit, n, voxel, dist + t), vec3(2.2)) * 1.6;
    return color * (1.0 - smoothstep(16.0, 32.0, t));
}

/** What the side of a polished block shows of what is around it. */
vec4 onBlock(ivec2 pixel, vec3 p, vec3 way, float dist) {
    vec3 n = sideAt(pixel, p);
    vec3 hit = p + uInBlock;
    int kind = kindBehind(hit, n);
    // Not on players and plants. Lamps are too bright themselves to show anything.
    if (max(abs(n.x), max(abs(n.y), abs(n.z))) < 0.96 || kind == 0 || kind > WATER || ((kind - 1) & 8) != 0) {
        return vec4(0.0);
    }
    ivec3 cell = (ivec3(floor(hit - n * 0.01)) + uBase) & 255;
    int id = int(texelFetch(uIds, cell, 0).r);
    float shine = texelFetch(uSkins, ivec2(id % SKINS_A_ROW * 7 + 6, id / SKINS_A_ROW), 0).a;
    if (shine <= 0.0) {
        return vec4(0.0);
    }
    // Gold shows all in gold.
    vec3 tint = pow(texelFetch(uVoxels, cell, 0).rgb, vec3(2.2));
    tint = mix(vec3(1.0), tint / max(max(tint.r, max(tint.g, tint.b)), 0.001), 0.85);
    float fade = shine * (1.0 - smoothstep(GROUND_FAR * 0.6, GROUND_FAR, dist)) * clearAt(dist);
    vec3 from = hit + n * (0.02 + dist * 0.001);
    vec3 back = reflect(way, n);
    float mirror = mirrorAt(way, n, 4.0);
    vec4 color = vec4(0.0);
    if (uBlocks > 0.0) {
        // A smooth sheen of the sky, the ground and lamps. A picture of what is around would look like glass, and a scattered one has grain.
        float share = clamp((0.65 + 0.35 * mirror) * min(uBlocks * 0.6, 0.6) * fade, 0.0, 0.95);
        vec2 light = lightAt(from);
        vec3 sky = mix(uHorizon, uSkyTop, smoothstep(0.0, 0.8, back.y));
        vec3 sheen = mix(uHorizon * 0.4, sky, smoothstep(-0.35, 0.3, back.y)) * mix(0.1, 1.0, light.x * light.x);
        sheen += vec3(1.0, 0.72, 0.42) * 0.5 * light.y * light.y * (1.0 - 0.7 * light.x * uDaylight);
        color = vec4(sheen * tint * share, share);
    }
    if (uLights > 0.0) {
        color.rgb += lampFrom(from, back, dist) * tint * (0.35 + 0.65 * mirror) * uLights * fade;
    }
    return color;
}

/** Of glass or water, whichever comes first before what is on the screen. */
vec4 onSurface(vec3 way, float dist, out bool wet, out int level) {
    wet = false;
    level = 0;
    uint wanted = (uGlass > 0.0 || uDrops && uRain > 0.0 ? GLASSES : 0u) | (uWater > 0.0 ? WATERS : 0u);
    if (wanted == 0u) {
        return vec4(0.0);
    }
    vec3 eye = uEye + uInBlock;
    float t;
    vec3 n;
    vec4 voxel;
    // The frame of glass is on the screen itself, just as far away.
    if (!trace(eye, way, min(dist * 1.002 + 0.02, FAR), wanted, t, n, voxel)) {
        return vec4(0.0);
    }
    vec3 hit = eye + way * t;
    int kind = int(voxel.a * 255.0 + 0.5);
    wet = isWater(kind);
    level = int(floor(hit.y - 0.01)) + uBase.y;
    wantsFigures = !wet;
    return wet ? onWater(way, hit, n, t, dist - t) : onGlass(way, hit, n, t, kind == PANE ? 0.125 : 1.0, tintOf(voxel.rgb));
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float depth = texelFetch(uDepth, pixel, 0).r;
    vec3 p = placeOf(pixel);
    vec3 way = normalize(p - uEye);
    float dist = depth >= 1.0 ? 1.0e4 : distance(p, uEye);
    vec4 color = vec4(0.0);
    if (uRain + uPool + uSnow > 0.0 && dist < GROUND_FAR) {
        isRough = uThrifty;
        color = onGround(pixel, p, way, dist);
        isRough = false;
    }
    bool molten = false;
    if (uLavaMirror > 0.0 && dist < FAR && color.a == 0.0) {
        wantsFigures = false;
        color = onLava(pixel, p, way, dist);
        molten = color.a > 0.0;
        wantsFigures = true;
    }
    if (uBlocks + uLights > 0.0 && !molten && dist < GROUND_FAR && color.a < 0.9) {
        // Below the water that is on it.
        vec4 dry = onBlock(pixel, p, way, dist);
        color = vec4(color.rgb + dry.rgb * (1.0 - color.a), 1.0 - (1.0 - color.a) * (1.0 - dry.a));
    }
    bool wet;
    int level;
    vec4 above = onSurface(way, dist, wet, level);
    if (!wet) {
        level = int(floor(p.y + uInBlock.y + way.y * 0.01 - 0.01)) + uBase.y;
    }
    color = vec4(above.rgb + color.rgb * (1.0 - above.a), 1.0 - (1.0 - above.a) * (1.0 - color.a));
    // Below nothing on water and lava, with a part of how high it is, for mirror.fsh to find them.
    float cover = min(color.a, 0.99);
    oColor = vec4(min(color.rgb, vec3(16.0)), (wet || molten) && cover > 0.0 ? -cover - 2.0 * float(level & 7) : cover);
}
