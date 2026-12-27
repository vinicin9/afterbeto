package com.vinicin9.afterbeto;

/** Efeitos conhecidos do After Effects e do Sapphire, em versões próprias. */
final class MoreFx {
    static final String[][] LIST = {
        {"Fatias (Slice)", "float n = floor(u.y * 12.0); u.x += sin(n * 2.4 + t * 4.0 + seed) * 0.12 * s;"},
        {"Deep Glow", "half3 g = half3(0.0); for (int i = 0; i < 24; i++) { float a = float(i) * 2.4;"
                + " float2 q = u + float2(cos(a), sin(a)) * sqrt(float(i)) * 8.0 / res;"
                + " g += max(at(q).rgb - 0.45, 0.0); } o += g / 8.0 * s;"},
        {"Turbulent Displace", "u += float2(sin(u.y * 17.0 + t * 3.0 + seed) + sin(u.y * 41.0 - t),"
                + " cos(u.x * 19.0 + t * 2.0) + cos(u.x * 37.0 + seed)) * 0.012 * s;"},
        {"Aberração cromática", "float2 d = c * 0.05 * s; o.r = at(u + d).r; o.b = at(u - d).b;"},
        {"Directional Blur", "float2 d = float2(cos(seed), sin(seed)) * 0.12 * s; o = half3(0.0);"
                + " for (int i = 0; i < 20; i++) o += at(u + d * (float(i) / 19.0 - 0.5)).rgb; o /= 20.0;"},
        {"CC Radial Blur", "o = half3(0.0); for (int i = 0; i < 20; i++)"
                + " o += at(0.5 + c * (1.0 - 0.25 * s * float(i) / 19.0)).rgb; o /= 20.0;"},
        {"CC Tiler", "u = fract(c * (1.0 + abs(s) * 3.0) + 0.5);"},
        {"Optics Compensation", "u = 0.5 + c * (1.0 + s * 1.5 * dot(c, c)) / (1.0 + max(s, 0.0) * 0.4);"},
        {"Venetian Blinds", "o *= step(min(abs(s), 1.0), fract(u.x * 14.0));"},
        {"CC Light Sweep", "float line = u.x + u.y * 0.4 - fract(t * 0.5 + seed * 0.1) * 1.8 + 0.2;"
                + " o += half3(1.0, 0.95, 0.8) * smoothstep(0.12, 0.0, abs(line)) * s;"},
        {"Invert Flash", "o = mix(o, 1.0 - o, step(0.5, fract(t * 6.0)) * min(abs(s), 1.0));"},
        {"Twitch", "float k = floor(t * 12.0) + seed; float on = step(0.6, fract(sin(k * 91.7) * 43758.5));"
                + " u = 0.5 + c / (1.0 + on * 0.25 * s); u.x += on * (fract(sin(k * 12.9) * 437.5) - 0.5) * 0.15 * s;"}
    };

    static String source(String name) {
        for (String[] f : LIST) {
            if (!f[0].equals(name)) continue;
            // Os que mudam a posição rodam antes de ler o pixel; os de cor, depois.
            boolean color = f[1].contains("o ") || f[1].contains("o.r");
            return "uniform shader content; uniform float2 res; uniform float t; uniform float s; uniform float seed;"
                    + "half4 at(float2 u) { return content.eval(clamp(u, 0.0, 1.0) * res); }"
                    + "half4 main(float2 p) { if (s == 0.0) return content.eval(p);"
                    + "float2 u = p / res; float2 c = u - 0.5;"
                    + (color ? "half4 h = at(u); half3 o = h.rgb;" + f[1]
                             : f[1] + "half4 h = at(u); half3 o = h.rgb;")
                    + "return half4(clamp(o, 0.0, h.a), h.a); }";
        }
        return null;
    }
}
