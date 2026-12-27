#version 120
attribute vec4 mc_Entity;
varying vec2 uv,lm;
varying vec4 tint;
varying float glow;
void main(){
    gl_Position=ftransform();
    uv=(gl_TextureMatrix[0]*gl_MultiTexCoord0).xy;
    lm=(gl_TextureMatrix[1]*gl_MultiTexCoord1).xy;
    tint=gl_Color;
    glow=float(abs(mc_Entity.x-17002.0)<.5);
}
