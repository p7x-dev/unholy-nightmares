#version 120
attribute vec4 mc_Entity;
uniform mat4 gbufferModelViewInverse;
varying vec2 uv, lm;
varying vec4 tint;
varying vec3 relativePos;
varying float water;
void main() {
    gl_Position = ftransform();
    relativePos = (gbufferModelViewInverse * gl_ModelViewMatrix * gl_Vertex).xyz;
    uv = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lm = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    tint = gl_Color;
    water = float(abs(mc_Entity.x-17001.0)<0.5);
}
