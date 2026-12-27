package com.vinicin9.afterbeto;

import android.app.AlertDialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** 1000 combinações: 10 formas x 10 cores x 10 acabamentos. */
final class ComboFx {
    private static final String[][] SHAPE = {
        {"Zoom", "u = 0.5 + c / (1.0 + 0.4 * s);"},
        {"Giro", "float a = s * 0.6; u = 0.5 + float2(c.x * cos(a) - c.y * sin(a), c.x * sin(a) + c.y * cos(a));"},
        {"Onda", "u.x += sin(u.y * 30.0 + t * 5.0) * 0.03 * s;"},
        {"Tremor", "u += float2(sin(t * 37.0 + seed), cos(t * 31.0 + seed)) * 0.03 * s;"},
        {"Espelho", "u.x = mix(u.x, 0.5 - abs(c.x), min(abs(s), 1.0));"},
        {"Lente", "u = 0.5 + c * (1.0 + dot(c, c) * s);"},
        {"Vórtice", "float a = (0.7 - length(c)) * s * 3.0; u = 0.5 + float2(c.x * cos(a) - c.y * sin(a), c.x * sin(a) + c.y * cos(a));"},
        {"Pixel", "float n = 300.0 / (1.0 + abs(s) * 5.0); u = (floor(u * n) + 0.5) / n;"},
        {"Azulejo", "u = abs(mod(c * (1.0 + abs(s) * 2.0) + 1.5, 2.0) - 1.0);"},
        {"Falha", "u.x += step(0.8, fract(sin(floor(u.y * 24.0) + floor(t * 8.0) + seed) * 437.5)) * 0.08 * s;"}
    };
    private static final String[][] COLOR = {
        {"Cinema", "o = mix(o, o * half3(1.15, 1.0, 0.82), m);"},
        {"Gelo", "o = mix(o, o * half3(0.75, 0.95, 1.3), m);"},
        {"Preto e branco", "o = mix(o, half3(g), m);"},
        {"Sépia", "o = mix(o, half3(g * 1.2, g, g * 0.75), m);"},
        {"Negativo", "o = mix(o, 1.0 - o, m);"},
        {"Vívido", "o = mix(half3(g), o, 1.0 + s);"},
        {"Contraste", "o = (o - 0.5) * (1.0 + s) + 0.5;"},
        {"Neon", "o = mix(o, abs(o - half3(at(u + 2.0 / res).rgb)) * half3(3.0, 8.0, 10.0), m);"},
        {"Pôster", "o = mix(o, floor(o * 5.0) / 4.0, m);"},
        {"Arco-íris", "o = mix(o, o * half3(0.5 + 0.5 * cos(6.283 * (u.x + t * 0.2) + float3(0.0, 2.1, 4.2))) * 1.8, m);"}
    };
    private static final String[][] FINISH = {
        {"Limpo", ""},
        {"Vinheta", "o *= 1.0 - smoothstep(0.25, 0.75, length(c)) * m;"},
        {"Grão", "o += (fract(sin(dot(p + t * 60.0, float2(12.9, 78.2))) * 43758.5) - 0.5) * 0.3 * s;"},
        {"Linhas", "o *= 1.0 - step(0.5, fract(p.y / 6.0)) * 0.4 * m;"},
        {"RGB", "o.r = mix(o.r, at(u + float2(0.02 * s, 0.0)).r, m); o.b = mix(o.b, at(u - float2(0.02 * s, 0.0)).b, m);"},
        {"Brilho", "o += max(half3(at(u + 6.0 / res).rgb) - 0.55, 0.0) * s * 1.5;"},
        {"Flash", "o += pow(max(0.0, sin(t * 8.0)), 8.0) * s;"},
        {"Desfoque", "o = mix(o, half3((at(u + 7.0 / res) + at(u - 7.0 / res)).rgb) * 0.5, m * 0.7);"},
        {"Barras", "o *= mix(1.0, step(abs(c.y), 0.38), m);"},
        {"Vazamento", "o += half3(1.0, 0.45, 0.1) * smoothstep(0.7, 0.0, length(u - float2(0.1 + 0.2 * sin(t), 0.2))) * s;"}
    };

    static String name(int i) {
        return SHAPE[i / 100][0] + " · " + COLOR[i / 10 % 10][0] + " · " + FINISH[i % 10][0];
    }

    /** Código do efeito pelo nome, ou null se não for uma combinação. */
    static String source(String name) {
        String famous = MoreFx.source(name);
        if (famous != null) return famous;
        for (int i = 0; i < 1000; i++)
            if (name(i).equals(name))
                return "uniform shader content; uniform float2 res; uniform float t; uniform float s; uniform float seed;"
                        + "half4 at(float2 u) { return content.eval(clamp(u, 0.0, 1.0) * res); }"
                        + "half4 main(float2 p) { if (s == 0.0) return content.eval(p);"
                        + "float2 u = p / res; float2 c = u - 0.5;"
                        + "{" + SHAPE[i / 100][1] + "}"
                        + "half4 h = at(u); half3 o = h.rgb; float g = dot(o, half3(0.299, 0.587, 0.114));"
                        + "float m = min(abs(s), 1.0);"
                        + COLOR[i / 10 % 10][1] + FINISH[i % 10][1]
                        + "return half4(clamp(o, 0.0, h.a), h.a); }";
        return null;
    }

    static void pick(EditorBase e, java.util.function.Consumer<String> chosen) {
        List<String> all = new ArrayList<>();
        for (int i = 0; i < 1000; i++) all.add(name(i));
        ArrayAdapter<String> adapter = new ArrayAdapter<>(e, android.R.layout.simple_list_item_1, new ArrayList<>(all));
        EditText search = new EditText(e);
        search.setHint("Buscar: zoom, neon, grão...");
        ListView list = new ListView(e);
        list.setAdapter(adapter);
        LinearLayout box = new LinearLayout(e);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(search);
        box.addView(list);
        AlertDialog d = new AlertDialog.Builder(e, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("1000 combinações").setView(box).create();
        list.setOnItemClickListener((p, v, i, id) -> {
            d.dismiss();
            chosen.accept(adapter.getItem(i));
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable text) {
                adapter.clear();
                for (String n : all)
                    if (n.toLowerCase().contains(text.toString().toLowerCase())) adapter.add(n);
            }
        });
        d.show();
    }
}
