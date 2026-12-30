package com.lienche.lucent.ui.glass

/**
 * AGSL RuntimeShader programs for real-time Android 13+ (API 33+) Liquid Glass optics
 * and sculpted volumetric silk studio wallpapers.
 *
 * Optical SDF refraction, chromatic dispersion, interactive touch spotlight, and specular
 * rim mathematics adapted from Kyant0/AndroidLiquidGlass (Apache License 2.0, Copyright 2025 Kyant).
 */
internal object LiquidGlassShaders {

    private const val ROUNDED_RECT_SDF = """
float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0001));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

    const val REFRACTION_SHADER = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    float clamped = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - clamped * clamped));
}

half4 main(float2 coord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - (-sd / max(refractionHeight, 0.001))) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 centerNorm = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0);
    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * centerNorm;
    float2 grad = length(rawGrad) > 0.001 ? normalize(rawGrad) : float2(0.0);

    float2 refractedCoord = coord + d * grad;
    return content.eval(refractedCoord);
}
"""

    const val REFRACTION_WITH_DISPERSION_SHADER = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    float clamped = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - clamped * clamped));
}

half4 main(float2 coord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - (-sd / max(refractionHeight, 0.001))) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 centerNorm = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0);
    float2 rawGrad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * centerNorm;
    float2 grad = length(rawGrad) > 0.001 ? normalize(rawGrad) : float2(0.0);

    float2 refractedCoord = coord + d * grad;
    float edgeFactor = clamp(1.0 - (-sd / max(refractionHeight, 0.001)), 0.0, 1.0);
    float diag = (centeredCoord.x * centeredCoord.y) / max(halfSize.x * halfSize.y, 1.0);
    float dispersionIntensity = chromaticAberration * (0.45 * edgeFactor + 0.85 * diag);
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

    const val SPECULAR_HIGHLIGHT_SHADER = """
uniform float2 size;
uniform float4 cornerRadii;
layout(color) uniform half4 color;
uniform float angle;
uniform float falloff;

$ROUNDED_RECT_SDF

half4 main(float2 coord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 lightDir = float2(cos(angle), sin(angle));
    float d = dot(grad, lightDir);
    float primary = pow(max(0.0, d), falloff);
    float opposite = pow(max(0.0, -d), falloff * 1.4) * 0.48;
    float baseRim = 0.14;
    return color * clamp(primary + opposite + baseRim, 0.0, 1.0);
}
"""

    const val TOUCH_SPOTLIGHT_SHADER = """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.15, dist);
    return color * (intensity * intensity);
}
"""

    /**
     * Museum-grade procedural volumetric silk-fold studio wallpaper (inspired by iOS 26 / macOS Tahoe).
     * Creates crisp luminous silk ridges & deep sculptural tonal folds so Liquid Glass lenses
     * visibly curve, bend, and refract real high-contrast optical lines.
     */
    const val SCULPTED_SILK_WALLPAPER_SHADER = """
uniform float2 resolution;
uniform float time;
layout(color) uniform half4 colorBase;
layout(color) uniform half4 colorMid;
layout(color) uniform half4 colorSilk;
layout(color) uniform half4 colorHighlight;
uniform float isLight;

float wave(float2 p, float freq, float phase, float tilt) {
    float coord = p.x * cos(tilt) + p.y * sin(tilt);
    float cross = -p.x * sin(tilt) + p.y * cos(tilt);
    float bend = sin(cross * 2.1 + phase) * 0.28 + cos(cross * 1.3 - phase * 0.7) * 0.18;
    return sin((coord + bend) * freq + phase);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(resolution, float2(1.0));
    float aspect = resolution.x / max(resolution.y, 1.0);
    float2 p = float2((uv.x - 0.5) * aspect, uv.y - 0.5);

    // Sculpted overlapping volumetric silk ribbons (calm, editorial, zero garish RGB blobs)
    float w1 = wave(p, 4.2, time * 0.35, 0.62);
    float w2 = wave(p + float2(0.18, -0.12), 5.6, -time * 0.28 + 1.4, -0.48);
    float w3 = wave(p + float2(-0.15, 0.22), 7.8, time * 0.22 + 2.9, 0.95);

    // Fold shading with crisp specular silk ridges (gives Liquid Glass real curves to bend!)
    float fold1 = smoothstep(-0.85, 0.92, w1);
    float fold2 = smoothstep(-0.65, 0.95, w2);
    float crest1 = pow(clamp(1.0 - abs(w1 - 0.32) * 1.85, 0.0, 1.0), 3.2);
    float crest2 = pow(clamp(1.0 - abs(w2 + 0.18) * 2.15, 0.0, 1.0), 3.8);
    float filament = pow(clamp(1.0 - abs(w3) * 3.4, 0.0, 1.0), 5.0) * 0.38;

    // Subtle radial depth vignette for editorial framing
    float radial = clamp(1.0 - length(p * float2(0.9, 0.78)), 0.0, 1.0);

    half3 col = colorBase.rgb;
    col = mix(col, colorMid.rgb, fold1 * 0.68 + radial * 0.22);
    col = mix(col, colorSilk.rgb, fold2 * 0.48 * (0.45 + 0.55 * fold1));

    // Luminous silk ridge highlights
    float spec = clamp(crest1 * 0.52 + crest2 * 0.42 + filament, 0.0, 1.0);
    col = mix(col, colorHighlight.rgb, spec * (isLight > 0.5 ? 0.72 : 0.46));

    // Micro optical grain to eliminate gradient banding on OLED screens
    float grain = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
    col += grain * (isLight > 0.5 ? 0.008 : 0.012);

    return half4(clamp(col, 0.0, 1.0), 1.0);
}
"""
}
