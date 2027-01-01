// Makes shadows soft without running over edges. The last time also says what they do to the colors.

uniform sampler2D uShadow;
uniform int uStep;
uniform bool uLast;

in vec2 vUv;
out vec4 oShade;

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
        float weight = exp(-dot(off, off) * 60.0 / (1.0 + dist * dist * 0.02)) * (1.0 - smoothstep(0.02, 0.06 + dist * 0.004, abs(dot(off, n))));
        sum += there.r * weight;
        weights += weight;
    }
    float sun = sum / weights;
    if (!uLast) {
        oShade = vec4(sun, n);
        return;
    }
    vec3 change = sunOn(n, lightAt(p + uInBlock + n * 0.05), sun);
    float fade = clearAt(dist) * (1.0 - smoothstep(100.0, 140.0, dist));
    oShade = vec4(mix(vec3(1.0), change, fade), 1.0);
}
