// Bodies and the visuals of modules, drawn mirrored behind water, glass or a puddle, wherever that is seen.

const int WATER = 0;
const int PUDDLE = 1;
const int GLASS = 2;

uniform sampler2D uMirror;
uniform sampler2D uWater;
uniform sampler2D uDepth;
/** Of the picture that the water was found in, which is some frames old. */
uniform sampler2D uOldDepth;
/** Where there is glass or ground for a puddle, see Surface. */
uniform usampler2D uMap;
/** The block that map begins with, on the two axes that the surface lies along. */
uniform ivec3 uCorner;
uniform vec2 uPlanes;
uniform mat4 uToWorld;
uniform vec3 uEye;
uniform mat4 uOldView;
/** The part of the old picture, but not of its depth, that was on the screen. */
uniform vec2 uInner;
uniform vec2 uStart;
uniform vec3 uMoved;
uniform int uKind;
/** Which axis the surface looks along, and where on it, from the viewer. */
uniform int uAxis;
uniform float uAt;
/** The block of the viewer, and where in it they are. */
uniform ivec3 uBase;
uniform vec3 uInBlock;
/** Of the viewer, within what the waves repeat after. */
uniform vec2 uPlace;
uniform float uStrength;
/** How strong polished blocks are, 0 for all else. As in reflect.fsh. */
uniform float uPolished;
/** Models hide what is behind them, the drawings of modules cover it as far as they are bright. */
uniform bool uSolid;
/** The last three bits of how high the water is, as reflect.fsh writes them. */
uniform int uLevel;

in vec2 vUv;
out vec4 oColor;

uint mapAt(ivec2 cell) {
    return any(lessThan(cell, ivec2(0))) || any(greaterThanEqual(cell, textureSize(uMap, 0))) ? 0u : texelFetch(uMap, cell, 0).r;
}

ivec2 blockOf() {
    return uBase.xz;
}

bool holdsWater(ivec2 at) {
    return (mapAt(at + uBase.xz - uCorner.xy) & 4u) != 0u;
}

bool fallsOff(ivec2 at) {
    return (mapAt(at + uBase.xz - uCorner.xy) & 8u) != 0u;
}

/** How much of the water here the picture with it has. */
float findWater(vec3 hit, float behind) {
    vec4 old = uOldView * vec4(hit + uMoved, 1.0);
    vec2 at = old.xy / max(old.w, 0.001) * 0.5 + 0.5;
    // Below nothing on water and lava only.
    vec4 four = -textureGather(uWater, clamp(at, vec2(0.0), vec2(1.0)), 3);
    float water = 0.0;
    for (int i = 0; i < 4; i++) {
        water += four[i] > 0.0 && int(four[i] * 0.5) == uLevel ? mod(four[i], 2.0) * 0.25 : 0.0;
    }
    if (water < 0.02 && behind > 0.3) {
        // Nobody knows about water that was beyond the edge of the screen or behind something then. This looks like it.
        vec2 on = (at - uStart) / uInner;
        bool known = on == clamp(on, vec2(0.0), vec2(1.0));
        float seen = texture(uOldDepth, clamp(on, vec2(0.0), vec2(1.0))).r;
        float reached = uPlanes.x * uPlanes.y / (uPlanes.y - seen * (uPlanes.y - uPlanes.x));
        if (old.w <= 0.0 || at != clamp(at, vec2(0.0), vec2(1.0)) || known && reached < old.w - 0.2) {
            water = 0.02;
        }
    }
    return smoothstep(0.0, 0.02, water);
}

/** How much there is of glass, or how polished a block is. */
float glassAt(vec3 hit) {
    vec2 on = uAxis == 0 ? hit.yz : uAxis == 1 ? hit.xz : hit.xy;
    ivec2 base = uAxis == 0 ? uBase.yz : uAxis == 1 ? uBase.xz : uBase.xy;
    vec2 cell = floor(on);
    uint there = mapAt(ivec2(cell) + base - uCorner.xy);
    // Panes may fill only one half.
    float along = uAxis == 0 ? on.y - cell.y : on.x - cell.x;
    return (there & (along < 0.5 ? 1u : 2u)) == 0u ? 0.0 : uPolished > 0.0 ? float(there >> 4u) / 15.0 * uPolished : 1.0;
}

void main() {
    vec4 world = uToWorld * vec4(vec3(vUv, min(texture(uDepth, vUv).r, 0.99999)) * 2.0 - 1.0, 1.0);
    vec3 p = world.xyz / world.w;
    vec3 way = normalize(p - uEye);
    float t = (uAt - uEye[uAxis]) / way[uAxis];
    float dist = distance(p, uEye);
    if (t <= 0.0 || t > dist + 0.05 + (uKind == GLASS ? dist * 0.002 : 0.0)) {
        discard;
    }
    vec3 hit = uEye + way * t;
    float there;
    vec2 bent;
    if (uKind == WATER) {
        there = findWater(hit, dist - t);
        vec2 place = hit.xz + uPlace;
        vec2 wave = vec2(sin(place.x * 1.7 + place.y * 0.9 + uTime * 1.6) + sin(place.y * 3.1 - place.x * 1.3 + uTime * 2.3),
                cos(place.y * 1.9 - place.x * 0.7 + uTime * 1.4) + cos(place.x * 2.7 + place.y * 2.1 + uTime * 2.0));
        bent = wave * 0.0011 * min(1.0, 5.0 / t) + wakes(hit + uInBlock).xy * 0.05 * min(1.0, 4.0 / t);
    } else if (uKind == GLASS) {
        there = glassAt(hit + uInBlock);
        bent = vec2(0.0);
    } else {
        vec2 at = hit.xz + uInBlock.xz;
        vec2 place = at + vec2(uBase.xz & 1023);
        float height = waterAt(at);
        there = smoothstep(0.1, 0.5, height);
        // Drops shake what is seen in it, and its edge bends it.
        const float NEAR = 0.03;
        vec2 slope = vec2(waterAt(at + vec2(NEAR, 0.0)) - height, waterAt(at + vec2(0.0, NEAR)) - height);
        bent = there <= 0.0 ? vec2(0.0) : ((rings(place).xy + wakes(hit + uInBlock).xy * 1.4) * 0.035 + slope * 0.10) * min(1.0, 4.0 / t);
    }
    if (there <= 0.001) {
        discard;
    }
    vec4 color = texture(uMirror, vUv + bent);
    float share = 0.03 + 0.97 * pow(1.0 - clamp(abs(way[uAxis]), 0.0, 1.0), 5.0);
    // More than the real things would, as these are there to be seen.
    if (uSolid) {
        float least = uPolished > 0.0 ? 0.7 : uKind == GLASS ? 0.42 : uKind == PUDDLE ? 0.5 : 0.45;
        oColor = vec4(color.rgb / max(color.a, 0.01), 1.0) * smoothstep(0.1, 0.6, color.a) * uStrength * mix(least, 1.0, share) * there;
        return;
    }
    float shown = uStrength * mix(uPolished > 0.0 ? 0.7 : uKind == GLASS ? 0.6 : 0.85, 1.0, share) * there;
    // Covers the water as far as it is bright. Only added to it, orange on blue would be grey.
    oColor = vec4(color.rgb, max(color.r, max(color.g, color.b))) * shown;
}
