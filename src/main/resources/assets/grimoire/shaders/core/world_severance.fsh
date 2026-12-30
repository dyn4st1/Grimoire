#version 150

uniform sampler2D Sampler0;

uniform float Saturation;
uniform float Brightness;
uniform float VignetteStrength;
uniform float SlashAngle;
uniform float SlashProgress;
uniform float SlashWidth;
uniform float SlashGlow;
uniform float DisplacementStrength;
uniform float DistortionStrength;
uniform float ImpactProgress;
uniform float ChantProgress;
uniform float GeometryIntensity;
uniform vec2 ScreenResolution;
uniform float Time;

in vec2 texCoord;
out vec4 fragColor;

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float noise1D(float x) {
    float i = floor(x);
    float f = fract(x);
    float u = f * f * (3.0 - 2.0 * f);
    return mix(hash11(i), hash11(i + 1.0), u);
}

float fbm1D(float x) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * (noise1D(x) * 2.0 - 1.0);
        x *= 2.13;
        a *= 0.48;
    }
    return v;
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a, ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-6), 0.0, 1.0);
    return length(pa - ba * h);
}

// Irregular branching fracture sprouting off the main dimensional fissure
float branchIntensity(vec2 p, vec2 dir, vec2 normal, float branchOriginAlong, float sideSign, float branchLen, float branchAngleOffset, float visibility) {
    if (visibility <= 0.001 || branchLen <= 0.001) return 0.0;
    float c = cos(branchAngleOffset * sideSign);
    float s = sin(branchAngleOffset * sideSign);
    vec2 bDir = dir * c + normal * s;
    vec2 bNorm = vec2(-bDir.y, bDir.x);

    vec2 rel = p - dir * branchOriginAlong;
    float bAlong = dot(rel, bDir);
    if (bAlong < 0.0 || bAlong > branchLen) return 0.0;

    float bJitter = fbm1D(bAlong * 48.0 + branchOriginAlong * 19.0) * 0.0030 * (bAlong / branchLen);
    float bDist = abs(dot(rel, bNorm) - bJitter);
    float taper = (1.0 - bAlong / branchLen) * smoothstep(0.0, 0.015, bAlong);
    float core = exp(-bDist / max(0.0005, SlashWidth * 0.40 * taper + 0.00032));
    return core * taper * visibility;
}

void main() {
    vec2 res = max(ScreenResolution, vec2(1.0));
    float shortSide = min(res.x, res.y);
    float aa = max(0.0006, 1.25 / shortSide);
    vec2 minUV = vec2(0.5) / res;
    vec2 maxUV = vec2(1.0) - minUV;

    // Aspect-ratio-invariant isotropic coordinates centered at screen middle (+x right, +y up)
    vec2 p = ((texCoord - 0.5) * res) / shortSide;
    vec2 halfExt = (0.5 * res) / shortSide;

    vec2 dir = vec2(cos(SlashAngle), sin(SlashAngle));
    vec2 normal = vec2(-dir.y, dir.x);

    // Exact distance from screen center to viewport border along slash direction
    float edgeX = abs(dir.x) > 1e-4 ? (halfExt.x / abs(dir.x)) : 1e6;
    float edgeY = abs(dir.y) > 1e-4 ? (halfExt.y / abs(dir.y)) : 1e6;
    float edgeDist = min(edgeX, edgeY);
    float halfSlashLen = edgeDist * max(SlashProgress, 0.0);

    float along = dot(p, dir);
    float perp = dot(p, normal);
    float jitterAmp = mix(0.0009, 0.0034, clamp(DisplacementStrength * 34.0 + SlashProgress * 0.30, 0.0, 1.0));
    float crackJitter = fbm1D(along * 24.0 + 3.7) * jitterAmp;
    float signedDist = perp - crackJitter;
    float absDist = abs(signedDist);

    float spanMask = 0.0;
    if (SlashProgress > 0.001) {
        float tipStart = halfSlashLen * (SlashProgress >= 0.98 ? 0.98 : 0.74);
        spanMask = 1.0 - smoothstep(tipStart, halfSlashLen + 0.003, abs(along));
    }

    // ------------------------------------------------------------------
    // 1. Directional Spatial Fault Displacement (Release & Aftermath)
    // ------------------------------------------------------------------
    vec2 sampleUV = texCoord;
    float faultActive = clamp(DisplacementStrength, 0.0, 0.06);
    if (faultActive > 0.0001 && SlashProgress > 0.01) {
        float side = smoothstep(-0.0012, 0.0012, signedDist) * 2.0 - 1.0;
        // Combine normal separation + strong directional tectonic shear along the exact slash axis
        vec2 faultDirIso = normalize(normal * 0.72 + dir * 0.69);
        float faultEnvelope = (SlashProgress >= 0.95)
            ? 1.0
            : (1.0 - smoothstep(halfSlashLen * 0.85, halfSlashLen + 0.18, abs(along)));
        vec2 dispIso = faultDirIso * side * faultActive * faultEnvelope;
        sampleUV += (dispIso * shortSide) / res;
    }

    // ------------------------------------------------------------------
    // 2. Spatial Refraction & Peripheral Ripples (Stages 1-5 + Release)
    // ------------------------------------------------------------------
    float distStrength = clamp(DistortionStrength, 0.0, 1.0);
    float chant = clamp(ChantProgress, 0.0, 1.0);
    float geomVis = clamp(GeometryIntensity, 0.0, 1.2);

    if (distStrength > 0.0005 || geomVis > 0.01) {
        float radial = length(p);
        float edgeMask = smoothstep(0.24, 0.72, radial);

        // Subtle concentric spatial ripples near viewport edges starting in Stage 1 (0.00-0.45s)
        float ripple = sin(radial * 42.0 - Time * 2.8) * 0.0014 * edgeMask * max(distStrength, geomVis * 0.28);
        vec2 radialDir = radial > 1e-4 ? (p / radial) : vec2(0.0);

        // Restrained directional spatial shimmer in Stages 3-4
        float waveA = sin(along * 20.0 + Time * 1.8) * cos(perp * 18.0 - Time * 1.4);
        vec2 ambientRefractIso = radialDir * ripple + normal * waveA * 0.0018 * distStrength * edgeMask;

        // Focused lens bend right beside the emerging spatial fissure
        float crackLens = exp(-absDist * 40.0) * spanMask;
        float lensSign = signedDist >= 0.0 ? 1.0 : -1.0;
        vec2 fissureRefractIso = normal * lensSign * 0.0088 * crackLens * distStrength;

        sampleUV += ((ambientRefractIso + fissureRefractIso) * shortSide) / res;
    }

    vec2 clampedUV = clamp(sampleUV, minUV, maxUV);

    // Subtle chromatic dispersion along the cut seam during displacement
    vec3 color;
    float chromaAmt = faultActive * 0.16 * exp(-absDist * 14.0) * spanMask;
    if (chromaAmt > 0.0002) {
        vec2 chromaUV = (normal * chromaAmt * shortSide) / res;
        float r = texture(Sampler0, clamp(clampedUV + chromaUV, minUV, maxUV)).r;
        float g = texture(Sampler0, clampedUV).g;
        float b = texture(Sampler0, clamp(clampedUV - chromaUV, minUV, maxUV)).b;
        color = vec3(r, g, b);
    } else {
        color = texture(Sampler0, clampedUV).rgb;
    }

    // ------------------------------------------------------------------
    // 3. Restrained World Dimming, Desaturation & Cinematic Vignette
    // ------------------------------------------------------------------
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float sat = clamp(Saturation, 0.0, 1.5);
    vec3 coolMono = vec3(luma * 0.94, luma * 0.975, luma * 1.05);
    color = mix(coolMono, color, sat);
    color *= clamp(Brightness, 0.15, 1.35);

    float vig = clamp(VignetteStrength, 0.0, 0.95);
    if (vig > 0.001) {
        vec2 normPos = (texCoord - 0.5) * 2.0;
        float radSq = dot(normPos, normPos);
        float vigFactor = 1.0 - smoothstep(0.32, 1.62, radSq) * vig;
        color *= vigFactor;
    }

    // ------------------------------------------------------------------
    // 4. Precision High-Tier Geometric Ritual Architecture (0.00 - 3.50s)
    //    Stage 1 (0.00-0.45): Perimeter hairlines & corner marks
    //    Stage 2 (0.45-1.20): Concentric astrolabe rings & counter-rotating arcs
    //    Stage 3 (1.20-2.10): Rings contract & guide rails fold onto SlashAngle
    //    Stage 4 (2.10-3.00): Lines converge tightly into focal tension around crack
    //    Stage 5 (3.00-3.50): All vectors lock cleanly onto cutting plane
    // ------------------------------------------------------------------
    if (geomVis > 0.002 && ImpactProgress < 0.15) {
        float stageEdge = smoothstep(0.0, 0.13, chant);          // Stage 1: edge frame
        float stageConstruct = smoothstep(0.11, 0.34, chant);    // Stage 2: geometric rings
        float stageLock = smoothstep(0.34, 0.62, chant);         // Stage 3: converge onto cut plane
        float stageFocus = smoothstep(0.60, 0.96, chant);        // Stage 4-5: razor plane alignment

        float implosion = 1.0 - smoothstep(0.28, 0.58, SlashProgress);
        float gAlpha = geomVis * implosion;

        // Color evolves from refined antique gold-silver -> stark cold celestial silver as space locks
        vec3 goldTint = vec3(0.95, 0.78, 0.48);
        vec3 silverTint = vec3(0.76, 0.91, 1.00);
        vec3 geomCol = mix(goldTint, silverTint, smoothstep(0.30, 0.85, chant));

        float lineAccum = 0.0;

        // 4A. Stage 1+: Delicate perimeter framing hairlines & corner registration brackets (never crowds center)
        if (stageEdge > 0.001) {
            vec2 margin = halfExt - vec2(0.036);
            vec2 ap = abs(p);
            float cornerMask = step(margin.x - 0.095, ap.x) + step(margin.y - 0.095, ap.y);
            float hEdge = (1.0 - smoothstep(0.0, aa * 1.2, abs(ap.y - margin.y))) * step(ap.x, margin.x) * clamp(cornerMask, 0.0, 1.0);
            float vEdge = (1.0 - smoothstep(0.0, aa * 1.2, abs(ap.x - margin.x))) * step(ap.y, margin.y) * clamp(cornerMask, 0.0, 1.0);
            // Subtle breathing edge ripple arcs at top/bottom perimeter
            float edgeWave = (1.0 - smoothstep(0.0, aa * 1.8, abs(ap.y - (margin.y - 0.012 - 0.004 * sin(Time * 2.2 + ap.x * 12.0))))) *
                             smoothstep(0.18, 0.55, ap.x) * (1.0 - smoothstep(margin.x - 0.04, margin.x, ap.x));
            lineAccum += (hEdge + vEdge) * 0.34 * stageEdge + edgeWave * 0.16 * stageEdge;
        }

        // 4B. Stage 2+: Precision concentric astrolabe rings, angular ticks & counter-rotating arcs
        if (stageConstruct > 0.001) {
            float r = length(p);
            float phi = atan(perp, along + 1e-6);

            // Contract cleanly during Stage 3-5 while keeping center crosshair completely uncluttered
            float outerR = mix(0.365, 0.165, stageLock * 0.70 + stageFocus * 0.30);
            float innerR = mix(0.245, 0.102, stageLock * 0.65 + stageFocus * 0.35);

            // Slow, exact mechanical rotation that decelerates to dead lock at Stage 5
            float rotDamp = 1.0 - stageFocus * 0.85;
            float rot1 = Time * 0.42 * rotDamp;
            float rot2 = -Time * 0.31 * rotDamp;

            // Segmented outer ring (4 symmetrical arcs that rotate into plane alignment)
            float arcOuter = smoothstep(0.20, 0.68, cos(phi * 4.0 - rot1));
            float outerRing = (1.0 - smoothstep(0.0, aa * 1.3, abs(r - outerR))) * mix(arcOuter, 1.0, stageLock * 0.35);

            // Fine twin hairline companion ring
            float arcTwin = smoothstep(0.10, 0.62, cos(phi * 2.0 + rot2));
            float twinRing = (1.0 - smoothstep(0.0, aa * 1.05, abs(r - (outerR - 0.011)))) * arcTwin * 0.55;

            // Inner precision calibration circle (softly opens near cut axis as crack emerges)
            float axisGap = smoothstep(0.016, 0.048, abs(perp));
            float innerRing = (1.0 - smoothstep(0.0, aa * 1.15, abs(r - innerR))) * mix(1.0, axisGap, stageFocus * 0.75) * 0.62;

            // 24 precision radial ticks along outer astrolabe annulus
            float tickAngle = abs(sin(12.0 * phi - rot1 * 0.5));
            float radialBand = 1.0 - smoothstep(0.002, 0.007, abs(r - outerR));
            float ticks = (1.0 - smoothstep(0.0, aa * 68.0, tickAngle)) * radialBand * 0.48;

            lineAccum += (outerRing * 0.42 + twinRing + innerRing + ticks) * stageConstruct;

            // 4C. Stage 3-5: Parallel cutting-plane guide rails & converging diamond focus markers
            if (stageLock > 0.001) {
                // Two razor-thin parallel rails glide inward from ±0.14 down onto ±0.008 hugging the cut plane
                float railOffset = mix(0.145, 0.0075, stageLock * 0.58 + stageFocus * 0.42);
                float railSpan = mix(0.24, edgeDist * 0.72, stageFocus);
                float railMask = (1.0 - smoothstep(railSpan * 0.78, railSpan, abs(along)))
                               * smoothstep(0.032, 0.075, abs(along));
                float twinRails = (1.0 - smoothstep(0.0, aa * 1.15, abs(abs(perp) - railOffset))) * railMask;

                // Subtle centerline alignment hairline extending ahead of the fissure tips in Stage 4-5
                float guideCenter = (1.0 - smoothstep(0.0, aa * 1.0, abs(perp)))
                                  * smoothstep(halfSlashLen + 0.01, halfSlashLen + 0.04, abs(along))
                                  * (1.0 - smoothstep(edgeDist * 0.65, edgeDist * 0.92, abs(along)));

                // Symmetrical diamond focus prisms sliding along the cutting axis toward the fissure tips
                float prismPos = mix(outerR * 1.18, max(0.09, halfSlashLen + 0.038), stageFocus);
                float diamondD = abs(abs(along) - prismPos) * 0.72 + abs(perp);
                float diamondLine = 1.0 - smoothstep(0.0, aa * 1.5, abs(diamondD - 0.0095));
                float diamondCore = exp(-diamondD * 220.0) * 0.55;

                // Delicate cross-axis alignment calipers
                float caliperD = sdSegment(vec2(abs(along), abs(perp)), vec2(prismPos + 0.018, 0.0), vec2(prismPos + 0.068, 0.0));
                float caliper = 1.0 - smoothstep(0.0, aa * 1.15, caliperD);

                lineAccum += (twinRails * 0.44 + guideCenter * 0.28 * stageFocus + diamondLine * 0.78 + diamondCore + caliper * 0.42) * stageLock;
            }
        }

        color += geomCol * lineAccum * gAlpha;
    }

    // ------------------------------------------------------------------
    // 5. Razor-Sharp Silver-White Dimensional Fissure, Void Slit & Dissolution
    // ------------------------------------------------------------------
    if (SlashProgress > 0.001 && (SlashWidth > 0.00005 || SlashGlow > 0.001)) {
        float dissolve = clamp(ImpactProgress, 0.0, 1.0);

        float dissolveMask = 1.0;
        if (dissolve > 0.01) {
            float rayNoise = noise1D(along * 42.0 + Time * 5.5) * 0.55 + noise1D(along * 115.0 - Time * 9.0) * 0.45;
            float threshold = dissolve * 0.92;
            dissolveMask = smoothstep(threshold - 0.12, threshold + 0.18, rayNoise) * (1.0 - dissolve * 0.85);
            float sliverBand = abs(absDist - dissolve * 0.028 * (0.4 + rayNoise));
            float slivers = exp(-sliverBand / max(0.00065, SlashWidth * 0.55)) * smoothstep(0.35, 0.85, rayNoise) * (1.0 - dissolve) * spanMask;
            color += vec3(0.84, 0.93, 1.0) * slivers * SlashGlow * 0.88;
        }

        float w = max(SlashWidth, 0.00032);
        float core = exp(-pow(absDist / (w * 0.68), 1.9)) * spanMask * dissolveMask;
        float silverEdge = exp(-absDist / (w * 2.3)) * spanMask * dissolveMask;
        float halo = exp(-absDist / (w * 11.0 + 0.0085)) * spanMask * (0.38 + 0.62 * dissolveMask);

        float branchVis = smoothstep(0.36, 0.95, SlashProgress) * (1.0 - dissolve * 0.9) * clamp(SlashGlow, 0.0, 1.5);
        float branches = 0.0;
        if (branchVis > 0.01) {
            branches += branchIntensity(p, dir, normal, -0.24 * edgeDist,  1.0, 0.11, 0.42, branchVis);
            branches += branchIntensity(p, dir, normal,  0.14 * edgeDist, -1.0, 0.13, 0.36, branchVis);
            branches += branchIntensity(p, dir, normal,  0.41 * edgeDist,  1.0, 0.09, 0.48, branchVis);
            branches += branchIntensity(p, dir, normal, -0.47 * edgeDist, -1.0, 0.08, 0.51, branchVis);
            branches += branchIntensity(p, dir, normal, -0.04 * edgeDist,  1.0, 0.06, 0.62, branchVis * 0.7);
        }

        float shimmer = 0.94 + 0.06 * sin(along * 28.0 - Time * 14.0);
        vec3 haloCol = vec3(0.60, 0.79, 1.00) * halo * SlashGlow * 0.60;
        vec3 silverCol = vec3(0.86, 0.94, 1.00) * (silverEdge * 0.80 + branches * 0.88) * clamp(SlashGlow + 0.35, 0.0, 1.8) * shimmer;
        vec3 coreCol = vec3(1.0, 1.0, 1.0) * (core * 1.48 + branches * 0.58);

        color += haloCol + silverCol + coreCol;
    }

    // Brief deep-void dimensional seam right inside the torn rift at peak displacement
    if (faultActive > 0.0001) {
        float slit = 1.0 - smoothstep(0.16, 0.48, absDist / max(0.0004, SlashWidth));
        float openMask = smoothstep(0.002, 0.018, faultActive) * spanMask;
        color = mix(color, vec3(0.022, 0.032, 0.065), openMask * slit * 0.92);
        color += vec3(0.64, 0.86, 1.0) * exp(-abs(absDist - SlashWidth * 0.52) * shortSide) * openMask;
    }

    color = clamp(color, 0.0, 1.0);
    fragColor = vec4(color, 1.0);
}
