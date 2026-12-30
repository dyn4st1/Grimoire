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
uniform vec2 ScreenResolution;
uniform float Time;

in vec2 texCoord;
out vec4 fragColor;

// Fast deterministic 1D/2D value noise for organic fracture geometry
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

// Compute distance to an irregular branching crack sprouting off the main fissure
float branchIntensity(vec2 p, vec2 dir, vec2 normal, float branchOriginAlong, float sideSign, float branchLen, float branchAngleOffset, float visibility) {
    if (visibility <= 0.001 || branchLen <= 0.001) return 0.0;
    float c = cos(branchAngleOffset * sideSign);
    float s = sin(branchAngleOffset * sideSign);
    vec2 bDir = dir * c + normal * s;
    vec2 bNorm = vec2(-bDir.y, bDir.x);

    vec2 rel = p - dir * branchOriginAlong;
    float bAlong = dot(rel, bDir);
    if (bAlong < 0.0 || bAlong > branchLen) return 0.0;

    float bJitter = fbm1D(bAlong * 48.0 + branchOriginAlong * 19.0) * 0.0032 * (bAlong / branchLen);
    float bDist = abs(dot(rel, bNorm) - bJitter);
    float taper = (1.0 - bAlong / branchLen) * smoothstep(0.0, 0.015, bAlong);
    float core = exp(-bDist / max(0.00055, SlashWidth * 0.42 * taper + 0.00035));
    return core * taper * visibility;
}

void main() {
    vec2 res = max(ScreenResolution, vec2(1.0));
    float shortSide = min(res.x, res.y);
    vec2 minUV = vec2(0.5) / res;
    vec2 maxUV = vec2(1.0) - minUV;

    // Aspect-ratio-invariant isotropic coordinates centered at screen middle
    // +x = right, +y = up, 1.0 unit = screen short side
    vec2 p = ((texCoord - 0.5) * res) / shortSide;
    vec2 halfExt = (0.5 * res) / shortSide;

    vec2 dir = vec2(cos(SlashAngle), sin(SlashAngle));
    vec2 normal = vec2(-dir.y, dir.x);

    // Exact distance from screen center to viewport border along slash direction
    float edgeX = abs(dir.x) > 1e-4 ? (halfExt.x / abs(dir.x)) : 1e6;
    float edgeY = abs(dir.y) > 1e-4 ? (halfExt.y / abs(dir.y)) : 1e6;
    float edgeDist = min(edgeX, edgeY);
    float halfSlashLen = edgeDist * max(SlashProgress, 0.0);

    // Subtle crystalline micro-fracture displacement along the fissure line
    float along = dot(p, dir);
    float jitterAmp = mix(0.0012, 0.0038, clamp(DisplacementStrength * 35.0 + SlashProgress * 0.35, 0.0, 1.0));
    float crackJitter = fbm1D(along * 22.0 + 3.7) * jitterAmp;
    float signedDist = dot(p, normal) - crackJitter;
    float absDist = abs(signedDist);

    // End tapering so precursor fissure tapers to razor points, and full slash spans edge-to-edge
    float spanMask = 0.0;
    if (SlashProgress > 0.001) {
        float tipStart = halfSlashLen * (SlashProgress >= 0.98 ? 0.98 : 0.72);
        spanMask = 1.0 - smoothstep(tipStart, halfSlashLen + 0.003, abs(along));
    }

    // ------------------------------------------------------------------
    // 1. Spatial Fault Displacement (Phase F & G)
    // ------------------------------------------------------------------
    vec2 sampleUV = texCoord;
    float faultActive = clamp(DisplacementStrength, 0.0, 0.06);
    if (faultActive > 0.0001 && SlashProgress > 0.01) {
        // Smooth anti-aliased side sign right across the seam
        float side = smoothstep(-0.0012, 0.0012, signedDist) * 2.0 - 1.0;
        // Primary displacement along crack normal, plus subtle 16% shear for spatial fault feel
        vec2 faultDirIso = normalize(normal + dir * 0.16);
        float faultEnvelope = (SlashProgress >= 0.95)
            ? 1.0
            : (1.0 - smoothstep(halfSlashLen * 0.85, halfSlashLen + 0.18, abs(along)));
        vec2 dispIso = faultDirIso * side * faultActive * faultEnvelope;
        sampleUV += (dispIso * shortSide) / res;
    }

    // ------------------------------------------------------------------
    // 2. Spatial Refraction (Phase C/D distant shimmer + fissure lensing)
    // ------------------------------------------------------------------
    float distStrength = clamp(DistortionStrength, 0.0, 1.0);
    if (distStrength > 0.0005) {
        // Subtle atmospheric periphery refraction (preserves center aiming clarity)
        float radial = length(p);
        float edgeFactor = smoothstep(0.22, 0.75, radial);
        float wave1 = sin(p.x * 18.0 + Time * 1.9 + p.y * 9.0);
        float wave2 = cos(p.y * 16.0 - Time * 1.5 + p.x * 7.0);
        vec2 ambientRefractIso = vec2(wave1, wave2) * 0.0022 * distStrength * edgeFactor;

        // Focused dimensional lens bend immediately adjacent to the crack
        float crackLens = exp(-absDist * 38.0) * spanMask;
        float lensSign = signedDist >= 0.0 ? 1.0 : -1.0;
        vec2 fissureRefractIso = normal * lensSign * 0.0085 * crackLens * distStrength;

        sampleUV += ((ambientRefractIso + fissureRefractIso) * shortSide) / res;
    }

    // Clamp UVs strictly inside texel centers to eliminate black border artifacts
    vec2 clampedUV = clamp(sampleUV, minUV, maxUV);

    // Subtle chromatic split right near the dimensional tear during active displacement
    vec3 color;
    float chromaAmt = faultActive * 0.14 * exp(-absDist * 14.0) * spanMask;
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
    // 3. Color Grading: Desaturation, Dimming, Vignette
    // ------------------------------------------------------------------
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    float sat = clamp(Saturation, 0.0, 1.5);
    // Faint silver-slate cool cast when heavily desaturated
    vec3 coolMono = vec3(luma * 0.96, luma * 0.985, luma * 1.04);
    color = mix(coolMono, color, sat);

    // Brightness / strictly bounded release exposure pulse
    color *= clamp(Brightness, 0.15, 1.35);

    // Soft cinematic edge vignette
    float vig = clamp(VignetteStrength, 0.0, 0.95);
    if (vig > 0.001) {
        vec2 normPos = (texCoord - 0.5) * 2.0;
        float radSq = dot(normPos, normPos);
        float vigFactor = 1.0 - smoothstep(0.35, 1.65, radSq) * vig;
        color *= vigFactor;
    }

    // ------------------------------------------------------------------
    // 4. Silver-White Dimensional Fissure, Halo, Micro-Branches & Dissolution
    // ------------------------------------------------------------------
    if (SlashProgress > 0.001 && (SlashWidth > 0.00005 || SlashGlow > 0.001)) {
        float dissolve = clamp(ImpactProgress, 0.0, 1.0);

        // During Phase G aftermath, break fissure into fine shimmering silver light slivers
        float dissolveMask = 1.0;
        if (dissolve > 0.01) {
            float rayNoise = noise1D(along * 42.0 + Time * 5.5) * 0.55 + noise1D(along * 115.0 - Time * 9.0) * 0.45;
            float threshold = dissolve * 0.92;
            dissolveMask = smoothstep(threshold - 0.12, threshold + 0.18, rayNoise) * (1.0 - dissolve * 0.85);
            // Scatter fine silver slivers slightly outward along normal as crack dissolves
            float sliverBand = abs(absDist - dissolve * 0.028 * (0.4 + rayNoise));
            float slivers = exp(-sliverBand / max(0.0007, SlashWidth * 0.6)) * smoothstep(0.35, 0.85, rayNoise) * (1.0 - dissolve) * spanMask;
            color += vec3(0.84, 0.92, 1.0) * slivers * SlashGlow * 0.85;
        }

        float w = max(SlashWidth, 0.00035);
        // Ultra-bright pure white razor core
        float core = exp(-pow(absDist / (w * 0.72), 1.85)) * spanMask * dissolveMask;
        // Crisp thin silver metallic edge
        float silverEdge = exp(-absDist / (w * 2.4)) * spanMask * dissolveMask;
        // Soft luminous outer halo
        float halo = exp(-absDist / (w * 11.5 + 0.009)) * spanMask * (0.4 + 0.6 * dissolveMask);

        // Irregular crystalline micro-branches during full severance & peak tension
        float branchVis = smoothstep(0.35, 0.95, SlashProgress) * (1.0 - dissolve * 0.9) * clamp(SlashGlow, 0.0, 1.5);
        float branches = 0.0;
        if (branchVis > 0.01) {
            branches += branchIntensity(p, dir, normal, -0.24 * edgeDist,  1.0, 0.11, 0.42, branchVis);
            branches += branchIntensity(p, dir, normal,  0.14 * edgeDist, -1.0, 0.13, 0.36, branchVis);
            branches += branchIntensity(p, dir, normal,  0.41 * edgeDist,  1.0, 0.09, 0.48, branchVis);
            branches += branchIntensity(p, dir, normal, -0.47 * edgeDist, -1.0, 0.08, 0.51, branchVis);
            branches += branchIntensity(p, dir, normal, -0.04 * edgeDist,  1.0, 0.06, 0.62, branchVis * 0.7);
        }

        // Subtle shimmer modulation
        float shimmer = 0.93 + 0.07 * sin(along * 28.0 - Time * 14.0);

        vec3 haloCol = vec3(0.62, 0.78, 0.99) * halo * SlashGlow * 0.62;
        vec3 silverCol = vec3(0.86, 0.93, 1.0) * (silverEdge * 0.78 + branches * 0.85) * clamp(SlashGlow + 0.35, 0.0, 1.8) * shimmer;
        vec3 coreCol = vec3(1.0, 1.0, 1.0) * (core * 1.45 + branches * 0.55);

        // Additive luminous fissure on top of world
        color += haloCol + silverCol + coreCol;
    }

    // Subtle soft highlight roll-off to keep exposure cinematic rather than harshly clipped
    color = clamp(color, 0.0, 1.0);
    fragColor = vec4(color, 1.0);
}
