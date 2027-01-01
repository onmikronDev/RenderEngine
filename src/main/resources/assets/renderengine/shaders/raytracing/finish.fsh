#version 330
// Glow, sharpness and colors: the last step.

uniform sampler2D uPicture;
uniform sampler2D uGlow;
uniform float uBloom;
uniform float uExposure;
uniform float uFilm;
uniform float uSaturation;
uniform float uContrast;
uniform float uWarmth;
uniform float uSharp;
uniform float uVignette;
uniform float uGrain;
uniform float uFringe;
uniform float uTime;
/** Of the world, to tell edges of things from those in their textures. */
uniform sampler2D uDepth;
uniform bool uSmooth;
/** How many drops are on the camera, 0 for none. */
uniform float uLens;

in vec2 vUv;
out vec4 oColor;

vec3 look(vec2 uv) {
    if (uFringe <= 0.0) {
        return texture(uPicture, uv).rgb;
    }
    vec2 off = (uv - 0.5) * dot(uv - 0.5, uv - 0.5) * uFringe * 0.03;
    return vec3(texture(uPicture, uv + off).r, texture(uPicture, uv).g, texture(uPicture, uv - off).b);
}

/** As the eye tells it apart, also far above 1. */
float lightness(vec3 color) {
    float light = dot(color, vec3(0.299, 0.587, 0.114));
    return sqrt(light / (1.0 + light));
}

/** Depth goes evenly over anything flat, however it is tilted. */
bool isEdge(vec2 uv, vec2 pixel) {
    float here = texture(uDepth, uv).r;
    float across = texture(uDepth, uv + vec2(pixel.x, 0.0)).r + texture(uDepth, uv - vec2(pixel.x, 0.0)).r - 2.0 * here;
    float along = texture(uDepth, uv + vec2(0.0, pixel.y)).r + texture(uDepth, uv - vec2(0.0, pixel.y)).r - 2.0 * here;
    return max(abs(across), abs(along)) > 0.004 * (1.0 - here) + 1.0e-6;
}

/** The same without stairs: mixed along the edge that goes through here. */
vec3 smoothed(vec2 uv, vec2 pixel, vec3 here) {
    float a = lightness(texture(uPicture, uv + vec2(-0.5, -0.5) * pixel).rgb);
    float b = lightness(texture(uPicture, uv + vec2(0.5, -0.5) * pixel).rgb);
    float c = lightness(texture(uPicture, uv + vec2(-0.5, 0.5) * pixel).rgb);
    float d = lightness(texture(uPicture, uv + vec2(0.5, 0.5) * pixel).rgb);
    float middle = lightness(here);
    float low = min(middle, min(min(a, b), min(c, d)));
    float high = max(middle, max(max(a, b), max(c, d)));
    if (high - low < max(0.03, high * 0.1)) {
        return here;
    }
    vec2 way = vec2(c + d - a - b, a + c - b - d);
    float least = max((a + b + c + d) * 0.03, 0.008);
    way = clamp(way / (min(abs(way.x), abs(way.y)) + least), -8.0, 8.0) * pixel;
    vec3 near = (texture(uPicture, uv - way / 6.0).rgb + texture(uPicture, uv + way / 6.0).rgb) * 0.5;
    vec3 wide = near * 0.5 + (texture(uPicture, uv - way * 0.5).rgb + texture(uPicture, uv + way * 0.5).rgb) * 0.25;
    float there = lightness(wide);
    return there < low || there > high ? near : wide;
}

vec3 film(vec3 x) {
    return clamp(x * (2.51 * x + 0.03) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

float lensHash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

/** Drops that stay for a while and dry, and a few that run down. */
vec2 throughDrops(vec2 uv) {
    float wide = float(textureSize(uPicture, 0).x) / float(textureSize(uPicture, 0).y);
    vec2 bent = vec2(0.0);
    for (int i = 0; i < 2; i++) {
        vec2 q = uv * vec2(wide, 1.0) * (i == 0 ? 5.0 : 11.0) + float(i) * 7.3;
        vec2 cell = floor(q);
        float clock = uTime * 0.12 + lensHash(cell + 3.0);
        float turn = mod(floor(clock), 512.0);
        float age = fract(clock);
        if (lensHash(cell + turn * 1.7) > 0.4 * uLens) {
            continue;
        }
        vec2 middle = 0.3 + 0.4 * vec2(lensHash(cell + turn * 3.1), lensHash(cell + turn * 5.7));
        // Large ones get heavy and slide.
        middle.y -= i == 0 ? smoothstep(0.5, 1.0, age) * 0.25 : 0.0;
        float size = (0.1 + 0.14 * lensHash(cell + turn * 2.3)) * smoothstep(0.0, 0.03, age) * (1.0 - smoothstep(0.7, 1.0, age));
        vec2 away = (q - cell - middle) * vec2(1.0, 0.85);
        float d = length(away) / max(size, 0.001);
        bent -= d < 1.0 ? away / max(size, 0.001) * (0.35 + 0.65 * d * d) * (1.0 - smoothstep(0.85, 1.0, d)) * 0.07 : vec2(0.0);
    }
    return bent;
}

void main() {
    vec2 vUv = uLens > 0.0 ? clamp(vUv + throughDrops(vUv), 0.001, 0.999) : vUv;
    vec2 pixel = 1.0 / vec2(textureSize(uPicture, 0));
    vec3 color = look(vUv);
    if (uSmooth && isEdge(vUv, pixel)) {
        color = smoothed(vUv, pixel, color);
    } else if (uSharp > 0.0) {
        vec3 a = texture(uPicture, vUv + vec2(pixel.x, 0.0)).rgb;
        vec3 b = texture(uPicture, vUv - vec2(pixel.x, 0.0)).rgb;
        vec3 c = texture(uPicture, vUv + vec2(0.0, pixel.y)).rgb;
        vec3 d = texture(uPicture, vUv - vec2(0.0, pixel.y)).rgb;
        vec3 low = min(color, min(min(a, b), min(c, d)));
        vec3 high = max(color, max(max(a, b), max(c, d)));
        color = clamp(color + (color * 4.0 - a - b - c - d) * 0.25 * uSharp, low * 0.9, high * 1.1);
    }
    color += texture(uGlow, vUv).rgb * uBloom;
    color *= uExposure;
    color = mix(clamp(color, 0.0, 1.0), film(color * 0.8), uFilm);
    color *= vec3(1.0 + uWarmth * 0.18, 1.0, 1.0 - uWarmth * 0.18);
    color = pow(max(color, vec3(0.0)), vec3(1.0 / 2.2));
    color = mix(vec3(dot(color, vec3(0.299, 0.587, 0.114))), color, uSaturation);
    color = (color - 0.5) * uContrast + 0.5;
    vec2 from = vUv - 0.5;
    color *= 1.0 - uVignette * smoothstep(0.15, 0.75, dot(from, from) * 1.6);
    float grain = fract(sin(dot(gl_FragCoord.xy + fract(uTime) * 61.0, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    // A little noise is always there, against stripes in the sky.
    color += grain * (uGrain * 0.09 + 1.0 / 255.0);
    oColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
