package com.vinicin9.afterbeto;

import java.util.Map;
import java.util.TreeMap;

/** Um efeito aplicado numa camada, com controles, keyframes e curva só dele. */
final class FxLayer {
    static final String MOTION = "m:", SHADER = "s:";

    final String type;
    final float[] p;
    final TreeMap<Integer, float[]> keys = new TreeMap<>();
    final float[] curve = {0.42f, 0f, 0.58f, 1f};
    /** RuntimeShader já compilado (Object para não exigir Android 13 na carga da classe). */
    Object shader;

    FxLayer(String type) {
        this.type = type;
        p = blur() ? new float[]{1, 0, 0, 0, 0.5f, 0.5f, 1} : new float[]{0, 0, 0, 0, 1};
    }

    boolean blur() { return type.equals(SHADER + "S_BlurMoCurves"); }

    String[] names() {
        if (blur()) return new String[]{"Z Dist", "Rotate", "Shift X", "Shift Y", "Centro X", "Centro Y", "Desfoque"};
        if (type.startsWith(MOTION)) return new String[]{"Magnitude", "Frequência", "Seed"};
        return new String[]{"Magnitude", "Frequência", "Seed", "Fase", "Mix"};
    }

    float max(int i) { return blur() && i == 1 ? 360 : 10; }

    MotionPreset motion() {
        return type.startsWith(MOTION) ? MotionPreset.find(type.substring(2)) : null;
    }

    AeEffects.Effect effect() {
        return type.startsWith(SHADER) ? AeEffects.find(type.substring(2)) : null;
    }

    String label() {
        MotionPreset m = motion();
        if (m != null) return m.label;
        AeEffects.Effect e = effect();
        return e != null ? e.name : type.substring(2);
    }

    /** Cópia com os keyframes deslocados (p ms para trás). */
    FxLayer copy(int back) {
        FxLayer n = new FxLayer(type);
        System.arraycopy(p, 0, n.p, 0, p.length);
        for (Map.Entry<Integer, float[]> e : keys.entrySet()) n.keys.put(e.getKey() - back, e.getValue().clone());
        System.arraycopy(curve, 0, n.curve, 0, 4);
        return n;
    }
}
