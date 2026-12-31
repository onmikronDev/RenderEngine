#version 120

varying float vLight;
varying vec2 vTexture;
/** 0 at the feet, 1 at the top. The two lights are those places. */
varying float vHeight;

void main() {
    vec3 normal = normalize(gl_NormalMatrix * gl_Normal);
    // From above the viewer's right shoulder, so that arms and legs stand out from the body.
    vLight = 0.72 + 0.28 * max(0.0, dot(normal, normalize(vec3(0.35, 0.7, 0.6))));
    vTexture = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    vec3 feet = gl_LightSource[6].position.xyz;
    vec3 body = gl_LightSource[7].position.xyz - feet;
    vHeight = dot((gl_ModelViewMatrix * gl_Vertex).xyz - feet, body) / max(0.0001, dot(body, body));
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    gl_ClipVertex = gl_ModelViewMatrix * gl_Vertex;
}
