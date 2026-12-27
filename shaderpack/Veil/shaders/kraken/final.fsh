#version 120
uniform sampler2D colortex0, depthtex0;
uniform float rainStrength, viewWidth, viewHeight, frameTimeCounter;
uniform ivec2 eyeBrightnessSmooth;
uniform int isEyeInWater;
varying vec2 uv;
#define CAVE_DARKNESS 0.32 // [0.0 0.15 0.32 0.45]
#define GLOW 0.14 // [0.0 0.08 0.14 0.22]
#define RAIN_GRADE 0.15 // [0.0 0.08 0.15 0.25]
void main() {
    vec3 c = texture2D(colortex0,uv).rgb;
    float sky = clamp(float(eyeBrightnessSmooth.y)/240.0,0.0,1.0);
    float light = max(max(c.r,c.g),c.b);
    float cave = (1.0-sky)*(1.0-smoothstep(.1,.75,light));
    c *= 1.0-CAVE_DARKNESS*cave;
    c *= mix(vec3(1.0),vec3(.45,.72,.95),sky*rainStrength*RAIN_GRADE);
    if(isEyeInWater==1) c *= vec3(.76,.94,1.04);
    vec2 d = vec2(1.6/viewWidth,1.6/viewHeight);
    vec3 bloom = vec3(0.0);
    for(int i=-1;i<=1;i+=2) {
        bloom += max(texture2D(colortex0,uv+vec2(d.x*float(i),0.0)).rgb-.78,0.0);
        bloom += max(texture2D(colortex0,uv+vec2(0.0,d.y*float(i))).rgb-.78,0.0);
    }
    c *= vec3(1.06,0.84,0.88);
    c.r += .018*(.5+.5*sin(frameTimeCounter*2.7))*smoothstep(.04,.55,light);
    gl_FragColor=vec4(c+GLOW*bloom,1.0);
}
