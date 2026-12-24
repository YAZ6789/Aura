package com.aura.foldmusic.rendering

/**
 * The edge lights. Each style is its own small program made of the shared start and end plus one pattern, so only the
 * chosen one is compiled.
 *
 * Every pattern is drawn along one unbroken path around the screen: `u` runs once around it (0 in the middle of the
 * bottom, half a turn at the top), `d` is how deep into the screen a point lies. The path bends smoothly through the
 * corners, so nothing is cut there, and everything that depends on `u` repeats after a full turn, so there is no seam.
 */
object EdgeLightShaders {
    val count: Int get() = looks.size

    /** How deep a style shines, counted in reaches. The first Aura's two shine furthest in. */
    fun depth(style: Int): Float = if (style == 0 || style == 2) 15f else 9f

    /** How deep any of a style can really be seen, in reaches, on the strongest beat. Nothing further in is worked out. */
    fun shine(style: Int): Float = SHINE.getOrElse(style) { depth(style) }

    /** Measured with the Depth test; run it again when a pattern changes. */
    private val SHINE = floatArrayOf(13.4f, 8.9f, 13.2f, 8.9f, 7.3f, 7.6f, 8.4f, 7.6f, 6.4f, 8.2f, 8.9f, 8.9f)

    /** How many times smaller a style may be drawn. Fine lines need more points than soft light. */
    fun shrink(style: Int, reach: Float): Float = (reach / if (style in FINE) 26f else 17f).coerceIn(1f, 3f)

    private val FINE = setOf(0, 4, 5, 8, 9)

    fun source(style: Int): String = START + (looks.getOrNull(style) ?: looks[0]) + END

    private const val START = """
        uniform float2 uResolution;
        uniform float uFlow;      // moves on evenly, faster with quicker music
        uniform float uDirection;
        uniform float uIntensity;
        uniform float uReach;     // how far the light reaches into the screen, in pixels
        uniform float uSoftness;
        uniform float uCorner;
        uniform float uMask;
        uniform float uFill;
        uniform float uBeat;
        uniform float uSwell;
        uniform float uKick;      // the beat again, but sharp: there at once and quickly gone
        uniform float uBass;
        uniform float uCut;       // how many reaches deep this style may shine
        uniform float uFollow;    // what it follows: 0 the beat, 1 the bass, 2 the voice and melody
        uniform float uVoice;
        uniform float uTune;      // how high the melody is, 0 to 1
        uniform float uMid;
        uniform float uTreble;
        uniform float3 uRings;    // how far each of the last three beats has travelled, 0 to 1
        uniform float3 uRingPower;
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

        const float TAU = 6.2831853;

        float band(float i) {
            i = abs(i);
            if (i > 23.0) i = 46.0 - i;
            float g = floor(i / 4.0 + 0.001);
            float k = i - g * 4.0;
            float4 v = g < 0.5 ? uSpec0 : (g < 1.5 ? uSpec1 : (g < 2.5 ? uSpec2 : (g < 3.5 ? uSpec3 : (g < 4.5 ? uSpec4 : uSpec5))));
            return k < 0.5 ? v.x : (k < 1.5 ? v.y : (k < 2.5 ? v.z : v.w));
        }

        // Loudness at m (0 = lowest notes, 1 = highest), as one smooth curve through the bands
        float loud(float m) {
            float x = clamp(m, 0.0, 1.0) * 23.0 + 0.5;
            float i = floor(x);
            float f = x - i;
            return band(i - 1.0) * 0.5 * (1.0 - f) * (1.0 - f) + band(i) * (0.5 + f * (1.0 - f)) + band(i + 1.0) * 0.5 * f * f;
        }

        float3 palette(float t) {
            float x = fract(t) * 4.0;
            float f = smoothstep(0.0, 1.0, fract(x));
            if (x < 1.0) return mix(uColor0.rgb, uColor1.rgb, f);
            if (x < 2.0) return mix(uColor1.rgb, uColor2.rgb, f);
            if (x < 3.0) return mix(uColor2.rgb, uColor3.rgb, f);
            return mix(uColor3.rgb, uColor0.rgb, f);
        }

        float hash21(float2 p) {
            p = fract(mod(p, 289.0) * float2(0.12334, 0.45621) + 0.137);
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        float noise(float2 p) {
            float2 i = floor(p);
            float2 f = p - i;
            f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
            return mix(mix(hash21(i), hash21(i + float2(1.0, 0.0)), f.x), mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), f.x), f.y);
        }

        // Noise around the path that meets itself again after a full turn
        float around(float u, float size, float2 shift) {
            return noise(float2(cos(u * TAU), sin(u * TAU)) * size + shift);
        }

        // A light that is strongest at the very edge; softness decides how gently it ends
        float glow(float d, float w) {
            return exp(-pow(max(d, 0.0) / max(w, 1.0), mix(1.9, 1.05, uSoftness)));
        }

        float bell(float x, float w) {
            x /= w;
            return exp(-x * x);
        }

        // A little more light towards the edge, too wide to read as a border
        float rim(float d) {
            return exp(-d / (uReach * (0.30 + uSoftness * 0.20) + 1.5)) * (0.60 - uSoftness * 0.25);
        }

        float3 hot(float3 c, float k) {
            return mix(c, float3(1.0), clamp(k, 0.0, 1.0));
        }

        // The first Aura's light: a hot line, a strong glow and a wide soft haze behind it
        float core(float d, float w) {
            return exp(-d / max(w * (0.08 + uSoftness * 0.12), 1.8)) * (1.05 - uSoftness * 0.45);
        }

        float classic(float d, float w) {
            return core(d, w) * 0.72 + glow(d, w) * 0.66 + exp(-d / (w * (1.5 + uSoftness * 1.1))) * (0.12 + uSoftness * 0.24);
        }

        // Which note belongs to a place on the path: low in the middle of a side, high towards its ends
        float note(float v, float3 path) {
            float along = (v < 0.5 ? v : 1.0 - v) * 2.0 * path.x;
            if (uMask > 0.5 && uMask < 1.5 || uMask > 2.5) return clamp(along / path.y, 0.0, 1.0);
            if (uMask > 1.5) return clamp((path.x - along) / path.z, 0.0, 1.0);
            return mix(clamp(along / path.y, 0.0, 1.0), 1.0 - abs(2.0 * v - 1.0), uFill);
        }

        // How strongly the music hits this place. A beat hits all of the edge at once; the bass rises from the bottom like
        // a tide; the voice is one bright place that climbs both sides with the notes and sinks again.
        float hit(float v, float3 path) {
            if (uFollow < 0.5) return uKick;
            float ends = path.y / (2.0 * path.x);
            float x = v / mix(ends, 1.0, uFill);
            if (uMask > 2.5) x = v / ends;
            else if (uMask > 1.5) x = mix(v / ends, (v - ends) / (1.0 - 2.0 * ends), uFill);
            else if (uMask > 0.5) x = note(v, path);
            if (uFollow < 1.5) {
                float top = uSwell * 1.35 - 0.12;
                return smoothstep(top + 0.34, top - 0.34, x) * (0.25 + 0.75 * uSwell);
            }
            x = (x - uTune) / 0.19;
            return uVoice * exp(-x * x);
        }

        // Color and strength of the light at u, d. path = quarter of the way around, half width, half height
        float4 look(float u, float d, float3 path) {
            float v = abs(u) * 2.0; // 0 in the middle of the bottom, 1 at the top
            float kick = hit(v, path);
            float beat = uFollow < 0.5 ? uBeat : kick;
            float r = uReach * (0.84 + 0.46 * kick + 0.20 * uBass); // all of it jumps with the music
            float wide = uReach * 1.12 * (0.72 + uBass * 0.55 + kick * 0.62);
            float t = uFlow;
            float I = 0.0;
            float3 c = float3(0.0);
"""

    private const val END = """
            return float4(c, I);
        }

        // Too bright a color turns white; this holds on to the color instead
        float3 keep(float3 c, float k) {
            return mix(min(c, 1.0), c / max(max(c.r, max(c.g, c.b)), 1.0), k);
        }

        half4 main(float2 px) {
            float2 res = max(uResolution, float2(2.0));
            float2 h = res * 0.5;
            float2 p = px - h;
            float2 q = abs(p);
            float small = min(res.x, res.y);
            float r = uReach;

            // Sides that are off are moved far away, so the others run straight on into the corner
            float far = (res.x + res.y) * 4.0;
            float offSide = (uMask > 0.5 && uMask < 1.5 || uMask > 2.5) ? far : 0.0;
            float offTop = uMask > 1.5 ? far : 0.0;
            float offBottom = (uMask > 1.5 && uMask < 2.5) ? (uFill > 0.999 ? far : smoothstep(0.0, 0.35, uFill) * r * 9.0) : 0.0;
            // Once the light has run down to the corners, what is left of the sides slides out and the bottom runs straight on
            float late = max(1.0 - sqrt(uFill / 0.12), 0.0);
            float sink = late * late * late * r * uCut;
            float2 e = float2(h.x - q.x + offSide + sink, p.y > 0.0 ? h.y - q.y + offBottom : h.y - q.y + offTop + sink);
            float near = min(e.x, e.y);
            if (near > r * uCut) return half4(0.0);

            // Depth: nothing at the edge itself, right into the very corner, and rounder the further in it gets
            float2 k = max(e, float2(0.01));
            float ratio = near / max(k.x, k.y);
            float d = max(near, 0.0) * pow(1.0 + ratio * ratio * ratio, -0.33333);
            if (uCorner > 1.0 && max(e.x, e.y) < uCorner) d *= clamp((uCorner - length(uCorner - e)) / max(near, 0.01), 0.0, 1.0);

            // Place on the path
            float R = clamp(r * uCut * 0.92, small * 0.12, small * 0.34);
            float arc = R * 1.65;
            float2 inner = h - R;
            float quarter = inner.x + arc + inner.y;
            float sinkY = p.y > 0.0 ? 0.0 : sink;
            float2 g = R - e;
            float along;
            if (g.x > 0.0 && g.y > 0.0) along = inner.x + sink + atan(g.x, g.y) * 0.63661977 * arc;
            else if (g.y > 0.0 || (g.x <= 0.0 && e.y <= e.x)) along = q.x;
            else along = inner.x + sink + arc + inner.y - q.y + sinkY;
            float v = along / (2.0 * quarter);
            if (p.y < 0.0) v = 1.0 - v;
            float u = (p.x < 0.0 ? -0.5 : 0.5) * v;

            // Draining: the light leaves the top middle first, runs down both sides and stays along the bottom
            float lit = 1.0;
            if (uFill < 0.999) {
                float down = (1.0 - v) * 2.0 * quarter;
                float w = quarter * mix(0.02, 0.20, smoothstep(0.0, 0.40, uFill)); // a long soft end, shorter as it arrives
                float front = mix(quarter * 2.0 - inner.x - arc - w, -w * 1.5, uFill);
                float run = (down - front - w * 0.6) / w;
                lit = smoothstep(front - w, front + w, down) * (1.0 + 2.4 * uFill * (1.0 - uFill) * exp(-run * run));
            }

            float4 l = look(u, d, float3(quarter, h));
            float I = l.w * lit * smoothstep(uCut, uCut * 0.5, near / r);
            float power = max(I, 0.0) * uIntensity;
            if (uFollow > 0.5) power *= 0.26 + 1.55 * hit(v, float3(quarter, h)); // the rest of the edge only glows quietly
            else if (uCut < 10.0) power *= 0.78 + 0.85 * uKick + 0.30 * uBass;
            float a = 1.0 - exp(-power * 2.2);
            if (uCorner > 1.0) {
                float2 b = q - h + uCorner;
                a *= smoothstep(1.0, -1.0, min(max(b.x, b.y), 0.0) + length(max(b, 0.0)) - uCorner);
            }
            // Fine grain hides the steps between dark shades
            a = clamp(a + (hash21(px + floor(fract(uFlow) * 60.0)) - 0.5) / 190.0 * step(0.004, a), 0.0, 1.0);
            // Strong light burns brighter than its own color, like a real lamp, so a beat really flashes
            float3 c = max(mix(float3(dot(l.rgb, float3(0.30, 0.59, 0.11))), l.rgb, 1.25), 0.0);
            if (uCut > 10.0) {
                // The first Aura's curve: brightest at the very edge, full color right behind it, then quickly dark
                a = 0.95 * (1.0 - exp(-power * 0.80 - power * power * 0.50));
                float hotLine = exp(-d / (r * (0.10 + uSoftness * 0.12) + 1.8));
                c = min(keep(c * min(power, 2.3), 0.72) + hotLine * 0.12 * min(power, 1.35), 1.0);
            } else {
                c = min(keep(c * (1.0 + 0.95 * smoothstep(0.20, 1.6, power)), 0.86), 1.0);
            }
            float peak = max(c.r, max(c.g, c.b));
            // Dark colors glow without laying a shadow over what is underneath
            return half4(half3(c * a), half(a * mix(peak, 1.0, 0.30)));
        }
"""

    private val looks: List<String> = listOf(
        // 0
        """
            // Orbiting Aurora: two and three waves of light circling in opposite directions, thick where they meet
            float k = t * 1.7;
            float live = loud(note(v, path));
            float w1 = sin(u * TAU * 2.0 - k * 2.1) * 0.5 + 0.5;
            float w2 = sin(u * TAU * 3.0 + k * 1.4 + 1.4) * 0.5 + 0.5;
            float shimmer = around(u, 1.6, float2(k * 0.34, d / r * 0.35 - k * 0.22)) * 0.6 + around(u, 3.7, float2(9.0 - k * 0.30, k * 0.26 + d / r * 0.5)) * 0.4;
            float at = u + k * 0.16 + kick * 0.08 + shimmer * 0.20;
            c = mix(palette(at), palette(at + 0.35), w2 * 0.26);
            float boost = 0.72 + uBass * 0.68 + kick * 0.82 + uMid * 0.24;
            float w = wide * (0.76 + 0.48 * w1 + 0.45 * live + 0.35 * kick);
            I = classic(d, w) * (0.48 + 0.38 * w1 + 0.32 * live + 0.45 * kick) * boost;
        """,
        // 1
        """
            // Comets: three lights chasing each other, each with a long fading tail
            float base = glow(d, r * 0.55) * (0.10 + 0.20 * uSwell);
            c = palette(u + t * 0.03) * base;
            I = base;
            for (int i = 0; i < 3; i++) {
                float k = float(i);
                float x = fract(abs(t) * 0.105 + k / 3.0 - u * uDirection);
                float tail = max(exp(-x * (7.5 - 2.0 * uSwell)), exp(-pow((1.0 - x) * 46.0, 2.0)));
                float body = tail * glow(d, r * (0.30 + 0.75 * sqrt(tail) + 0.70 * tail * tail + 0.80 * kick * tail));
                float head = max(exp(-x * 34.0), exp(-pow((1.0 - x) * 46.0, 2.0)));
                float3 tone = hot(palette(k * 0.25 + 0.06 * t + x * 0.5 * (1.0 - smoothstep(0.72, 0.93, x))), head * exp(-d / (r * 0.35)) * 0.75);
                float s = body * (0.95 + 0.90 * kick);
                c += tone * s;
                I += s;
            }
            c /= max(I, 0.0001);
        """,
        // 2
        """
            // Beat Pulse: the whole edge jumps with every beat and throws a wave of light inwards
            float k = t * 1.7;
            float ripple = sin(u * TAU * 4.0 + k * 2.8) * 0.5 + 0.5;
            float shock = exp(-abs(d - (1.0 - kick) * wide * 1.8) / max(wide * 0.42, 4.0)) * kick;
            float w = wide * (0.65 + 0.85 * uBass + 0.95 * kick);
            c = palette(u * 2.0 - k * 0.20 + kick * 0.12);
            I = classic(d, w) * (0.40 + 0.55 * uBass + 1.15 * kick + 0.65 * shock + 0.35 * loud(note(v, path)) * ripple);
        """,
        // 3
        """
            // Halo: one calm, even light that breathes
            float breath = 0.5 + 0.5 * sin(t * 0.85);
            float w = r * (1.05 + 0.22 * breath + 0.45 * uSwell + 0.28 * beat);
            I = glow(d, w) * (0.62 + 0.12 * breath + 0.26 * uSwell + 0.22 * beat) + rim(d) * 0.30;
            c = palette(u + t * 0.035 + 0.05 * sin(u * TAU * 2.0 + t * 0.2));
        """,
        // 4
        """
            // Equalizer: round bars, always a whole number of them around the screen
            float n = floor(path.x * 4.0 / max(16.0, uReach * 0.62) * 0.5) * 2.0;
            float pitch = path.x * 4.0 / n;
            float x = u * n;
            float id = floor(x);
            float fat = pitch * 0.30;
            float sd = 1000.0;
            float tall = 1.0;
            for (int i = -1; i <= 1; i++) {
                float j = id + float(i);
                float uc = (j + 0.5) / n;
                uc -= floor(uc + 0.5);
                float vc = abs(uc) * 2.0;
                float m = note(vc, path);
                float b = r * (0.16 + 2.15 * loud(m) * (0.80 + 0.30 * beat) + 0.35 * beat * (1.0 - m));
                float dx = (x - j - 0.5) * pitch;
                float s = length(float2(dx, max(d - max(b - fat, 0.0), 0.0))) - fat;
                if (s < sd) { sd = s; tall = b; }
            }
            float body = smoothstep(0.9, -0.9, sd);
            float up = clamp(d / max(tall, 1.0), 0.0, 1.0);
            I = body * (0.55 + 0.60 * up) + exp(-max(sd, 0.0) / (pitch * (0.22 + 0.45 * uSoftness))) * 0.26 * (1.0 - body) + glow(d, r * 0.45) * (0.10 + 0.18 * beat);
            c = hot(palette(u + t * 0.05 + up * 0.10), body * up * up * 0.18);
        """,
        // 5
        """
            // Ribbons: thin silk threads weaving through each other
            float all = glow(d, r * 0.8) * (0.14 + 0.18 * uSwell);
            c = palette(u + t * 0.03) * all;
            I = all;
            for (int i = 0; i < 4; i++) {
                float k = float(i);
                float a = u * TAU;
                float swing = 0.42 * sin(a * (3.0 + k) + t * (0.55 + 0.13 * k) + k * 1.9) + 0.26 * sin(a * (7.0 - k) - t * (0.40 + 0.09 * k) + k * 3.1);
                float at = r * (1.05 + swing * (1.0 + 0.9 * uSwell) + 0.45 * beat * sin(a * 2.0 + k * 1.57));
                float thin = r * (0.040 + 0.05 * uSoftness) + 1.0;
                float s = bell(d - at, thin) * 0.80 + exp(-abs(d - at) / (r * (0.16 + 0.22 * uSoftness))) * 0.26;
                s *= 0.62 + 0.38 * sin(a * (2.0 + k) - t * 0.7 + k * 2.4) + 0.35 * beat;
                c += hot(palette(k * 0.25 + 0.10 * sin(a + k) + t * 0.02), bell(d - at, thin) * 0.30) * s;
                I += s;
            }
            c /= max(I, 0.0001);
        """,
        // 6
        """
            // Ripple: every beat starts in the middle of the bottom and runs around both sides to the top
            float reachV = mix(path.y / (2.0 * path.x), 1.0, uFill);
            float x = v;
            if (uMask > 2.5) reachV = path.y / (2.0 * path.x);
            else if (uMask > 0.5 && uMask < 1.5) { reachV = 1.0; x = note(v, path); }
            x /= reachV;
            I = glow(d, r * (0.50 + 0.35 * uSwell)) * (0.20 + 0.24 * uSwell);
            c = palette(x * 0.5 + t * 0.03);
            float s = 0.0;
            for (int i = 0; i < 3; i++) {
                float a = i == 0 ? uRings.x : (i == 1 ? uRings.y : uRings.z);
                float power = i == 0 ? uRingPower.x : (i == 1 ? uRingPower.y : uRingPower.z);
                float at = a * 1.25;
                float back = at - x;
                float wave = back > 0.0 ? exp(-back * 6.0) : exp(-back * back * 700.0);
                wave *= power * (1.0 - a) * smoothstep(0.0, 0.05, a);
                s += wave * glow(d, r * (0.45 + 1.10 * wave));
            }
            c = hot(mix(c, palette(x * 0.5 + 0.25 + t * 0.03), clamp(s, 0.0, 1.0)), clamp(s, 0.0, 1.0) * exp(-d / (r * 0.4)) * 0.45);
            I += s * 1.25 + rim(d) * 0.22;
        """,
        // 7
        """
            // Liquid: thick light flowing along the edge like honey
            float n = around(u, 2.3, float2(t * 0.24, t * 0.11));
            float n2 = around(u + 0.03 * n, 6.5, float2(5.0 - t * 0.30, n * 1.4 + t * 0.17));
            float top = r * (0.28 + 1.25 * n * (0.75 + 0.7 * uSwell) + 0.75 * n2 * n2 + 0.42 * beat);
            float edge = r * (0.17 + 0.34 * uSoftness) + 1.0;
            float body = smoothstep(top + edge, top - edge, d);
            float up = clamp(d / max(top, 1.0), 0.0, 1.4);
            float shine = bell(d - top + edge * 1.1, edge + r * 0.10);
            I = body * (0.50 + 0.28 * up + 0.30 * beat) + shine * 0.16 + exp(-max(d - top, 0.0) / (r * 0.45)) * 0.20;
            c = hot(palette(u + t * 0.03 + n2 * 0.28 + up * 0.16), shine * 0.08);
        """,
        // 8
        """
            // Sound wave: the music itself as one smooth line, with a softer one behind it
            float m = note(v, path);
            float a = u * TAU;
            float l1 = loud(m);
            float l2 = loud(clamp(m * 0.86 + 0.07, 0.0, 1.0));
            float w1 = r * (0.34 + 2.05 * l1 * (0.80 + 0.20 * sin(a * 14.0 + t * 1.5)) + 0.40 * beat * (1.0 - m) + 0.07 * sin(a * 9.0 - t * 1.1));
            float w2 = r * (0.52 + 2.45 * l2 * (0.74 + 0.26 * sin(a * 11.0 - t * 1.2 + 1.7)) + 0.55 * beat * (1.0 - m));
            float line = r * (0.035 + 0.05 * uSoftness) + 1.0;
            float soft = r * (0.05 + 0.22 * uSoftness) + 1.0;
            float f1 = smoothstep(w1 + soft, w1 - soft, d) * (0.24 + 0.36 * clamp(d / max(w1, 1.0), 0.0, 1.0));
            float f2 = smoothstep(w2 + soft, w2 - soft, d) * 0.17;
            float s1 = bell(d - w1, line) + 0.28 * exp(-abs(d - w1) / (r * 0.16));
            float s2 = bell(d - w2, line) * 0.38;
            I = f1 + f2 + s1 * 0.80 + s2 + rim(d) * 0.18;
            float3 one = hot(palette(u + t * 0.03), s1 * 0.35);
            float3 two = palette(u + t * 0.03 + 0.30);
            c = (one * (f1 + s1 * 0.80 + rim(d) * 0.18) + two * (f2 + s2)) / max(I, 0.0001);
        """,
        // 9
        """
            // Sparkle: small glints that come and go over a quiet glow
            float base = glow(d, r * (0.75 + 0.35 * uSwell)) * (0.30 + 0.25 * uSwell + 0.20 * beat);
            c = palette(u + t * 0.025) * base;
            I = base;
            float n = floor(path.x * 4.0 / (uReach * 1.15));
            float cell = path.x * 4.0 / n;
            for (int i = -1; i <= 1; i++) for (int row = 0; row < 3; row++) {
                float j = floor(u * n) + float(i);
                float own = j - floor(j / n) * n;
                float h = hash21(float2(own, float(row) * 7.0 + 3.0));
                float h2 = hash21(float2(own + 41.0, float(row) * 5.0 + 1.0));
                float2 at = float2((j + 0.5 + (h - 0.5) * 0.7) * cell, r * (0.15 + float(row) * 0.75 + h2 * 0.6));
                float life = 0.5 + 0.5 * sin(t * (0.5 + 0.9 * h2) + h * 40.0);
                life = life * life * life * life * (0.55 + 0.9 * uTreble + 0.6 * beat) * (1.0 - float(row) * 0.22);
                float size = r * (0.060 + 0.080 * h2);
                float l = length(float2(u * n * cell, d) - at);
                float s = (exp(-l * l / (size * size)) * 1.5 + exp(-l / (size * 2.6)) * 0.42) * life * smoothstep(cell * 0.95, cell * 0.5, l);
                c += hot(palette(h + t * 0.02), exp(-l * l / (size * size)) * 0.7) * s;
                I += s;
            }
            c /= max(I, 0.0001);
        """,
        // 10
        """
            // Aurora: curtains of light that drift along the edge
            float n = around(u, 1.7, float2(t * 0.21, -t * 0.15));
            float n2 = around(u, 3.6, float2(7.0 - t * 0.27, t * 0.19 + 3.0));
            float rays = around(u, 17.0, float2(t * 0.42, t * 0.23 + 11.0));
            float w = r * (1.0 - 0.28 * uSoftness * uSoftness) * (0.50 + 1.55 * n * n2 * 2.0 + 0.55 * loud(note(v, path)) + 0.45 * beat);
            I = glow(d, w) * (0.34 + 0.95 * n) * (0.84 + 0.52 * rays * smoothstep(0.0, r * 1.2, d)) * (0.85 + 0.45 * beat + 0.25 * uSwell);
            c = palette(u + t * 0.055 + n * 0.30 + d / r * 0.05);
            I += rim(d) * (0.35 + 0.35 * beat);
        """,
        // 11
        """
            // Heartbeat: the whole edge swells on the beat and sends a soft wave inwards
            float w = r * (0.55 + 0.85 * beat + 0.50 * uSwell);
            I = glow(d, w) * (0.42 + 0.35 * uSwell + 0.75 * beat);
            c = palette(u + t * 0.045);
            float wave = 0.0;
            for (int i = 0; i < 3; i++) {
                float a = i == 0 ? uRings.x : (i == 1 ? uRings.y : uRings.z);
                float power = i == 0 ? uRingPower.x : (i == 1 ? uRingPower.y : uRingPower.z);
                float go = 1.0 - (1.0 - a) * (1.0 - a);
                wave += power * (1.0 - a) * (1.0 - a) * smoothstep(0.02, 0.26, a) * bell(d - go * uReach * 4.2, uReach * (0.42 + 0.40 * go));
            }
            c = mix(c, palette(u + t * 0.045 + 0.25), clamp(wave, 0.0, 1.0));
            I += wave * 0.62 + rim(d) * (0.40 + 0.5 * beat);
        """
    )
}
