package com.vinicin9.afterbeto;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class Clips {
    // mode 0: apaga o começo, 1: divide em dois, 2: apaga o final. p é o tempo dentro do clipe.
    public static boolean cut(List<String> layers, List<Integer> durations, int i, int p, int mode) {
        if (i < 0 || i >= layers.size()) return false;
        int length = durations.get(i);
        Adjustments a = Adjustments.of(layers.get(i));
        if (mode == 2 && p > length && a.source > a.in + length) {
            a.out = Math.min(a.in + p, a.source);
            durations.set(i, a.out - a.in);
            return true;
        }
        if (mode == 0 && p < 0 && a.in > 0) {
            int d = Math.min(-p, a.in);
            a.in -= d;
            a.offset = Math.max(0, a.offset - d);
            shift(a, -d);
            Fx.cut(a, a, -d);
            TransformPanel.cut(layers.get(i), layers.get(i), -d, 0);
            durations.set(i, length + d);
            return true;
        }
        if (p < 200 || p > length - 200) return false;
        if (mode == 0) {
            a.in += p;
            a.offset = Math.max(0, a.offset) + p;
            shift(a, p);
            Fx.cut(a, a, p);
            TransformPanel.cut(layers.get(i), layers.get(i), p, 0);
            durations.set(i, length - p);
            return true;
        }
        if (mode == 1) {
            String key = layers.get(i).split("#")[0] + "#" + System.nanoTime();
            Adjustments b = Adjustments.of(key);
            System.arraycopy(a.values, 0, b.values, 0, a.values.length);
            System.arraycopy(a.curve, 0, b.curve, 0, 4);
            b.keys.putAll(a.keys);
            shift(b, p);
            b.speed = a.speed;
            b.fill = a.fill;
            b.fillAmount = a.fillAmount;
            b.in = a.in + p;
            b.out = a.in + length;
            b.offset = Math.max(0, a.offset) + p;
            b.motion = a.motion;
            Fx.cut(a, b, p);
            b.dist = a.dist;
            b.force = a.force;
            b.rate = a.rate;
            b.seed = a.seed;
            b.volume = a.volume;
            TransformPanel.cut(layers.get(i), key, p, 1);
            layers.add(i + 1, key);
            durations.add(i + 1, length - p);
        }
        a.out = a.in + p;
        durations.set(i, p);
        return true;
    }

    private static void shift(Adjustments a, int p) {
        TreeMap<Integer, float[]> moved = new TreeMap<>();
        for (Map.Entry<Integer, float[]> e : a.keys.entrySet()) {
            moved.put(e.getKey() - p, e.getValue().clone());
        }
        a.keys.clear();
        a.keys.putAll(moved);
    }
}
