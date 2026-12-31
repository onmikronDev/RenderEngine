#version 120

varying vec4 vSpot;
varying vec4 vColor;

void main() {
    vSpot = gl_MultiTexCoord0;
    vColor = gl_Color;
    gl_ClipVertex = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
