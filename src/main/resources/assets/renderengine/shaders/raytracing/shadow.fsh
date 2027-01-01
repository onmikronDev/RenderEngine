// Whether the sun or the moon reaches what is on the screen: how much of it, and to which side the place looks.

/** How many rays for a pixel at the edge of a shadow. */
uniform int uRays;
/** What one ray for each pixel has found. The others are only for where that is not the same all around. */
uniform sampler2D uFound;
uniform bool uHasFound;
/** Parts of players and mobs: middle and color, half of the size, turn. */
uniform vec4 uBoxes[360];
/** The ball around each of them, and which boxes it has. */
uniform vec4 uBodies[48];
uniform int uBodyCount;
/** Whether light comes through the holes in leaves, and what shows where those are. See RayBlocks. */
uniform bool uLeaves;
uniform usampler3D uIds;
uniform sampler2D uSkins;
uniform sampler2D uAtlas;
uniform bool uHasAtlas;

in vec2 vUv;
out vec4 oShadow;

const float FAR = 96.0;
/** Half the width of the sun, one block away. Larger than in the sky, so that edges are soft. */
const float SOFT = 0.012;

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

bool hitBody(vec3 o, vec3 d) {
    for (int j = 0; j < uBodyCount; j++) {
        if (!isNearBody(o, d, uBodies[j * 2])) {
            continue;
        }
        int last = int(uBodies[j * 2 + 1].y);
        for (int i = int(uBodies[j * 2 + 1].x); i < last; i++) {
            vec3 size = uBoxes[i * 3 + 1].xyz;
            vec4 turn = uBoxes[i * 3 + 2];
            vec3 from = turned(o - uBoxes[i * 3].xyz, turn);
            // Not on the part itself, which has clothes around it.
            if (all(lessThan(abs(from), size + 0.09))) {
                continue;
            }
            vec3 to = turned(d, turn);
            to = mix(to, vec3(1.0e-5), lessThan(abs(to), vec3(1.0e-5)));
            float t;
            vec3 n;
            if (hitBox(from, 1.0 / to, -size, size, t, n)) {
                return true;
            }
        }
    }
    return false;
}

/** Whether a side of leaves has a hole there. */
bool isHole(vec3 hit, vec3 n) {
    const int SKINS_A_ROW = 146;
    int id = int(texelFetch(uIds, (ivec3(floor(hit - n * 0.01)) + uBase) & 255, 0).r);
    if (id >> 4 != 18 && id >> 4 != 161) {
        return false;
    }
    int side = n.y < -0.5 ? 0 : n.y > 0.5 ? 1 : n.z < -0.5 ? 2 : n.z > 0.5 ? 3 : n.x < -0.5 ? 4 : 5;
    vec4 corners = texelFetch(uSkins, ivec2(id % SKINS_A_ROW * 7 + side, id / SKINS_A_ROW), 0);
    corners.x = corners.x < 0.0 ? -1.0 - corners.x : corners.x;
    vec3 f = fract(hit - n * 0.001);
    vec2 on = side == 0 ? vec2(f.x, 1.0 - f.z) : side == 1 ? f.xz : side == 2 ? vec2(1.0 - f.x, 1.0 - f.y) : side == 3 ? vec2(f.x, 1.0 - f.y)
            : side == 4 ? vec2(f.z, 1.0 - f.y) : vec2(1.0 - f.z, 1.0 - f.y);
    return textureLod(uAtlas, mix(corners.xy, corners.zw, clamp(on, 0.002, 0.998)), 0.0).a < 0.5;
}

bool hitBlocks(vec3 o, vec3 d) {
    float left = FAR;
    // Hardly any light gets through three of them, and each one costs as much as a ray.
    for (int i = 0; i < 3; i++) {
        float t;
        vec3 n;
        vec4 voxel;
        if (!trace(o, d, left, BLOCKS, t, n, voxel)) {
            return false;
        }
        if (!uLeaves || !uHasAtlas || !isHole(o + d * t, n)) {
            return true;
        }
        // From inside of it only the next block counts.
        o += d * (t + 0.002);
        left -= t;
    }
    return true;
}

/** Whether the neighbours are all as bright. Their rays go to other parts of the sun, so together they find soft edges too. */
bool isEven(ivec2 pixel, vec4 here) {
    ivec2 last = textureSize(uFound, 0) - 1;
    for (int i = 0; i < 16; i++) {
        ivec2 to = ivec2[16](ivec2(-1, 0), ivec2(1, 0), ivec2(0, -1), ivec2(0, 1), ivec2(-2, -2), ivec2(2, -2), ivec2(-2, 2), ivec2(2, 2),
                ivec2(-4, -1), ivec2(4, 1), ivec2(1, -4), ivec2(-1, 4), ivec2(-3, 1), ivec2(3, -1), ivec2(-1, -3), ivec2(1, 3))[i];
        vec4 there = texelFetch(uFound, clamp(pixel + to, ivec2(0), last), 0);
        if (abs(there.r - here.r) > 0.02 && dot(there.gba, here.gba) > 0.9) {
            return false;
        }
    }
    return true;
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    if (uHasFound) {
        vec4 found = texelFetch(uFound, pixel, 0);
        if (found.gba == vec3(0.0) || isEven(pixel, found)) {
            oShadow = found;
            return;
        }
    }
    float depth = texelFetch(uDepth, pixel, 0).r;
    oShadow = vec4(1.0, 0.0, 0.0, 0.0);
    if (depth >= 1.0) {
        return;
    }
    vec3 p = placeOf(pixel);
    float dist = distance(p, uEye);
    vec3 n = sideAt(pixel, p);
    oShadow.gba = n;
    if (dist > 150.0) {
        return;
    }
    vec3 hit = p + uInBlock;
    // Plants, players and mobs have light on them from every side.
    float facing = kindBehind(hit, n) == 0 ? 1.0 : smoothstep(0.0, 0.12, dot(n, uSunDir));
    if (facing <= 0.0) {
        oShadow.r = 0.0;
        return;
    }
    vec3 from = hit + n * (0.015 + dist * 0.0012);
    vec3 side = normalize(cross(uSunDir, abs(uSunDir.y) < 0.9 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0)));
    vec3 up = cross(side, uSunDir);
    float start = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float sun = 0.0;
    int rays = uHasFound ? uRays : 1;
    for (int i = 0; i < rays; i++) {
        float angle = (start + float(i) * 0.61803399) * 6.2831853;
        float away = SOFT * sqrt((float(i) + fract(start * 7.31 + 0.5)) / float(rays));
        vec3 d = normalize(uSunDir + (side * cos(angle) + up * sin(angle)) * away);
        if (!hitBody(from, d) && !hitBlocks(from, d)) {
            sun += 1.0;
        }
    }
    oShadow.r = sun / float(rays) * facing;
}
