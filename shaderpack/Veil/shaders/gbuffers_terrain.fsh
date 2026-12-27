#version 120
uniform sampler2D texture,lightmap;
varying vec2 uv,lm;
varying vec4 tint;
varying float glow;
void main(){
    vec4 c=texture2D(texture,uv)*tint;
    if(c.a<.1) discard;
    float chroma=max(c.r,max(c.g,c.b))-min(c.r,min(c.g,c.b));
    float mask=glow*smoothstep(.17,.43,chroma);
    c.rgb*=mix(texture2D(lightmap,lm).rgb,vec3(1.2),mask);
    gl_FragData[0]=c;
}
