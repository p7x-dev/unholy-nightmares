#version 120
uniform sampler2D texture,lightmap;
varying vec2 uv,lm;
varying vec4 tint;
#define WEATHER_ALPHA 0.62 // [0.35 0.5 0.62 0.8 1.0]
void main(){
    vec4 c=texture2D(texture,uv)*tint;
    c.rgb*=texture2D(lightmap,lm).rgb*vec3(.85,.94,1.0);
    c.a*=WEATHER_ALPHA;
    gl_FragData[0]=c;
}
