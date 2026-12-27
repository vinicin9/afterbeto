package com.vinicin9.afterbeto;

import java.util.ArrayList;
import java.util.List;

/**
 * Efeitos em shader, organizados e numerados como o menu Efeitos do After Effects.
 * O nome é o identificador salvo no projeto: não renomear.
 *
 * Em cada corpo: u = posição 0..1, c = u - 0.5, r = distância do centro, h = cor original,
 * s = magnitude (0..2), m = magnitude limitada a 1, t = tempo, seed = evolução.
 */
final class AeEffects {
    static final class Effect {
        final String name, category, body;
        int number;
        Effect(String category, String name, String body) {
            this.category = category;
            this.name = name;
            this.body = body;
        }
    }

    static final List<Effect> ALL = new ArrayList<>();

    static Effect find(String name) {
        for (Effect e : ALL) if (e.name.equals(name)) return e;
        return null;
    }

    static final String HEADER = ""
            + "uniform shader content; uniform float2 res; uniform float t; uniform float s; uniform float seed;\n"
            + "float4 at(float2 u) { return float4(content.eval(clamp(u, 0.0, 1.0) * res)); }\n"
            + "float lum(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }\n"
            + "float hash(float2 p) { return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453); }\n"
            + "float noise(float2 p) { float2 i = floor(p); float2 f = fract(p); f = f * f * (3.0 - 2.0 * f);\n"
            + "  return mix(mix(hash(i), hash(i + float2(1.0, 0.0)), f.x),\n"
            + "    mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x), f.y); }\n"
            + "float fbm(float2 p) { float v = 0.0; float a = 0.5;\n"
            + "  for (int i = 0; i < 5; i++) { v += a * noise(p); p *= 2.0; a *= 0.5; } return v; }\n"
            + "float3 hsv(float3 c) { float3 k = clamp(abs(mod(c.x * 6.0 + float3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);\n"
            + "  return c.z * mix(float3(1.0), k, c.y); }\n"
            + "float3 toHsv(float3 c) { float hi = max(c.r, max(c.g, c.b)); float d = hi - min(c.r, min(c.g, c.b));\n"
            + "  float x = 0.0; if (d > 0.0) { if (hi == c.r) x = mod((c.g - c.b) / d, 6.0);\n"
            + "  else if (hi == c.g) x = (c.b - c.r) / d + 2.0; else x = (c.r - c.g) / d + 4.0; }\n"
            + "  return float3(x / 6.0, hi > 0.0 ? d / hi : 0.0, hi); }\n"
            + "float2 rot(float2 v, float a) { return float2(v.x * cos(a) - v.y * sin(a), v.x * sin(a) + v.y * cos(a)); }\n"
            + "float4 blurBox(float2 u, float2 d) { float4 o = float4(0.0);\n"
            + "  for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) o += at(u + float2(float(x), float(y)) * d);\n"
            + "  return o / 49.0; }\n"
            + "float4 blurLine(float2 u, float2 d) { float4 o = float4(0.0);\n"
            + "  for (int i = -8; i <= 8; i++) o += at(u + d * float(i)); return o / 17.0; }\n"
            + "float4 glowAt(float2 u, float2 d, float limit) { float4 o = float4(0.0);\n"
            + "  for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) {\n"
            + "    float4 v = at(u + float2(float(x), float(y)) * d); o += v * step(limit, lum(v.rgb)); }\n"
            + "  return o / 49.0; }\n"
            + "float edge(float2 u, float w) { float2 d = float2(w) / res;\n"
            + "  float a = lum(at(u - d).rgb); float b = lum(at(u + float2(d.x, -d.y)).rgb);\n"
            + "  float e = lum(at(u + float2(-d.x, d.y)).rgb); float f = lum(at(u + d).rgb);\n"
            + "  return length(float2(b + f - a - e, e + f - a - b)); }\n";

    static String source(Effect e) {
        return HEADER
                + "half4 main(float2 p) { float2 u = p / res; float2 c = u - 0.5; float r = max(length(c), 0.001);\n"
                + " float m = clamp(s, 0.0, 1.0); float4 h = at(u);\n"
                + " " + e.body + "\n"
                + " return half4(clamp(h, 0.0, 1.0)); }\n";
    }

    private static String category;

    private static void add(String name, String body) {
        ALL.add(new Effect(category, name, body));
    }

    static {
        category = "Canal";
        add("Azul isolado", "h.rgb = mix(h.rgb, float3(0.0, 0.0, h.b), m);");
        add("Combinar YUV", "float y = lum(h.rgb); float2 q = rot(float2(h.b - y, h.r - y), s * 1.6); h.rgb = float3(y + q.y, y - 0.51 * q.y - 0.19 * q.x, y + q.x);");
        add("Inverter", "h.rgb = mix(h.rgb, 1.0 - h.rgb, m);");
        add("Inverter luminância", "float y = lum(h.rgb); h.rgb = mix(h.rgb, h.rgb + (1.0 - 2.0 * y), m);");
        add("Misturador de canais", "h.rgb = mix(h.rgb, h.brg, m);");
        add("Trocar vermelho e azul", "h.rgb = mix(h.rgb, h.bgr, m);");
        add("Verde isolado", "h.rgb = mix(h.rgb, float3(0.0, h.g, 0.0), m);");
        add("Vermelho isolado", "h.rgb = mix(h.rgb, float3(h.r, 0.0, 0.0), m);");

        category = "Chave (Keying)";
        add("Chave de cor azul", "float k = smoothstep(0.05, 0.25, h.b - max(h.r, h.g)); h.rgb *= 1.0 - k * m;");
        add("Chave de cor verde", "float k = smoothstep(0.05, 0.25, h.g - max(h.r, h.b)); h.rgb *= 1.0 - k * m;");
        add("Chave de luminância", "float k = 1.0 - smoothstep(s * 0.3, s * 0.3 + 0.1, lum(h.rgb)); h.rgb *= 1.0 - k;");
        add("Extrair claros", "h.rgb *= smoothstep(s * 0.35, s * 0.35 + 0.15, lum(h.rgb));");
        add("Manter cor vermelha", "float k = smoothstep(0.08, 0.3, h.r - max(h.g, h.b)); h.rgb = mix(h.rgb, mix(float3(lum(h.rgb)), h.rgb, k), m);");
        add("Supressor de verde", "h.g = mix(h.g, min(h.g, max(h.r, h.b)), m);");

        category = "Correção de cor";
        add("Brilho", "h.rgb *= 1.0 + s * 0.6;");
        add("Colorama", "h.rgb = mix(h.rgb, hsv(float3(fract(lum(h.rgb) + t * 0.2 + seed * 0.01), 0.85, 1.0)), m);");
        add("Colorir", "h.rgb = mix(h.rgb, hsv(float3(fract(seed * 0.01 + 0.6), 0.6, lum(h.rgb) * 1.2)), m);");
        add("Contraste", "h.rgb = (h.rgb - 0.5) * (1.0 + s) + 0.5;");
        add("Curvas em S", "h.rgb = mix(h.rgb, h.rgb * h.rgb * (3.0 - 2.0 * h.rgb), s);");
        add("Equalizar", "h.rgb = mix(h.rgb, smoothstep(0.08, 0.92, h.rgb), s);");
        add("Exposição", "h.rgb *= pow(2.0, s - 0.3);");
        add("Filtro fotográfico frio", "h.rgb = mix(h.rgb, h.rgb * float3(0.75, 0.95, 1.25), s);");
        add("Filtro fotográfico quente", "h.rgb = mix(h.rgb, h.rgb * float3(1.25, 1.02, 0.72), s);");
        add("Gama", "h.rgb = pow(max(h.rgb, 0.0), float3(1.0 / (1.0 + s * 0.9)));");
        add("Girar matiz", "float3 v = toHsv(h.rgb); v.x = fract(v.x + s * 0.5 + seed * 0.01); h.rgb = hsv(v);");
        add("Níveis", "h.rgb = clamp((h.rgb - 0.1 * s) / max(1.0 - 0.25 * s, 0.2), 0.0, 1.0);");
        add("Preto e branco", "h.rgb = mix(h.rgb, float3(lum(h.rgb)), m);");
        add("Saturação", "h.rgb = mix(float3(lum(h.rgb)), h.rgb, 1.0 + s);");
        add("Sépia", "h.rgb = mix(h.rgb, lum(h.rgb) * float3(1.2, 1.0, 0.75), m);");
        add("Sombra e realce", "float y = lum(h.rgb); h.rgb += s * 0.25 * ((1.0 - y) * (1.0 - y) - y * y);");
        add("Tingir", "h.rgb = mix(h.rgb, mix(float3(0.05, 0.02, 0.2), float3(1.0, 0.85, 0.6), lum(h.rgb)), m);");
        add("Tritone", "float y = lum(h.rgb); float3 q = y < 0.5 ? mix(float3(0.0, 0.05, 0.2), float3(0.8, 0.2, 0.4), y * 2.0) : mix(float3(0.8, 0.2, 0.4), float3(1.0, 0.95, 0.7), y * 2.0 - 1.0); h.rgb = mix(h.rgb, q, m);");
        add("Vibratilidade", "float sat = max(h.r, max(h.g, h.b)) - min(h.r, min(h.g, h.b)); h.rgb = mix(float3(lum(h.rgb)), h.rgb, 1.0 + s * (1.0 - sat));");
        add("Vinheta", "h.rgb *= 1.0 - m * smoothstep(0.25, 0.75, r);");

        category = "Desfoque e nitidez";
        add("Desfoque", "h = blurBox(u, float2(0.004 * s));");
        add("Desfoque bilateral", "float4 o = float4(0.0); float w = 0.0; for (int x = -3; x <= 3; x++) for (int y = -3; y <= 3; y++) { float4 v = at(u + float2(float(x), float(y)) * 0.004 * s); float k = exp(-12.0 * distance(v.rgb, h.rgb)); o += v * k; w += k; } h = o / max(w, 0.001);");
        add("Desfoque de lente", "float4 o = float4(0.0); float w = 0.0; for (int i = 0; i < 40; i++) { float a = float(i) * 2.39996; float d = sqrt(float(i) / 40.0) * 0.025 * s; float4 v = at(u + float2(cos(a), sin(a) * res.x / res.y) * d); float k = 0.2 + pow(lum(v.rgb), 4.0) * 3.0; o += v * k; w += k; } h = o / w;");
        add("Desfoque direcional", "float a = seed * 0.0628; h = blurLine(u, float2(cos(a), sin(a)) * 0.005 * s);");
        add("Desfoque horizontal", "h = blurLine(u, float2(0.005 * s, 0.0));");
        add("Desfoque vertical", "h = blurLine(u, float2(0.0, 0.005 * s));");
        add("Desfoque radial (giro)", "float4 o = float4(0.0); for (int i = -8; i <= 8; i++) o += at(0.5 + rot(c, float(i) * 0.008 * s)); h = o / 17.0;");
        add("Desfoque radial (zoom)", "float4 o = float4(0.0); for (int i = 0; i < 16; i++) o += at(0.5 + c * (1.0 - 0.012 * s * float(i))); h = o / 16.0;");
        add("Foco central", "h = blurBox(u, float2(0.006 * s * smoothstep(0.15, 0.6, r)));");
        add("Inclinar e deslocar", "h = blurBox(u, float2(0.006 * s * smoothstep(0.1, 0.4, abs(c.y))));");
        add("Máscara de nitidez", "h.rgb += (h.rgb - blurBox(u, float2(0.003)).rgb) * s * 2.0;");
        add("Nitidez", "float2 d = 1.0 / res * 2.0; h.rgb += (4.0 * h.rgb - at(u + float2(d.x, 0.0)).rgb - at(u - float2(d.x, 0.0)).rgb - at(u + float2(0.0, d.y)).rgb - at(u - float2(0.0, d.y)).rgb) * s;");

        category = "Distorção";
        add("Bojo", "h = at(0.5 + c * (1.0 - 0.45 * s * max(0.0, 1.0 - r * 2.0)));");
        add("Caleidoscópio", "float g = 6.2832 / (4.0 + floor(mod(seed, 7.0))); float a = abs(mod(atan(c.y, c.x) + t * s * 0.3, g) - g * 0.5); h = at(0.5 + float2(cos(a), sin(a)) * r);");
        add("Coordenadas polares", "float2 q = float2(atan(c.y, c.x) / 6.2832 + 0.5, r * 1.6); h = at(mix(u, q, m));");
        add("Deslocamento turbulento", "float2 q = float2(fbm(u * 6.0 + t + seed), fbm(u * 6.0 + 5.2 - t + seed)) - 0.5; h = at(u + q * 0.12 * s);");
        add("Distorção de lente", "h = at(0.5 + c * (1.0 + (dot(c, c) - 0.2) * s * 0.8));");
        add("Esticar centro", "float2 q = c; q.x = sign(c.x) * pow(abs(c.x) * 2.0, 1.0 + s) * 0.5; h = at(0.5 + q);");
        add("Espelho", "if (u.x > 0.5) h = at(float2(1.0 - u.x, u.y));");
        add("Espelho vertical", "if (u.y > 0.5) h = at(float2(u.x, 1.0 - u.y));");
        add("Espelho quádruplo", "h = at(0.5 - abs(c));");
        add("Glitch", "float n = fract(sin(floor(u.y * 18.0) * 12.9 + floor(t * 8.0) + seed) * 437.5); float2 q = u; if (n > 0.6) q.x += (n - 0.8) * s * 0.5; h = at(q);");
        add("Gota d'água", "float w = sin(r * 70.0 - t * 12.0) * exp(-r * 6.0); h = at(u + c / r * w * 0.05 * s);");
        add("Mosaico espelhado", "float2 q = c * (1.0 + s * 2.0) + 0.5; h = at(1.0 - abs(mod(q, 2.0) - 1.0));");
        add("Onda", "h = at(u + float2(sin(u.y * 20.0 + t * 5.0 + seed) * 0.04 * s, 0.0));");
        add("Onda vertical", "h = at(u + float2(0.0, sin(u.x * 20.0 + t * 5.0 + seed) * 0.04 * s));");
        add("Ondulação", "h = at(u + c / r * sin(r * 50.0 - t * 8.0 + seed) * 0.03 * s);");
        add("Perspectiva inclinada", "float2 q = c; q.x *= 1.0 + c.y * s * 0.8; h = at(0.5 + q);");
        add("Pinça", "h = at(0.5 + c * (1.0 + s * max(0.0, 1.0 - r * 2.0)));");
        add("Redemoinho", "h = at(0.5 + rot(c, s * 5.0 * max(0.0, 0.7 - r)));");
        add("Separar RGB", "float2 d = float2(0.025 * s, 0.0); h.r = at(u + d).r; h.b = at(u - d).b;");
        add("Tremulação de calor", "h = at(u + float2(noise(u * float2(30.0, 12.0) + float2(0.0, t * 6.0)) - 0.5, 0.0) * 0.03 * s);");

        category = "Estilizar";
        add("Aberração cromática", "float2 d = c * 0.05 * s; h.r = at(u + d).r; h.b = at(u - d).b;");
        add("Bordas brilhantes", "h.rgb = h.rgb * edge(u, 2.0) * (2.0 + s * 4.0);");
        add("Bordas coloridas", "h.rgb = mix(h.rgb, hsv(float3(fract(r + t * 0.2), 0.9, 1.0)) * edge(u, 2.0) * 3.0, m);");
        add("Cartoon", "float3 q = floor(h.rgb * 5.0 + 0.5) / 5.0; q *= 1.0 - smoothstep(0.2, 0.5, edge(u, 1.5)); h.rgb = mix(h.rgb, q, m);");
        add("Desenho a lápis", "h.rgb = mix(h.rgb, float3(1.0 - clamp(edge(u, 1.5) * 2.5, 0.0, 1.0)), m);");
        add("Encontrar bordas", "h.rgb = mix(h.rgb, float3(edge(u, 1.5) * 2.0), m);");
        add("Glow", "h.rgb += glowAt(u, float2(0.006), 0.65).rgb * s * 0.8;");
        add("Halftone", "float2 g = rot(p, 0.5) / (8.0 + 8.0 * s); float d = length(fract(g) - 0.5); h.rgb = mix(h.rgb, float3(step(d, (1.0 - lum(h.rgb)) * 0.7) < 0.5 ? 1.0 : 0.0), m);");
        add("Limiar", "h.rgb = mix(h.rgb, float3(step(0.5, lum(h.rgb))), m);");
        add("Linhas de varredura", "h.rgb *= 1.0 - m * 0.45 * step(0.5, fract(p.y / 6.0 + t));");
        add("Matriz de pontos", "float2 g = fract(p / 10.0) - 0.5; h.rgb *= mix(1.0, smoothstep(0.55, 0.3, length(g)), m);");
        add("Mosaico", "float n = 90.0 / (s * 1.5 + 0.2); h = at((floor(u * n) + 0.5) / n);");
        add("Néon", "h.rgb = mix(h.rgb, hsv(float3(fract(seed * 0.01 + 0.83), 0.8, 1.0)) * edge(u, 2.0) * 4.0, m);");
        add("Pintura a óleo", "float2 q = u + (float2(noise(p / 6.0), noise(p / 6.0 + 9.0)) - 0.5) * 0.025 * s; h = at(q); h.rgb = floor(h.rgb * 10.0 + 0.5) / 10.0;");
        add("Posterizar", "float n = max(2.0, floor(10.0 - s * 4.0)); h.rgb = floor(h.rgb * n) / n;");
        add("Relevo", "float2 d = 2.0 / res; float e = lum(at(u - d).rgb) - lum(at(u + d).rgb); h.rgb = mix(h.rgb, float3(0.5 + e * 2.0), m);");
        add("Relevo colorido", "float2 d = 2.0 / res; h.rgb += (lum(at(u - d).rgb) - lum(at(u + d).rgb)) * s * 2.0;");
        add("Scatter", "float2 q = float2(hash(p + seed), hash(p + seed + 7.0)) - 0.5; h = at(u + q * 0.04 * s);");
        add("Sonho", "float3 b = blurBox(u, float2(0.006)).rgb; h.rgb = mix(h.rgb, 1.0 - (1.0 - h.rgb) * (1.0 - b), m * 0.8);");
        add("Strobe", "h.rgb = mix(h.rgb, float3(1.0), m * step(0.5, fract(t * 6.0)));");
        add("Visão noturna", "float y = lum(h.rgb) * 1.6 + (hash(p + t) - 0.5) * 0.2; h.rgb = mix(h.rgb, float3(0.1, 1.0, 0.2) * y * (1.0 - smoothstep(0.35, 0.75, r)), m);");
        add("VHS", "float2 q = u; q.x += (noise(float2(u.y * 80.0, t * 20.0)) - 0.5) * 0.015 * s; h = at(q); h.r = at(q + float2(0.008 * s, 0.0)).r; h.rgb += (hash(p + t) - 0.5) * 0.15 * s;");

        category = "Gerar";
        add("Borda", "float d = min(min(u.x, 1.0 - u.x) * res.x, min(u.y, 1.0 - u.y) * res.y); if (d < res.x * 0.03 * s) h.rgb = hsv(float3(fract(seed * 0.01), seed > 0.5 ? 0.8 : 0.0, 1.0));");
        add("Gradiente de 4 cores", "float3 q = mix(mix(float3(1.0, 0.9, 0.2), float3(0.2, 1.0, 0.4), u.x), mix(float3(1.0, 0.2, 0.6), float3(0.2, 0.4, 1.0), u.x), u.y); h.rgb = mix(h.rgb, q, m * 0.55);");
        add("Gradiente linear", "h.rgb = mix(h.rgb, mix(float3(0.1, 0.0, 0.4), float3(1.0, 0.4, 0.2), u.y), m * 0.6);");
        add("Grade", "float2 g = abs(fract(u * float2(8.0, 8.0 * res.y / res.x)) - 0.5); if (max(g.x, g.y) > 0.5 - 0.03 * s) h.rgb = float3(1.0);");
        add("Listras de luz", "float2 q = rot(c, 0.6); float k = pow(max(sin(q.x * 25.0 + t * 3.0 + seed), 0.0), 8.0); h.rgb += k * s * 0.45;");
        add("Raios de luz", "float a = atan(c.y, c.x); float k = pow(noise(float2(a * 8.0 + seed, t * 2.0)), 3.0); h.rgb += float3(1.0, 0.9, 0.7) * k * s * smoothstep(0.05, 0.5, r);");
        add("Raio elétrico", "float x = u.x + (fbm(float2(u.y * 8.0, t * 6.0 + seed)) - 0.5) * 0.4; h.rgb += float3(0.4, 0.6, 1.0) * 0.012 * s / max(abs(x - 0.5), 0.004);");
        add("Ruído fractal", "float n = fbm(u * 5.0 + float2(t * 0.5, seed)); h.rgb = mix(h.rgb, float3(n), m * 0.7);");
        add("Reflexo de lente", "float2 o = float2(0.25 + 0.5 * fract(t * 0.15 + seed * 0.01), 0.3); float d = length((u - o) * float2(1.0, res.y / res.x)); float2 g = 1.0 - o; h.rgb += float3(1.0, 0.8, 0.5) * (0.025 / max(d, 0.03) + smoothstep(0.1, 0.0, length(u - g)) * 0.3) * s;");
        add("Tabuleiro", "float2 g = floor(u * float2(8.0, 8.0 * res.y / res.x)); if (mod(g.x + g.y, 2.0) > 0.5) h.rgb *= 1.0 - m * 0.6;");
        add("Vazamento de luz", "float k = fbm(u * 2.0 + float2(t * 0.6, seed)); h.rgb += float3(1.0, 0.35, 0.1) * smoothstep(0.45, 0.85, k) * s;");

        category = "Perspectiva";
        add("Bisel das bordas", "float w = 0.08 * s + 0.001; if (u.x < w || u.y < w) h.rgb *= 1.35; if (u.x > 1.0 - w || u.y > 1.0 - w) h.rgb *= 0.55;");
        add("Cilindro", "float a = asin(clamp(c.x * 2.0, -1.0, 1.0)) / 3.1416; h = at(float2(mix(u.x, 0.5 + a, m), u.y)); h.rgb *= 1.0 - m * c.x * c.x * 2.0;");
        add("Esfera", "float k = r * 2.0; if (k < 1.0) { float z = asin(k) / k / 1.5708; h = at(mix(u, 0.5 + c * z, m)); h.rgb *= mix(1.0, sqrt(1.0 - k * k) + 0.25, m); } else h.rgb *= 1.0 - m;");
        add("Giro 3D", "float a = sin(t * 1.5 + seed) * s * 0.7; float d = 1.0 + c.x * sin(a); float2 q = float2(c.x / max(cos(a), 0.15), c.y) / max(d, 0.2); h = at(0.5 + q); if (abs(q.x) > 0.5 || abs(q.y) > 0.5) h.rgb = float3(0.0);");
        add("Sombra projetada", "float2 q = 0.5 + c * (1.0 + 0.3 * s); float2 d = q - float2(0.04 * s); if (abs(q.x - 0.5) < 0.5 && abs(q.y - 0.5) < 0.5) h = at(q); else h.rgb = (abs(d.x - 0.5) < 0.5 && abs(d.y - 0.5) < 0.5) ? float3(0.0) : float3(0.25);");

        category = "Ruído e granulação";
        add("Granulação de filme", "h.rgb += (noise(p / 2.0 + hash(float2(floor(t * 24.0), seed)) * 500.0) - 0.5) * s * 0.35;");
        add("Listras de ruído", "h.rgb += (hash(float2(floor(p.x / 3.0), floor(t * 20.0) + seed)) - 0.5) * s * 0.4;");
        add("Mediana", "float2 d = float2(0.004 * s); float4 a = at(u - float2(d.x, 0.0)); float4 b = at(u + float2(d.x, 0.0)); h = max(min(a, b), min(max(a, b), h)); a = at(u - float2(0.0, d.y)); b = at(u + float2(0.0, d.y)); h = max(min(a, b), min(max(a, b), h));");
        add("Poeira e riscos", "float x = hash(float2(floor(t * 12.0), seed)); if (abs(u.x - x) < 0.002 * s) h.rgb += 0.5; h.rgb *= 1.0 - step(1.0 - 0.012 * s, noise(p / 5.0 + floor(t * 12.0) * 37.0));");
        add("Ruído", "h.rgb += (hash(p + t * 37.0 + seed) - 0.5) * s * 0.5;");
        add("Ruído colorido", "float2 q = p + t * 31.0 + seed; h.rgb += (float3(hash(q), hash(q + 3.1), hash(q + 7.7)) - 0.5) * s * 0.5;");
        add("Ruído HLS", "float3 v = toHsv(h.rgb); v.x = fract(v.x + (hash(p + seed + t) - 0.5) * s * 0.3); h.rgb = hsv(v);");
        add("Sal e pimenta", "float n = hash(p + floor(t * 12.0) + seed); if (n < 0.02 * s) h.rgb = float3(0.0); if (n > 1.0 - 0.02 * s) h.rgb = float3(1.0);");

        category = "Simulação";
        add("Bolhas", "float2 g = u * float2(8.0, 8.0 * res.y / res.x) + float2(0.0, t * 1.5); float2 i = floor(g); float2 q = fract(g) - 0.5; if (hash(i + seed) > 0.65) { float d = length(q); h.rgb += (smoothstep(0.03, 0.0, abs(d - 0.3)) + smoothstep(0.08, 0.0, length(q + 0.12))) * s * 0.6; }");
        add("Chuva", "float2 g = float2(p.x / 9.0 + p.y / 60.0, p.y / 90.0 - t * 9.0); float n = hash(floor(g) + seed); if (n > 0.9 && abs(fract(g.x) - 0.5) < 0.12) h.rgb += fract(g.y) * s * 0.6;");
        add("Confete", "float2 g = u * float2(18.0, 18.0 * res.y / res.x) - float2(0.0, t * 4.0); float2 i = floor(g); float n = hash(i + seed); float2 q = rot(fract(g) - 0.5, t * 4.0 + n * 6.0); if (n > 0.9 && abs(q.x) < 0.3 && abs(q.y) < 0.15) h.rgb = mix(h.rgb, hsv(float3(hash(i), 0.8, 1.0)), m);");
        add("Faíscas", "float2 g = u * float2(20.0, 20.0 * res.y / res.x) + float2(sin(t + u.y * 9.0), t * 5.0); float n = hash(floor(g) + seed); if (n > 0.93) h.rgb += float3(1.0, 0.5, 0.1) * smoothstep(0.3, 0.0, length(fract(g) - 0.5)) * s * 1.5;");
        add("Neve", "float k = 0.0; for (int i = 0; i < 3; i++) { float z = 10.0 + float(i) * 8.0; float2 g = u * float2(z, z * res.y / res.x) - float2(sin(t + float(i)) * 0.5, t * (1.0 + float(i) * 0.5)); float n = hash(floor(g) + seed + float(i)); if (n > 0.82) k += smoothstep(0.2, 0.05, length(fract(g) - 0.5)); } h.rgb += k * s * 0.8;");
        add("Quebra em blocos", "float2 g = floor(u * float2(10.0, 10.0 * res.y / res.x)); float2 d = float2(hash(g + seed), hash(g + seed + 4.0)) - 0.5; h = at(u + d * s * 0.15 * (0.5 + 0.5 * sin(t * 3.0))); ");

        category = "Transição";
        add("Cortina horizontal", "if (abs(c.x) < s * 0.25) h.rgb = float3(0.0);");
        add("Cortina vertical", "if (abs(c.y) < s * 0.25) h.rgb = float3(0.0);");
        add("Dissolver em blocos", "if (hash(floor(p / (res.x / 30.0)) + seed) < s * 0.5) h.rgb = float3(0.0);");
        add("Dissolver granulado", "if (hash(p + seed) < s * 0.5) h.rgb = float3(0.0);");
        add("Fade para branco", "h.rgb = mix(h.rgb, float3(1.0), clamp(s * 0.5, 0.0, 1.0));");
        add("Fade para preto", "h.rgb *= 1.0 - clamp(s * 0.5, 0.0, 1.0);");
        add("Íris circular", "if (length(c * float2(1.0, res.y / res.x)) > (1.0 - s * 0.5) * length(float2(0.5, 0.5 * res.y / res.x))) h.rgb = float3(0.0);");
        add("Limpeza linear", "if (u.x < s * 0.5) h.rgb = float3(0.0);");
        add("Limpeza radial", "if (atan(c.x, c.y) / 6.2832 + 0.5 < s * 0.5) h.rgb = float3(0.0);");
        add("Persianas", "if (fract(u.y * 10.0) < s * 0.5) h.rgb = float3(0.0);");
        add("Zoom de saída", "float k = clamp(s * 0.5, 0.0, 1.0); h = at(0.5 + rot(c, k * 3.0) / max(1.0 - k, 0.02)); h.rgb *= 1.0 - k * k;");

        java.text.Collator order = java.text.Collator.getInstance(new java.util.Locale("pt", "BR"));
        ALL.sort((a, b) -> {
            int n = order.compare(a.category, b.category);
            return n != 0 ? n : order.compare(a.name, b.name);
        });
        for (int i = 0; i < ALL.size(); i++) ALL.get(i).number = i + 1;
    }
}
