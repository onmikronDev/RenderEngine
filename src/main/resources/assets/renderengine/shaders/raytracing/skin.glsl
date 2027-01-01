// What the sides of blocks look like, and the light that comes through glass.

uniform usampler3D uIds;
uniform sampler2D uSkins;
uniform sampler2D uAtlas;
uniform bool uHasAtlas;

/** As in Tracer. */
const int SKINS_A_ROW = 146;

/** Whether the block beside this one is the same, for glass that looks like one piece. */
bool isSameGlass(vec3 at, ivec3 next) {
    ivec3 cell = ivec3(floor(at)) + uBase;
    return texelFetch(uIds, cell & 255, 0).r == texelFetch(uIds, (cell + next) & 255, 0).r;
}

/** Whether a ray only goes on from one block into the next of the same glass. */
bool goesOn(vec3 hit, vec3 n) {
    return isSameGlass(hit - n * 0.01, ivec3(round(n)));
}

/** The picture on a side of a block, with how much of it there is. @param small how many of its pixels are in one of the screen */
vec4 pictureOn(vec3 hit, vec3 n, float small) {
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
    if (kindAt(ivec3(floor(hit - n * 0.01)) + uBase) >= GLASS) {
        // Without the frame where the next one is of the same glass.
        const float FRAME = 0.1;
        for (int i = 0; i < 3; i++) {
            ivec3 next = ivec3(i == 0, i == 1, i == 2);
            if (abs(n[i]) < 0.5 && f[i] < FRAME && isSameGlass(hit - n * 0.01, -next)) {
                f[i] = FRAME;
            } else if (abs(n[i]) < 0.5 && f[i] > 1.0 - FRAME && isSameGlass(hit - n * 0.01, next)) {
                f[i] = 1.0 - FRAME;
            }
        }
    }
    vec2 on = side == 0 ? vec2(f.x, 1.0 - f.z) : side == 1 ? f.xz : side == 2 ? vec2(1.0 - f.x, 1.0 - f.y) : side == 3 ? vec2(f.x, 1.0 - f.y)
            : side == 4 ? vec2(f.z, 1.0 - f.y) : vec2(1.0 - f.z, 1.0 - f.y);
    vec4 color = textureLod(uAtlas, mix(corners.xy, corners.zw, clamp(on, 0.002, 0.998)), clamp(log2(max(small, 1.0e-3)), 0.0, 4.0));
    return vec4(color.rgb * tint, color.a);
}

/** The color that glass gives the sun here. Blocks of the same glass that touch are one piece. */
vec3 sunThrough(vec3 o, float open, float sun) {
    vec3 left = vec3(1.0);
    float longest = 64.0;
    int pieces = 0;
    for (int i = 0; i < 12 && pieces < 4; i++) {
        float t;
        vec3 n;
        vec4 voxel;
        if (!trace(o, uSunDir, longest, GLASSES, t, n, voxel)) {
            break;
        }
        vec3 tint = tintOf(voxel.rgb);
        if (min(tint.r, min(tint.g, tint.b)) < 0.999 && !goesOn(o + uSunDir * t, n)) {
            left *= tint;
            pieces++;
        }
        // From inside of it only the next one counts.
        o += uSunDir * (t + 0.002);
        longest -= t;
    }
    return mix(vec3(1.0), left * (pieces > 0 ? 1.15 : 1.0), 0.85 * sun * uPower * smoothstep(0.2, 0.8, open));
}
