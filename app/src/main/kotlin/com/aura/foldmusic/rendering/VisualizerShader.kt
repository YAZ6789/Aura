package com.aura.foldmusic.rendering

/**
 * The light show of iTunes: a ring that swings with the music and leaves its light behind as it grows outwards, over slow
 * clouds in the colors of the song. Everything is soft, so it is drawn on a smaller canvas.
 */
internal object VisualizerShader {
    const val SHRINK = 2f

    val source = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uKick;
        uniform float uBass;
        uniform float uMid;
        uniform float uTreble;
        uniform float uVoice;
        uniform float4 uColor0;
        uniform float4 uColor1;
        uniform float4 uColor2;
        uniform float4 uColor3;

        float3 tint(float x) {
            float t = fract(x) * 4.0;
            float3 a = mix(uColor0.rgb, uColor1.rgb, smoothstep(0.0, 1.0, t));
            a = mix(a, uColor2.rgb, smoothstep(1.0, 2.0, t));
            a = mix(a, uColor3.rgb, smoothstep(2.0, 3.0, t));
            return mix(a, uColor0.rgb, smoothstep(3.0, 4.0, t));
        }

        float hash(float2 p) { return fract(sin(dot(p, float2(41.3, 289.1))) * 43758.5); }

        half4 main(float2 at) {
            float2 uv = (at - 0.5 * uResolution) / min(uResolution.x, uResolution.y);
            float turn = uTime * 0.06;
            uv = float2(uv.x * cos(turn) - uv.y * sin(turn), uv.x * sin(turn) + uv.y * cos(turn));
            uv *= 1.0 - 0.09 * uKick;
            float r = length(uv);
            float a = atan(uv.y, uv.x);
            float3 light = float3(0.0);

            // Clouds folded into themselves
            float2 q = uv * 2.4;
            for (int i = 0; i < 4; i++) {
                float n = float(i) + 1.0;
                q += float2(sin(q.y * 1.3 + uTime * 0.21 * n), cos(q.x * 1.5 - uTime * 0.17 * n)) * (0.42 / n + 0.10 * uBass);
            }
            float cloud = 0.5 + 0.5 * sin(q.x * 1.6 + q.y * 1.1);
            light += tint(0.18 * q.x + uTime * 0.02) * cloud * cloud * (0.16 + 0.26 * uBass);

            // The ring and the light it left behind
            for (int i = 0; i < 9; i++) {
                float age = float(i) / 9.0;
                float then = uTime - age * 1.1;
                float wave = sin(a * 3.0 + then * 1.7) * (0.020 + 0.060 * uBass) + sin(a * 5.0 - then * 2.3) * (0.010 + 0.050 * uMid) + sin(a * 9.0 + then * 3.1) * 0.040 * uTreble;
                float ring = (0.15 + 0.06 * uKick + wave) * (1.0 + age * age * 3.4 + age * 0.6);
                float d = abs(r - ring);
                float thin = 0.0022 + 0.007 * age;
                light += tint(age * 0.75 + 0.12 * sin(a + uTime * 0.3) - uTime * 0.05) * (thin / (d + thin)) * (1.0 - age) * (0.34 + 0.45 * uKick + 0.30 * uVoice);
            }

            // Rays from the middle
            float ray = pow(max(0.0, cos(a * 7.0 + sin(r * 9.0 - uTime * 1.6) * 1.1)), 6.0);
            light += tint(0.5 + uTime * 0.03) * ray * exp(-r * 4.2) * (0.10 + 0.55 * uMid);
            light += mix(tint(uTime * 0.07), float3(1.0), 0.45) * exp(-r * r * (150.0 - 70.0 * uKick)) * (0.35 + 0.9 * uKick);

            // Sparks flying out with the high notes
            float lane = floor(a * 11.0);
            float fly = fract(hash(float2(lane, 3.0)) + uTime * (0.10 + 0.16 * hash(float2(lane, 7.0))));
            float2 spark = float2((fract(a * 11.0) - 0.5) * r * 0.57, r - fly * 1.1);
            light += tint(hash(float2(lane, 1.0))) * exp(-dot(spark, spark) * 26000.0 / (1.0 + 6.0 * fly)) * (0.3 + 2.4 * uTreble) * (1.0 - fly);

            light *= 1.0 - 0.45 * smoothstep(0.45, 1.05, r);
            light = 1.0 - exp(-light * 1.7);
            return half4(half3(light), 1.0);
        }
    """
}
