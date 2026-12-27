#define LYCA_ATMOSPHERE 0.78 // [0.35 0.55 0.78 0.92 1.0] Strength of the Lycanites atmosphere grading
#define LYCA_CAVE_DARKNESS 0.52 // [0.25 0.40 0.52 0.64 0.74] Deeper shadows in caves and ruins
#define LYCA_END_DARKNESS 0.42 // [0.20 0.32 0.42 0.54 0.66] Darker, colder End
#define LYCA_NETHER_DUSK 0.48 // [0.18 0.32 0.48 0.62 0.76] Warmer Nether haze
#define LYCA_KRAKEN_DREAD 0.74 // [0.25 0.45 0.62 0.74 0.88] Kraken interior dread
#define LYCA_WATER_DEPTH 0.56 // [0.20 0.38 0.56 0.72 0.88] Deeper underwater tint
#define LYCA_VIGNETTE 0.24 // [0.06 0.14 0.24 0.34 0.46] Darken screen edges
#define LYCA_REALM_EFFECTS 0.72 // [0.0 0.35 0.55 0.72 0.9 1.0] Strength of boss-realm distortion, haze and motes

void LycaApplyWorldGrade(inout vec3 color, vec2 uv) {
    float eyeLight = float(max(eyeBrightness.x, eyeBrightness.y)) / 240.0;
    float cave = 1.0 - smoothstep(0.035, 0.46, eyeLight);
    float farHaze = smoothstep(0.90, 0.998, texture2D(depthtex0, uv).r);
    float caveGrade = LYCA_ATMOSPHERE;
#ifdef LYCA_KRAKEN
    // Keep the Kraken interior eerie, but do not stack the full cave-darkening pass on it.
    caveGrade *= 0.24;
#endif
    // Let torchlight, emissive ore and other bright details survive the cave grade.
    float sceneLuma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float shadowOnly = 1.0 - smoothstep(0.10, 0.52, sceneLuma);
    float caveInfluence = cave * caveGrade * shadowOnly;
    color *= 1.0 - caveInfluence * LYCA_CAVE_DARKNESS * 0.55;
    color = mix(color, color * vec3(0.68, 0.78, 1.08), caveInfluence * 0.28);
    color += caveInfluence * LYCA_ATMOSPHERE * vec3(0.050, 0.058, 0.075);

#ifdef LYCA_END
    float luminance = dot(color, vec3(0.2126, 0.7152, 0.0722));
    vec3 cold = mix(color, vec3(luminance) * vec3(0.62, 0.72, 1.12), 0.46 * LYCA_ATMOSPHERE);
    color = mix(cold, vec3(0.10, 0.13, 0.22), farHaze * 0.38 * LYCA_ATMOSPHERE);
    color *= 1.0 - LYCA_END_DARKNESS * LYCA_ATMOSPHERE;
#endif

#ifdef LYCA_NETHER
    color = mix(color, color * vec3(1.28, 0.72, 0.56), LYCA_NETHER_DUSK * LYCA_ATMOSPHERE);
    color = mix(color, vec3(0.27, 0.10, 0.09), farHaze * 0.18 * LYCA_ATMOSPHERE);
#endif

#ifdef LYCA_KRAKEN
    float pulse = 0.5 + 0.5 * sin(frameTimeCounter * 1.35);
    color = mix(color, color * vec3(0.70, 0.86, 0.98), LYCA_KRAKEN_DREAD * 0.30 * LYCA_ATMOSPHERE);
    color = mix(color, color * vec3(1.06, 0.68, 0.64), LYCA_KRAKEN_DREAD * (0.06 + pulse * 0.05) * LYCA_ATMOSPHERE);
#endif

    if (isEyeInWater == 1) {
        vec3 deepWater = color * vec3(0.34, 0.66, 0.94);
        color = mix(color, deepWater, LYCA_WATER_DEPTH * LYCA_ATMOSPHERE);
    }

    vec2 aspectUv = (uv - 0.5) * vec2(viewWidth / max(viewHeight, 1.0), 1.0);
    float edge = smoothstep(0.15, 0.78, length(aspectUv));
    color *= 1.0 - edge * LYCA_VIGNETTE * LYCA_ATMOSPHERE * (1.0 - cave * 0.55);
#ifdef LYCA_KRAKEN
    color = max(color, vec3(0.075, 0.085, 0.105));
#endif
}

float LycaHash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
}

// Subtle, dimension-specific refraction makes the atmosphere feel spatial
// while keeping the pixel shift below a few pixels at common resolutions.
vec2 LycaRealmUv(vec2 uv) {
    vec2 offset = vec2(0.0);
    vec2 centered = uv - 0.5;
#ifdef LYCA_NETHER
    offset.x += sin(uv.y * 22.0 + frameTimeCounter * 0.75 + sin(uv.x * 9.0)) * 0.0010;
    offset.y += sin(uv.x * 13.0 - frameTimeCounter * 0.28) * 0.00035;
#endif
#ifdef LYCA_KRAKEN
    float radius = length(centered);
    float angle = atan(centered.y, centered.x);
    float ripple = sin(radius * 42.0 - frameTimeCounter * 0.85 + sin(angle * 3.0) * 1.4);
    vec2 radial = centered / max(radius, 0.08);
    offset += radial * ripple * 0.0011;
#endif
#ifdef LYCA_END
    float radius = length(centered);
    vec2 radial = centered / max(radius, 0.08);
    offset += radial * sin(radius * 30.0 - frameTimeCounter * 0.38) * 0.00055;
#endif
#ifdef LYCA_VEIL
    offset += vec2(
        sin(uv.y * 16.0 + frameTimeCounter * 0.17),
        sin(uv.x * 12.0 - frameTimeCounter * 0.13)
    ) * vec2(0.00075, 0.00045);
#endif
#ifdef LYCA_DREAM
    offset += vec2(
        sin(uv.y * 8.0 + frameTimeCounter * 0.07),
        sin(uv.x * 6.0 - frameTimeCounter * 0.05)
    ) * 0.00025;
#endif
    vec2 halfTexel = 0.5 / vec2(max(viewWidth, 1.0), max(viewHeight, 1.0));
    return clamp(uv + offset * LYCA_REALM_EFFECTS, halfTexel, vec2(1.0) - halfTexel);
}

// Sparse drifting motes are rendered in the final pass: no particle entities,
// world scans, or extra geometry are needed, and the effect stays client-side.
float LycaMotes(vec2 uv, float time, float density, float speed, float size) {
    vec2 grid = vec2(58.0, 34.0);
    vec2 p = uv * grid;
    vec2 cell = floor(p);
    float visibility = 0.0;
    for (int y = -1; y <= 1; ++y) {
        for (int x = -1; x <= 1; ++x) {
            vec2 id = cell + vec2(float(x), float(y));
            float seed = LycaHash(id);
            vec2 center = id + vec2(LycaHash(id + 13.7), LycaHash(id + 51.9));
            center.x += sin(time * (0.25 + seed * 0.55) + seed * 20.0) * 0.18;
            center.y -= time * speed;
            vec2 delta = (p - center) * vec2(1.0, 1.65);
            float radius = size * (0.55 + seed * 0.7);
            float mote = 1.0 - smoothstep(radius * 0.25, radius, length(delta));
            float alive = step(1.0 - density, seed);
            float twinkle = 0.55 + 0.45 * sin(time * (1.0 + seed * 2.0) + seed * 44.0);
            visibility = max(visibility, mote * alive * twinkle);
        }
    }
    return visibility;
}

void LycaApplyRealmAtmosphere(inout vec3 color, vec2 uv) {
    float time = frameTimeCounter;
    vec2 centered = uv - 0.5;
    float radius = length(centered);
    float edge = smoothstep(0.18, 0.76, radius);
    float sceneDepth = texture2D(depthtex0, uv).r;
    float geometryMask = 1.0 - smoothstep(0.9995, 1.0, sceneDepth);
    float distanceHaze = smoothstep(0.88, 0.997, sceneDepth) * geometryMask;
    float moteMask = geometryMask * (0.30 + 0.70 * smoothstep(0.55, 0.995, sceneDepth));
#ifdef LYCA_NETHER
    float heat = sin(uv.y * 19.0 + time * 0.72 + sin(uv.x * 8.0 + time * 0.3));
    float ash = LycaMotes(uv, time, 0.24, 0.20, 0.13);
    color *= 1.0 + heat * 0.025 * LYCA_REALM_EFFECTS;
    color = mix(color, vec3(0.24, 0.045, 0.025), edge * 0.12 * LYCA_REALM_EFFECTS);
    color = mix(color, vec3(0.24, 0.075, 0.045), distanceHaze * 0.24 * LYCA_REALM_EFFECTS);
    color += vec3(1.0, 0.25, 0.055) * ash * moteMask * 0.30 * LYCA_REALM_EFFECTS;
#endif
#ifdef LYCA_END
    float starDust = LycaMotes(uv, time, 0.20, 0.055, 0.095);
    float fold = sin(radius * 32.0 - time * 0.55) * 0.5 + 0.5;
    color = mix(color, color * vec3(0.62, 0.69, 1.18), edge * 0.18 * LYCA_REALM_EFFECTS);
    color = mix(color, vec3(0.055, 0.075, 0.16), distanceHaze * 0.24 * LYCA_REALM_EFFECTS);
    color += vec3(0.30, 0.48, 1.0) * starDust * moteMask * (0.18 + fold * 0.14) * LYCA_REALM_EFFECTS;
#endif
#ifdef LYCA_KRAKEN
    float current = sin(radius * 25.0 - time * 0.9 + sin(atan(centered.y, centered.x) * 3.0) * 1.8);
    float silt = LycaMotes(uv, time, 0.27, 0.11, 0.12);
    color *= 1.0 + current * 0.025 * LYCA_REALM_EFFECTS;
    color = mix(color, vec3(0.018, 0.09, 0.14), edge * 0.19 * LYCA_REALM_EFFECTS);
    color = mix(color, vec3(0.025, 0.11, 0.15), distanceHaze * 0.28 * LYCA_REALM_EFFECTS);
    color += vec3(0.24, 0.72, 0.86) * silt * moteMask * 0.19 * LYCA_REALM_EFFECTS;
#endif
#ifdef LYCA_VEIL
    float veil = sin(uv.y * 12.0 + time * 0.18 + sin(uv.x * 7.0 - time * 0.12));
    float spores = LycaMotes(uv, time, 0.18, 0.09, 0.11);
    color = mix(color, vec3(0.035, 0.012, 0.065), edge * 0.22 * LYCA_REALM_EFFECTS);
    color = mix(color, vec3(0.035, 0.012, 0.065), distanceHaze * 0.30 * LYCA_REALM_EFFECTS);
    color += vec3(0.24, 0.055, 0.42) * (0.5 + 0.5 * veil) * 0.035 * LYCA_REALM_EFFECTS;
    color += vec3(0.48, 0.20, 0.78) * spores * moteMask * 0.20 * LYCA_REALM_EFFECTS;
#endif
#ifdef LYCA_DREAM
    float dreamMist = sin(uv.y * 8.0 + time * 0.08 + sin(uv.x * 5.0) * 1.2);
    color = mix(color, vec3(0.008, 0.006, 0.018), (0.18 + distanceHaze * 0.22) * LYCA_REALM_EFFECTS);
    color += vec3(0.07, 0.035, 0.12) * (0.5 + dreamMist * 0.5) * 0.055 * LYCA_REALM_EFFECTS;
#endif
}
