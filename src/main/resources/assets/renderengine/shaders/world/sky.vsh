#version 120

varying vec3 Way;

void main() {
    Way = gl_Vertex.xyz;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
