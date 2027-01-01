#version 330
// Clouds with a volume, and the northern lights above them.

uniform sampler3D uNoise;
uniform sampler2D uLast;
/** Of the world, for what it hides. */
uniform sampler2D uDepth;
uniform mat4 uToWorld;
uniform mat4 uLastView;
uniform vec3 uMoved;
uniform vec3 uEye;
/** Of the viewer: height, and place within what the noise repeats after, with the wind. */
uniform vec3 uPlace;
uniform vec3 uSunDir;
uniform vec3 uSunColor;
uniform vec3 uSkyTop;
uniform vec3 uHorizon;
uniform float uLow;
uniform float uThick;
uniform float uCover;
uniform float uDense;
uniform float uTime;
uniform float uAurora;
uniform float uUnder;
uniform int uSteps;
uniform int uFrame;
uniform bool uFirst;

in vec2 vUv;
out vec4 oClouds;

/** The noise repeats after that many blocks. */
const float PERIOD = 1024.0;

float density(vec3 p, bool fine) {
    float h = (p.y - uLow) / uThick;
    if (h < 0.0 || h > 1.0) {
        return 0.0;
    }
    float shape = smoothstep(0.0, 0.12, h) * smoothstep(1.0, 0.35, h);
    float least = (1.0 - uCover * 0.8) * 0.88;
    if (shape * 1.2 <= least) {
        // Too near to the edge for any noise to make a cloud there.
        return 0.0;
    }
    float wide = texture(uNoise, vec3(p.xz / PERIOD, 0.37).xzy).b;
    if ((0.75 + wide * 0.45) * shape <= least) {
        return 0.0;
    }
    float base = texture(uNoise, vec3(p.x, p.y * 1.4, p.z) * 2.0 / PERIOD).r;
    float d = (base * 0.75 + wide * 0.45) * shape - least;
    if (d <= 0.0 || !fine) {
        return max(d, 0.0) * 4.0;
    }
    float edge = texture(uNoise, p * 8.0 / PERIOD + uTime * 0.002).g;
    return clamp((d - (1.0 - edge) * 0.2) * 7.0, 0.0, 1.0);
}

vec3 aurora(vec3 d, float shift) {
    if (d.y < 0.08) {
        return vec3(0.0);
    }
    vec3 sum = vec3(0.0);
    for (int i = 0; i < 28; i++) {
        float h = (float(i) + shift) / 28.0;
        vec2 p = d.xz / d.y * (1.0 + h * 0.55) * 0.16;
        float bend = texture(uNoise, vec3(p * 0.35, uTime * 0.0016)).b;
        float line = texture(uNoise, vec3(p * 0.6 + bend * 0.5, 0.2 + uTime * 0.0022)).b;
        float curtain = pow(max(0.0, 1.0 - abs(line - 0.5) * 13.0), 2.0);
        sum += mix(vec3(0.08, 1.0, 0.45), vec3(0.55, 0.15, 1.0), h) * curtain * exp(-h * 2.6);
    }
    return sum / 28.0 * 1.9 * smoothstep(0.08, 0.35, d.y);
}

void main() {
    vec4 world = uToWorld * vec4(vUv * 2.0 - 1.0, 0.9, 1.0);
    vec3 d = normalize(world.xyz / world.w - uEye);
    vec3 o = uPlace + uEye;
    float shift = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))) + float(uFrame & 63) * 0.61803399);

    float a = (uLow - o.y) / d.y;
    float b = (uLow + uThick - o.y) / d.y;
    float start = max(min(a, b), 0.0);
    float end = min(max(a, b), start + 700.0);

    vec4 before = uLastView * vec4(uEye + d * max(start, 300.0) + uMoved, 1.0);
    vec2 at = before.xy / before.w * 0.5 + 0.5;
    bool isKnown = !uFirst && before.w > 0.0 && all(greaterThan(at, vec2(0.0))) && all(lessThan(at, vec2(1.0)));
    ivec2 square = ivec2(gl_FragCoord.xy) >> 3;
    // Behind hills and walls only reflections show them. One that is hidden is so all around, or it may come into view.
    vec2 apart = 6.0 / vec2(textureSize(uDepth, 0));
    bool isHidden = uPlace.y + uEye.y < uLow && texture(uDepth, vUv).r < 1.0 && texture(uDepth, vUv + apart).r < 1.0 && texture(uDepth, vUv - apart).r < 1.0
            && texture(uDepth, vUv + vec2(apart.x, -apart.y)).r < 1.0 && texture(uDepth, vUv + vec2(-apart.x, apart.y)).r < 1.0;
    if (isKnown && (square.x + square.y * (isHidden ? 3 : 1) + uFrame & (isHidden ? 7 : 1)) != 0) {
        // Half of it rests in turns. In squares, as the card works on groups of pixels.
        oClouds = texture(uLast, at);
        return;
    }
    vec3 light = vec3(0.0);
    float clear = 1.0;
    if (end > start && start < 3500.0) {
        float size = (end - start) / float(uSteps);
        float c = dot(d, uSunDir);
        float phase = 0.55 + 0.35 * 0.51 / pow(1.49 - 1.4 * c, 1.5) + 0.1 * (1.0 - c);
        vec3 under = mix(uHorizon, uSkyTop, 0.35) * uUnder;
        for (int i = 0; i < uSteps && clear > 0.02; i++) {
            vec3 p = o + d * (start + (float(i) + shift) * size);
            float here = density(p, true);
            if (here <= 0.0) {
                continue;
            }
            float above = 0.0;
            float reach = 5.0;
            vec3 q = p;
            for (int j = 0; j < 5; j++) {
                q += uSunDir * reach;
                above += density(q, false) * reach;
                reach *= 1.6;
            }
            above *= uDense * 0.05;
            float direct = exp(-above) * 0.75 + exp(-above * 0.22) * 0.25;
            float h = (p.y - uLow) / uThick;
            vec3 color = uSunColor * direct * phase * 0.95 + under * (0.28 + 0.42 * h);
            float gone = exp(-here * uDense * 0.07 * size);
            light += color * clear * (1.0 - gone);
            clear *= gone;
        }
        float haze = exp(-start / 1400.0);
        light = light * haze;
        clear = mix(1.0, clear, haze);
    }
    if (uAurora > 0.0) {
        light += aurora(d, shift) * uAurora * clear;
    }

    vec4 now = vec4(light, clear);
    if (isKnown) {
        // Twice as much as if each picture had a new one.
        now = mix(texture(uLast, at), now, isHidden ? 0.5 : 0.154);
    }
    oClouds = now;
}
