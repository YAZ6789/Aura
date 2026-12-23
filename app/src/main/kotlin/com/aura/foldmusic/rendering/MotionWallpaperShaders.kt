package com.aura.foldmusic.rendering

/**
 * The moving wallpapers, drawn on the graphics chip. Each one is its own small program made of the shared
 * start and end plus one picture, so only the chosen wallpaper is ever compiled.
 * They all take their four colours from the album and swell a little with the music.
 */
object MotionWallpaperShaders {
    /** Drifting colour; also sits behind album art. */
    const val SOFT_COLOR = 4

    val count: Int get() = pictures.size

    /** How many times smaller a picture may be drawn. The soft ones lose nothing; those with lines and small lights need more. */
    fun shrink(preset: Int): Float = when (preset) {
        2, 4, 5 -> 4f
        3, 8, 14, 16 -> 3f
        0, 1, 6, 7, 9, 10, 11, 12, 15, 18, 21 -> 2f
        else -> 1.5f
    }

    fun source(preset: Int): String = START + (pictures.getOrNull(preset) ?: pictures[SOFT_COLOR]) + END

    private const val START = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uAudioEnergy;
        uniform float uBassEnergy;
        uniform float uPieces;   // how much floats around: 0 none, 1 a lot
        uniform float uStrength; // how far the picture stands out from its own quiet background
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
            float beat = clamp(uBassEnergy * 0.6 + uAudioEnergy * 0.4, 0.0, 1.0) * 0.8;
            float3 c0 = uColor0.rgb;
            float3 c1 = uColor1.rgb;
            float3 c2 = uColor2.rgb;
            float3 c3 = uColor3.rgb;
            float3 dark = mix(c3 * 0.30, float3(0.012, 0.014, 0.020), 0.45);
            float3 col = dark;
            float up = 0.5 - uv.y; // 0.5 at the top edge
"""

    private const val END = """
            float3 quiet = mix(dark, mix(c0, c2, uv.x * 0.6 + uv.y * 0.4) * 0.26, 0.55 + 0.35 * up);
            col = mix(quiet, col, uStrength);
            float vig = 1.0 - dot(uv - 0.5, uv - 0.5) * 0.65;
            col *= clamp(vig, 0.42, 1.05);
            col *= 0.96 + beat * 0.12;
            // Roll off only the brightest parts, so colours stay as chosen
            float peak = max(col.r, max(col.g, col.b));
            if (peak > 0.8) col *= (0.8 + (1.0 - exp(-(peak - 0.8) * 1.6)) * 0.2) / peak;
            float grain = (hash21(uv * res + fract(uTime * 17.3)) - 0.5) * 0.018;
            col = clamp(col + grain, 0.0, 1.0);

            return half4(half3(col), 1.0);
        }
"""

    private val pictures: List<String> = listOf(
        // 0
        """
            // Aurora: curtains hanging over a dark sky with stars
            float star = pow(hash21(floor(fragCoord / 5.0)), 90.0);
            col += star * (0.16 + 0.40 * uPieces) * (0.7 + 0.3 * sin(uTime * 0.7 + hash21(floor(fragCoord / 5.0)) * 40.0)) * smoothstep(-0.2, 0.4, up);
            for (int i = 0; i < 3; i++) {
                float k = float(i);
                float x = p.x * (1.5 + k * 0.45) + k * 3.7 + t * (0.32 + k * 0.10);
                float base = -0.16 + k * 0.11 + 0.17 * sin(x * 1.3 + t) + 0.12 * (valueNoise(float2(x * 1.7, t * 0.8 + k)) - 0.5);
                float h = up - base;
                float rays = 0.55 + 0.45 * valueNoise(float2(x * 15.0, t * 1.6 + k * 7.0));
                float glow = smoothstep(-0.02, 0.05, h) * exp(-max(h, 0.0) * (4.4 - beat * 1.4)) * rays;
                float3 tone = mix(i == 0 ? c1 : (i == 1 ? c0 : c2), c2, clamp(h * 2.0, 0.0, 0.75));
                col += tone * glow * (0.95 - k * 0.16);
            }
        """,
        // 1
        """
            // Under water: light from above, shifting caustics, glowing plankton
            float depth = smoothstep(-0.55, 0.55, up);
            col = mix(dark, c2 * 0.42, depth);
            float2 w = p * 5.2 + float2(fbm(p * 2.0 + t * 0.6), fbm(p * 2.0 - t * 0.5)) * 2.4;
            float net = pow(1.0 - abs(sin(w.x * 1.7 + t * 0.8) * cos(w.y * 1.9 - t * 0.6)), 5.0) * (0.35 + 0.65 * valueNoise(p * 2.4 + t * 0.7));
            col += c1 * net * depth * 0.55;
            float shaft = pow(valueNoise(float2(p.x * 3.4 + up * 1.4, t * 0.5)), 3.0);
            col += c0 * shaft * depth * 0.75;
            for (int i = 0; i < 2; i++) {
                float2 g = p * (8.0 + float(i) * 6.0) + float2(t * 0.20, t * (0.30 + float(i) * 0.18));
                float2 id = floor(g);
                float h = hash21(id + float(i) * 17.0);
                float2 o = fract(g) - 0.5 - (float2(h, fract(h * 17.0)) - 0.5) * 0.6;
                col += c1 * step(1.0 - 0.30 * uPieces, h) * exp(-dot(o, o) * 210.0) * (0.5 + 0.5 * sin(uTime * 0.6 + h * 50.0)) * (0.55 + beat * 0.4);
            }
        """,
        // 2
        """
            // Silk: soft folds with a sheen along each ridge
            float2 q = float2(fbm(p * 1.1 + t * 0.22), fbm(p * 1.1 + 5.2 - t * 0.18));
            float fold = p.x * 1.6 + p.y * 1.1 + q.x * 2.6 + q.y * 1.2;
            float a = sin(fold * 3.1 + t * 0.9);
            float slope = cos(fold * 3.1 + t * 0.9);
            col = mix(c0, c1, smoothstep(-0.8, 0.8, sin(fold * 1.1 - t * 0.4))) * (0.24 + 0.46 * (a * 0.5 + 0.5));
            col = mix(col, c2, 0.38 * smoothstep(0.35, 0.9, q.y + a * 0.15));
            col += mix(c0, float3(1.0), 0.45) * pow(max(slope, 0.0), 14.0) * 0.34;
            col *= 0.86 + 0.14 * a;
        """,
        // 3
        """
            // A low sun through haze, with embers rising
            float2 sun = p - float2(0.0, 0.20);
            float d = length(sun);
            float disc = smoothstep(0.205, 0.198, d);
            float haze = exp(-d * (2.5 - beat * 0.5));
            col = mix(dark, c1 * 0.55, exp(-abs(p.y - 0.24) * 3.6));
            col += c0 * haze * 0.95;
            float bands = smoothstep(0.42, 0.60, fract((p.y - 0.12) * 15.0 - t * 0.35));
            col = mix(col, mix(c2, c0, clamp((p.y - 0.02) * 2.8, 0.0, 1.0)) * 1.25, disc * mix(1.0, bands, smoothstep(0.16, 0.30, p.y)));
            for (int i = 0; i < 3; i++) {
                float s = 7.0 + float(i) * 5.0;
                float2 g = p * s + float2(sin(t * 1.4 + p.y * 4.0 + float(i)) * 0.5, uTime * (0.10 + float(i) * 0.05));
                float2 id = floor(g);
                float h = hash21(id + float(i) * 31.0);
                float2 o = fract(g) - 0.5 - (float2(fract(h * 7.0), fract(h * 13.0)) - 0.5) * 0.7;
                col += c2 * step(1.0 - 0.24 * uPieces, h) * exp(-dot(o, o) * 300.0) * (0.55 + 0.30 * sin(uTime * 0.9 + h * 90.0)) * (0.65 + beat * 0.4);
            }
        """,
        // 4
        """
            // Soft drifting colour; also sits behind album art
            float2 q = float2(fbm(p * 1.3 + float2(t * 0.45, -t * 0.30)), fbm(p * 1.3 + float2(4.2 - t * 0.35, t * 0.40 + 1.8)));
            float2 w = p + (q - 0.5) * 0.75;
            float g1 = exp(-length(w - float2(sin(t * 0.9) * 0.55, cos(t * 0.7) * 0.38)) * (2.1 - beat * 0.5));
            float g2 = exp(-length(w - float2(cos(t * 0.65 + 2.1) * 0.62, sin(t * 0.85 + 1.3) * 0.42)) * (2.3 - beat * 0.4));
            float g3 = exp(-length(w - float2(sin(t * 0.55 + 4.0) * 0.48, cos(t * 0.95 + 3.2) * 0.35)) * (2.4 - beat * 0.4));
            col += c0 * g1 * 1.05 + c1 * g2 * 1.0 + c2 * g3 * 0.95;
        """,
        // 5
        """
            // Poured metal: smooth, high contrast, almost no colour
            float2 q = float2(fbm(p * 0.9 + t * 0.16), fbm(p * 0.9 + 3.1 - t * 0.14));
            float h = fbm(p * 1.0 + q * 2.4);
            float h2 = fbm((p + float2(0.012, 0.018)) * 1.0 + q * 2.4);
            float light = clamp((h - h2) * 16.0 + 0.5, 0.0, 1.0);
            float sky = 0.5 + 0.5 * sin(light * 9.0 + h * 6.0);
            col = mix(c3 * 0.35, c1 * 0.62, smoothstep(0.15, 0.85, light));
            col = mix(col, c0 * 0.95, pow(sky, 5.0) * 0.62 * smoothstep(0.25, 0.75, light));
        """,
        // 6
        """
            // Blossom light: soft clouds of colour, with a few small petals far apart
            float cloud = fbm(p * 1.5 + float2(t * 0.16, -t * 0.10));
            float cloud2 = fbm(p * 2.4 + 4.0 - float2(t * 0.12, t * 0.08) + cloud);
            col = mix(c3 * 0.60, c1 * 0.46, smoothstep(0.25, 0.75, cloud + up * 0.35));
            col = mix(col, c0 * 0.58, smoothstep(0.42, 0.80, cloud2) * 0.62);
            col = mix(col, c2 * 0.55, exp(-length(p - float2(0.35, -0.32)) * 2.2) * 0.65);
            for (int i = 0; i < 3; i++) {
                float k = float(i);
                float s = 6.4 - k * 1.5;
                float2 g = p * s + float2(sin(t * 0.6 + k * 2.0 + p.y * 1.5) * 0.30 - t * 0.28, -t * (0.62 - k * 0.08)) + k * 7.3;
                float2 id = floor(g);
                float h = hash21(id + k * 13.0);
                float here = step(1.0 - 0.40 * uPieces, h);
                float2 o = fract(g) - 0.5 - (float2(fract(h * 31.0), fract(h * 11.0)) - 0.5) * 0.45;
                float a = uTime * (0.14 + fract(h * 47.0) * 0.22) + h * 30.0;
                o = float2(o.x * cos(a) - o.y * sin(a), o.x * sin(a) + o.y * cos(a));
                o.y *= 1.7 + 0.6 * sin(a * 1.3);
                o.x += o.y * o.y * 1.6;
                float soft = 0.020 + k * 0.030;
                float petal = smoothstep(0.14 + soft, 0.14 - soft, length(o)) * here;
                col = mix(col, mix(c0, c1, clamp(0.35 + o.x * 2.4, 0.0, 1.0)) * 0.92, petal * (0.62 - k * 0.14));
            }
        """,
        // 7
        """
            // Ice: facets that catch the light one after another
            float2 g = p * 4.2 + float2(t * 0.10, -t * 0.06);
            float2 id = floor(g);
            float best = 9.0; float second = 9.0; float who = 0.0; float2 away = float2(0.0);
            for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
                float2 cell = id + float2(float(x), float(y));
                float h = hash21(cell);
                float2 o = cell + 0.5 + 0.42 * float2(sin(t * 0.7 + h * 40.0), cos(t * 0.6 + h * 71.0)) - g;
                float d = dot(o, o);
                if (d < best) { second = best; best = d; who = h; away = o; } else if (d < second) { second = d; }
            }
            float edge = sqrt(second) - sqrt(best);
            float tilt = clamp(dot(away, float2(cos(who * 6.3), sin(who * 6.3))) * 0.55 + fract(who * 17.0) * 0.7 + 0.15, 0.0, 1.0);
            col = mix(c3 * 0.55, c2 * 0.42, tilt * 0.7 + up * 0.5 + 0.1);
            col += c1 * pow(tilt, 3.0) * 0.38;
            col += c0 * smoothstep(0.055, 0.0, edge) * 0.42;
            col += c0 * pow(0.5 + 0.5 * sin(t * 1.1 + who * 60.0), 14.0) * (0.24 + beat * 0.25);
        """,
        // 8
        """
            // Lava lamp: blobs rising, meeting and parting, lit from below
            float field = 0.0; float3 tint = float3(0.0);
            for (int i = 0; i < 7; i++) {
                float k = float(i);
                float h = hash21(float2(k, 4.7));
                float2 at = float2((h - 0.5) * res.x / res.y * 0.82 + sin(t * (0.7 + h) + k * 2.1) * 0.10, 0.72 - fract(h * 7.0 + t * (0.10 + h * 0.07)) * 1.44);
                float r = 0.10 + 0.10 * fract(h * 23.0) + beat * 0.018;
                float w = r * r / (dot(p - at, p - at) + 0.0008);
                field += w; tint += w * (i / 3 * 3 == i ? c0 : (i / 2 * 2 == i ? c1 : c2));
            }
            tint /= max(field, 0.001);
            col = mix(dark, c2 * 0.34, smoothstep(-0.5, 0.65, -up));
            float body = smoothstep(0.92, 1.06, field);
            float core = smoothstep(1.0, 3.4, field);
            col += tint * smoothstep(0.35, 1.0, field) * 0.20;
            col = mix(col, tint * (0.62 + 0.40 * core) + c1 * 0.22 * smoothstep(-0.4, 0.5, -up), body);
            col += float3(1.0) * body * smoothstep(1.30, 1.06, field) * 0.10;
        """,
        // 9
        """
            // Rain on still water: rings spreading and crossing
            float h = 0.0;
            float2 slope = float2(0.0);
            for (int i = 0; i < 6; i++) {
                float k = float(i);
                float cycle = uTime * 0.115 + k * 0.1667;
                float n = floor(cycle);
                float age = fract(cycle);
                float2 at = (float2(hash21(float2(k, n)), hash21(float2(n, k + 9.0))) - 0.5) * aspect * 1.05;
                float2 d = p - at;
                float l = length(d) + 0.0001;
                float front = age * 1.05;
                float ring = sin((l - front) * 40.0) * exp(-abs(l - front) * 12.0) * (1.0 - age) * 0.72 * smoothstep(0.0, 0.06, age);
                h += ring; slope += d / l * ring;
            }
            float2 swell = float2(fbm(p * 2.2 + t * 0.4), fbm(p * 2.2 + 7.0 - t * 0.35)) - 0.5;
            float2 n2 = slope * 0.9 + swell * 0.55;
            float mirror = smoothstep(-0.7, 0.75, up + n2.y * 0.9 + n2.x * 0.3);
            col = mix(dark, c2 * 0.60, mirror);
            col = mix(col, c0 * 0.72, smoothstep(0.60, 1.0, mirror) * 0.75);
            col += c1 * pow(clamp(n2.x * 0.7 + n2.y * 1.1, 0.0, 1.0), 1.6) * (1.1 + beat * 0.7);
        """,
        // 10
        """
            // Cut paper: stacked sheets with soft shadows between them
            col = mix(c0, float3(1.0), 0.20) * 0.86;
            for (int i = 0; i < 6; i++) {
                float k = float(i);
                float x = p.x * (1.5 + k * 0.22) + k * 2.6;
                float line = 0.34 - k * 0.155 + 0.085 * sin(x * 1.9 + t * (0.55 + k * 0.10)) + 0.05 * sin(x * 3.7 - t * 0.6 + k);
                float d = up - line;
                float3 tone = i == 0 ? mix(c0, c1, 0.45) : (i == 1 ? c1 : (i == 2 ? mix(c1, c2, 0.5) : (i == 3 ? c2 : (i == 4 ? mix(c2, c3, 0.45) : mix(c2, c3, 0.8)))));
                col *= 1.0 - 0.42 * exp(-max(d, 0.0) * 26.0) * step(0.0, d);
                float fibre = 0.965 + 0.07 * valueNoise(fragCoord * 0.35 + k * 9.0);
                col = mix(col, tone * 0.80 * fibre, smoothstep(0.0015, -0.0015, d));
                col += 0.10 * exp(-abs(d) * 300.0);
            }
        """,
        // 11
        """
            // A city seen out of focus through a window at night
            col = mix(dark, c2 * 0.16, smoothstep(0.5, -0.5, up)) + c1 * 0.10 * exp(-abs(up + 0.12) * 5.0);
            for (int i = 0; i < 4; i++) {
                float k = float(i);
                float s = 2.3 + k * 1.15;
                float2 g = p * s + float2(t * (0.06 + k * 0.025), sin(t * 0.2 + k) * 0.06) + k * 5.1;
                float2 id = floor(g);
                float h = hash21(id + k * 19.0);
                float2 o = fract(g) - 0.5 - (float2(fract(h * 5.0), fract(h * 9.0)) - 0.5) * 0.45;
                float r = 0.17 + 0.12 * fract(h * 31.0);
                float d = length(o);
                float disc = smoothstep(r + 0.02, r - 0.05, d) * (0.72 + 0.28 * smoothstep(r * 0.55, r, d));
                float band = smoothstep(0.42, -0.02, abs(up + 0.08));
                float3 tone = fract(h * 3.0) < 0.45 ? c0 : (fract(h * 3.0) < 0.75 ? c1 : c2);
                col += tone * disc * step(0.86 - 0.44 * uPieces, h) * band * (0.25 + 0.07 * sin(uTime * 0.4 + h * 60.0) + beat * 0.08);
            }
        """,
        // 12
        """
            // Galaxy: a tilted spiral turning slowly, with dust and stars
            float2 cell = floor(fragCoord / 4.0);
            float star = hash21(cell);
            col = dark * 0.7 + float3(0.9, 0.95, 1.0) * pow(star, 110.0) * (0.25 + 0.75 * uPieces) * (0.75 + 0.25 * sin(uTime * 0.6 + star * 900.0));
            float2 g = float2(p.x * 0.90 + p.y * 0.44, (p.y * 0.90 - p.x * 0.44) * 2.0) * 1.15;
            float r = length(g) + 0.0001;
            float turn = log(r + 0.03) * 2.6 + t * 0.30;
            float2 s = float2(g.x * cos(turn) - g.y * sin(turn), g.x * sin(turn) + g.y * cos(turn));
            float arm = pow(0.5 + 0.5 * (s.x * s.x - s.y * s.y) / (r * r), 1.7);
            float dust = fbm(s * 7.0 + 3.0);
            float fall = exp(-r * 3.4);
            col += mix(c0, c2, smoothstep(0.05, 0.55, r)) * arm * fall * (0.45 + 1.25 * dust) * 1.35;
            col += c1 * pow(dust, 3.0) * arm * fall * 2.6;
            col -= 0.22 * smoothstep(0.55, 0.75, fbm(s * 5.0 + 11.0)) * fall;
            col += mix(c1, float3(1.0), 0.55) * exp(-r * (12.0 - beat * 3.0)) * 1.05;
            float2 gs = s * 34.0;
            float sp = hash21(floor(gs));
            float2 so = fract(gs) - 0.5;
            col += float3(1.0) * step(0.80, sp) * exp(-dot(so, so) * 26.0) * arm * fall * (0.15 + 0.70 * uPieces);
        """,
        // 13
        """
            // Neon grid: an endless floor running to a mountain horizon
            float hz = p.y - 0.06;
            col = mix(dark * 0.8, c2 * 0.50, smoothstep(0.55, 0.0, -hz));
            float star = hash21(floor(fragCoord / 4.0));
            col += pow(star, 120.0) * smoothstep(0.05, 0.4, -hz) * 0.9;
            float ridge = 0.03 + 0.16 * abs(valueNoise(float2(p.x * 5.0 + 3.0, 1.0)) - 0.25) * smoothstep(0.02, 0.45, abs(p.x)) + 0.03 * valueNoise(float2(p.x * 19.0, 4.0));
            float under = -hz - ridge;
            col += c0 * exp(-abs(hz) * 8.0) * 0.55;
            col = mix(col, dark * 0.55, smoothstep(0.002, -0.002, under));
            col += c1 * exp(-abs(under) * 210.0) * 0.85 * step(hz, 0.0);
            if (hz > 0.0) {
                float z = 0.16 / (hz + 0.006);
                float2 g = float2(p.x * z * 5.2, z * 2.2 + uTime * 0.30);
                float2 l = abs(fract(g) - 0.5);
                float wx = 0.016 + z * 0.010;
                float wz = 0.018 + z * z * 0.020;
                float line = max(smoothstep(0.5 - wx * 2.0, 0.5, l.x), smoothstep(0.5 - min(wz, 0.24) * 2.0, 0.5, l.y) * smoothstep(9.0, 3.0, z));
                float soft = pow(l.x * 2.0, 7.0) + pow(l.y * 2.0, 7.0) * smoothstep(7.0, 2.0, z);
                float far = exp(-z * 0.13);
                col = mix(dark * 0.6, c2 * 0.30, exp(-hz * 7.0));
                col += mix(c0, c1, clamp(hz * 2.2, 0.0, 1.0)) * (line * 0.70 + soft * (0.14 + beat * 0.16)) * far;
                col += c0 * exp(-hz * 24.0) * 0.55;
            }
        """,
        // 14
        """
            // Ink falling through dark water
            float2 q = p * 1.7 + float2(0.0, -t * 0.22);
            for (int i = 1; i < 6; i++) {
                float k = float(i);
                q += float2(sin(q.y * k * 1.15 + t * 0.55 + k * 1.7), cos(q.x * k * 1.05 - t * 0.45 + k * 2.3)) * 0.62 / k;
            }
            float body = fbm(q * 1.15);
            float wisp = fbm(q * 3.1 + body * 2.0);
            float ink = smoothstep(0.24, 0.56, body);
            col = mix(dark * 0.8, c3 * 0.7, 0.4 + up * 0.5);
            col = mix(col, mix(c0, c2, smoothstep(0.35, 0.65, wisp)), ink * 0.85);
            col = mix(col, c1, smoothstep(0.50, 0.78, wisp) * ink * 0.75);
            col *= 0.62 + 1.15 * wisp;
            col += mix(c1, float3(1.0), 0.4) * pow(clamp(1.0 - abs(wisp - 0.50) * 9.0, 0.0, 1.0), 3.0) * ink * (0.26 + beat * 0.2);
        """,
        // 15
        """
            // Soap bubbles with colours sliding over their skin
            col = mix(c3 * 0.8, c0 * 0.40, smoothstep(-0.6, 0.7, up + p.x * 0.4)) + c1 * 0.20 * exp(-length(p - float2(-0.3, -0.35)) * 2.6);
            for (int i = 0; i < 11; i++) {
                float k = float(i);
                float h = hash21(float2(k, 2.3));
                if (k > 3.5 + 7.0 * uPieces) continue;
                float h2 = fract(h * 37.0);
                float r = 0.045 + 0.125 * h2 * h2 + 0.012 * beat;
                float2 at = float2((fract(h * 13.0) - 0.5) * aspect.x * 1.05 + 0.05 * sin(t * (0.8 + h) + k), 0.72 - fract(h * 5.0 + t * (0.026 + 0.022 * (1.0 - h2))) * 1.44);
                float2 d = p - at;
                d *= 1.0 + 0.035 * float2(sin(t * 3.0 + k), -sin(t * 3.0 + k));
                float n = length(d) / r;
                if (n < 1.0) {
                    float rim = pow(n, 5.0);
                    float film = sin(n * 5.0 + d.y / r * 3.2 + 1.8 * sin(d.x / r * 2.4 + t * 1.6 + k) + t * 1.2);
                    float3 skin = mix(mix(c0, c1, 0.5 + 0.5 * film), c2, 0.5 + 0.5 * sin(film * 2.2 + k + t));
                    float edge = smoothstep(1.0, 0.965, n);
                    col = mix(col, col * 0.86 + skin * (0.09 + 0.58 * rim), edge);
                    float2 gl = d / r - float2(-0.42, -0.48);
                    col += float3(1.0) * exp(-dot(gl, gl) * 42.0) * 0.42 * edge;
                    float2 gl2 = d / r - float2(0.45, 0.52);
                    col += skin * exp(-dot(gl2, gl2) * 16.0) * 0.22 * edge;
                }
            }
        """,
        // 16
        """
            // A tunnel of light panels rushing past
            float2 c = p - float2(sin(t * 0.7) * 0.07, cos(t * 0.55) * 0.05);
            float r = length(c) + 0.0005;
            float a = atan(c.y, c.x) / 6.2831853 + 0.5;
            float z = 0.30 / r;
            float travel = z * 2.4 + uTime * 0.26;
            float twist = a + 0.03 * z + t * 0.05;
            float2 g = float2(fract(twist) * 16.0, travel);
            float2 id = floor(g);
            float2 f = fract(g);
            float h = hash21(id + 3.0);
            float gap = smoothstep(0.03, 0.10 + z * 0.02, f.x) * smoothstep(0.97, 0.90 - z * 0.02, f.x) * smoothstep(0.04, 0.12 + z * 0.03, f.y) * smoothstep(0.96, 0.88 - z * 0.03, f.y);
            float3 tone = h < 0.34 ? c0 : (h < 0.67 ? c1 : c2);
            float lit = pow(0.5 + 0.5 * sin(uTime * 0.35 + h * 70.0), 3.0);
            float near = smoothstep(0.03, 0.30, r);
            col = dark * 0.5 + tone * gap * near * (0.10 + 0.55 * lit * step(0.35, fract(h * 9.0)) + beat * 0.07);
            col += mix(c1, float3(1.0), 0.35) * exp(-r * (13.0 - beat * 3.0)) * 0.60;
        """,
        // 17
        """
            // A map of glowing height lines, slowly changing
            float2 m = p * 1.55 + float2(t * 0.09, -t * 0.05);
            float e = 0.004;
            float lift = t * 0.05;
            float h0 = fbm(m + fbm(m * 0.7 + lift) * 0.9);
            float hx = fbm(m + float2(e, 0.0) + fbm((m + float2(e, 0.0)) * 0.7 + lift) * 0.9);
            float hy = fbm(m + float2(0.0, e) + fbm((m + float2(0.0, e)) * 0.7 + lift) * 0.9);
            float slope = length(float2(hx - h0, hy - h0)) / e * 1.55;
            float v = h0 * 22.0;
            float d = abs(fract(v) - 0.5) / (slope * 22.0 + 0.25);
            float major = step(0.5, abs(floor(v / 4.0) * 4.0 - floor(v)) < 0.5 ? 1.0 : 0.0);
            float3 tone = mix(c2, mix(c0, c1, smoothstep(0.48, 0.66, h0)), smoothstep(0.30, 0.52, h0));
            col = mix(dark * 0.7, tone * 0.36, smoothstep(0.25, 0.72, h0));
            float wide = mix(0.0010, 0.0022, major);
            col += tone * smoothstep(wide + 0.0016, wide, d) * mix(0.55, 1.0, major);
            col += tone * exp(-d * 120.0) * (0.10 + beat * 0.14);
        """,
        // 18
        """
            // Fireflies over tall grass on a summer night
            col = mix(c3 * 0.55, c2 * 0.34, smoothstep(0.5, -0.32, up)) + c1 * 0.10 * exp(-abs(up + 0.18) * 6.0);
            float star = hash21(floor(fragCoord / 4.0));
            col += pow(star, 130.0) * smoothstep(0.0, 0.4, up) * 0.8;
            for (int i = 0; i < 4; i++) {
                float k = float(i);
                float s = 34.0 - k * 6.5;
                float tall = -0.20 - k * 0.055;
                float height = clamp((up + 0.5) / (tall + 0.62), 0.0, 1.3);
                float sway = (sin(t * 3.2 + p.x * 3.0 + k) + 0.5 * sin(t * 5.1 + p.x * 7.0)) * 0.020 * height * height;
                float x = (p.x + sway) * s + k * 9.7;
                float ink = 0.0;
                for (int j = -1; j <= 1; j++) {
                    float id = floor(x) + float(j);
                    float h = hash21(float2(id, k + 1.0));
                    float tip = tall + (h - 0.5) * 0.20;
                    float g = clamp((up + 0.5) / (tip + 0.5), 0.0, 1.0);
                    float lean = (fract(h * 23.0) - 0.5) * 1.9 * g * g;
                    float wide = 0.44 * (1.0 - g);
                    ink = max(ink, smoothstep(wide + 0.06, wide, abs(x - id - 0.5 - lean)) * step(g, 0.995));
                }
                col = mix(col, mix(c2 * 0.20, dark * 0.30, k / 3.0) + c0 * 0.05 * (1.0 - k / 3.0), ink);
                for (int n = 0; n < 5; n++) {
                    if (float(n) > 5.0 * uPieces) continue;
                    float q = float(n) + k * 5.0;
                    float h = hash21(float2(q, 8.1));
                    float2 at = float2((h - 0.5) * aspect.x + 0.10 * sin(t * (0.9 + h) + q * 2.0), 0.18 + (fract(h * 29.0) - 0.5) * 0.52 + 0.06 * cos(t * (1.2 + h) + q));
                    float blink = pow(0.5 + 0.5 * sin(uTime * (0.35 + h * 0.30) + h * 80.0), 2.5) * (0.62 + beat * 0.25);
                    float l = length(p - at);
                    col += mix(c0, float3(1.0), 0.45) * exp(-l * l * 32000.0 / (1.0 + k)) * blink * 1.2 + c0 * exp(-l * (40.0 - k * 3.0)) * blink * 0.28;
                }
            }
        """,
        // 19
        """
            // Sound ridges: stacked lines that rise with the music
            col = dark * 0.45;
            for (int i = 0; i < 26; i++) {
                float k = float(i);
                float base = 0.33 - k * 0.030;
                float x = p.x * 1.15;
                float env = exp(-x * x * 9.0);
                float n = valueNoise(float2(x * 9.0 + k * 5.3, t * 1.5 + k * 0.7)) * 0.65 + valueNoise(float2(x * 24.0 - k * 3.1, t * 2.6 + k)) * 0.35;
                float line = base + env * n * n * (0.16 + beat * 0.12) + 0.002 * sin(x * 40.0 + k + t * 2.0);
                float d = up - line;
                float3 tone = mix(c0, k < 13.0 ? c1 : c2, abs(k - 13.0) / 13.0);
                col = mix(col, dark * 0.45 + tone * 0.13 * env * exp(-max(-d, 0.0) * 22.0), smoothstep(0.001, -0.001, d));
                col = mix(col, mix(tone, float3(1.0), 0.25 * env), smoothstep(0.0030, 0.0010, abs(d)) * (0.45 + 0.55 * env));
            }
        """,
        // 20
        """
            // Kaleidoscope: slowly folding stained glass
            float r = length(p) + 0.0001;
            float a = atan(p.y, p.x) + t * 0.12;
            float wedge = 6.2831853 / 10.0;
            a = abs(mod(a, wedge) - wedge * 0.5);
            float2 q = r * float2(cos(a), sin(a)) * 3.0;
            float glow = 0.0;
            float3 sum = float3(0.0);
            for (int i = 0; i < 4; i++) {
                float k = float(i);
                q = abs(q) - float2(0.62 + 0.16 * sin(t * 0.6 + k), 0.30 + 0.12 * cos(t * 0.45 + k * 1.3));
                float w = 0.7 + k * 0.45 + t * 0.10;
                q = float2(q.x * cos(w) - q.y * sin(w), q.x * sin(w) + q.y * cos(w)) * 1.22;
                float lead = min(abs(q.x), abs(q.y));
                glow += exp(-lead * 34.0) * (0.55 - k * 0.09);
                sum += (i == 0 ? c0 : (i == 1 ? c1 : (i == 2 ? c2 : mix(c0, c2, 0.5)))) * (0.5 + 0.5 * sin(q.x * 2.6 + q.y * 1.9 + k * 2.0));
            }
            col = sum * 0.36 * (0.55 + 0.45 * sin(length(q) * 2.4 - t * 1.5));
            col = mix(col, sum * 0.42, 0.35);
            col += mix(c1, float3(1.0), 0.45) * glow * (0.18 + beat * 0.12);
            col += c0 * exp(-r * 7.0) * 0.30;
        """,
        // 21
        """
            // Snow falling over pines
            col = mix(c2 * 0.62, c3 * 0.75, smoothstep(-0.15, 0.55, up));
            float2 moon = p - float2(0.17, -0.27);
            col += mix(c0, float3(1.0), 0.5) * (smoothstep(0.062, 0.056, length(moon)) * 0.75 + exp(-length(moon) * 6.5) * 0.34);
            for (int i = 0; i < 4; i++) {
                float k = float(i);
                float s = 13.0 - k * 2.6;
                float x = p.x * s + k * 4.7 + t * 0.05 * (k + 1.0);
                float ground = -0.13 - k * 0.095 + 0.028 * sin(p.x * (3.0 + k) + k * 2.0);
                float tree = 0.0; float cap = 0.0;
                for (int j = -1; j <= 1; j++) {
                    float id = floor(x) + float(j);
                    float h = hash21(float2(id, k + 5.0));
                    float tall = (0.13 + 0.12 * h) * (0.8 + k * 0.30);
                    float g = (up - ground) / tall;
                    float tier = fract(g * 5.0);
                    float wide = (1.0 - g) * 0.50 * (0.58 + 0.42 * (1.0 - tier));
                    float dx = abs(x - id - 0.5 - (fract(h * 19.0) - 0.5) * 0.5);
                    float here = smoothstep(wide + 0.03, wide - 0.02, dx) * step(g, 1.0) * step(-0.2, g);
                    tree = max(tree, here);
                    cap = max(cap, here * smoothstep(0.35, 0.0, tier) * step(0.04, g));
                }
                float3 far = mix(c2 * 0.46, dark * 0.55, k / 3.0);
                col = mix(col, far, tree);
                col = mix(col, mix(far, mix(c0, float3(1.0), 0.4), 0.42), cap * 0.75);
                col = mix(col, mix(c1 * 0.55, mix(c0, float3(1.0), 0.35) * 0.62, 0.25 + k * 0.17), smoothstep(0.002, -0.002, up - ground));
            }
            for (int i = 0; i < 5; i++) {
                float k = float(i);
                float s = 20.0 - k * 3.4;
                float2 g = float2(p.x + 0.03 * sin(t * 1.6 + p.y * 5.0 + k), p.y - uTime * (0.016 + k * 0.007)) * s + k * 3.3;
                float h = hash21(floor(g) + k * 7.0);
                float2 o = fract(g) - 0.5 - (float2(h, fract(h * 17.0)) - 0.5) * 0.7;
                col += float3(0.92, 0.96, 1.0) * step(1.0 - 0.45 * uPieces, h) * smoothstep(0.085 + k * 0.010, 0.01, length(o)) * (0.34 + k * 0.05);
            }
        """,
        // 22
        """
            // Agate: polished stone bands with bright veins
            float2 c = p - float2(-0.22, 0.10);
            float2 warp = float2(fbm(p * 2.1 + t * 0.05), fbm(p * 2.1 + 6.0 - t * 0.04)) - 0.5;
            float d = length(c * float2(1.0, 1.25) + warp * 0.42);
            float v = d * 13.0 - t * 0.35 + fbm(p * 5.0) * 0.55;
            float id = floor(v);
            float f = fract(v);
            float h = hash21(float2(id, 3.0));
            float h2 = hash21(float2(id + 1.0, 3.0));
            float3 a0 = h < 0.30 ? c0 : (h < 0.55 ? c1 : (h < 0.80 ? c2 : c3 * 1.2));
            float3 a1 = h2 < 0.30 ? c0 : (h2 < 0.55 ? c1 : (h2 < 0.80 ? c2 : c3 * 1.2));
            col = mix(a0, a1, smoothstep(0.80, 1.0, f)) * (0.50 + 0.30 * h);
            col *= 0.80 + 0.26 * sin(v * 18.0 + fbm(p * 9.0) * 5.0) * (0.35 + 0.65 * h);
            float vein = smoothstep(0.075, 0.0, abs(f - 0.90)) * step(0.45, h2);
            float sheen = pow(0.5 + 0.5 * sin(p.x * 4.0 + p.y * 6.0 + warp.x * 9.0 - t * 1.4), 5.0);
            col = mix(col, mix(c1, float3(1.0), 0.60), vein * (0.50 + 0.50 * sheen));
            col += float3(1.0) * sheen * 0.055 + c0 * beat * 0.05;
        """,
        // 23
        """
            // Dot wave: a field of dots swelling as waves pass under it
            float s = 30.0;
            float2 g = p * s;
            g = float2(g.x * 0.924 - g.y * 0.383, g.x * 0.383 + g.y * 0.924);
            float2 id = floor(g) + 0.5;
            float2 at = float2(id.x * 0.924 + id.y * 0.383, -id.x * 0.383 + id.y * 0.924) / s;
            float wave = sin(at.x * 5.0 + t * 1.2 + 2.0 * sin(at.y * 3.0 + t * 0.6)) * 0.5 + sin(length(at - float2(0.25, 0.2)) * 9.0 - t * 1.7) * 0.5;
            wave = 0.5 + 0.5 * wave * (0.8 + beat * 0.4);
            float r = 0.05 + 0.30 * wave * wave;
            float d = length(g - id);
            float3 tone = mix(c2, mix(c0, c1, smoothstep(0.45, 0.95, wave)), smoothstep(0.10, 0.60, wave));
            col = mix(dark * 0.55, tone * 0.16, wave);
            float dotty = smoothstep(r + 0.035, r - 0.035, d);
            col = mix(col, tone * (0.55 + 0.50 * wave) + 0.12 * smoothstep(0.4, 0.0, length(g - id + 0.14)), dotty);
        """
    )
}
