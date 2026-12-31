#version 450
// Depth and colors of the screen in the size of a shot. Each pixel is one of the screen, and none between two.

uniform sampler2D uPicture;
uniform sampler2D uDepth;

/** Of the shot. */
uniform ivec3 uSize;

layout(location = 0) out float oDepth;
layout(location = 1) out vec4 oColor;

void main() {
    ivec2 pixel = (ivec2(gl_FragCoord.xy) * 2 + 1) * textureSize(uDepth, 0) / (uSize.xy * 2);
    oDepth = texelFetch(uDepth, pixel, 0).r;
    oColor = texelFetch(uPicture, pixel, 0);
}
