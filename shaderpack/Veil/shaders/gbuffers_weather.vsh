#version 120
varying vec2 uv,lm;
varying vec4 tint;
void main(){
    gl_Position=ftransform();
    uv=(gl_TextureMatrix[0]*gl_MultiTexCoord0).xy;
    lm=(gl_TextureMatrix[1]*gl_MultiTexCoord1).xy;
    tint=gl_Color;
}
