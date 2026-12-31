
/** What the ones before have made. */
uniform sampler2D uBelow;
uniform bool uHasBelow;

in vec2 vUv;
out vec4 oColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec3 p = placeOf(pixel);
    bool isSky = texelFetch(uDepth, pixel, 0).r >= 1.0;
    inWater = false;
    here = pictureAt(pixelAt(pixel));
    vec4 own = ray(p + uInBlock, isSky ? vec3(0.0) : sideAt(pixel, p), normalize(p - uEye), isSky ? 1.0e4 : distance(p, uEye));
    if (any(isnan(own)) || any(isinf(own))) {
        own = vec4(0.0);
    }
    own = vec4(clamp(own.rgb, 0.0, 16.0), clamp(own.a, 0.0, 1.0));
    vec4 below = uHasBelow ? texelFetch(uBelow, pixel, 0) : vec4(0.0);
    oColor = vec4(own.rgb + below.rgb * (1.0 - own.a), 1.0 - (1.0 - own.a) * (1.0 - below.a));
}
