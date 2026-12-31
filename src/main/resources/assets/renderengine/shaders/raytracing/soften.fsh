// Takes the noise out of the light without mixing one surface with another. The last time also says what it does to the colors.

uniform sampler2D uGathered;
uniform sampler2D uSurface;
uniform int uStep;
uniform bool uLast;
uniform float uBounce;

in vec2 vUv;
out vec4 oLight;

const float KERNEL[3] = float[3](0.375, 0.25, 0.0625);

vec3 unfolded(vec2 p) {
    vec3 n = vec3(p, 1.0 - abs(p.x) - abs(p.y));
    float t = max(-n.z, 0.0);
    return normalize(n + vec3(n.x >= 0.0 ? -t : t, n.y >= 0.0 ? -t : t, 0.0));
}

vec3 placeHere(ivec2 pixel, ivec2 size) {
    return placeOf((pixel * 2 + 1) * textureSize(uDepth, 0) / (size * 2));
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 size = textureSize(uGathered, 0);
    vec4 surface = texelFetch(uSurface, pixel, 0);
    vec3 n = unfolded(surface.xy);
    vec3 p = placeHere(pixel, size);
    vec3 light = vec3(0.0);
    float lightSum = 0.0;
    float air = 0.0;
    float airSum = 0.0;
    for (int y = -2; y <= 2; y++) {
        for (int x = -2; x <= 2; x++) {
            ivec2 tap = pixel + ivec2(x, y) * uStep;
            if (any(lessThan(tap, ivec2(0))) || any(greaterThanEqual(tap, size))) {
                continue;
            }
            float weight = KERNEL[abs(x)] * KERNEL[abs(y)];
            vec4 there = texelFetch(uGathered, tap, 0);
            vec4 other = texelFetch(uSurface, tap, 0);
            air += there.a * weight;
            airSum += weight;
            if (surface.z < 0.0 || other.z < 0.0) {
                continue;
            }
            float off = abs(dot(n, placeHere(tap, size) - p));
            weight *= exp(-off / (0.02 + surface.z * 0.004)) * pow(max(dot(n, unfolded(other.xy)), 0.0), 16.0);
            light += there.rgb * weight;
            lightSum += weight;
        }
    }
    vec3 all = lightSum > 0.0 ? light / lightSum : texelFetch(uGathered, pixel, 0).rgb;
    if (uLast) {
        if (surface.z < 0.0) {
            all = vec3(1.0);
        } else {
            // The game has darkened what is far from the sky already, so there only the color of the light counts.
            float open = lightAt(p + uInBlock + n * 0.05).x;
            float bright = max(dot(all, vec3(0.2126, 0.7152, 0.0722)), 0.001);
            // The color counts everywhere, how dark it is only a little.
            float least = mix(1.0, 0.9, open);
            vec3 tint = clamp(all / bright, vec3(0.3), vec3(2.4));
            all = mix(vec3(1.0), tint * max(bright, least), uBounce);
            all = mix(vec3(1.0), all, clearAt(surface.z) * (1.0 - smoothstep(76.0, 96.0, surface.z)));
        }
    }
    oLight = vec4(all, air / airSum);
}
