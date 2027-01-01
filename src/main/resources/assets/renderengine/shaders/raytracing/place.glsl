// Where the pixels of the screen are, for what follows rays from there.

/** In the size of the shot, see small.fsh. */
uniform sampler2D uDepth;
uniform mat4 uToWorld;
uniform vec3 uEye;
/** Of the viewer within the block. */
uniform vec3 uInBlock;
/** Size of the screen. */
uniform vec2 uFull;
/** Pixels of the shot beyond the screen: left of and below it, and on both sides together. */
uniform ivec3 uBorder;
uniform ivec3 uBeyond;
/** Which share of the shot the screen is, and where in it that begins. */
uniform vec2 uInner;
uniform vec2 uStart;
/** To the sun or the moon. */
uniform vec3 uSunDir;
/** How strong its light is. */
uniform float uPower;
/** What light and shadow of it make of the colors that the game has given everything. */
uniform vec3 uLit;
uniform vec3 uDark;
/** Start, end, density, and 1 if it does not set in slowly. */
uniform vec4 uFog;

/** From around the viewer, not from their block. */
vec3 placeAt(vec2 uv, float depth) {
    vec4 world = uToWorld * vec4(vec3(uv, min(depth, 0.99999)) * 2.0 - 1.0, 1.0);
    return world.xyz / world.w;
}

/** From a place in the shot to that on the screen, which is below 0 or above 1 beyond its edges. */
vec2 toScreen(vec2 uv) {
    return (uv - uStart) / uInner;
}

/** As whole numbers divide, rounded down, but from a fraction that is put right: cards take long to divide whole ones. */
ivec2 divided(ivec2 a, ivec2 b) {
    ivec2 q = ivec2(floor(vec2(a) / vec2(b)));
    ivec2 rest = a - q * b;
    return q + ivec2(greaterThanEqual(rest, b)) - ivec2(lessThan(rest, ivec2(0)));
}

/** Where in the shot the pixel of the screen is that this one stands for. @param inner size of the shot without its border */
vec2 pixelOn(ivec2 pixel, ivec2 inner) {
    // In whole numbers, as small.fsh, for both to round alike.
    ivec2 on = pixel - uBorder.xy;
    if (inner != ivec2(uFull)) {
        on = divided((on * 2 + 1) * ivec2(uFull), inner * 2);
    }
    return (vec2(on) + 0.5) / uFull * uInner + uStart;
}

vec2 pixelAt(ivec2 pixel) {
    return pixelOn(pixel, textureSize(uDepth, 0) - uBeyond.xy);
}

vec3 placeOf(ivec2 pixel) {
    return placeAt(pixelAt(pixel), texelFetch(uDepth, pixel, 0).r);
}

vec3 shorter(vec3 a, vec3 b) {
    return dot(a, a) < dot(b, b) ? a : b;
}

vec3 sideAt(ivec2 pixel, vec3 p) {
    ivec2 last = textureSize(uDepth, 0) - 1;
    vec3 right = placeOf(min(pixel + ivec2(1, 0), last)) - p;
    vec3 left = p - placeOf(max(pixel - ivec2(1, 0), ivec2(0)));
    vec3 up = placeOf(min(pixel + ivec2(0, 1), last)) - p;
    vec3 down = p - placeOf(max(pixel - ivec2(0, 1), ivec2(0)));
    // There is nothing beyond the edge of the screen.
    vec3 n = cross(pixel.x == 0 ? right : pixel.x == last.x ? left : shorter(right, left),
            pixel.y == 0 ? up : pixel.y == last.y ? down : shorter(up, down));
    n = dot(n, n) > 0.0 ? normalize(n) : vec3(0.0, 1.0, 0.0);
    n = dot(n, p - uEye) > 0.0 ? -n : n;
    // Sides of blocks are straight, whatever the depth says far away.
    vec3 size = abs(n);
    float most = max(size.x, max(size.y, size.z));
    return most > 0.96 ? sign(n) * step(vec3(most), size) : n;
}

/** What is behind a place on the screen. */
int kindBehind(vec3 hit, vec3 n) {
    return kindAt(ivec3(floor(hit - n * 0.05)) + uBase);
}

float clearAt(float dist) {
    float t = clamp((dist - uFog.x) / (uFog.y - uFog.x), 0.0, 1.0);
    float soft = t * t * (3.0 - 2.0 * t);
    return (1.0 - mix(soft, max(t, soft), uFog.w)) * exp(-uFog.z * dist);
}

/** Of the sky and of lamps, from 0 to 1. */
vec2 lightAt(vec3 p) {
    ivec3 cell = ivec3(floor(p)) + uBase;
    if (cell.y > 255) {
        return vec2(1.0, 0.0);
    }
    uint light = texelFetch(uLight, cell & 255, 0).r;
    vec2 both = vec2(light >> 4u, light & 15u);
    if (kindAt(cell) != 0) {
        // Slabs and stairs have none of their own.
        light = cell.y == 255 ? 240u : texelFetch(uLight, (cell + ivec3(0, 1, 0)) & 255, 0).r;
        both = max(both, vec2(light >> 4u, light & 15u));
    }
    return both / 15.0;
}

/** How much light from the sun or the moon changes what is here. Where the sky is far there is none to take away. */
vec3 sunOn(vec3 n, vec2 light, float sun) {
    vec3 dark = mix(uDark, vec3(1.0), n.y > 0.5 ? 0.0 : 0.2);
    vec3 change = mix(dark, uLit, sun);
    change = mix(change, max(change, vec3(1.0)), light.y * light.y * 0.7);
    return mix(vec3(1.0), change, uPower * smoothstep(0.2, 0.8, light.x));
}
