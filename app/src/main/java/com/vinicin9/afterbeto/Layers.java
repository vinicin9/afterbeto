package com.vinicin9.afterbeto;

import android.app.AlertDialog;

/** Menu de camada: selecionar, duplicar, copiar, colar e trancar. */
final class Layers {
    private static String copied;

    static void menu(EditorBase e) {
        if (e.videoUri == null) {
            e.message("Selecione um clipe primeiro.");
            return;
        }
        String key = e.videoUri.toString();
        Adjustments a = Adjustments.of(key);
        String[] items = {"Selecionar todas as camadas", "Duplicar camada", "Copiar camada",
                "Colar camada", "Colar estilo", a.locked ? "Destrancar camada" : "Trancar camada",
                "Nova camada de ajuste"};
        new AlertDialog.Builder(e, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setItems(items, (d, i) -> {
                    if (i == 6) AdjustLayers.create(e);
                    else if (i == 0) {
                        e.timelineSeekBar.all = true;
                        e.timelineSeekBar.invalidate();
                    } else if (i == 1) add(e, key);
                    else if (i == 2) {
                        copied = key;
                        e.message("Camada copiada.");
                    } else if (i == 5) {
                        a.locked = !a.locked;
                        e.message(a.locked ? "Camada trancada." : "Camada destrancada.");
                    } else if (copied == null) e.message("Copie uma camada primeiro.");
                    else if (i == 3) add(e, copied);
                    else {
                        style(copied, key);
                        e.refreshEffect();
                    }
                }).show();
    }

    private static void style(String from, String to) {
        Adjustments a = Adjustments.of(from), b = Adjustments.of(to);
        System.arraycopy(a.values, 0, b.values, 0, a.values.length);
        for (FxLayer f : a.fx) b.fx.add(f.copy(0));
        b.force = a.force;
        b.rate = a.rate;
        b.seed = a.seed;
        b.fill = a.fill;
        b.fillAmount = a.fillAmount;
        Fx.cut(a, b, 0);
        String color = EditorBase.clipEffects.get(from);
        if (color != null) EditorBase.clipEffects.put(to, color);
    }

    private static void add(EditorBase e, String from) {
        String key = from.split("#")[0] + "#" + System.nanoTime();
        Adjustments a = Adjustments.of(from), b = Adjustments.of(key);
        style(from, key);
        b.in = a.in;
        b.out = a.out;
        b.source = a.source;
        b.speed = a.speed;
        b.volume = a.volume;
        b.keys.putAll(a.keys);
        TransformPanel.cut(from, key, 0, 1);
        int length = (a.out > 0 ? a.out : a.source) - a.in;
        b.offset = e.total();
        e.layers.add(key);
        e.durations.add(length);
        e.open(e.layers.size() - 1, 0, false);
    }
}
