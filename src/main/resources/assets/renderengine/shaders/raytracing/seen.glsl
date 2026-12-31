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
uniform usampler3D uIds;
uniform sampler2D uSkins;
uniform sampler2D uAtlas;
uniform bool uHasAtlas;
uniform mat4 uView;
/** Of a pixel, one block away. */
uniform float uPixel;
/** Players and mobs as boxes, as in shadow.fsh, and their colors. */
uniform vec4 uBoxes[96];
uniform vec4 uBoxColors[48];
uniform int uBoxCount;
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
const int SKINS_A_ROW = 146;

/** Water and lava get real models from mirror.fsh. */
bool wantsFigures = true;
/** Not on dry blocks, where uBright does not count. */
bool inWater = true;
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

/** The picture on a side of a block. */
vec3 skinAt(vec3 hit, vec3 n, vec4 voxel, float dist) {
    int shape = (int(voxel.a * 255.0 + 0.5) - 1) & 7;
    if (!uHasAtlas || shape == 3 || shape == 4) {
        return voxel.rgb;
    }
    int id = int(texelFetch(uIds, (ivec3(floor(hit - n * 0.01)) + uBase) & 255, 0).r);
    int side = n.y < -0.5 ? 0 : n.y > 0.5 ? 1 : n.z < -0.5 ? 2 : n.z > 0.5 ? 3 : n.x < -0.5 ? 4 : 5;
    ivec2 at = ivec2(id % SKINS_A_ROW * 7, id / SKINS_A_ROW);
    vec4 corners = texelFetch(uSkins, at + ivec2(side, 0), 0);
    vec3 tint = vec3(1.0);
    if (corners.x < 0.0) {
        corners.x = -1.0 - corners.x;
        tint = texelFetch(uSkins, at + ivec2(6, 0), 0).rgb;
    }
    vec3 f = fract(hit - n * 0.001);
    vec2 on = side == 0 ? vec2(f.x, 1.0 - f.z) : side == 1 ? f.xz : side == 2 ? vec2(1.0 - f.x, 1.0 - f.y) : side == 3 ? vec2(f.x, 1.0 - f.y)
            : side == 4 ? vec2(f.z, 1.0 - f.y) : vec2(1.0 - f.z, 1.0 - f.y);
    vec4 color = textureLod(uAtlas, mix(corners.xy, corners.zw, clamp(on, 0.002, 0.998)), clamp(log2(max(dist * uPixel * 16.0, 1.0e-3)), 0.0, 4.0));
    return mix(voxel.rgb, color.rgb * tint, step(0.5, color.a));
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

bool hitFigure(vec3 o, vec3 d, float longest, out float t, out vec3 n, out vec3 color) {
    t = longest;
    bool found = false;
    for (int i = 0; i < uBoxCount; i++) {
        vec4 middle = uBoxes[i * 2];
        vec4 size = uBoxes[i * 2 + 1];
        vec3 from = o - middle.xyz;
        from = vec3(from.x * middle.w + from.z * size.w, from.y, from.z * middle.w - from.x * size.w);
        vec3 to = vec3(d.x * middle.w + d.z * size.w, d.y, d.z * middle.w - d.x * size.w);
        to = mix(to, vec3(1.0e-5), lessThan(abs(to), vec3(1.0e-5)));
        float at;
        vec3 side;
        if (hitBox(from, 1.0 / to, -size.xyz, size.xyz, at, side) && at < t) {
            t = at;
            n = vec3(side.x * middle.w - side.z * size.w, side.y, side.z * middle.w + side.x * size.w);
            color = uBoxColors[i].rgb;
            found = true;
        }
    }
    return found;
}

/** @param dist from the eye to where the ray starts */
vec3 seenFrom(vec3 o, vec3 d, float dist) {
    float t;
    vec3 n;
    vec4 voxel;
    bool isHit = trace(o, d, FAR, BLOCKS | WATERS, t, n, voxel);
    vec3 color;
    float at;
    if (uEntities && dist < 40.0 && hitScreen(o, d, min(t, 24.0), color, at)) {
        return mix(uHorizon, color, clearAt(at));
    }
    vec3 side;
    if (uEntities && wantsFigures && uBoxCount > 0 && hitFigure(o, d, min(t, 48.0), at, side, color)) {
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
                sun = trace(hit + n * 0.02, uSunDir, 64.0, BLOCKS, far, there, other) ? 0.0 : 1.0;
            }
            color *= sunOn(n, light, sun);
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

float mirrorAt(vec3 way, vec3 n, float power) {
    return pow(1.0 - clamp(dot(-way, n), 0.0, 1.0), power);
}

