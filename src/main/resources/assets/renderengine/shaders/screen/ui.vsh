#version 120

// Puts everything Batch2D draws on whole screen pixels, so that it stays sharp at small and uneven scales. Only the
// corners move, by less than a pixel; what is turned or in perspective is left as it is.

uniform vec2 uScreen; // in pixels

varying vec2 vTexCoord;
varying vec4 vColor;
varying vec4 vShape;       // a box in pixels where vSnapped is set, see Batch2D
varying vec4 vBorderColor; // for text, the part of the atlas with the glyph
varying float vSnapped;
varying float vWeight;     // for text, how much bolder it is drawn, in em
varying float vTint;       // for a box over the blurred picture, how much of it its color covers; otherwise -1

const float X_HEIGHT = 0.51; // of the font, in em
const float STEM = 0.085;

vec2 toPixels(vec2 position) {
    return ((gl_ModelViewProjectionMatrix * vec4(position, 0.0, 1.0)).xy * 0.5 + 0.5) * uScreen;
}

void main() {
    mat4 m = gl_ModelViewProjectionMatrix;
    vec4 shape = gl_MultiTexCoord2;
    vec4 position = m * gl_Vertex;
    vTexCoord = gl_MultiTexCoord0.xy;
    vColor = gl_Color;
    vShape = shape;
    bool text = shape.x < 0.0;
    vec4 last = gl_MultiTexCoord3;
    vTint = -1.0;
    if (shape.x > 0.0 && last.a > 255.5) {
        // Above the border's alpha, see Batch2D.
        float tint = floor(last.a / 256.0);
        last.a -= tint * 256.0;
        vTint = (tint - 1.0) / 126.0;
    }
    vBorderColor = text ? last / 32767.0 : last / 255.0;
    vWeight = 0.0;

    vec2 perUnit = vec2(m[0][0], m[1][1]) * 0.5 * uScreen;
    bool straight = abs(m[1][0]) + abs(m[0][1]) + abs(m[0][3]) + abs(m[1][3]) < 1e-6 && abs(m[3][3] - 1.0) < 1e-6
            && perUnit.x > 0.0 && perUnit.y < 0.0;
    vSnapped = straight ? 1.0 : 0.0;
    if (straight) {
        vec2 pixel = toPixels(gl_Vertex.xy);
        if (text) {
            // The baseline and the top of the small letters fall between two rows of pixels.
            float em = shape.z * -perUnit.y;
            float baseline = toPixels(vec2(gl_Vertex.x, shape.y)).y;
            float height = X_HEIGHT * em;
            float stretch = em < 32.0 ? max(1.0, floor(height + 0.6)) / height : 1.0;
            // A pixel more on each side, for the pixels the outline only touches.
            vec2 side = sign(vTexCoord - (vBorderColor.xy + vBorderColor.zw) * 0.5);
            vec2 texPerPixel = shape.w / vec2(em, em * stretch);
            pixel.x += side.x;
            pixel.y = floor(baseline + 0.5) + (pixel.y - baseline) * stretch - side.y;
            vTexCoord += side * texPerPixel;
            vWeight = clamp(1.0 - STEM * em, 0.0, 0.4) * 0.2 / em;
        } else if (vTexCoord.x > -1.5) {
            vec2 other = toPixels(gl_Vertex.xy + shape.yz);
            if (shape.x > 0.0) {
                pixel = floor(pixel + 0.5);
                vShape.z = shape.z * perUnit.x;
                vShape.w = shape.w > 0.0 ? max(1.0, floor(shape.w * perUnit.x + 0.5)) : 0.0;
            } else if (shape.w > 0.0) {
                // A bar along the top of a panel. Its thickness is rounded, not its two edges: these would make it a
                // pixel thicker or thinner depending on where it is.
                float inset = shape.w - 1.0;
                vec2 size = abs(perUnit);
                vec2 border = inset > 0.0 ? max(vec2(1.0), floor(inset * size + 0.5)) : vec2(0.0);
                float side = sign(shape.y);
                vec2 corner = floor(toPixels(vec2(gl_Vertex.x - side * inset, gl_Vertex.y + min(shape.z, 0.0) - inset)) + 0.5);
                pixel.x = corner.x + side * border.x;
                pixel.y = corner.y - border.y - (shape.z < 0.0 ? max(1.0, floor(-shape.z * size.y + 0.5)) : 0.0);
            } else {
                // A line thinner than a pixel must not fall between two.
                vec2 from = floor(pixel + 0.5);
                vec2 to = floor(other + 0.5);
                vec2 middle = floor((pixel + other) * 0.5);
                vec2 lost = vec2(equal(from, to));
                pixel = mix(from, middle + step(other, pixel), lost);
            }
        }
        position.xy = pixel / uScreen * 2.0 - 1.0;
    }
    gl_Position = position;
}
