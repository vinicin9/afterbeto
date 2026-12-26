package com.vinicin9.afterbeto;

/** Presets de movimento. t vai de 0 a 1. */
public enum MotionPreset {
    SHAKE("Shake"), IMPACT("Impacto"), ZOOM_IN("Zoom in"),
    SPIN("Giro"), SLIDE("Deslizar"), FLASH("Flash");

    public final String label;

    MotionPreset(String label) { this.label = label; }

    /** out = {dx, dy (fração do tamanho), escala, rotação em graus, flash 0..1} */
    public void sample(float t, float[] out) {
        float dx = 0, dy = 0, scale = 1, rot = 0, flash = 0;
        float fade = 1 - t;
        switch (this) {
            case SHAKE:
                dx = (float) Math.sin(t * 50) * 0.04f * fade;
                dy = (float) Math.cos(t * 37) * 0.03f * fade;
                rot = (float) Math.sin(t * 29) * 3f * fade;
                scale = 1.1f;
                break;
            case IMPACT:
                scale = 1 + 0.45f * fade * fade * fade;
                dy = (float) Math.sin(t * 60) * 0.025f * fade * fade;
                break;
            case ZOOM_IN:
                scale = 1 + 0.35f * t;
                break;
            case SPIN:
                rot = -180 * fade;
                scale = 1 + fade;
                break;
            case SLIDE:
                dx = fade;
                break;
            case FLASH:
                flash = fade * fade;
                scale = 1 + 0.08f * fade;
                break;
        }
        out[0] = dx;
        out[1] = dy;
        out[2] = scale;
        out[3] = rot;
        out[4] = flash;
    }
}
