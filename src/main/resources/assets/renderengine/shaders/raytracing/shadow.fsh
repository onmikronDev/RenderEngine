// Whether the sun or the moon reaches what is on the screen: how much of it, and to which side the place looks.

/** How many rays for a pixel at the edge of a shadow. */
uniform int uRays;
/** What one ray for each pixel has found. The others are only for where that is not the same all around. */
uniform sampler2D uFound;
uniform bool uHasFound;
/** Boxes of players and mobs: middle and cosine of their turn, half of the size and sine. */
uniform vec4 uBoxes[96];
uniform int uBoxCount;

in vec2 vUv;
out vec4 oShadow;

const float FAR = 96.0;
/** Half the width of the sun, one block away. Larger than in the sky, so that edges are soft. */
const float SOFT = 0.022;

vec3 turned(vec3 v, vec2 turn) {
    return vec3(v.x * turn.x + v.z * turn.y, v.y, v.z * turn.x - v.x * turn.y);
}

bool hitBody(vec3 o, vec3 d) {
    for (int i = 0; i < uBoxCount; i++) {
        vec4 middle = uBoxes[i * 2];
        vec4 size = uBoxes[i * 2 + 1];
        vec2 turn = vec2(middle.w, size.w);
        vec3 from = turned(o - middle.xyz, turn);
        // Not on the body itself, which is not quite a box.
        if (all(lessThan(abs(from), size.xyz + 0.09))) {
            continue;
        }
        vec3 to = turned(d, turn);
        to = mix(to, vec3(1.0e-5), lessThan(abs(to), vec3(1.0e-5)));
        float t;
        vec3 n;
        if (hitBox(from, 1.0 / to, -size.xyz, size.xyz, t, n)) {
            return true;
        }
    }
    return false;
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
        float t;
        vec3 there;
        vec4 voxel;
        if (!hitBody(from, d) && !trace(from, d, FAR, BLOCKS, t, there, voxel)) {
            sun += 1.0;
        }
    }
    oShadow.r = sun / float(rays) * facing;
}
