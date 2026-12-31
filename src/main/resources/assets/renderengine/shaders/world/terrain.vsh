#version 120

varying vec3 View;

/** 0 for none. */
uniform float Wind;
uniform float Seconds;
/** Where the eye is in the world, within what the waves repeat after. */
uniform vec3 Eye;
uniform mat4 ToWorld;
uniform mat4 FromWorld;

const float ROUND = 6.2831853;
/** All waves fit into 1024 blocks a whole number of times. */
const float BLOCK = ROUND / 1024.0;

/** How far that place is moved. BlockStyle has marked by the alpha what sways. */
vec3 sway(vec3 at, float mark) {
    if (mark > 252.5 || mark < 247.5) return vec3(0.0);
    float gust = 0.6 + 0.4 * sin(BLOCK * (13.0 * at.x + 9.0 * at.z) - Seconds * 0.7);
    if (mark < 249.0) {
        // Down only, or it would come out of its banks.
        return vec3(0.0, 0.035 * (sin(BLOCK * (110.0 * at.x + 60.0 * at.z) + Seconds * 1.9) + sin(BLOCK * (70.0 * at.z - 130.0 * at.x) + Seconds * 1.3) - 2.0), 0.0);
    }
    if (mark < 251.0) {
        return vec3(sin(BLOCK * (160.0 * at.x + 90.0 * at.z) + Seconds * 2.3), 0.0, sin(BLOCK * (100.0 * at.x - 150.0 * at.z) + Seconds * 1.9)) * 0.09 * gust;
    }
    return vec3(sin(BLOCK * (150.0 * at.x + 170.0 * at.y) + Seconds * 1.7), 0.6 * sin(BLOCK * (140.0 * at.z + 190.0 * at.x) + Seconds * 1.4),
            sin(BLOCK * (160.0 * at.z - 130.0 * at.y) + Seconds * 1.5)) * 0.03 * gust;
}

void main() {
    // The same position as without this program, for what is drawn on top of blocks.
    gl_Position = ftransform();
    View = (gl_ModelViewMatrix * gl_Vertex).xyz;
    if (Wind > 0.0) {
        vec3 moved = sway((ToWorld * vec4(View, 1.0)).xyz + Eye, gl_Color.a * 255.0) * Wind;
        if (moved != vec3(0.0)) {
            View += mat3(FromWorld) * moved;
            gl_Position = gl_ProjectionMatrix * vec4(View, 1.0);
        }
    }
    gl_FrontColor = gl_Color;
    gl_BackColor = gl_Color;
    gl_TexCoord[0] = gl_TextureMatrix[0] * gl_MultiTexCoord0;
    gl_TexCoord[1] = gl_TextureMatrix[1] * gl_MultiTexCoord1;
}
