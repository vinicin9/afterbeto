package com.vinicin9.afterbeto;

import java.util.ArrayList;
import java.util.Collections;

/** Transformações animáveis (posição, zoom, rotação, opacidade) com keyframes, estilo After Effects. */
final class Keyframes {
    private Keyframes() { }

    static final int POS_X = 0, POS_Y = 1, SCALE = 2, ROT = 3, OPACITY = 4;
    static final int COUNT = 5;
    static final String[] NAMES = {"Posição X", "Posição Y", "Zoom", "Rotação", "Opacidade"};
    static final String[] UNITS = {"%", "%", "%", "°", "%"};
    static final float[] DEFAULTS = {0f, 0f, 100f, 0f, 100f};
    static final float[] MIN = {-100f, -100f, 10f, -360f, 0f};
    static final float[] MAX = {100f, 100f, 400f, 360f, 100f};

    /** Um keyframe. O tempo é medido no arquivo de origem, então dividir/mover o clipe não o desloca. */
    static final class Key {
        final long t;
        final float v;
        Key(long t, float v) { this.t = t; this.v = v; }
    }

    /** Uma propriedade: valor fixo (base) ou animada por keyframes. */
    static final class Prop {
        float base;
        final ArrayList<Key> keys = new ArrayList<>();

        Prop(float base) { this.base = base; }

        boolean animated() { return !keys.isEmpty(); }

        float valueAt(long t, boolean smooth) {
            int n = keys.size();
            if (n == 0) return base;
            if (n == 1 || t <= keys.get(0).t) return keys.get(0).v;
            Key last = keys.get(n - 1);
            if (t >= last.t) return last.v;
            for (int i = 0; i < n - 1; i++) {
                Key a = keys.get(i), b = keys.get(i + 1);
                if (t >= a.t && t <= b.t) {
                    float f = (t - a.t) / (float) (b.t - a.t);
                    if (smooth) f = f * f * (3f - 2f * f);
                    return a.v + (b.v - a.v) * f;
                }
            }
            return last.v;
        }

        int indexNear(long t) {
            for (int i = 0; i < keys.size(); i++) {
                if (Math.abs(keys.get(i).t - t) < 50) return i;
            }
            return -1;
        }

        boolean hasKeyNear(long t) { return indexNear(t) >= 0; }

        /** Cria ou atualiza o keyframe em t. Retorna true se criou um novo. */
        boolean setKey(long t, float v) {
            int i = indexNear(t);
            if (i >= 0) {
                keys.set(i, new Key(keys.get(i).t, v));
                return false;
            }
            keys.add(new Key(t, v));
            Collections.sort(keys, (a, b) -> Long.compare(a.t, b.t));
            return true;
        }

        void removeKeyNear(long t) {
            int i = indexNear(t);
            if (i >= 0) keys.remove(i);
        }
    }

    /** Todas as propriedades de um clipe. */
    static final class Transform {
        final Prop[] p = new Prop[COUNT];
        boolean smooth = true;

        Transform() {
            for (int i = 0; i < COUNT; i++) p[i] = new Prop(DEFAULTS[i]);
        }

        float get(int i, long t) { return p[i].valueAt(t, smooth); }

        Transform copy() {
            Transform n = new Transform();
            n.smooth = smooth;
            for (int i = 0; i < COUNT; i++) {
                n.p[i].base = p[i].base;
                n.p[i].keys.addAll(p[i].keys);
            }
            return n;
        }
    }
}
