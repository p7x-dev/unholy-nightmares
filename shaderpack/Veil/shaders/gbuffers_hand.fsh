#version 120
uniform sampler2D texture,lightmap;
uniform int heldItemId;
varying vec2 uv,lm;
varying vec4 tint;
void main(){
    vec4 c=texture2D(texture,uv)*tint;
    if (c.a<.1) discard;
    vec3 lighting=texture2D(lightmap,lm).rgb;
    if (heldItemId==17003) {
        float shine=smoothstep(.68,.95,max(c.r,max(c.g,c.b)));
        lighting=mix(lighting,vec3(1.15),shine);
    }
    gl_FragData[0]=vec4(c.rgb*lighting,c.a);
}
