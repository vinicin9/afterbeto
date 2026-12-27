package com.vinicin9.afterbeto;

/** Efeitos de movimento. out = {dx, dy, escala, graus, flash}. */
public enum MotionPreset {
    FX0("Tremor leve", "Agitação", 0, 0.4f, 1f),
    FX1("Tremor médio", "Agitação", 0, 0.8f, 1.2f),
    FX2("Tremor forte", "Agitação", 0, 1.4f, 1.5f),
    FX3("Terremoto", "Agitação", 0, 2.2f, 0.7f),
    FX4("Câmera na mão", "Agitação", 0, 0.6f, 0.35f),
    FX5("Nervoso", "Agitação", 0, 1f, 2.2f),
    FX6("Vibrar na horizontal", "Agitação", 1, 1f, 1.0f),
    FX7("Vibrar na vertical", "Agitação", 2, 1f, 1.0f),
    FX8("Tremor giratório", "Agitação", 3, 1f, 1.0f),
    FX9("Balanço", "Movimento", 4, 1f, 1.0f),
    FX10("Pêndulo", "Movimento", 4, 1.8f, 1.5f),
    FX11("Flutuar", "Movimento", 5, 1f, 1.0f),
    FX12("Onda", "Movimento", 5, 1.8f, 1.5f),
    FX13("Pulsar", "Movimento", 6, 1f, 1.0f),
    FX14("Batida", "Movimento", 6, 1.8f, 1.5f),
    FX15("Zoom suave", "Entrada", 7, 1f, 1f),
    FX16("Zoom impacto", "Entrada", 7, 1.8f, 1f),
    FX17("Giro", "Entrada", 8, 1f, 1f),
    FX18("Giro duplo", "Entrada", 8, 1.8f, 1f),
    FX19("Vem da esquerda", "Entrada", 9, -1f, 1f),
    FX20("Vem da direita", "Entrada", 9, 1.8f, 1f),
    FX21("Cair", "Entrada", 10, 1f, 1f),
    FX22("Subir", "Entrada", 10, -1f, 1f),
    FX23("Flash", "Entrada", 11, 1f, 1f),
    FX24("Flash forte", "Entrada", 11, 1.8f, 1f);

    public final String label, category;
    private final int kind;
    private final float amp, speed;

    MotionPreset(String label, String category, int kind, float amp, float speed) {
        this.label = label; this.category = category;
        this.kind = kind; this.amp = amp; this.speed = speed;
    }

    static MotionPreset find(String name) {
        for (MotionPreset p : values()) if (p.name().equals(name)) return p;
        return null;
    }

    public void at(int ms, float[] out) {
        float s = ms / 1000f * speed;
        float f = 1 - Math.min(1, ms / 700f);
        f = f * f;
        float a = (float) Math.sin(s * 47), b = (float) Math.cos(s * 39), w = (float) Math.sin(s * 4);
        float x = 0, y = 0, z = 1, r = 0, flash = 0;
        switch (kind) {
            case 0: x = a * .025f; y = b * .02f; r = (float) Math.sin(s * 31) * 1.5f; z = 1 + .08f * amp; x *= amp; y *= amp; r *= amp; break;
            case 1: x = a * .03f; z = 1.07f; break;
            case 2: y = a * .03f; z = 1.07f; break;
            case 3: r = a * 4; z = 1.12f; break;
            case 4: r = w * 6 * amp; z = 1.2f; break;
            case 5: y = w * .03f * amp; x = (float) Math.cos(s * 3) * .02f; z = 1.1f; break;
            case 6: z = 1 + .08f * amp * Math.abs(w); break;
            case 7: z = 1 + .5f * amp * f; break;
            case 8: r = -180 * amp * f; z = 1 + f; break;
            case 9: x = amp < 0 ? -f : f; break;
            case 10: y = amp < 0 ? f : -f; break;
            default: flash = Math.min(1, f * amp); z = 1 + .08f * f;
        }
        out[0] = x; out[1] = y; out[2] = z; out[3] = r; out[4] = flash;
    }
}
