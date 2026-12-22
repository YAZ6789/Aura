package com.aura.foldmusic.rendering

/**
 * Hardware-accelerated Android Graphics Shading Language (AGSL / RuntimeShader) port of Aura's Metal shaders.
 * 1) All 10 tempo & beat-reactive screen-edge lighting designs (driven by 24 live FFT bands, kick beatPulse, beatPhase).
 * 2) All 8 full-screen GPU motion wallpaper & album mesh backdrop presets.
 */
object AuraAgslShaders {

    val EDGE_LIGHTS_AGSL: String = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uIntensity;
        uniform float uThickness;
        uniform float uSpeed;
        uniform float uAudioEnergy;
        uniform float uBassEnergy;
        uniform float uMidEnergy;
        uniform float uTrebleEnergy;
        uniform float uBeatPulse;
        uniform float uBeatPhase;
        uniform float uCornerRadius;
        uniform float uSoftness;
        uniform float uDirection;
        uniform float uStyle;
        uniform float uEdgeMask;
        uniform float4 uColor0;
        uniform float4 uColor1;
        uniform float4 uColor2;
        uniform float4 uColor3;
        uniform float4 uSpec0;
        uniform float4 uSpec1;
        uniform float4 uSpec2;
        uniform float4 uSpec3;
        uniform float4 uSpec4;
        uniform float4 uSpec5;

        const float PI = 3.14159265;

        float sampleSpectrum(float normIdx) {
            float f = clamp(normIdx, 0.0, 1.0) * 23.0;
            int i = int(clamp(floor(f), 0.0, 23.0));
            int group = i / 4;
            int lane = i - group * 4;
            float4 v = uSpec0;
            if (group == 1) v = uSpec1;
            else if (group == 2) v = uSpec2;
            else if (group == 3) v = uSpec3;
            else if (group == 4) v = uSpec4;
            else if (group == 5) v = uSpec5;
            if (lane == 0) return v.x;
            if (lane == 1) return v.y;
            if (lane == 2) return v.z;
            return v.w;
        }

        float sdRoundedBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + r;
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }

        float3 samplePalette4(float t, float3 c0, float3 c1, float3 c2, float3 c3) {
            float x = fract(t) * 4.0;
            float idx = floor(x);
            float f = smoothstep(0.0, 1.0, fract(x));
            if (idx < 0.5) return mix(c0, c1, f);
            if (idx < 1.5) return mix(c1, c2, f);
            if (idx < 2.5) return mix(c2, c3, f);
            return mix(c3, c0, f);
        }

        float hash21(float2 p) {
            p = fract(p * float2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float valueNoise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        float fbm(float2 p) {
            float v = 0.0;
            float a = 0.5;
            float2x2 rot = float2x2(0.8, 0.6, -0.6, 0.8);
            for (int i = 0; i < 4; i++) {
                v += a * valueNoise(p);
                p = rot * p * 2.02 + float2(13.7, 9.2);
                a *= 0.5;
            }
            return v;
        }

        half4 main(float2 fragCoord) {
            float2 res = max(uResolution, float2(1.0));
            float2 px = fragCoord;
            float2 uv = px / res;
            float2 halfRes = res * 0.5;
            float2 p = px - halfRes;

            float radius = clamp(uCornerRadius, 0.0, min(halfRes.x, halfRes.y) * 0.25);
            float sdf = sdRoundedBox(p, halfRes, radius);

            // True full-corner distance: when radius is 0 (flush Z Fold inner bezel), distance wraps
            // tightly into all 4 physical corners with ZERO dark corner cutoff!
            float distRect = min(min(px.x, res.x - px.x), min(px.y, res.y - px.y));
            float distAll = (radius < 1.0) ? distRect : max(0.0, -sdf);
            float distTopBottom = min(px.y, res.y - px.y);
            float distLeftRight = min(px.x, res.x - px.x);
            float distBottom = res.y - px.y;

            int style = int(uStyle + 0.5);
            int edgeMask = int(uEdgeMask + 0.5);

            float edgeDist = distAll;
            if (edgeMask == 1 || style == 8) {
                edgeDist = distTopBottom;
            } else if (edgeMask == 2) {
                edgeDist = distLeftRight;
            } else if (edgeMask == 3) {
                edgeDist = distBottom;
            }

            float2 normP = p / halfRes;
            float angle = atan(normP.y, normP.x);
            float phase = (angle + PI) / (2.0 * PI);

            float dir = (uDirection < 0.0) ? -1.0 : 1.0;
            float tempoClock = (uBeatPhase * (0.45 + uSpeed * 0.65) + uTime * 0.12 * uSpeed) * dir;
            float kick = clamp(uBeatPulse, 0.0, 1.0);
            float bass = clamp(uBassEnergy, 0.0, 1.0);
            float mid = clamp(uMidEnergy, 0.0, 1.0);
            float treble = clamp(uTrebleEnergy, 0.0, 1.0);
            float beatSine = sin(uBeatPhase * 6.2831853) * 0.5 + 0.5;

            float beatBoost = 0.72 + bass * 0.68 + kick * 0.82 + mid * 0.24;
            float minDim = min(res.x, res.y);
            float baseSpread = minDim * (0.012 + uThickness * 0.062) * (0.72 + bass * 0.55 + kick * 0.62);

            float3 c0 = uColor0.rgb;
            float3 c1 = uColor1.rgb;
            float3 c2 = uColor2.rgb;
            float3 c3 = uColor3.rgb;

            float3 color = float3(0.0);
            float energyEnvelope = 1.0;

            float symPhase = abs(fract(phase * 2.0) * 2.0 - 1.0);
            float liveBand = sampleSpectrum(symPhase);

            if (style == 0) {
                // 0. ORBITING AURORA
                float w1 = sin(phase * 12.56637 - tempoClock * 2.1) * 0.5 + 0.5;
                float w2 = sin(phase * 18.84955 + tempoClock * 1.4 + 1.4) * 0.5 + 0.5;
                float shimmer = fbm(float2(phase * 8.0 + tempoClock * 0.45, edgeDist * 0.02 - abs(tempoClock) * 0.6));
                float paletteT = phase + tempoClock * 0.16 + kick * 0.08 + shimmer * 0.14;
                color = samplePalette4(paletteT, c0, c1, c2, c3);
                color = mix(color, samplePalette4(paletteT + 0.35, c0, c1, c2, c3), w2 * 0.26);
                energyEnvelope = (0.48 + 0.38 * w1 + 0.32 * liveBand + 0.45 * kick) * beatBoost;
                baseSpread *= (0.76 + 0.48 * w1 + 0.45 * liveBand + 0.35 * kick);
            } else if (style == 1) {
                // 1. CHASING COMETS
                float head1 = fract(tempoClock * 0.25);
                float head2 = fract(tempoClock * 0.25 + 0.5);
                float head3 = fract(-tempoClock * 0.16 + 0.25);

                float d1 = fract(head1 - phase);
                float d2 = fract(head2 - phase);
                float d3 = fract(phase - head3);

                float flare = 1.0 + kick * 1.25 + bass * 0.55;
                float trail1 = pow(clamp(1.0 - d1 * 2.2, 0.0, 1.0), 2.2) + exp(-min(d1, 1.0 - d1) * 38.0) * 1.4 * flare;
                float trail2 = pow(clamp(1.0 - d2 * 2.2, 0.0, 1.0), 2.2) + exp(-min(d2, 1.0 - d2) * 38.0) * 1.4 * flare;
                float trail3 = pow(clamp(1.0 - d3 * 3.0, 0.0, 1.0), 2.5) * (0.55 + treble * 0.85);

                float3 col1 = samplePalette4(abs(tempoClock) * 0.08, c0, c1, c2, c3);
                float3 col2 = samplePalette4(abs(tempoClock) * 0.08 + 0.5, c0, c1, c2, c3);
                float3 col3 = samplePalette4(abs(tempoClock) * 0.08 + 0.25, c0, c1, c2, c3);

                color = samplePalette4(phase + tempoClock * 0.07, c0, c1, c2, c3) * (0.14 + bass * 0.25)
                      + col1 * trail1 + col2 * trail2 + col3 * trail3;
                energyEnvelope = (0.32 + (trail1 + trail2 + trail3 * 0.6) * 0.65) * beatBoost;
                baseSpread *= (0.64 + 0.55 * clamp(trail1 + trail2, 0.0, 1.35) + kick * 0.45);
            } else if (style == 2) {
                // 2. BEAT PULSE
                float wave = sin(phase * 25.13274 + tempoClock * 2.8) * 0.5 + 0.5;
                float shock = exp(-abs(edgeDist - (1.0 - kick) * baseSpread * 1.8) / max(baseSpread * 0.42, 4.0)) * kick;
                color = samplePalette4(phase * 2.0 - tempoClock * 0.20 + kick * 0.12, c0, c1, c2, c3);
                energyEnvelope = (0.36 + 0.55 * bass + 1.15 * kick + 0.65 * shock + 0.35 * liveBand * wave);
                baseSpread *= (0.65 + 0.85 * bass + 0.95 * kick);
            } else if (style == 3) {
                // 3. VELVET HALO
                float breathe = 0.66 + 0.34 * beatSine + kick * 0.45 + bass * 0.30;
                float drift = sin(phase * 6.28318 + tempoClock * 0.5) * 0.12;
                color = samplePalette4(phase + tempoClock * 0.07 + drift, c0, c1, c2, c3);
                energyEnvelope = breathe * (0.78 + bass * 0.45 + kick * 0.40);
                baseSpread *= (0.85 + 0.55 * breathe);
            } else if (style == 4) {
                // 4. EDGE SPECTRUM: Pixel-uniform rounded equalizer bars hugging all 4 edges
                float W = res.x;
                float H = res.y;
                float perim = 2.0 * (W + H);

                float dTop = px.y;
                float dBot = H - px.y;
                float dLeft = px.x;
                float dRight = W - px.x;
                float minSide = min(min(dTop, dBot), min(dLeft, dRight));

                float arcPos = 0.0;
                float edgeNorm = 0.5;
                if (minSide == dTop) {
                    arcPos = px.x;
                    edgeNorm = abs(px.x / W * 2.0 - 1.0);
                } else if (minSide == dRight) {
                    arcPos = W + px.y;
                    edgeNorm = abs(px.y / H * 2.0 - 1.0);
                } else if (minSide == dBot) {
                    arcPos = W + H + (W - px.x);
                    edgeNorm = abs(px.x / W * 2.0 - 1.0);
                } else {
                    arcPos = 2.0 * W + H + (H - px.y);
                    edgeNorm = abs(px.y / H * 2.0 - 1.0);
                }

                float barPitch = max(16.0, minDim * 0.016);
                float barIndex = floor(arcPos / barPitch);
                float cell = fract(arcPos / barPitch);
                float barWidthMask = smoothstep(0.16, 0.28, cell) * (1.0 - smoothstep(0.72, 0.84, cell));

                float bandPos = clamp(edgeNorm * 0.88 + fract(barIndex * 0.037) * 0.12, 0.0, 1.0);
                float specVal = sampleSpectrum(bandPos);
                float barLevel = clamp(specVal * 1.15 + kick * (1.0 - edgeNorm * 0.55) * 0.55 + treble * edgeNorm * 0.35, 0.08, 1.35);

                float maxBarPx = minDim * (0.020 + uThickness * 0.095);
                float barHeightPx = max(6.0, maxBarPx * barLevel);

                float barBody = (1.0 - smoothstep(barHeightPx - 5.0, barHeightPx + 1.0, edgeDist)) * barWidthMask;
                float tipGlow = exp(-abs(edgeDist - barHeightPx) / 6.0) * barWidthMask * 0.65;
                float baseRibbon = exp(-edgeDist / 5.0) * 0.45;

                float normArc = arcPos / max(perim, 1.0);
                color = samplePalette4(normArc * 2.0 + tempoClock * 0.08, c0, c1, c2, c3);
                float barIntensity = (barBody * 1.15 + tipGlow + baseRibbon) * (0.78 + kick * 0.55) * uIntensity;

                float insideMask = (radius < 1.0) ? 1.0 : smoothstep(1.0, -1.0, sdf);
                float3 finalRGB = color * barIntensity + float3(1.0) * (tipGlow * 0.25 * uIntensity);
                float alpha = clamp(barIntensity * 0.92, 0.0, 0.95) * insideMask;
                float dither = (hash21(px + fract(uTime)) - 0.5) * (1.0 / 255.0);
                finalRGB = max(finalRGB + dither, 0.0) * insideMask;
                return half4(half3(finalRGB * alpha), half(alpha));
            } else if (style == 5) {
                // 5. NEON DASHES
                float dashCount = 48.0;
                float travel = fract(phase * dashCount - tempoClock * 1.5);
                float dash = smoothstep(0.10, 0.22, travel) * (1.0 - smoothstep(0.58, 0.72, travel));
                float dotSpark = smoothstep(0.78, 0.86, travel) * (1.0 - smoothstep(0.88, 0.96, travel));
                color = samplePalette4(phase + tempoClock * 0.16, c0, c1, c2, c3);
                color = mix(color, samplePalette4(phase + 0.5 - tempoClock * 0.12, c0, c1, c2, c3), dotSpark * 0.65);
                energyEnvelope = (0.20 + dash * (0.78 + kick * 0.85) + dotSpark * (0.85 + treble * 1.1)) * beatBoost;
                baseSpread *= (0.58 + dash * (0.45 + bass * 0.5) + dotSpark * (0.45 + kick * 0.6));
            } else if (style == 6) {
                // 6. CORNER SPOTLIGHTS
                float2 cornerTL = float2(-halfRes.x, -halfRes.y);
                float2 cornerTR = float2( halfRes.x, -halfRes.y);
                float2 cornerBR = float2( halfRes.x,  halfRes.y);
                float2 cornerBL = float2(-halfRes.x,  halfRes.y);
                float beatSlotF = mod(floor(uBeatPhase), 4.0);
                int beatSlot = int(beatSlotF + 0.5);
                float diag = length(halfRes) * (0.36 + uThickness * 0.34 + kick * 0.16);
                float s0 = exp(-length(p - cornerTL) / diag) * (0.45 + (beatSlot == 0 ? (0.85 + kick * 0.85) : bass * 0.35));
                float s1 = exp(-length(p - cornerTR) / diag) * (0.45 + (beatSlot == 1 ? (0.85 + kick * 0.85) : bass * 0.35));
                float s2 = exp(-length(p - cornerBR) / diag) * (0.45 + (beatSlot == 2 ? (0.85 + kick * 0.85) : bass * 0.35));
                float s3 = exp(-length(p - cornerBL) / diag) * (0.45 + (beatSlot == 3 ? (0.85 + kick * 0.85) : bass * 0.35));
                float sumS = max(s0 + s1 + s2 + s3, 0.001);
                color = (c0 * s0 + c1 * s1 + c2 * s2 + c3 * s3) / sumS;
                energyEnvelope = (0.24 + sumS * 1.05) * beatBoost;
                baseSpread *= (1.05 + sumS * 0.90);
            } else if (style == 7) {
                // 7. LIQUID PLASMA
                float2 nCoord = float2(phase * 14.0 + tempoClock * 0.55, edgeDist * 0.018 - abs(tempoClock) * 1.1);
                float n1 = fbm(nCoord);
                float n2 = fbm(nCoord * 1.9 + float2(n1 * (2.2 + bass * 1.2), -n1 * 1.8));
                color = samplePalette4(phase + n2 * 0.38 + tempoClock * 0.09, c0, c1, c2, c3);
                energyEnvelope = (0.35 + n2 * (0.85 + kick * 0.95 + bass * 0.55)) * beatBoost;
                baseSpread *= (0.58 + n2 * (0.75 + bass * 0.65 + kick * 0.65));
            } else if (style == 8) {
                // 8. DUAL HORIZON
                float xNorm = uv.x;
                float xBand = sampleSpectrum(abs(xNorm * 2.0 - 1.0));
                float centerFocus = exp(-pow((xNorm - 0.5) * 1.55, 2.0));
                color = samplePalette4(xNorm + tempoClock * 0.16, c0, c1, c2, c3);
                energyEnvelope = (0.36 + 0.50 * centerFocus + 0.65 * xBand + 0.65 * kick) * beatBoost;
                baseSpread *= (0.62 + 0.55 * centerFocus + 0.72 * xBand + 0.52 * kick);
            } else {
                // 9. STARLIGHT MIST
                float cellPhase = floor(phase * 110.0);
                float cellEdge = floor(edgeDist / 10.0);
                float rnd = hash21(float2(cellPhase, cellEdge));
                float twinkle = pow(sin(abs(tempoClock) * (2.8 + rnd * 4.5) + rnd * 18.0) * 0.5 + 0.5, 4.0);
                float star = step(0.82, rnd) * twinkle * (1.2 + kick * 1.8 + treble * 1.5);
                color = samplePalette4(phase + tempoClock * 0.06, c0, c1, c2, c3);
                energyEnvelope = (0.38 + bass * 0.42 + star) * beatBoost;
                baseSpread *= (0.82 + 0.35 * liveBand + 0.48 * kick);
            }

            float soft = clamp(uSoftness, 0.0, 1.0);
            float coreWidth = max(1.8, baseSpread * (0.08 + soft * 0.12));
            float coreGlow = exp(-edgeDist / coreWidth) * (1.05 - soft * 0.45);
            float outerPow = mix(1.9, 1.05, soft);
            float outerGlow = exp(-pow(edgeDist / max(baseSpread, 1.0), outerPow));
            float ultraSoft = exp(-edgeDist / max(baseSpread * (1.5 + soft * 1.1), 1.0)) * (0.12 + soft * 0.24);

            float combined = (coreGlow * 0.72 + outerGlow * 0.66 + ultraSoft) * energyEnvelope * uIntensity;
            float3 finalRGB = color * combined + float3(1.0) * (coreGlow * coreGlow * (0.22 - soft * 0.10) * uIntensity * min(energyEnvelope, 1.35));

            float insideMask = (radius < 1.0) ? 1.0 : smoothstep(1.0, -1.0, sdf);
            float alpha = clamp(combined * 0.88, 0.0, 0.94) * insideMask;

            float dither = (hash21(px + fract(uTime)) - 0.5) * (1.0 / 255.0);
            finalRGB = max(finalRGB + dither, 0.0) * insideMask;

            return half4(half3(finalRGB * alpha), half(alpha));
        }
    """.trimIndent()

    val MOTION_BACKDROP_AGSL: String = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uAudioEnergy;
        uniform float uBassEnergy;
        uniform float uPreset;
        uniform float4 uColor0;
        uniform float4 uColor1;
        uniform float4 uColor2;
        uniform float4 uColor3;

        float hash21(float2 p) {
            p = fract(p * float2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float valueNoise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        float fbm(float2 p) {
            float v = 0.0;
            float a = 0.5;
            float2x2 rot = float2x2(0.8, 0.6, -0.6, 0.8);
            for (int i = 0; i < 4; i++) {
                v += a * valueNoise(p);
                p = rot * p * 2.02 + float2(13.7, 9.2);
                a *= 0.5;
            }
            return v;
        }

        half4 main(float2 fragCoord) {
            float2 res = max(uResolution, float2(1.0));
            float2 uv = fragCoord / res;
            float2 aspect = float2(res.x / res.y, 1.0);
            float2 p = (uv - 0.5) * aspect;

            float t = uTime * 0.22;
            float beat = uBassEnergy * 0.18 + uAudioEnergy * 0.12;

            float3 c0 = uColor0.rgb;
            float3 c1 = uColor1.rgb;
            float3 c2 = uColor2.rgb;
            float3 c3 = uColor3.rgb;

            float2 q = float2(
                fbm(p * 1.4 + float2(t * 0.45, -t * 0.30)),
                fbm(p * 1.4 + float2(-t * 0.35 + 4.2, t * 0.40 + 1.8))
            );
            float2 r = float2(
                fbm(p * 1.8 + 2.2 * q + float2(1.7, 9.2) + t * 0.25),
                fbm(p * 1.8 + 2.2 * q + float2(8.3, 2.8) - t * 0.20)
            );
            float f = fbm(p * 1.6 + 1.9 * r);

            float2 orb1 = float2(sin(t * 0.9) * 0.55, cos(t * 0.7) * 0.38);
            float2 orb2 = float2(cos(t * 0.65 + 2.1) * 0.62, sin(t * 0.85 + 1.3) * 0.42);
            float2 orb3 = float2(sin(t * 0.55 + 4.0) * 0.48, cos(t * 0.95 + 3.2) * 0.35);

            float g1 = exp(-length(p - orb1) * (1.55 - beat * 0.4));
            float g2 = exp(-length(p - orb2) * (1.70 - beat * 0.3));
            float g3 = exp(-length(p - orb3) * (1.85 - beat * 0.3));

            float3 baseDark = mix(c3 * 0.18, float3(0.03, 0.04, 0.06), 0.68);
            float3 col = baseDark;

            int mode = int(mod(floor(uPreset + 0.5), 5.0));
            if (mode == 0) {
                float ribbon = smoothstep(0.18, 0.88, sin(p.x * 2.6 + q.x * 4.2 + t * 1.1) * 0.5 + 0.5);
                float verticalFade = smoothstep(-0.55, 0.55, -p.y + q.y * 0.45);
                col += c0 * (g1 * 0.58 + ribbon * verticalFade * 0.42);
                col += c1 * (g2 * 0.52 + f * 0.36);
                col += c2 * (g3 * 0.48 + (1.0 - ribbon) * f * 0.26);
            } else if (mode == 1) {
                float caustic = pow(clamp(1.0 - abs(sin((p.x + r.x) * 4.0 + t) * cos((p.y + r.y) * 4.0 - t)), 0.0, 1.0), 3.0);
                col += c0 * (g1 * 0.62 + caustic * 0.32);
                col += c1 * (g2 * 0.55 + f * 0.30);
                col += c2 * (g3 * 0.45);
            } else if (mode == 2) {
                float silk = sin(p.x * 3.5 + r.x * 5.0 - t * 1.4) * 0.5 + 0.5;
                col = mix(c3 * 0.25, c0 * 0.72, smoothstep(0.15, 0.85, silk));
                col = mix(col, c1 * 0.78, g2 * 0.65);
                col += c2 * (g3 * 0.55 + pow(f, 2.0) * 0.35);
            } else if (mode == 3) {
                float horizon = exp(-abs(p.y + 0.12 + q.x * 0.22) * 3.2);
                col += c0 * (horizon * 0.75 + g1 * 0.45);
                col += c1 * (g2 * 0.55 + f * 0.28);
                col += c2 * (g3 * 0.42 * horizon);
            } else {
                col += c0 * (g1 * 0.65 + f * 0.25);
                col += c1 * (g2 * 0.62 + q.x * 0.22);
                col += c2 * (g3 * 0.58 + r.y * 0.24);
            }

            float vig = 1.0 - dot(uv - 0.5, uv - 0.5) * 0.65;
            col *= clamp(vig, 0.42, 1.05);
            col *= (0.86 + beat * 0.45);

            col = col / (col + float3(0.72));
            col = pow(max(col, 0.0), float3(0.95));
            float grain = (hash21(uv * res + fract(uTime * 17.3)) - 0.5) * 0.018;
            col = clamp(col + grain, 0.0, 1.0);

            return half4(half3(col), 1.0);
        }
    """.trimIndent()
}
