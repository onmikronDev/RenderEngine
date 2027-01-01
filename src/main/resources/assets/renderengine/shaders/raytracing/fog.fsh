// Fog that lies on the ground, thinner where the sky does not reach and brighter around lamps.

uniform sampler3D uNoise;
uniform ivec3 uSize;
uniform int uSteps;
uniform float uDensity;
/** From the block of the viewer. */
uniform float uTop;
uniform float uPatches;
uniform float uLamps;
uniform vec3 uTint;
uniform vec3 uSunColor;
/** The block of the viewer within what the noise repeats after, as far as the fog has drifted. */
uniform vec3 uPlace;

in vec2 vUv;
out vec4 oFog;

const float LONGEST = 128.0;
const float PERIOD = 1024.0;

/** @param p from the block of the viewer */
float thick(vec3 p) {
    float low = smoothstep(0.0, 9.0, uTop - p.y);
    if (low <= 0.0) {
        return 0.0;
    }
    vec3 q = (p + uPlace) / PERIOD;
    float wide = textureLod(uNoise, vec3(q.x, q.y * 2.0, q.z) * 5.0, 0.0).r;
    float small = textureLod(uNoise, vec3(q.x, q.y * 2.0, q.z).zyx * 13.0, 0.0).r;
    float patches = smoothstep(0.25, 0.75, wide * 0.65 + small * 0.35);
    return low * mix(1.0, patches * 1.7, uPatches);
}

/** As lightAt, but not in steps from block to block. What is inside of blocks does not count. */
vec2 smoothLight(vec3 p) {
    vec3 spot = p - 0.5;
    ivec3 corner = ivec3(floor(spot));
    vec3 part = spot - vec3(corner);
    vec2 sum = vec2(0.0);
    float weights = 0.0;
    for (int i = 0; i < 8; i++) {
        ivec3 o = ivec3(i & 1, i >> 1 & 1, i >> 2);
        ivec3 cell = corner + o + uBase;
        uint light = cell.y > 255 ? 240u : texelFetch(uLight, cell & 255, 0).r;
        vec3 share = mix(1.0 - part, part, vec3(o));
        float weight = light == 0u ? 0.0 : share.x * share.y * share.z;
        sum += vec2(light >> 4u, light & 15u) * weight;
        weights += weight;
    }
    return weights > 0.0 ? sum / weights / 15.0 : vec2(0.0);
}

void main() {
    ivec2 here = ivec2(gl_FragCoord.xy);
    ivec2 pixel = divided((here * 2 + 1) * textureSize(uDepth, 0), uSize.xy * 2);
    bool isSky = texelFetch(uDepth, clamp(pixel, ivec2(0), textureSize(uDepth, 0) - 1), 0).r >= 1.0;
    vec3 p = placeOf(pixel);
    vec3 way = normalize(p - uEye);
    vec3 eye = uEye + uInBlock;
    float far = isSky ? LONGEST : min(distance(p, uEye), LONGEST);
    float from = 0.0;
    if (eye.y > uTop) {
        // Nothing until the ray comes down to it.
        from = way.y < 0.0 ? (uTop - eye.y) / way.y : LONGEST;
    } else if (way.y > 0.0) {
        far = min(far, (uTop - eye.y) / way.y);
    }
    if (from >= far) {
        oFog = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    // More to the sun than away from it.
    float to = max(dot(way, uSunDir), 0.0);
    vec3 sun = uSunColor * (0.16 + 0.5 * pow(to, 6.0) + 0.7 * pow(to, 40.0));
    vec3 sum = vec3(0.0);
    float left = 1.0;
    float before = from;
    vec2 light = vec2(0.0);
    int lit = -2;
    for (int i = 0; i < uSteps && left > 0.01; i++) {
        float at = from + (far - from) * pow(float(i + 1) / float(uSteps), 1.6);
        float size = at - before;
        vec3 q = eye + way * (at - size * 0.5);
        before = at;
        float d = thick(q);
        if (d <= 0.0) {
            continue;
        }
        // Every second time is enough, as it changes slowly.
        if (i - lit > 1) {
            light = smoothLight(q);
            lit = i;
        }
        // Houses and caves have none.
        d *= smoothstep(0.9, 1.0, light.x);
        float kept = exp(-d * uDensity * size);
        vec3 color = uTint + sun * light.x * light.x + vec3(1.0, 0.62, 0.3) * uLamps * light.y * light.y * light.y * 0.8;
        sum += left * (1.0 - kept) * color;
        left *= kept;
    }
    oFog = vec4(sum, left);
}
