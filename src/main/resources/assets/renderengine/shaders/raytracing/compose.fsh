// Puts shadows, lava, reflections and clouds on the picture of the game.

uniform sampler2D uPicture;
uniform sampler2D uDepth;
uniform sampler2D uClouds;
uniform mat4 uToWorld;
uniform vec3 uEye;
uniform bool uHasClouds;
/** What reflections show, and in alpha how much they cover. */
uniform sampler2D uReflections;
uniform bool uHasReflections;
/** The same of what effects trace themselves. */
uniform sampler2D uOwn;
uniform bool uHasOwn;
/** What sun and shadow make of the colors. */
uniform sampler2D uShadows;
uniform bool uHasShadows;
/** What light from around makes of them, and in alpha the sun in the air. Smaller than the others. */
uniform sampler2D uAround;
uniform bool uHasAround;
uniform vec3 uAirColor;
/** Fog on the ground, and in alpha what it leaves of all behind it. As large as the light from around. */
uniform sampler2D uMist;
uniform bool uHasMist;
/** See Footprints. */
uniform vec4 uPrints[128];
uniform int uPrintCount;
uniform vec4 uPrintBox;
uniform float uPrintStrength;
/** The depth that these pictures were made with, which may be a few frames old, and the camera of then. */
uniform sampler2D uOldDepth;
uniform mat4 uOldView;
uniform mat4 uOldToWorld;
/** As in place.glsl: how far those pictures, but not their depth, go on beyond the screen. */
uniform ivec3 uBorder;
uniform ivec3 uBeyond;
uniform vec2 uInner;
uniform vec2 uStart;
/** How far the viewer has gone since. */
uniform vec3 uMoved;
/** Whether they are of this very frame. */
uniform bool uIsNow;
/** From the viewer up to the clouds, and up to their top. */
uniform vec2 uCloudHeight;

/** Which blocks are lava, 1 or 0, in a grid that wraps around. */
uniform usampler3D uLavaBlocks;
/** The block the viewer is in, and where in it they are. */
uniform ivec3 uBase;
uniform vec3 uInBlock;
uniform float uTime;
uniform float uLavaHeat;
/** Of a pixel, one block away. */
uniform float uPixel;
/** Start, end, density, and 1 if it does not set in slowly. */
uniform vec4 uFog;
uniform vec3 uFogColor;

in vec2 vUv;
out vec4 oColor;

vec3 placeAt(vec2 uv, float depth) {
    vec4 world = uToWorld * vec4(vec3(uv, min(depth, 0.99999)) * 2.0 - 1.0, 1.0);
    return world.xyz / world.w;
}

bool isLava(vec3 p) {
    ivec3 cell = ivec3(floor(p + uInBlock)) + uBase;
    return cell.y >= 0 && cell.y < 256 && texelFetch(uLavaBlocks, cell & 255, 0).r != 0u;
}

vec3 shorter(vec3 a, vec3 b) {
    return dot(a, a) < dot(b, b) ? a : b;
}

vec3 sideAt(vec3 p) {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 last = textureSize(uDepth, 0) - 1;
    vec3 near[4];
    for (int i = 0; i < 4; i++) {
        ivec2 tap = clamp(pixel + ivec2[4](ivec2(1, 0), ivec2(-1, 0), ivec2(0, 1), ivec2(0, -1))[i], ivec2(0), last);
        near[i] = placeAt((vec2(tap) + 0.5) / vec2(last + 1), texelFetch(uDepth, tap, 0).r);
    }
    vec3 n = cross(shorter(near[0] - p, p - near[1]), shorter(near[2] - p, p - near[3]));
    n = dot(n, n) > 0.0 ? normalize(n) : vec3(0.0, 1.0, 0.0);
    return dot(n, p - uEye) > 0.0 ? -n : n;
}

vec2 oldAt(vec3 p) {
    vec4 before = uOldView * vec4(p + uMoved, 1.0);
    return before.w > 0.0 ? before.xy / before.w * 0.5 + 0.5 : vUv;
}

/** 0 where nobody has looked yet. The edge of the old picture would be drawn out into stripes. */
float knownAt(vec3 p) {
    vec2 old = oldAt(p);
    vec2 beyond = max(max(-old, old - 1.0), vec2(0.0));
    return 1.0 - smoothstep(0.0, 0.08, max(beyond.x, beyond.y));
}

/** As in place.glsl. */
ivec2 divided(ivec2 a, ivec2 b) {
    ivec2 q = ivec2(floor(vec2(a) / vec2(b)));
    ivec2 rest = a - q * b;
    return q + ivec2(greaterThanEqual(rest, b)) - ivec2(lessThan(rest, ivec2(0)));
}

/** Whether that pixel of a picture of that size was on the same surface, from 0 to 1. */
float sameAt(ivec2 tap, ivec2 size, vec3 p, vec3 n, bool isSky, float dist) {
    ivec2 deep = textureSize(uOldDepth, 0);
    ivec2 full = textureSize(uDepth, 0);
    ivec2 from = divided((tap * 2 + 1) * (deep + uBeyond.xy), size * 2) - uBorder.xy;
    if (any(lessThan(from, ivec2(0))) || any(greaterThanEqual(from, deep))) {
        // Rays have found the ground there, and nothing that could stand before it.
        return 1.0;
    }
    float depth = texelFetch(uOldDepth, from, 0).r;
    if (isSky || depth >= 1.0) {
        return depth >= 1.0 == isSky ? 1.0 : 0.0;
    }
    vec2 uv = (vec2(divided((from * 2 + 1) * full, deep * 2)) + 0.5) / vec2(full);
    uv = uv * uInner + uStart;
    vec4 there = uOldToWorld * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
    return 1.0 - smoothstep(0.02, 0.08 + dist * 0.006, abs(dot(there.xyz / there.w - uMoved - p, n)));
}

/** The four pixels around a place in a picture of that size, and how much each of them belongs to it. */
void findOld(ivec2 size, vec3 p, vec3 n, bool isSky, float dist, out ivec2 taps[4], out float weights[4]) {
    if (uIsNow && size == textureSize(uDepth, 0)) {
        // Pixel for pixel the same.
        taps = ivec2[4](ivec2(gl_FragCoord.xy), ivec2(0), ivec2(0), ivec2(0));
        weights = float[4](1.0, 0.0, 0.0, 0.0);
        return;
    }
    vec2 spot = clamp(oldAt(p), vec2(0.0), vec2(1.0)) * vec2(size) - 0.5;
    ivec2 corner = ivec2(floor(spot));
    vec2 part = spot - vec2(corner);
    float sum = 0.0;
    float best = 0.0;
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        taps[i] = clamp(corner + o, ivec2(0), size - 1);
        float same = sameAt(taps[i], size, p, n, isSky, dist);
        best = max(best, same);
        vec2 share = mix(1.0 - part, part, vec2(o));
        weights[i] = share.x * share.y * (same + 0.001) + 1.0e-6;
        sum += weights[i];
    }
    if (best < 0.05) {
        // Someone stood before it then. What was on them, maybe with a light of their own, would stay here as a ghost, so
        // take the nearest place of the same surface that was seen.
        for (int ring = 0; ring < 5; ring++) {
            float reach = float[5](0.006, 0.015, 0.035, 0.075, 0.15)[ring] * float(size.y);
            for (int i = 0; i < 8; i++) {
                float turn = (float(i) + 0.5 * float(ring & 1)) * 0.7853982;
                ivec2 tap = ivec2(round(spot + vec2(cos(turn), sin(turn)) * reach));
                if (all(greaterThanEqual(tap, ivec2(0))) && all(lessThan(tap, size)) && sameAt(tap, size, p, n, isSky, dist) > 0.5) {
                    taps[0] = tap;
                    weights = float[4](1.0, 0.0, 0.0, 0.0);
                    return;
                }
            }
        }
    }
    for (int i = 0; i < 4; i++) {
        weights[i] /= sum;
    }
}

/** The air above lava trembles: where to look instead of here. */
vec2 heatAt(float dist) {
    float strength = 0.0;
    for (int i = 0; i < 3; i++) {
        float down = float[3](0.012, 0.04, 0.09)[i];
        vec2 uv = vUv - vec2(0.0, down);
        float depth = textureLod(uDepth, uv, 0.0).r;
        if (uv.y <= 0.0 || depth >= 1.0) {
            continue;
        }
        vec3 p = placeAt(uv, depth);
        float there = distance(p, uEye);
        // As high as the air here is above it, in blocks.
        float high = down * float(textureSize(uDepth, 0).y) * uPixel * there;
        if (there < 60.0 && there < dist + 1.0 && high < 1.6 && isLava(p + (p - uEye) * 0.0005)) {
            strength = max(strength, (1.0 - high / 1.6) * min(1.0, 6.0 / there + 0.25));
        }
    }
    if (strength <= 0.0) {
        return vUv;
    }
    vec2 wave = vec2(lavaNoise(vec2(vUv.x * 70.0, vUv.y * 45.0 - uTime * 2.6)), lavaNoise(vec2(vUv.x * 70.0 + 40.0, vUv.y * 45.0 - uTime * 2.6))) - 0.5;
    return vUv + wave * vec2(0.0045, 0.003) * strength * uLavaHeat;
}

/** What footprints make of the color of the ground. @param at from the block of the viewer */
float printsAt(vec3 at) {
    if (any(lessThan(at.xz, uPrintBox.xy)) || any(greaterThan(at.xz, uPrintBox.zw))) {
        return 1.0;
    }
    float deep = 0.0;
    float rim = 0.0;
    for (int i = 0; i < uPrintCount; i++) {
        vec4 print = uPrints[i * 2];
        vec4 how = uPrints[i * 2 + 1];
        vec2 away = (at.xz - print.xz) / how.z;
        if (abs(at.y - print.y) > 0.1 || dot(away, away) > 0.07) {
            continue;
        }
        vec2 on = vec2(dot(away, how.xy), dot(away, vec2(-how.y, how.x)));
        // The ball of the foot and the heel.
        float edge = min(length((on - vec2(0.045, 0.0)) / vec2(0.095, 0.056)), length((on + vec2(0.085, 0.0)) / vec2(0.055, 0.045)));
        deep = max(deep, (1.0 - smoothstep(0.72, 1.0, edge)) * print.w * mix(1.0, 0.75, how.w));
        rim = max(rim, smoothstep(0.9, 1.1, edge) * (1.0 - smoothstep(1.1, 1.45, edge)) * print.w * (1.0 - how.w));
    }
    return 1.0 - deep * 0.6 * uPrintStrength + rim * (1.0 - deep) * 0.16 * uPrintStrength;
}

void main() {
    vec2 from = vUv;
    bool inLava = uLava && isLava(uEye);
    if (uLava && uLavaHeat > 0.0 && !inLava) {
        from = heatAt(distance(placeAt(vUv, texture(uDepth, vUv).r), uEye));
    }
    vec3 color = pow(texture(uPicture, from).rgb, vec3(2.2));
    float depth = texture(uDepth, vUv).r;
    bool isSky = depth >= 1.0;
    vec3 p = placeAt(vUv, depth);
    vec3 way = normalize(p - uEye);
    float dist = distance(p, uEye);

    ivec2 taps[4];
    float weights[4];
    vec3 side = isSky || !uHasShadows && !uHasReflections && !uHasOwn && !uHasAround && !uHasMist && uPrintCount == 0 ? vec3(0.0) : sideAt(p);
    vec4 around = vec4(1.0, 1.0, 1.0, 0.0);
    vec4 mist = vec4(0.0, 0.0, 0.0, 1.0);
    if (uHasAround || uHasMist) {
        findOld(uHasAround ? textureSize(uAround, 0) : textureSize(uMist, 0), p, side, isSky, dist, taps, weights);
    }
    if (uHasMist) {
        mist = vec4(0.0);
        for (int i = 0; i < 4; i++) {
            mist += texelFetch(uMist, taps[i], 0) * weights[i];
        }
    }
    if (uPrintCount > 0 && !isSky && side.y > 0.8 && dist < 32.0) {
        color *= printsAt(p + uInBlock);
    }
    if (uHasAround) {
        around = vec4(0.0);
        for (int i = 0; i < 4; i++) {
            around += texelFetch(uAround, taps[i], 0) * weights[i];
        }
        if (!isSky && !inLava) {
            // The color of what is around counts more than its light, or white things would only get whiter.
            float bright = dot(around.rgb, vec3(0.2126, 0.7152, 0.0722));
            color *= max(mix(vec3(bright), around.rgb, 1.45), vec3(0.0)) / (1.0 + 0.3 * clamp(bright - 1.0, 0.0, 1.0));
        }
    }
    if (uHasShadows || uHasReflections || uHasOwn) {
        findOld(textureSize(uOldDepth, 0) + uBeyond.xy, p, side, isSky, dist, taps, weights);
    }
    if (uHasShadows && !isSky && !inLava) {
        vec3 change = vec3(0.0);
        for (int i = 0; i < 4; i++) {
            change += texelFetch(uShadows, taps[i], 0).rgb * weights[i];
        }
        color *= change;
    }

    vec3 shine = vec3(0.0);
    float lava = 0.0;
    float hot = 0.0;
    float clear = 1.0;
    if (uLava && !isSky && dist < 110.0 && isLava(p + way * (0.004 + dist * 0.0003))) {
        // Entities can stand in the same block. They are hardly ever as orange.
        lava = smoothstep(0.35, 0.6, (color.r - color.b) / max(color.r, 0.01)) * (1.0 - smoothstep(85.0, 110.0, dist));
    }
    if (lava > 0.0) {
        vec3 n = sideAt(p);
        vec4 rock = lavaOn(p + uInBlock + vec3(uBase & 1023), n, uTime, dist * uPixel / max(dot(-way, n), 0.05));
        hot = rock.x;
        float t = clamp((dist - uFog.x) / (uFog.y - uFog.x), 0.0, 1.0);
        float soft = t * t * (3.0 - 2.0 * t);
        clear = (1.0 - mix(soft, max(t, soft), uFog.w)) * exp(-uFog.z * dist);
        shine = lavaShine(hot) * uLavaGlow * clear + uFogColor * (1.0 - clear);
        color = mix(color, lavaCrust(rock.y) * clear, lava);
    }

    color += shine * lava;
    if (inLava && uFog.z > 0.5) {
        // Inside of it: slow light and dark in what the fog has left.
        float t = uTime * 0.25;
        float glow = lavaRough(way.xy * 2.2 + vec2(t, -t)) * lavaRough(way.zy * 2.2 + vec2(9.0 - t, t)) * 3.4;
        color *= 0.3 + 0.75 * glow * glow;
        color += vec3(0.55, 0.09, 0.002) * smoothstep(0.8, 1.9, glow) * uLavaGlow * (1.0 - exp(-uFog.z * dist));
    }

    if (uHasReflections) {
        vec4 seen = vec4(0.0);
        for (int i = 0; i < 4; i++) {
            vec4 one = texelFetch(uReflections, taps[i], 0);
            seen += vec4(one.rgb, one.a < 0.0 ? mod(-one.a, 2.0) : one.a) * weights[i];
        }
        seen *= isSky ? 1.0 : knownAt(p);
        color = color * (1.0 - seen.a) + seen.rgb;
    }
    if (uHasOwn) {
        vec4 own = vec4(0.0);
        for (int i = 0; i < 4; i++) {
            own += texelFetch(uOwn, taps[i], 0) * weights[i];
        }
        own *= knownAt(p);
        color = color * (1.0 - own.a) + own.rgb;
    }
    if (!inLava) {
        color += around.a * uAirColor;
        color = color * mist.a + mist.rgb;
    }

    float entry = way.y == 0.0 ? 1.0e5 : max(0.0, min((uCloudHeight.x - uEye.y) / way.y, (uCloudHeight.y - uEye.y) / way.y));
    bool reaches = max((uCloudHeight.x - uEye.y) / way.y, (uCloudHeight.y - uEye.y) / way.y) > 0.0;
    if (uHasClouds && (isSky || reaches && entry > 0.0 && dist > entry + 8.0)) {
        vec4 clouds = texture(uClouds, oldAt(uEye + way * 2000.0));
        color = color * clouds.a + clouds.rgb;
    }
    oColor = vec4(min(color, vec3(16.0)), 1.0);
}
