// The example of docs/RAYTRACING.md: a lamp in the air whose light blocks keep away, for rays.custom.

/** Where it is, and its color. */
uniform vec3 uLamp;
uniform vec4 uLampColor;
/** In blocks. */
uniform float uLampReach;

vec4 ray(vec3 hit, vec3 n, vec3 way, float dist) {
    vec3 light = vec3(0.0);
    vec3 to = uLamp - hit;
    float far = length(to);
    if (far < uLampReach) {
        to /= far;
        float t;
        vec3 side;
        vec4 block;
        float lit = max(dot(n, to), 0.0) * pow(1.0 - far / uLampReach, 2.0);
        if (lit > 0.0 && !trace(hit + n * 0.02, to, far, BLOCKS, t, side, block)) {
            light = here * uLampColor.rgb * lit * 6.0;
        }
    }
    // The lamp itself, unless something stands before it.
    vec3 eye = uEye + uInBlock;
    float along = dot(uLamp - eye, way);
    if (along > 0.0 && along < dist) {
        light += uLampColor.rgb * 3.0 * smoothstep(0.25, 0.1, distance(eye + way * along, uLamp));
    }
    return vec4(light * clearAt(min(dist, far)), 0.0);
}
