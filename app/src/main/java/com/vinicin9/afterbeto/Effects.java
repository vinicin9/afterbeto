
package com.vinicin9.afterbeto;

import android.graphics.Color;
import android.graphics.ColorMatrix;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * After Beto
 * Biblioteca de efeitos e presets de cores.
 */
public final class Effects {

    private Effects() {}

    public static class Preset {

        public final String name;
        public final String category;
        public final ColorMatrix matrix;
        public final int overlayColor;
        public final float intensity;

        public Preset(
                String name,
                String category,
                ColorMatrix matrix,
                int overlayColor,
                float intensity
        ) {
            this.name = name;
            this.category = category;
            this.matrix = new ColorMatrix(matrix);
            this.overlayColor = overlayColor;
            this.intensity = intensity;
        }
    }

    private static final List<Preset> PRESETS = new ArrayList<>();

    static {

        // ORIGINAL
        add("Original", "Básicos", identity(), Color.TRANSPARENT, 1f);

        // CINEMATOGRÁFICOS
        add("Cinematic", "Cinema", cinematic(), 0x22001835, 1f);
        add("Teal Orange", "Cinema", tealOrange(), 0x18007888, 1f);
        add("Dark Movie", "Cinema", contrast(1.3f, 0.85f), 0x44000015, 1f);
        add("Film Look", "Cinema", contrast(1.12f, 0.95f), 0x18D6A36A, 1f);

        // VINTAGE
        add("Vintage", "Vintage", vintage(), 0x22C58A45, 1f);
        add("Retro", "Vintage", retro(), 0x33A85C32, 1f);
        add("Old Film", "Vintage", contrast(0.9f, 1.08f), 0x228A673F, 1f);
        add("Sepia", "Vintage", sepia(), 0x00000000, 1f);

        // CORES
        add("Black & White", "Preto e branco", grayscale(), 0x00000000, 1f);
        add("Cold", "Cores", cold(), 0x00000000, 1f);
        add("Warm", "Cores", warm(), 0x00000000, 1f);
        add("Vibrant", "Cores", saturation(1.7f), 0x00000000, 1f);
        add("Soft", "Cores", saturation(0.65f), 0x00000000, 1f);
        add("Fade", "Cores", fade(), 0x00000000, 1f);
        add("High Contrast", "Cores", contrast(1.5f, 0.9f), 0x00000000, 1f);

        // ESTÉTICOS
        add("Purple", "Estético", purple(), 0x220066AA, 1f);
        add("Dream", "Estético", dream(), 0x22FF99CC, 1f);
        add("Golden", "Estético", warm(), 0x33FFD080, 1f);
        add("Neon", "Estético", saturation(1.9f), 0x220066FF, 1f);
        add("Blue Film", "Estético", cold(), 0x22003388, 1f);
        add("Dark Mood", "Estético", contrast(1.4f, 0.75f), 0x44000000, 1f);

        // LUZ
        add("Bright", "Luz", brightness(35f), 0x00000000, 1f);
        add("Dark", "Luz", brightness(-35f), 0x00000000, 1f);
        add("Matte", "Luz", fade(), 0x00000000, 1f);
        add("Glow", "Luz", brightness(18f), 0x22FFFFFF, 1f);
    }

    private static void add(
            String name,
            String category,
            ColorMatrix matrix,
            int overlay,
            float intensity
    ) {
        PRESETS.add(
                new Preset(
                        name,
                        category,
                        matrix,
                        overlay,
                        intensity
                )
        );
    }

    public static List<Preset> getAll() {
        return Collections.unmodifiableList(PRESETS);
    }

    public static List<Preset> getByCategory(String category) {

        List<Preset> result = new ArrayList<>();

        for (Preset preset : PRESETS) {
            if (preset.category.equalsIgnoreCase(category)) {
                result.add(preset);
            }
        }

        return result;
    }

    public static Preset getByName(String name) {

        for (Preset preset : PRESETS) {
            if (preset.name.equalsIgnoreCase(name)) {
                return preset;
            }
        }

        return PRESETS.get(0);
    }

    public static ColorMatrix getMatrix(String name) {
        return new ColorMatrix(getByName(name).matrix);
    }

    public static ColorMatrix withIntensity(
            Preset preset,
            float intensity
    ) {

        float amount = Math.max(0f, Math.min(1f, intensity));

        ColorMatrix result = new ColorMatrix();

        result.setConcat(
                interpolate(identity(), preset.matrix, amount),
                identity()
        );

        return result;
    }

    private static ColorMatrix interpolate(
            ColorMatrix original,
            ColorMatrix effect,
            float amount
    ) {

        float[] a = new float[20];
        float[] b = new float[20];
        float[] output = new float[20];

        original.getArray(a);
        effect.getArray(b);

        for (int i = 0; i < 20; i++) {
            output[i] = a[i] + (b[i] - a[i]) * amount;
        }

        ColorMatrix matrix = new ColorMatrix();
        matrix.set(output);

        return matrix;
    }

    private static ColorMatrix identity() {
        return new ColorMatrix();
    }

    private static ColorMatrix grayscale() {

        return new ColorMatrix(new float[]{
                0.299f, 0.587f, 0.114f, 0, 0,
                0.299f, 0.587f, 0.114f, 0, 0,
                0.299f, 0.587f, 0.114f, 0, 0,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix sepia() {

        return new ColorMatrix(new float[]{
                0.393f, 0.769f, 0.189f, 0, 0,
                0.349f, 0.686f, 0.168f, 0, 0,
                0.272f, 0.534f, 0.131f, 0, 0,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix saturation(float value) {

        ColorMatrix matrix = new ColorMatrix();
        matrix.setSaturation(value);

        return matrix;
    }

    private static ColorMatrix brightness(float value) {

        return new ColorMatrix(new float[]{
                1, 0, 0, 0, value,
                0, 1, 0, 0, value,
                0, 0, 1, 0, value,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix contrast(
            float contrast,
            float brightness
    ) {

        float offset = 128f * (1f - contrast);

        return new ColorMatrix(new float[]{
                contrast, 0, 0, 0, offset,
                0, contrast, 0, 0, offset,
                0, 0, contrast, 0, offset,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix warm() {

        return new ColorMatrix(new float[]{
                1.15f, 0, 0, 0, 8,
                0, 1.02f, 0, 0, 2,
                0, 0, 0.82f, 0, -4,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix cold() {

        return new ColorMatrix(new float[]{
                0.85f, 0, 0, 0, -3,
                0, 1.02f, 0, 0, 0,
                0, 0, 1.18f, 0, 8,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix vintage() {

        return new ColorMatrix(new float[]{
                1.08f, 0.08f, 0, 0, 5,
                0.04f, 0.95f, 0.02f, 0, 3,
                0, 0.05f, 0.78f, 0, 8,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix retro() {

        return new ColorMatrix(new float[]{
                1.10f, 0.05f, 0, 0, 8,
                0.02f, 0.92f, 0.03f, 0, 4,
                0, 0.04f, 0.85f, 0, 2,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix cinematic() {

        return new ColorMatrix(new float[]{
                1.15f, 0, 0, 0, -5,
                0, 1.05f, 0, 0, 0,
                0, 0, 0.92f, 0, 5,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix tealOrange() {

        return new ColorMatrix(new float[]{
                1.15f, 0, 0, 0, 8,
                0, 1.02f, 0, 0, 0,
                0, 0, 0.85f, 0, 10,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix purple() {

        return new ColorMatrix(new float[]{
                1.08f, 0, 0, 0, 5,
                0, 0.85f, 0, 0, 0,
                0, 0, 1.2f, 0, 10,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix dream() {

        return new ColorMatrix(new float[]{
                1.08f, 0.04f, 0, 0, 12,
                0, 1.02f, 0.03f, 0, 8,
                0.03f, 0, 1.12f, 0, 12,
                0, 0, 0, 1, 0
        });
    }

    private static ColorMatrix fade() {

        return new ColorMatrix(new float[]{
                0.85f, 0, 0, 0, 35,
                0, 0.85f, 0, 0, 35,
                0, 0, 0.85f, 0, 35,
                0, 0, 0, 1, 0
        });
    }
}
