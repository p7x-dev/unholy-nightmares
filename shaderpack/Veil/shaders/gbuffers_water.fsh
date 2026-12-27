#version 120
uniform sampler2D texture, lightmap, depthtex1, colortex4;
uniform float frameTimeCounter, rainStrength, viewWidth, viewHeight, near, far;
uniform vec3 cameraPosition, skyColor;
uniform mat4 gbufferModelView, gbufferProjection;
varying vec2 uv, lm;
varying vec4 tint;
varying vec3 relativePos;
varying float water;
#define WAVE_STRENGTH 0.055 // [0.0 0.025 0.055 0.08]
#define REFLECTION_STEPS 12 // [0 6 12 20]
float linearDepth(float z) {
    return near*far / (far-z*(far-near));
}
vec3 surfaceReflection(vec3 origin, vec3 ray) {
    vec3 sky = skyColor * (0.25 + 0.75*lm.y);
    float previous = 0.0;
    for (int i=1; i<=REFLECTION_STEPS; ++i) {
        float t = float(i)*float(i)*0.13;
        vec3 p = origin + ray*t;
        vec4 clip = gbufferProjection*vec4(p,1.0);
        if (clip.w<=0.0) break;
        vec2 st = clip.xy/clip.w*.5+.5;
        if (any(lessThan(st,vec2(0.0))) || any(greaterThan(st,vec2(1.0)))) break;
        float delta = -p.z-linearDepth(texture2D(depthtex1,st).r);
        if (delta>0.0 && previous<=0.0 && delta<.25+t*.15) {
            vec2 edge = min(st,1.0-st);
            return mix(sky,texture2D(colortex4,st).rgb,smoothstep(.0,.12,min(edge.x,edge.y)));
        }
        previous = delta;
    }
    return sky;
}
void main() {
    vec4 c = texture2D(texture,uv)*tint;
    c.rgb *= texture2D(lightmap,lm).rgb;
    if (water>.5) {
        vec2 screen = gl_FragCoord.xy/vec2(viewWidth,viewHeight);
        float gap = max(0.0,linearDepth(texture2D(depthtex1,screen).r)-linearDepth(gl_FragCoord.z));
        vec2 p = (cameraPosition+relativePos).xz;
        float t = frameTimeCounter;
        vec2 wave = vec2(cos(dot(p,vec2(1.6,.8))+t*1.6),sin(dot(p,vec2(-.7,2.1))-t*1.3));
        wave += rainStrength*.4*sin(p.yx*12.0+t*6.0);
        wave *= WAVE_STRENGTH*smoothstep(.0,.7,gap);
        vec3 normal = normalize(cross(dFdx(relativePos),dFdy(relativePos)));
        if (dot(normal,relativePos)>0.0) normal = -normal;
        normal = normalize(normal + vec3(wave.x,0.0,wave.y));
        vec3 view = normalize(relativePos);
        vec3 ray = mat3(gbufferModelView)*reflect(view,normal);
        float fresnel = pow(1.0-clamp(dot(-view,normal),0.0,1.0),4.0);
        vec3 reflected = surfaceReflection(mat3(gbufferModelView)*relativePos,ray);
        c.rgb = mix(c.rgb,reflected,(.12+.62*fresnel)*smoothstep(.0,.4,gap));
        c.rgb += vec3(.09,.15,.15)*(1.0-smoothstep(.0,.18,gap))*lm.y;
        c.a = mix(.36,.8,smoothstep(.0,6.0,gap));
    }
    gl_FragData[0]=c;
}
