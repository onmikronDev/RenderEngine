// Takes the noise out of the light without mixing one surface with another. The last time also says what it does to the colors.

uniform sampler2D uGathered;
uniform sampler2D uSurface;
uniform int uStep;
uniform bool uLast;
uniform float uBounce;
/** How much darker corners may get that little light reaches. */
uniform float uCorners;
/** What players hold: where from the block of the viewer and how far it reaches, and its color. */
uniform vec4 uHeld[8];
uniform int uHeldCount;
uniform float uDaylight;
uniform float uFullBright;
/** Brightness in the options of the game. */
uniform float uGamma;

in vec2 vUv;
out vec4 oLight;

const float KERNEL[3] = float[3](0.375, 0.25, 0.0625);

vec3 unfolded(vec2 p) {
    vec3 n = vec3(p, 1.0 - abs(p.x) - abs(p.y));
    float t = max(-n.z, 0.0);
    return normalize(n + vec3(n.x >= 0.0 ? -t : t, n.y >= 0.0 ? -t : t, 0.0));
}

/** What the game lights something with, as EntityRenderer has it: its nights are blue. */
vec3 gameLight(vec2 light) {
    light = light / (4.0 - 3.0 * light);
    float sky = light.x * (uDaylight * 0.95 + 0.05);
    float lamp = min(light.y * 1.5, 1.0);
    vec3 color = vec3(vec2(sky * (uDaylight * 0.65 + 0.35)), sky)
            + vec3(lamp, lamp * ((lamp * 0.6 + 0.4) * 0.6 + 0.4), lamp * (lamp * lamp * 0.6 + 0.4));
    color = clamp(color * 0.96 + 0.03, 0.0, 1.0);
    vec3 up = 1.0 - color;
    color = mix(color, 1.0 - up * up * up * up, uGamma) * 0.96 + 0.03;
    return mix(color, vec3(1.0), uFullBright);
}

/** Straight from each light, with one ray, so that it has no noise. */
vec3 heldAt(vec3 at, vec3 n, float dist) {
    vec3 sum = vec3(0.0);
    for (int i = 0; i < uHeldCount; i++) {
        vec3 to = uHeld[i * 2].xyz - at;
        float d = length(to);
        float reach = uHeld[i * 2].w;
        if (d >= reach || d < 0.001) {
            continue;
        }
        to /= d;
        float fade = 1.0 - d / reach;
        float strength = fade * fade / (1.0 + d * d * 0.03) * (max(dot(n, to), 0.0) * 0.85 + 0.15);
        float t;
        vec3 side;
        vec4 voxel;
        if (strength > 0.001 && !trace(at + n * (0.02 + dist * 0.0015), to, d - 0.05, BLOCKS, t, side, voxel)) {
            sum += uHeld[i * 2 + 1].rgb * strength;
        }
    }
    return sum;
}

ivec2 depthPixel(ivec2 pixel, ivec2 size) {
    return divided((pixel * 2 + 1) * textureSize(uDepth, 0), size * 2);
}

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 size = textureSize(uGathered, 0);
    vec4 surface = texelFetch(uSurface, pixel, 0);
    vec3 n = unfolded(surface.xy);
    vec3 p = placeOf(depthPixel(pixel, size));
    // How far something is from the surface, straight from where it is on the screen: a fraction of these two.
    vec4 above = vec4(n, -dot(n, p)) * uToWorld;
    vec4 below = vec4(uToWorld[0].w, uToWorld[1].w, uToWorld[2].w, uToWorld[3].w);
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
            ivec2 spot = depthPixel(tap, size);
            vec4 at = vec4(vec3(pixelAt(spot), min(texelFetch(uDepth, spot, 0).r, 0.99999)) * 2.0 - 1.0, 1.0);
            float off = abs(dot(above, at) / dot(below, at));
            // Most of the neighbours look exactly the same way.
            float alike = other.xy == surface.xy ? 1.0 : pow(max(dot(n, unfolded(other.xy)), 0.0), 16.0);
            weight *= exp(-off / (0.02 + surface.z * 0.004)) * alike;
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
            float least = mix(1.0, 1.0 - uCorners, open);
            vec3 tint = clamp(all / bright, vec3(0.3), vec3(2.4));
            all = mix(vec3(1.0), tint * max(bright, least), uBounce);
            all = mix(vec3(1.0), all, clearAt(surface.z) * (1.0 - smoothstep(76.0, 96.0, surface.z)));
            if (uHeldCount > 0) {
                // The game has made the colors as dark as it is here, and only what is missing of them comes back.
                vec3 dark = pow(gameLight(lightAt(p + uInBlock + n * 0.05)), vec3(2.2));
                vec3 held = heldAt(p + uInBlock, n, surface.z) * (1.0 / max(dark, vec3(0.002)) - 1.0) * clearAt(surface.z);
                // compose.fsh makes light 1.45 times as colorful, which would leave no blue in this.
                all += mix(vec3(dot(held, vec3(0.2126, 0.7152, 0.0722))), held, 1.0 / 1.45);
            }
        }
    }
    oLight = vec4(all, air / airSum);
}
