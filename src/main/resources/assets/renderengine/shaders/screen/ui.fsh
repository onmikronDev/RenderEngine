#version 120

// Everything Batch2D draws: a rounded box where the shape has a size, text from the atlas where it is negative, and
// otherwise a plain rectangle or a part of a ring.

uniform sampler2D uAtlas;
uniform vec2 uUnitRange; // distance range divided by the atlas size
uniform sampler2D uBackdrop; // the blurred screen, see Backdrop
uniform vec2 uScreen; // in pixels

varying vec2 vTexCoord;   // for a box, the position in it from 0 to 1
varying vec4 vColor;
varying vec4 vShape;      // width, height, corner radius, border width; for an arc 0, its width, where its middle is and how far its ends are
varying vec4 vBorderColor;
varying float vSnapped;
varying float vWeight;
varying float vTint;

const float ARC = -8.0; // the middle of an arc, see Batch2D
const float RANGE_EM = 4.0 / 48.0; // the atlas' distance range in em

float median(float r, float g, float b) {
    return max(min(r, g), min(max(r, g), b));
}

// As in rounded_rect.fsh.
float sdRoundedBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// Distance to the outline, over 0 inside. Outside of its own part of the atlas there are other glyphs.
float glyphDistance(vec2 at) {
    vec3 msd = texture2D(uAtlas, clamp(at, vBorderColor.xy, vBorderColor.zw)).rgb;
    vec2 outside = max(vBorderColor.xy - at, at - vBorderColor.zw) / uUnitRange;
    return median(msd.r, msd.g, msd.b) - 0.5 + vWeight / RANGE_EM - max(max(outside.x, outside.y), 0.0);
}

float textAlpha(vec2 stepX, vec2 stepY, float pixelRange) {
    if (pixelRange > 2.5) {
        return clamp(pixelRange * glyphDistance(vTexCoord) + 0.5, 0.0, 1.0);
    }
    // One sample would miss most of what a pixel covers when the atlas is shrunk this much.
    float sum = 0.0;
    for (int x = 0; x < 4; x++) {
        for (int y = 0; y < 4; y++) {
            vec2 offset = (vec2(float(x), float(y)) - 1.5) * 0.25;
            sum += clamp(pixelRange * 4.0 * glyphDistance(vTexCoord + offset.x * stepX + offset.y * stepY) + 0.5, 0.0, 1.0);
        }
    }
    return sum / 16.0;
}

// The outer edge is 1 away from the middle.
float arcDistance(vec2 at) {
    float halfWidth = vShape.y * 0.5;
    float line = 1.0 - halfWidth;
    float turn = vShape.z;
    vec2 p = vec2(abs(at.x * cos(turn) + at.y * sin(turn)), at.x * sin(turn) - at.y * cos(turn));
    vec2 end = vec2(sin(vShape.w), cos(vShape.w));
    bool past = vShape.w < 3.1415 && end.y * p.x > end.x * p.y;
    return (past ? length(p - end * line) : abs(length(p) - line)) - halfWidth;
}

void main() {
    // Derivatives have to be taken for every pixel, whatever it shows.
    vec2 stepX = dFdx(vTexCoord);
    vec2 stepY = dFdy(vTexCoord);
    vec2 texelStep = max(abs(stepX) + abs(stepY), vec2(1e-6));
    vec2 size = vSnapped > 0.5 ? 1.0 / texelStep : vShape.xy;
    vec2 halfSize = size * 0.5;
    float d = sdRoundedBox(vTexCoord * size - halfSize, halfSize, min(vShape.z, min(halfSize.x, halfSize.y)));
    // Straight edges lie between two pixels already.
    float aa = vSnapped > 0.5 ? 0.5 : max(fwidth(d) * 0.75, 0.0001);

    vec4 color = vColor;
    float alpha = 1.0;
    if (vShape.x > 0.0) {
        alpha = 1.0 - smoothstep(-aa, aa, d);
        float border = vShape.w > 0.0 ? smoothstep(-vShape.w - aa, -vShape.w + aa, d) : 0.0;
        if (vTint >= 0.0) {
            // The alpha of the color is that of the whole window here, the picture included.
            vec3 behind = texture2D(uBackdrop, gl_FragCoord.xy / uScreen).rgb;
            vec3 inside = mix(behind, vColor.rgb, vTint);
            color.rgb = mix(inside, vBorderColor.rgb, border * vBorderColor.a);
        } else {
            color = mix(vColor, vBorderColor, border);
        }
    } else if (vShape.x < 0.0) {
        alpha = textAlpha(stepX, stepY, 0.5 * dot(uUnitRange, 1.0 / texelStep));
    } else if (vTexCoord.x < ARC + 4.0) {
        alpha = clamp(0.5 - arcDistance(vTexCoord - ARC) / max(length(vec2(stepX.x, stepY.x)), 1e-6), 0.0, 1.0);
    }
    if (alpha <= 0.001) discard;
    gl_FragColor = vec4(color.rgb, color.a * alpha);
}
