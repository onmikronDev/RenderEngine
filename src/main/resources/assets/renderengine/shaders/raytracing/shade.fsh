// Makes shadows soft without running over edges. The last time also says what they do to the colors.

uniform sampler2D uShadow;
uniform int uStep;
uniform bool uLast;
/** As in shadow.fsh. */
uniform vec4 uBodies[48];
uniform int uBodyCount;

in vec2 vUv;
out vec4 oShade;

/** How much of the sky players and mobs keep from the ground they stand on, in sun and in shadow. */
float below(vec3 hit) {
    float open = 1.0;
    for (int i = 0; i < uBodyCount; i++) {
        vec2 away = hit.xz - uBodies[i * 2].xz;
        vec4 body = uBodies[i * 2 + 1];
        float high = body.w - hit.y;
        float reach = body.z * 2.2 + 0.1;
        if (high > -0.1 && high < 1.5 && dot(away, away) < reach * reach) {
            open *= 1.0 - 0.5 * (1.0 - smoothstep(body.z * 0.3, reach, length(away))) * (1.0 - smoothstep(0.1, 1.5, high));
        }
    }
    return open;
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 here = texelFetch(uShadow, pixel, 0);
    vec3 n = here.gba;
    if (n == vec3(0.0)) {
        oShade = uLast ? vec4(1.0) : here;
        return;
    }
    ivec2 last = textureSize(uShadow, 0) - 1;
    // Mostly all around is equally bright, and softening would change nothing.
    bool isEven = true;
    for (int i = 0; i < 25 && isEven; i++) {
        vec4 there = texelFetch(uShadow, clamp(pixel + (ivec2(i % 5, i / 5) - 2) * uStep, ivec2(0), last), 0);
        isEven = there.r == here.r || dot(there.gba, n) < 0.9;
    }
    if (isEven && !uLast) {
        oShade = here;
        return;
    }
    vec3 p = placeOf(pixel);
    float dist = distance(p, uEye);
    float sum = here.r;
    float weights = 1.0;
    for (int i = 0; i < 25 && !isEven; i++) {
        ivec2 to = ivec2(i % 5, i / 5) - 2;
        ivec2 tap = pixel + to * uStep;
        if (to == ivec2(0) || any(lessThan(tap, ivec2(0))) || any(greaterThan(tap, last))) {
            continue;
        }
        vec4 there = texelFetch(uShadow, tap, 0);
        if (dot(there.gba, n) < 0.9) {
            continue;
        }
        vec3 off = placeOf(tap) - p;
        // As far as shadows are soft, in blocks, so that near ones stay sharp.
        float weight = exp(-dot(off, off) * 160.0 / (1.0 + dist * dist * 0.02)) * (1.0 - smoothstep(0.02, 0.06 + dist * 0.004, abs(dot(off, n))));
        sum += there.r * weight;
        weights += weight;
    }
    float sun = sum / weights;
    if (!uLast) {
        oShade = vec4(sun, n);
        return;
    }
    vec3 change = sunOn(n, lightAt(p + uInBlock + n * 0.05), sun);
    if (n.y > 0.9 && uBodyCount > 0 && dist < 48.0 && kindBehind(p + uInBlock, n) != 0) {
        change *= below(p + uInBlock);
    }
    if (uTinted && sun > 0.02 && dist < 64.0) {
        float open = lightAt(p + uInBlock + n * 0.05).x;
        change *= sunThrough(p + uInBlock + n * (0.015 + dist * 0.0012), open, sun);
    }
    float fade = clearAt(dist) * (1.0 - smoothstep(100.0, 140.0, dist));
    oShade = vec4(mix(vec3(1.0), change, fade), 1.0);
}
