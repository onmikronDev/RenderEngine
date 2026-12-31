#version 330
// One layer of the noise that clouds are made of. It repeats on every side.

uniform float uLayer;

in vec2 vUv;
out vec4 oNoise;

vec3 hash(vec3 p) {
    uvec3 q = uvec3(ivec3(p)) * uvec3(1597334673u, 3812015801u, 2798796415u);
    uint n = (q.x ^ q.y ^ q.z);
    uvec3 r = n * uvec3(1597334673u, 3812015801u, 2798796415u);
    return vec3(r >> 8u) / 16777216.0;
}

float cells(vec3 uv, float count) {
    vec3 p = uv * count;
    vec3 cell = floor(p);
    float nearest = 1.0;
    for (int z = -1; z <= 1; z++) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec3 o = vec3(x, y, z);
                vec3 d = o + hash(mod(cell + o, count)) - (p - cell);
                nearest = min(nearest, dot(d, d));
            }
        }
    }
    return 1.0 - sqrt(nearest);
}

float smoothNoise(vec3 uv, float count) {
    vec3 p = uv * count;
    vec3 cell = floor(p);
    vec3 f = p - cell;
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float sum = 0.0;
    for (int i = 0; i < 8; i++) {
        vec3 o = vec3(i & 1, (i >> 1) & 1, i >> 2);
        vec3 w = mix(1.0 - f, f, o);
        sum += hash(mod(cell + o, count) + 91.0).x * w.x * w.y * w.z;
    }
    return sum;
}

void main() {
    vec3 p = vec3(vUv, uLayer);
    float soft = smoothNoise(p, 4.0) * 0.5 + smoothNoise(p, 8.0) * 0.28 + smoothNoise(p, 16.0) * 0.15 + smoothNoise(p, 32.0) * 0.07;
    float round = cells(p, 4.0) * 0.6 + cells(p, 8.0) * 0.28 + cells(p, 16.0) * 0.12;
    float fine = cells(p, 8.0) * 0.55 + cells(p, 16.0) * 0.3 + cells(p, 32.0) * 0.15;
    oNoise = vec4(clamp(soft * 0.55 + round * 0.55, 0.0, 1.0), fine, soft, 1.0);
}
