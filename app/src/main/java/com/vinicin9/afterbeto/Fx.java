package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import org.json.JSONObject;

/** Distorções (Android 13+), ajustes manuais e volume. */
final class Fx {
    static final String[] NAMES = {"Onda", "Ondulação", "Redemoinho", "Bojo", "Pinça",
            "Espelho", "Pixelar", "Glitch", "Separar RGB", "Caleidoscópio",
            "Inverter", "Preto e branco", "Posterizar", "Vinheta", "Ruído", "Brilho", "Desfoque", "Limiar",
            "Azulejos", "S_Shake", "S_BlurMoCurves"};

    private static final String SHADER =
            "uniform shader content; uniform float2 res; uniform float t; uniform float s;"
            + "uniform float seed; uniform int k;"
            + "half4 at(float2 u) { return content.eval(clamp(u, 0.0, 1.0) * res); }"
            + "half4 main(float2 p) {"
            + " if (s == 0.0) return content.eval(p);"
            + " float2 u = p / res; float2 c = u - 0.5; float r = max(length(c), 0.001);"
            + " if (k == 0) u.x += sin(u.y * 20.0 + t * 5.0 + seed) * 0.04 * s;"
            + " if (k == 1) u += c / r * sin(r * 50.0 - t * 8.0 + seed) * 0.03 * s;"
            + " if (k == 2) { float a = s * 5.0 * max(0.0, 0.7 - r);"
            + "   u = 0.5 + float2(c.x * cos(a) - c.y * sin(a), c.x * sin(a) + c.y * cos(a)); }"
            + " if (k == 3) u = 0.5 + c * (1.0 - 0.45 * s * max(0.0, 1.0 - r * 2.0));"
            + " if (k == 4) u = 0.5 + c * (1.0 + s * max(0.0, 1.0 - r * 2.0));"
            + " if (k == 5 && u.x > 0.5) u.x = 1.0 - u.x;"
            + " if (k == 6) { float n = 90.0 / (abs(s) * 1.5 + 0.2); u = (floor(u * n) + 0.5) / n; }"
            + " if (k == 7) { float h = fract(sin(floor(u.y * 18.0) * 12.9 + floor(t * 8.0) + seed) * 437.5);"
            + "   if (h > 0.6) u.x += (h - 0.8) * s * 0.5; }"
            + " if (k == 8) { float2 d = float2(0.025 * s, 0.0);"
            + "   return half4(at(u + d).r, at(u).g, at(u - d).b, 1.0); }"
            + " if (k == 9) { float g = 6.2832 / (4.0 + floor(mod(seed, 7.0)));"
            + "   float a = abs(mod(atan(c.y, c.x) + t * s * 0.3, g) - g * 0.5);"
            + "   u = 0.5 + float2(cos(a), sin(a)) * r; }"
            + " if (k == 18) u = abs(mod(c * max(0.1, 1.0 + s * 2.0) + 1.5, 2.0) - 1.0);"
            + " if (k == 19) u = 0.5 + c * (1.0 - min(abs(s), 1.0) * 0.1) + float2(sin(t * 37.0 + seed) + sin(t * 23.0), cos(t * 31.0 + seed)) * 0.02 * s;"
            + " if (k == 20) { half4 o = half4(0.0); float w = cos(t * 3.0 + seed); float a0 = 0.25 * w;"
            + "   for (int i = 0; i < 24; i++) { float q = float(i) / 23.0 - 0.5; q *= 0.5 + abs(q);"
            + "   float a = (a0 + q * 0.35) * s; float z = max(0.2, 1.0 + (0.12 * abs(w) + q * 0.22) * s);"
            + "   float2 d = c * res / z; d = float2(d.x * cos(a) - d.y * sin(a), d.x * sin(a) + d.y * cos(a));"
            + "   o += at(abs(mod(0.5 + d / res + 1.0, 2.0) - 1.0)); } return o / 24.0; }"
            + " half4 h = at(u); float g = dot(h.rgb, half3(0.299, 0.587, 0.114)); float m = min(s, 1.0);"
            + " if (k == 10) h.rgb = mix(h.rgb, 1.0 - h.rgb, m);"
            + " if (k == 11) h.rgb = mix(h.rgb, half3(g), m);"
            + " if (k == 12) { float n = max(2.0, floor(10.0 - abs(s) * 4.0)); h.rgb = floor(h.rgb * n) / n; }"
            + " if (k == 13) h.rgb *= 1.0 - m * smoothstep(0.25, 0.75, r);"
            + " if (k == 14) h.rgb += (fract(sin(dot(p + t * 37.0 + seed, float2(12.9, 78.2))) * 43758.5) - 0.5) * s * 0.5;"
            + " if (k == 15) h.rgb *= 1.0 + s * 0.6;"
            + " if (k == 16) { h = half4(0.0); for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++)"
            + "   h += at(u + float2(float(x), float(y)) * 0.005 * s) / 25.0; }"
            + " if (k == 17) h.rgb = mix(h.rgb, half3(step(0.5, g)), m);"
            + " return h; }";

    private static RenderEffect effect(int k, float w, float h, float t, float s, float seed) {
        RuntimeShader shader = new RuntimeShader(SHADER);
        shader.setFloatUniform("res", w, h);
        shader.setFloatUniform("t", t);
        shader.setFloatUniform("s", s);
        shader.setFloatUniform("seed", seed);
        shader.setIntUniform("k", k);
        return RenderEffect.createRuntimeShaderEffect(shader, "content");
    }

    static RenderEffect ae(AeEffects.Effect e, float w, float h, float t, float s, float seed) {
        return ae(AeEffects.source(e), w, h, t, s, seed);
    }

    static RenderEffect ae(String source, float w, float h, float t, float s, float seed) {
        try {
            RuntimeShader shader = new RuntimeShader(source);
            shader.setFloatUniform("res", w, h);
            shader.setFloatUniform("t", t);
            shader.setFloatUniform("s", s);
            shader.setFloatUniform("seed", seed);
            return RenderEffect.createRuntimeShaderEffect(shader, "content");
        } catch (IllegalArgumentException error) {
            android.util.Log.w("Fx", error);
            return null;
        }
    }

    static void distort(View view, Adjustments a, int ms) {
        if (Build.VERSION.SDK_INT < 33 || view == null || view.getWidth() == 0) return;
        StringBuilder key = new StringBuilder();
        RenderEffect chain = null;
        for (Adjustments src : AdjustLayers.active(a, ms)) for (FxLayer f : src.fx) {
            int k = java.util.Arrays.asList(NAMES).indexOf(f.label());
            AeEffects.Effect ae = k < 0 ? f.effect() : null;
            String combo = k < 0 && ae == null ? ComboFx.source(f.label()) : null;
            if (!f.type.startsWith(FxLayer.SHADER) || (k < 0 && ae == null && combo == null)) continue;
            int at = AdjustLayers.local(src, a, ms);
            float[] v = params(f, at);
            if (v[0] == 0) continue;
            key.append(f.label()).append(' ').append(ms).append(' ').append(java.util.Arrays.toString(v)).append(view.getWidth());
            RenderEffect next = k >= 0 ? effect(k, view.getWidth(), view.getHeight(), at / 1000f * v[1], v[0], v[2])
                    : ae(combo != null ? combo : AeEffects.source(ae), view.getWidth(), view.getHeight(), at / 1000f * v[1], v[0], v[2]);
            if (next == null) continue;
            chain = chain == null ? next : RenderEffect.createChainEffect(next, chain);
        }
        String tag = key.length() == 0 ? null : key.toString();
        if (tag == null ? view.getTag() == null : tag.equals(view.getTag())) return;
        view.setTag(tag);
        view.setRenderEffect(chain);
    }

    static void thumb(View view, int k) {
        if (Build.VERSION.SDK_INT < 33) return;
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r > l && b > t) v.setRenderEffect(effect(k, r - l, b - t, 0.4f, 1.2f, 2));
        });
    }

    static void motion(Adjustments a, int ms, float[] m) {
        for (Adjustments src : AdjustLayers.active(a, ms)) for (FxLayer f : src.fx) {
            MotionPreset p = f.motion();
            if (p == null) continue;
            int at = AdjustLayers.local(src, a, ms);
            float[] v = params(f, at), n = {0, 0, 1, 0, 0};
            int shift = p.category.equals("Entrada") ? 0 : (int) (v[2] * 137);
            p.at((int) (at * v[1]) + shift, n);
            m[0] += n[0] * v[0];
            m[1] += n[1] * v[0];
            m[2] *= Math.max(0.05f, 1 + (n[2] - 1) * v[0]);
            m[3] += n[3] * v[0];
            m[4] = Math.max(0, Math.min(1, m[4] + n[4] * v[0]));
        }
    }

    static void add(EditorBase editor, String type) {
        FxLayer f = new FxLayer(type);
        editor.videoView.adjustments.fx.add(f);
        editor.refreshEffect();
        new FxPanel(editor, editor.videoView.adjustments, f).show();
    }

    static void migrate(Adjustments a) {
        if (a.motion != null) a.fx.add(new FxLayer(FxLayer.MOTION + a.motion));
        if (a.dist >= 0) a.fx.add(new FxLayer(FxLayer.SHADER + NAMES[a.dist]));
        for (FxLayer f : a.fx) { f.force = a.force; f.rate = a.rate; }
        a.motion = null;
        a.dist = -1;
    }

    static void browse(EditorBase editor, EffectsBrowser browser) {
        browser.extra = name -> {
            if (editor.videoUri == null) editor.message("Selecione um clipe primeiro.");
            else if (Build.VERSION.SDK_INT < 33) editor.message("Este efeito precisa do Android 13 ou mais novo.");
            else add(editor, FxLayer.SHADER + name);
        };
        browser.distortion = i -> {
            if (editor.videoUri == null) {
                editor.message("Selecione um clipe primeiro.");
            } else if (Build.VERSION.SDK_INT < 33) {
                editor.message("Distorção precisa do Android 13 ou mais novo.");
            } else {
                add(editor, FxLayer.SHADER + NAMES[i]);
            }
        };
        Adjustments a = editor.videoUri == null ? null : editor.videoView.adjustments;
        String color = editor.videoUri == null ? null : EditorBase.clipEffects.get(editor.videoUri.toString());
        if (a == null || (a.fx.isEmpty() && color == null)) browser.show();
        else used(editor, a, color, browser);
    }

    private static void used(EditorBase editor, Adjustments a, String color, EffectsBrowser browser) {
        android.app.Dialog d = new android.app.Dialog(editor);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout list = new LinearLayout(editor);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(24, 16, 24, 24);
        list.addView(item(editor, "Efeitos          + Efeito", 0xFF00E58A, () -> { d.dismiss(); browser.show(); }));
        for (FxLayer fl : a.fx) row(editor, list, fl.label(),
                () -> { d.dismiss(); new FxPanel(editor, a, fl).show(); },
                () -> { a.fx.remove(fl); d.dismiss(); editor.refreshEffect(); });
        if (color != null) row(editor, list, color, () -> { }, () -> { d.dismiss(); editor.clearEffect(); });
        d.setContentView(list);
        d.show();
        d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF14282E));
        d.getWindow().setGravity(android.view.Gravity.BOTTOM);
        d.getWindow().setLayout(-1, -2);
    }

    private static TextView item(Activity activity, String text, int color, Runnable action) {
        TextView view = new TextView(activity);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(15);
        view.setPadding(24, 36, 24, 36);
        view.setOnClickListener(v -> action.run());
        Icons.press(view);
        return view;
    }

    private static void row(Activity activity, LinearLayout list, String name, Runnable open, Runnable remove) {
        LinearLayout line = new LinearLayout(activity);
        line.addView(item(activity, name, -1, open), new LinearLayout.LayoutParams(0, -2, 1));
        line.addView(item(activity, "Remover", 0xFFFF6B6B, remove));
        list.addView(line);
    }

    /** {força, velocidade, seed} no instante ms, interpolando os keyframes. */
    static float[] params(FxLayer a, int ms) {
        float[] base = {a.force, a.rate, a.seed};
        if (a.keys.isEmpty()) return base;
        java.util.Map.Entry<Integer, float[]> x = a.keys.floorEntry(ms), y = a.keys.ceilingEntry(ms);
        if (x == null) return y.getValue().clone();
        if (y == null || x.getKey().equals(y.getKey())) return x.getValue().clone();
        float t = Adjustments.ease(a.curve, (ms - x.getKey()) / (float) (y.getKey() - x.getKey()));
        for (int i = 0; i < 3; i++) base[i] = x.getValue()[i] + (y.getValue()[i] - x.getValue()[i]) * t;
        return base;
    }

    static void cut(Adjustments from, Adjustments to, int p) {
        java.util.List<FxLayer> moved = new java.util.ArrayList<>();
        for (FxLayer f : from.fx) moved.add(f.copy(p));
        to.fx.clear();
        to.fx.addAll(moved);
    }

    interface Change { void set(int value); }

    private static void slider(LinearLayout box, String name, int max, int now, Change change) {
        TextView label = new TextView(box.getContext());
        label.setText(name + ": " + now);
        SeekBar bar = new SeekBar(box.getContext());
        bar.setMax(max);
        bar.setProgress(now);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int value, boolean user) {
                label.setText(name + ": " + value);
                change.set(value);
            }
            public void onStartTrackingTouch(SeekBar b) { }
            public void onStopTrackingTouch(SeekBar b) { }
        });
        box.addView(label);
        box.addView(bar);
    }

    private static AlertDialog.Builder dialog(Activity activity, String title, LinearLayout box) {
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(48, 24, 48, 0);
        return new AlertDialog.Builder(box.getContext()).setTitle(title).setView(box)
                .setPositiveButton("OK", null);
    }

    private static LinearLayout dark(Activity activity) {
        return new LinearLayout(new android.view.ContextThemeWrapper(activity,
                android.R.style.Theme_DeviceDefault_Dialog_Alert));
    }

    static void volume(Activity activity, Adjustments a, Runnable apply) {
        LinearLayout box = dark(activity);
        slider(box, "Volume", 100, Math.round(a.volume * 100), v -> {
            a.volume = v / 100f;
            apply.run();
        });
        dialog(activity, "Som do clipe", box)
                .setNegativeButton("Mudo", (d, i) -> { a.volume = 0; apply.run(); })
                .setNeutralButton("Ligar som", (d, i) -> { a.volume = 1; apply.run(); })
                .show();
    }

    static void save(JSONObject o, Adjustments a) throws Exception {
        o.put("dist", a.dist).put("force", a.force).put("rate", a.rate)
                .put("seed", a.seed).put("volume", a.volume).put("locked", a.locked);
        org.json.JSONArray list = new org.json.JSONArray();
        for (FxLayer f : a.fx) {
            JSONObject keys = new JSONObject();
            for (java.util.Map.Entry<Integer, float[]> e : f.keys.entrySet())
                keys.put(String.valueOf(e.getKey()), ProjectSession.array(e.getValue()));
            list.put(new JSONObject().put("type", f.type).put("force", f.force).put("rate", f.rate)
                    .put("seed", f.seed).put("keys", keys).put("curve", ProjectSession.array(f.curve)));
        }
        o.put("fx", list);
    }

    static void load(JSONObject o, Adjustments a) {
        a.dist = o.optInt("dist", -1);
        a.force = (float) o.optDouble("force", 1);
        a.rate = (float) o.optDouble("rate", 1);
        a.seed = (float) o.optDouble("seed", 0);
        a.volume = (float) o.optDouble("volume", 1);
        a.locked = o.optBoolean("locked");
        a.fx.clear();
        org.json.JSONArray list = o.optJSONArray("fx");
        for (int n = 0; list != null && n < list.length(); n++) {
            JSONObject j = list.optJSONObject(n);
            FxLayer f = new FxLayer(j.optString("type"));
            f.force = (float) j.optDouble("force", 0);
            f.rate = (float) j.optDouble("rate", 0);
            f.seed = (float) j.optDouble("seed", 0);
            JSONObject keys = j.optJSONObject("keys");
            for (java.util.Iterator<String> it = keys == null ? null : keys.keys(); it != null && it.hasNext(); ) {
                String time = it.next();
                org.json.JSONArray v = keys.optJSONArray(time);
                f.keys.put(Integer.parseInt(time), new float[]{(float) v.optDouble(0), (float) v.optDouble(1), (float) v.optDouble(2)});
            }
            org.json.JSONArray c = j.optJSONArray("curve");
            for (int i = 0; c != null && i < 4; i++) f.curve[i] = (float) c.optDouble(i);
            a.fx.add(f);
        }
    }
}
