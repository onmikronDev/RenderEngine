// The depth of the screen with a border around it, for what comes into view until the picture is shown. No one has drawn
// that, so rays look for the blocks there.

/** Of the screen, without the border. */
uniform sampler2D uScreenDepth;
uniform mat4 uView;

out float oDepth;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    ivec2 on = pixel - uBorder.xy;
    if (all(greaterThanEqual(on, ivec2(0))) && all(lessThan(on, textureSize(uScreenDepth, 0)))) {
        oDepth = texelFetch(uScreenDepth, on, 0).r;
        return;
    }
    vec3 way = normalize(placeAt(pixelOn(pixel, textureSize(uScreenDepth, 0)), 0.9) - uEye);
    float t;
    vec3 n;
    vec4 voxel;
    oDepth = 1.0;
    if (trace(uEye + uInBlock, way, 128.0, BLOCKS, t, n, voxel)) {
        vec4 at = uView * vec4(uEye + way * t, 1.0);
        oDepth = clamp(at.z / at.w * 0.5 + 0.5, 0.0, 0.99999);
    }
}
