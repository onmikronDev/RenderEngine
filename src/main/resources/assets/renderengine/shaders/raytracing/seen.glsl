// What a ray sees: blocks with their pictures and light, players and mobs, what is on the screen, and the sky.
// Needs trace.glsl, lava.glsl, place.glsl and uTime before it.

/** Colors of the screen. */
uniform sampler2D uPicture;
/** What sun and shadow make of them. */
uniform sampler2D uShade;
uniform bool uHasShade;
uniform sampler2D uClouds;
uniform bool uHasClouds;
/** Which state of a block is where, how each of them looks, and the pictures of all. See RayBlocks. */
uniform mat4 uView;
/** Of a pixel, one block away. */
uniform float uPixel;
/** Players and mobs as boxes, as in shadow.fsh. */
uniform vec4 uBoxes[360];
uniform vec4 uBodies[48];
uniform int uBodyCount;
uniform bool uEntities;
uniform vec3 uSkyTop;
uniform vec3 uHorizon;
/** Of the sun alone, without the moon. */
uniform float uSun;
/** How bright the sky lights blocks. */
uniform float uDaylight;
uniform float uFullBright;
/** How far blocks are as bright as lamps in water and glass. */
uniform float uBright;
/** Of lightning, going down from 1. */
uniform float uFlash;

const float FAR = 96.0;
const vec3 LIGHTNING = vec3(0.62, 0.72, 1.0);

/** Water and lava get real models from mirror.fsh. */
bool wantsFigures = true;
/** Not on dry blocks, where uBright does not count. */
bool inWater = true;
/** Whether what it shows may be less exact. */
bool isRough = false;
/** Whether that is so for all bodies, also those on the screen. */
bool isMirrored = false;

bool isMolten(int kind) {
    return kind == 14 || kind == 10;
}

bool onScreen(vec3 p, out vec2 uv) {
    vec4 at = uView * vec4(p, 1.0);
    uv = at.xy / max(at.w, 1.0e-4) * 0.5 + 0.5;
    // What is beyond the screen has a depth, but no colors.
    return at.w > 0.0 && all(greaterThan(uv, uStart)) && all(lessThan(uv, uStart + uInner));
}

ivec2 pixelOf(vec2 uv) {
    ivec2 size = textureSize(uDepth, 0);
    return clamp(ivec2(uv * vec2(size)), ivec2(0), size - 1);
}

/** What is on the screen there, as it looks in the end. */
vec3 pictureAt(vec2 uv) {
    vec3 color = pow(textureLod(uPicture, toScreen(uv), 0.0).rgb, vec3(2.2));
    return uHasShade ? color * textureLod(uShade, uv, 0.0).rgb : color;
}

vec3 skyAt(vec3 d) {
    vec3 color = mix(uHorizon, uSkyTop, smoothstep(0.0, 0.5, d.y));
    vec2 uv;
    if (uHasClouds && d.y > 0.0 && onScreen(uEye + d * 2000.0, uv)) {
        vec4 clouds = textureLod(uClouds, uv, 0.0);
        vec2 on = toScreen(uv);
        vec2 edge = smoothstep(vec2(0.0), vec2(0.12), min(on, 1.0 - on));
        color = mix(color, color * clouds.a + clouds.rgb, edge.x * edge.y);
    }
    color += vec3(1.0, 0.86, 0.62) * uSun * (7.0 * pow(max(dot(d, uSunDir), 0.0), 900.0) + 0.25 * pow(max(dot(d, uSunDir), 0.0), 24.0));
    return color + LIGHTNING * uFlash * (0.35 + 0.35 * smoothstep(0.0, 0.6, d.y));
}

/** How bright the game draws this side of a block. */
float brightness(vec2 light, vec3 n) {
    vec2 bright = light / (4.0 - 3.0 * light) * vec2(max(uDaylight, uFlash), 1.0);
    float side = n.y > 0.5 ? 1.0 : n.y < -0.5 ? 0.5 : abs(n.z) > 0.5 ? 0.8 : 0.6;
    return mix(max(bright.x, bright.y) * 0.95 + 0.05, 1.0, uFullBright) * side;
}

vec3 skinAt(vec3 hit, vec3 n, vec4 voxel, float dist) {
    int shape = (int(voxel.a * 255.0 + 0.5) - 1) & 7;
    if (!uHasAtlas || shape == 3 || shape == 4) {
        return voxel.rgb;
    }
    vec4 color = pictureOn(hit, n, dist * uPixel * 16.0);
    return mix(voxel.rgb, color.rgb, step(0.5, color.a));
}

/** Players, mobs, plants and all else that rays do not find among the blocks, if it is on the screen. */
bool hitScreen(vec3 o, vec3 d, float longest, out vec3 color, out float t) {
    float before = 0.0;
    for (int i = 1; i <= 28; i++) {
        float part = float(i) / 28.0;
        t = longest * part * part;
        vec2 uv;
        if (!onScreen(o + d * t - uInBlock, uv)) {
            return false;
        }
        vec3 there = placeOf(pixelOf(uv));
        float behind = distance(o + d * t - uInBlock, uEye) - distance(there, uEye);
        if (behind > 0.0 && behind < 0.5 + (t - before)) {
            float low = before;
            for (int j = 0; j < 5; j++) {
                float middle = (low + t) * 0.5;
                if (!onScreen(o + d * middle - uInBlock, uv)) {
                    return false;
                }
                there = placeOf(pixelOf(uv));
                if (distance(o + d * middle - uInBlock, uEye) > distance(there, uEye)) {
                    t = middle;
                } else {
                    low = middle;
                }
            }
            vec3 place = there + uInBlock;
            vec3 way = normalize(there - uEye) * 0.08;
            bool isBlock = kindAt(ivec3(floor(place + way)) + uBase) != 0 || kindAt(ivec3(floor(place - way)) + uBase) != 0
                    || kindAt(ivec3(floor(place - vec3(0.0, 0.06, 0.0))) + uBase) != 0;
            // Plants are only known from the screen, bodies would be there twice.
            if (isMirrored && texelFetch(uIds, (ivec3(floor(place + way)) + uBase) & 255, 0).r == 0u
                    && texelFetch(uIds, (ivec3(floor(place - way * 0.2)) + uBase) & 255, 0).r == 0u) {
                before = t;
                continue;
            }
            if (!isBlock && distance(place, o + d * t) < 0.35 && texelFetch(uDepth, pixelOf(uv), 0).r < 1.0) {
                color = pictureAt(uv);
                return true;
            }
        }
        before = t;
    }
    return false;
}

/** Into the box: back by its turn. */
vec3 turned(vec3 v, vec4 turn) {
    vec3 side = cross(v, turn.xyz) + turn.w * v;
    return v + 2.0 * cross(side, turn.xyz);
}

/** Whether a ray comes near a body at all. */
bool isNearBody(vec3 o, vec3 d, vec4 ball) {
    vec3 to = ball.xyz - o;
    float along = dot(to, d);
    return along > -ball.w && dot(to, to) - along * along < ball.w * ball.w;
}

bool hitFigure(vec3 o, vec3 d, float longest, out float t, out vec3 n, out vec3 color) {
    t = longest;
    bool found = false;
    for (int j = 0; j < uBodyCount; j++) {
        if (!isNearBody(o, d, uBodies[j * 2])) {
            continue;
        }
        int last = int(uBodies[j * 2 + 1].y);
        for (int i = int(uBodies[j * 2 + 1].x); i < last; i++) {
            vec3 size = uBoxes[i * 3 + 1].xyz;
            vec4 turn = uBoxes[i * 3 + 2];
            vec3 to = turned(d, turn);
            to = mix(to, vec3(1.0e-5), lessThan(abs(to), vec3(1.0e-5)));
            float at;
            vec3 side;
            if (hitBox(turned(o - uBoxes[i * 3].xyz, turn), 1.0 / to, -size, size, at, side) && at < t) {
                t = at;
                n = turned(side, vec4(-turn.xyz, turn.w));
                int packed_ = int(uBoxes[i * 3].w);
                color = vec3(packed_ >> 16, packed_ >> 8 & 255, packed_ & 255) / 255.0;
                found = true;
            }
        }
    }
    return found;
}

/** How far away is what {@link behindGlass} has found. */
float seenAt = 0.0;

/** All but glass. */
vec3 behindGlass(vec3 o, vec3 d, float dist) {
    float t;
    vec3 n;
    vec4 voxel;
    bool isHit = trace(o, d, FAR, BLOCKS | WATERS, t, n, voxel);
    seenAt = t;
    vec3 color;
    float at;
    if (uEntities && dist < (isRough ? 16.0 : 40.0) && hitScreen(o, d, min(t, 24.0), color, at)) {
        seenAt = at;
        return mix(uHorizon, color, clearAt(at));
    }
    vec3 side;
    if (uEntities && wantsFigures && uBodyCount > 0 && hitFigure(o, d, min(t, 48.0), at, side, color)) {
        seenAt = at;
        color = pow(color * brightness(lightAt(o + d * at + side * 0.05), side), vec3(2.2));
        return mix(uHorizon, color, clearAt(at));
    }
    if (!isHit) {
        return skyAt(d);
    }
    vec3 hit = o + d * t;
    int kind = int(voxel.a * 255.0 + 0.5);
    if (isWater(kind)) {
        color = mix(pow(voxel.rgb * brightness(lightAt(hit + n * 0.02), n), vec3(2.2)), uSkyTop, 0.4);
    } else if (uLava && isMolten(kind)) {
        // The screen still has the game's own there.
        color = lavaShine(lavaOn(hit + vec3(uBase & 1023), n, uTime, 0.05 + t * 0.004).x) * uLavaGlow;
        return mix(uHorizon, color, clearAt(t));
    } else if (((kind - 1) & 8) != 0) {
        color = pow(skinAt(hit, n, voxel, dist + t), vec3(2.2)) * 1.6;
    } else {
        vec2 light = lightAt(hit + n * 0.02);
        color = pow(skinAt(hit, n, voxel, dist + t) * brightness(light, n), vec3(2.2));
        if (uHasShade) {
            float sun = 0.0;
            if (dot(n, uSunDir) > 0.0 && light.x > 0.2) {
                float far;
                vec3 there;
                vec4 other;
                sun = isRough ? smoothstep(0.85, 1.0, light.x) : trace(hit + n * 0.02, uSunDir, 64.0, BLOCKS, far, there, other) ? 0.0 : 1.0;
            }
            color *= sunOn(n, light, sun);
            if (uTinted && sun > 0.0 && !isRough) {
                color *= sunThrough(hit + n * 0.02, light.x, sun);
            }
        }
    }
    vec2 uv;
    if (onScreen(hit - uInBlock, uv)) {
        // The screen has it as it is, with all that stands on it.
        float same = 1.0 - smoothstep(0.1, 0.3, distance(placeOf(pixelOf(uv)) + uInBlock, hit));
        vec2 on = toScreen(uv);
        vec2 edge = smoothstep(vec2(0.0), vec2(0.08), min(on, 1.0 - on));
        color = mix(color, pictureAt(uv), same * edge.x * edge.y);
    }
    if (inWater && uBright > 0.0 && !isWater(kind) && ((kind - 1) & 8) == 0) {
        color = max(color, mix(color, pow(skinAt(hit, n, voxel, dist + t), vec3(2.2)) * 1.6, uBright));
    }
    return mix(uHorizon, color, clearAt(t));
}

/** @param dist from the eye to where the ray starts */
vec3 seenFrom(vec3 o, vec3 d, float dist) {
    vec3 behind = behindGlass(o, d, dist);
    if (!uTinted || !uHasAtlas || isRough) {
        return behind;
    }
    float longest = min(seenAt, 48.0);
    float gone = 0.0;
    vec3 before = vec3(0.0);
    vec3 left = vec3(1.0);
    for (int i = 0; i < 12; i++) {
        float t;
        vec3 n;
        vec4 voxel;
        vec3 from = o + d * gone;
        if (!trace(from, d, longest - gone, GLASSES, t, n, voxel)) {
            break;
        }
        vec3 hit = from + d * t;
        gone += t + 0.002;
        if (goesOn(hit, n)) {
            continue;
        }
        vec4 glass = pictureOn(hit, n, (dist + gone) * uPixel * 16.0);
        vec3 color = pow(glass.rgb * brightness(lightAt(hit + n * 0.02), n), vec3(2.2));
        float there = clamp(glass.a, 0.0, 1.0) * clearAt(gone);
        before += left * color * there;
        left *= (1.0 - there) * tintOf(voxel.rgb);
    }
    return before + behind * left;
}

float mirrorAt(vec3 way, vec3 n, float power) {
    return pow(1.0 - clamp(dot(-way, n), 0.0, 1.0), power);
}

