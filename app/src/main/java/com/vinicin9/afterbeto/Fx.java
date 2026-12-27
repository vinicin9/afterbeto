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
            "Espelho", "Pixelar", "Glitch", "Separar RGB", "Caleidoscópio"};

    private static final String SHADER =
            "uniform shader content; uniform float2 res; uniform float t; uniform float s;"
            + "uniform float seed; uniform int k;"
            + "half4 at(float2 u) { return content.eval(clamp(u, 0.0, 1.0) * res); }"
            + "half4 main(float2 p) {"
            + " float2 u = p / res; float2 c = u - 0.5; float r = max(length(c), 0.001);"
            + " if (k == 0) u.x += sin(u.y * 20.0 + t * 5.0 + seed) * 0.04 * s;"
            + " if (k == 1) u += c / r * sin(r * 50.0 - t * 8.0 + seed) * 0.03 * s;"
            + " if (k == 2) { float a = s * 5.0 * max(0.0, 0.7 - r);"
            + "   u = 0.5 + float2(c.x * cos(a) - c.y * sin(a), c.x * sin(a) + c.y * cos(a)); }"
            + " if (k == 3) u = 0.5 + c * (1.0 - 0.45 * s * max(0.0, 1.0 - r * 2.0));"
            + " if (k == 4) u = 0.5 + c * (1.0 + s * max(0.0, 1.0 - r * 2.0));"
            + " if (k == 5 && u.x > 0.5) u.x = 1.0 - u.x;"
            + " if (k == 6) { float n = 90.0 / (s * 1.5 + 0.2); u = (floor(u * n) + 0.5) / n; }"
            + " if (k == 7) { float h = fract(sin(floor(u.y * 18.0) * 12.9 + floor(t * 8.0) + seed) * 437.5);"
            + "   if (h > 0.6) u.x += (h - 0.8) * s * 0.5; }"
            + " if (k == 8) { float2 d = float2(0.025 * s, 0.0);"
            + "   return half4(at(u + d).r, at(u).g, at(u - d).b, 1.0); }"
            + " if (k == 9) { float g = 6.2832 / (4.0 + floor(mod(seed, 7.0)));"
            + "   float a = abs(mod(atan(c.y, c.x) + t * s * 0.3, g) - g * 0.5);"
            + "   u = 0.5 + float2(cos(a), sin(a)) * r; }"
            + " return at(u); }";

    private static RenderEffect effect(int k, float w, float h, float t, float s, float seed) {
        RuntimeShader shader = new RuntimeShader(SHADER);
        shader.setFloatUniform("res", w, h);
        shader.setFloatUniform("t", t);
        shader.setFloatUniform("s", s);
        shader.setFloatUniform("seed", seed);
        shader.setIntUniform("k", k);
        return RenderEffect.createRuntimeShaderEffect(shader, "content");
    }

    static void distort(View view, Adjustments a, int ms) {
        if (Build.VERSION.SDK_INT < 33 || view == null || view.getWidth() == 0) return;
        String key = a.dist < 0 ? null
                : a.dist + " " + ms + " " + a.force + " " + a.rate + " " + a.seed + " " + view.getWidth();
        if (key == null ? view.getTag() == null : key.equals(view.getTag())) return;
        view.setTag(key);
        view.setRenderEffect(key == null ? null : effect(a.dist, view.getWidth(), view.getHeight(),
                ms / 1000f * a.rate, a.force, a.seed));
    }

    static void thumb(View view, int k) {
        if (Build.VERSION.SDK_INT < 33) return;
        view.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r > l && b > t) v.setRenderEffect(effect(k, r - l, b - t, 0.4f, 1.2f, 2));
        });
    }

    static void motion(MotionPreset p, Adjustments a, int ms, float[] m) {
        int shift = p.category.equals("Entrada") ? 0 : (int) a.seed * 137;
        p.at((int) (ms * a.rate) + shift, m);
        m[0] *= a.force;
        m[1] *= a.force;
        m[2] = Math.max(0.05f, 1 + (m[2] - 1) * a.force);
        m[3] *= a.force;
        m[4] = Math.min(1, m[4] * a.force);
    }

    static void browse(EditorBase editor, EffectsBrowser browser) {
        browser.distortion = i -> {
            if (editor.videoUri == null) {
                editor.message("Selecione um clipe primeiro.");
            } else if (Build.VERSION.SDK_INT < 33) {
                editor.message("Distorção precisa do Android 13 ou mais novo.");
            } else {
                editor.videoView.adjustments.dist = i;
                controls(editor, editor.videoView.adjustments);
            }
        };
        browser.show();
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

    static void controls(Activity activity, Adjustments a) {
        LinearLayout box = dark(activity);
        slider(box, "Força", 200, Math.round(a.force * 100), v -> a.force = v / 100f);
        slider(box, "Velocidade", 300, Math.round(a.rate * 100), v -> a.rate = v / 100f);
        slider(box, "Seed", 100, Math.round(a.seed), v -> a.seed = v);
        dialog(activity, "Ajustes do efeito", box).show();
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
                .put("seed", a.seed).put("volume", a.volume);
    }

    static void load(JSONObject o, Adjustments a) {
        a.dist = o.optInt("dist", -1);
        a.force = (float) o.optDouble("force", 1);
        a.rate = (float) o.optDouble("rate", 1);
        a.seed = (float) o.optDouble("seed", 0);
        a.volume = (float) o.optDouble("volume", 1);
    }
}
