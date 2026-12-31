#version 120
// For ShaderShape.

varying vec2 vUv;

void main() {
    vUv = gl_MultiTexCoord0.xy;
    gl_ClipVertex = gl_ModelViewMatrix * gl_Vertex;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
