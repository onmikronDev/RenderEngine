#version 450
// Rays through the blocks around the viewer. Positions are relative to the block the viewer is in.

/**
 * Color of each block, and in alpha what it is: 0 nothing, else 1 + shape + 8 if it glows + 16 for water, or 33 for
 * glass and 34 for a pane of it.
 */
uniform sampler3D uVoxels;
/** Of the sky in the upper four bits, of lamps in the lower ones. */
uniform usampler3D uLight;
/**
 * What is in each cube of 4 blocks: BLOCKS, GLASSES, WATERS or more of them. The next three bits say the same of the whole
 * section of 16 blocks it is in, and OCTANT whether its cube of 8 has anything.
 */
uniform usampler3D uBricks;
/** The block the viewer is in. */
uniform ivec3 uBase;

/** Whether there is any glass around that could color light. */
uniform bool uTinted;

const uint BLOCKS = 1u;
const uint GLASSES = 2u;
const uint WATERS = 4u;
const uint OCTANT = 64u;
const int WATER = 16;
const int GLASS = 33;
const int PANE = 34;

int kindAt(ivec3 cell) {
    return cell.y < 0 || cell.y > 255 ? 0 : int(texelFetch(uVoxels, cell & 255, 0).a * 255.0 + 0.5);
}

bool hitBox(vec3 o, vec3 inv, vec3 low, vec3 high, out float t, out vec3 n) {
    vec3 a = (low - o) * inv;
    vec3 b = (high - o) * inv;
    vec3 near = min(a, b);
    vec3 away = max(a, b);
    t = max(near.x, max(near.y, near.z));
    n = -sign(inv) * step(vec3(t), near);
    return t > 0.0 && min(away.x, min(away.y, away.z)) > t;
}

/** Whether a pane reaches out to what is there, as BlockPane has it. */
bool connects(ivec3 cell) {
    int kind = kindAt(cell);
    return kind >= GLASS || kind == 1 || kind == 1 + 8;
}

bool hitPane(vec3 o, vec3 inv, vec3 corner, ivec3 cell, out float t, out vec3 n) {
    bvec4 to = bvec4(connects(cell - ivec3(1, 0, 0)), connects(cell + ivec3(1, 0, 0)),
            connects(cell - ivec3(0, 0, 1)), connects(cell + ivec3(0, 0, 1)));
    if (!any(to)) {
        to = bvec4(true);
    }
    t = 1.0e9;
    n = vec3(0.0);
    float at;
    vec3 side;
    if ((to.x || to.y) && hitBox(o, inv, corner + vec3(to.x ? 0.0 : 0.4375, 0.0, 0.4375), corner + vec3(to.y ? 1.0 : 0.5625, 1.0, 0.5625), at, side)) {
        t = at;
        n = side;
    }
    if ((to.z || to.w) && hitBox(o, inv, corner + vec3(0.4375, 0.0, to.z ? 0.0 : 0.4375), corner + vec3(0.5625, 1.0, to.w ? 1.0 : 0.5625), at, side) && at < t) {
        t = at;
        n = side;
    }
    return t < 1.0e9;
}

bool hitBlock(vec3 o, vec3 inv, vec3 corner, int what, out float t, out vec3 n) {
    int shape = what & 7;
    vec3 low = vec3(0.0);
    vec3 high = vec3(1.0);
    if (shape == 1) {
        high.y = 0.5;
    } else if (shape == 2) {
        low.y = 0.5;
    } else if (shape == 3) {
        low = vec3(0.375, 0.0, 0.375);
        high = vec3(0.625, 1.0, 0.625);
    } else if (shape == 4) {
        low = vec3(0.42, 0.0, 0.42);
        high = vec3(0.58, 0.65, 0.58);
    } else if (shape == 5) {
        high.y = 0.89;
    } else if (shape == 6) {
        high.y = 0.0625;
    }
    return hitBox(o, inv, corner + low, corner + high, t, n);
}

bool isWater(int kind) {
    return kind > WATER && kind <= WATER + 8;
}

/** @param wanted what to look for: BLOCKS, GLASSES, WATERS or more of them */
bool trace(vec3 o, vec3 d, float longest, uint wanted, out float t, out vec3 n, out vec4 voxel) {
    d = mix(d, vec3(1.0e-5), lessThan(abs(d), vec3(1.0e-5)));
    vec3 inv = 1.0 / d;
    float at = 0.0;
    voxel = vec4(0.0);
    n = vec3(0.0);
    t = longest;
    for (int i = 0; i < 160 && at < longest; i++) {
        vec3 p = o + d * (at + 0.001);
        ivec3 cell = ivec3(floor(p)) + uBase;
        if (cell.y > 255 && d.y > 0.0 || cell.y < 0 && d.y < 0.0) {
            break;
        }
        // Far over what is empty, so that the way through air costs next to nothing.
        uint brick = cell.y >= 0 && cell.y < 256 ? texelFetch(uBricks, (cell >> 2) & 63, 0).r : 0u;
        float size = ((brick >> 3) & wanted) == 0u ? 16.0 : (brick & OCTANT) == 0u ? 8.0 : 4.0;
        if ((brick & wanted) != 0u) {
            size = 1.0;
            voxel = texelFetch(uVoxels, cell & 255, 0);
            int kind = int(voxel.a * 255.0 + 0.5);
            if (kind != 0 && ((kind >= GLASS ? GLASSES : isWater(kind) ? WATERS : BLOCKS) & wanted) != 0u) {
                vec3 corner = floor(p);
                bool hit = kind == PANE ? hitPane(o, inv, corner, cell, t, n) : hitBlock(o, inv, corner, kind == GLASS ? 0 : kind - 1, t, n);
                if (hit && t < longest) {
                    return true;
                }
            }
        }
        vec3 low = floor((p + vec3(uBase & 15)) / size) * size - vec3(uBase & 15);
        vec3 next = (low + step(0.0, d) * size - o) * inv;
        at = max(at + 0.0005, min(next.x, min(next.y, next.z)));
    }
    t = longest;
    return false;
}

/** What glass of this color leaves of light. Clear glass leaves all of it. */
vec3 tintOf(vec3 glass) {
    vec3 color = pow(glass, vec3(2.2));
    float most = max(color.r, max(color.g, color.b));
    float vivid = (most - min(color.r, min(color.g, color.b))) / max(most, 0.001);
    return mix(vec3(1.0), color / max(most, 0.001), 0.9 * smoothstep(0.25, 0.5, vivid));
}

/** The color that light has after all glass on its way. */
vec3 throughGlass(vec3 o, vec3 d, float longest) {
    vec3 left = vec3(1.0);
    for (int i = 0; uTinted && i < 3; i++) {
        float t;
        vec3 n;
        vec4 voxel;
        if (!trace(o, d, longest, GLASSES, t, n, voxel)) {
            break;
        }
        left *= tintOf(voxel.rgb);
        // From inside of it only the next one counts.
        o += d * (t + 0.002);
        longest -= t;
    }
    return left;
}
