package com.vinicin9.afterbeto;

import android.app.AlertDialog;
import android.os.Build;
import android.widget.EditText;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Camadas de ajuste: os efeitos valem para o vídeo abaixo, no intervalo de tempo da camada. */
final class AdjustLayers {
    static final List<Adjustments> LIST = new ArrayList<>();
    static List<Adjustments> CLIPS = new ArrayList<>();
    static Adjustments selected;
    static android.widget.LinearLayout strip;

    /** O próprio clipe e as camadas de ajuste ativas neste instante, na ordem de aplicação. */
    static List<Adjustments> active(Adjustments clip, int ms) {
        List<Adjustments> found = new ArrayList<>();
        found.add(clip);
        int global = Math.max(0, clip.offset) + ms;
        int index = CLIPS.indexOf(clip);
        for (Adjustments a : LIST)
            if (!a.off && global >= a.offset && global < a.offset + a.out && (index < 0 || index >= a.row))
                found.add(a);
        // As de baixo são aplicadas primeiro.
        java.util.Collections.sort(found.subList(1, found.size()), (x, y) -> y.row - x.row);
        return found;
    }

    static int local(Adjustments source, Adjustments clip, int ms) {
        return source == clip ? ms : Math.max(0, clip.offset) + ms - source.offset;
    }

    /** Tempo usado pelos keyframes do painel de efeito. */
    static int time(EditorBase e, Adjustments a) {
        int ms = e.videoView.getCurrentPosition();
        if (!LIST.contains(a)) return ms;
        return Math.max(0, Math.max(0, e.videoView.adjustments.offset) + ms - a.offset);
    }

    static void create(EditorBase e) {
        Adjustments a = new Adjustments();
        a.name = "Ajuste " + (LIST.size() + 1);
        a.offset = Math.max(0, e.videoView.adjustments.offset) + e.videoView.getCurrentPosition();
        a.out = e.videoView.getDuration() > 0 ? e.videoView.getDuration() : 3000;
        a.offset = Math.max(0, e.videoView.adjustments.offset);
        LIST.add(a);
        changed(e);
        select(e, a);
    }

    private static void changed(EditorBase e) {
        e.timelineSeekBar.requestLayout();
        e.timelineSeekBar.invalidate();
        e.refreshEffect();
    }

    private static AlertDialog.Builder dialog(EditorBase e, String title) {
        return new AlertDialog.Builder(e, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(title);
    }

    /** Seleciona a camada (ou nenhuma, com null) e mostra as ferramentas dela. */
    static void select(EditorBase e, Adjustments a) {
        selected = a;
        if (strip == null) return;
        android.view.View normal = ((android.view.ViewGroup) strip.getParent().getParent()).getChildAt(0);
        normal.setVisibility(a == null ? android.view.View.VISIBLE : android.view.View.GONE);
        ((android.view.View) strip.getParent()).setVisibility(a == null ? android.view.View.GONE : android.view.View.VISIBLE);
        e.timelineSeekBar.invalidate();
        if (a == null) return;
        if (e instanceof EditorActivity) ((EditorActivity) e).showPanel(null);
        strip.removeAllViews();
        tool(e, "✦ Efeito", () -> browse(e, a));
        tool(e, "◆ Keyframe", () -> keyframe(e, a));
        for (FxLayer f : a.fx) tool(e, "⚙ " + f.label(), () -> effect(e, a, f));
        tool(e, "✂ Dividir", () -> {
            int at = Math.max(0, e.videoView.adjustments.offset) + e.videoView.getCurrentPosition() - a.offset;
            if (at < 200 || at > a.out - 200) {
                e.message("Coloque a linha do tempo dentro da camada.");
                return;
            }
            Adjustments b = new Adjustments();
            b.name = a.name;
            b.offset = a.offset + at;
            b.out = a.out - at;
            b.row = a.row;
            b.off = a.off;
            for (FxLayer f : a.fx) b.fx.add(f.copy(at));
            a.out = at;
            LIST.add(b);
            changed(e);
            select(e, b);
        });
        tool(e, "Duplicar", () -> {
            Adjustments b = new Adjustments();
            b.name = a.name + " (cópia)";
            b.offset = a.offset + a.out;
            b.out = a.out;
            b.row = a.row;
            for (FxLayer f : a.fx) b.fx.add(f.copy(0));
            LIST.add(b);
            changed(e);
            select(e, b);
        });
        tool(e, "Renomear", () -> {
            EditText input = new EditText(e);
            input.setText(a.name);
            dialog(e, "Nome da camada").setView(input).setPositiveButton("OK", (x, w) -> {
                a.name = input.getText().toString();
                changed(e);
            }).show();
        });
        tool(e, a.off ? "Ativar" : "Desativar", () -> {
            a.off = !a.off;
            changed(e);
            select(e, a);
        });
        tool(e, "Excluir", () -> {
            LIST.remove(a);
            select(e, null);
            changed(e);
        });
        tool(e, "✕", () -> select(e, null));
    }

    private static void tool(EditorBase e, String name, Runnable action) {
        android.widget.TextView view = new android.widget.TextView(e);
        view.setText(name);
        view.setTextColor(0xFFFFFFFF);
        view.setGravity(android.view.Gravity.CENTER);
        int pad = Math.round(14 * e.getResources().getDisplayMetrics().density);
        view.setPadding(pad, 0, pad, 0);
        view.setOnClickListener(v -> action.run());
        strip.addView(view, new android.widget.LinearLayout.LayoutParams(-2, -1));
    }

    /** Cria keyframe em todos os efeitos no instante atual; se já houver, remove. */
    private static void keyframe(EditorBase e, Adjustments a) {
        if (a.fx.isEmpty()) {
            e.message("Adicione um efeito primeiro.");
            return;
        }
        int now = time(e, a);
        boolean removed = false;
        for (FxLayer f : a.fx) removed |= f.keys.keySet().removeIf(k -> Math.abs(k - now) < 100);
        if (!removed) for (FxLayer f : a.fx) f.keys.put(now, Fx.params(f, now).clone());
        e.message(removed ? "Keyframe removido." : "Keyframe criado.");
        changed(e);
    }

    private static void effect(EditorBase e, Adjustments a, FxLayer f) {
        dialog(e, f.label()).setItems(new String[]{"Editar intensidade", "Mover para cima", "Remover"}, (d, i) -> {
            if (i == 0) new FxPanel(e, a, f).show();
            else if (i == 1) {
                int at = a.fx.indexOf(f);
                if (at > 0) java.util.Collections.swap(a.fx, at, at - 1);
                changed(e);
                select(e, a);
            } else {
                a.fx.remove(f);
                changed(e);
                select(e, a);
            }
        }).show();
    }

    private static void browse(EditorBase e, Adjustments a) {
        java.util.function.Consumer<String> add = type -> {
            FxLayer f = new FxLayer(type);
            a.fx.add(f);
            changed(e);
            select(e, a);
            new FxPanel(e, a, f).show();
        };
        EffectsBrowser browser = new EffectsBrowser(e, p -> add.accept(FxLayer.MOTION + p.name()), preset -> { });
        browser.distortion = i -> add.accept(FxLayer.SHADER + Fx.NAMES[i]);
        browser.extra = name -> add.accept(FxLayer.SHADER + name);
        if (Build.VERSION.SDK_INT < 33) e.message("Os efeitos de imagem precisam do Android 13 ou mais novo.");
        browser.show();
    }

    static JSONArray save() throws Exception {
        JSONArray list = new JSONArray();
        for (Adjustments a : LIST) {
            JSONObject o = new JSONObject();
            Fx.save(o, a);
            list.put(o.put("name", a.name).put("off", a.off).put("offset", a.offset).put("out", a.out).put("row", a.row));
        }
        return list;
    }

    static void load(JSONArray list) throws Exception {
        LIST.clear();
        selected = null;
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            Adjustments a = new Adjustments();
            Fx.load(o, a);
            a.name = o.optString("name", "Ajuste");
            a.off = o.optBoolean("off");
            a.offset = o.optInt("offset");
            a.out = o.optInt("out", 3000);
            a.row = o.optInt("row");
            LIST.add(a);
        }
    }
}
