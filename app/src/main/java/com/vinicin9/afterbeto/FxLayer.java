package com.vinicin9.afterbeto;

import java.util.Map;
import java.util.TreeMap;

/** Um efeito aplicado numa camada, com controles, keyframes e curva só dele. */
final class FxLayer {
    static final String MOTION = "m:", SHADER = "s:";

    final String type;
    float force = 0, rate = 0, seed = 0;
    final TreeMap<Integer, float[]> keys = new TreeMap<>();
    final float[] curve = {0.42f, 0f, 0.58f, 1f};
    /** RuntimeShader já compilado (Object para não exigir Android 13 na carga da classe). */
    Object shader;

    FxLayer(String type) { this.type = type; }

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
    FxLayer copy(int p) {
        FxLayer n = new FxLayer(type);
        n.force = force;
        n.rate = rate;
        n.seed = seed;
        for (Map.Entry<Integer, float[]> e : keys.entrySet()) n.keys.put(e.getKey() - p, e.getValue().clone());
        System.arraycopy(curve, 0, n.curve, 0, 4);
        return n;
    }
}
