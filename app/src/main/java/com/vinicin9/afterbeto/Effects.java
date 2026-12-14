package com.vinicin9.afterbeto;

import android.graphics.ColorMatrix;

import java.util.ArrayList;

/** Catálogo de efeitos de cor. Cada preset é uma matriz de cor aplicada no preview. */
final class Effects {

    static class Preset {
        final String name, category;
        final float[] matrix;
        Preset(String name, String category, float[] matrix) {
            this.name = name; this.category = category; this.matrix = matrix;
        }
    }

    private static class Base {
        final String name, category; final float[] target;
        Base(String n, String c, float[] t) { name = n; category = c; target = t; }
    }

    private static final float[] ID = {
            1, 0, 0, 0, 0,
            0, 1, 0, 0, 0,
            0, 0, 1, 0, 0,
            0, 0, 0, 1, 0};

    static final String[] CATEGORIES = {"Todos", "Cor", "Filme", "Tons", "Estilo"};

    // ---------- helpers ----------
    private static float[] sat(float s) {
        ColorMatrix m = new ColorMatrix();
        m.setSaturation(s);
        return m.getArray().clone();
    }

    private static float[] hue(float deg) {
        double r = Math.toRadians(deg);
        float c = (float) Math.cos(r), s = (float) Math.sin(r);
        return new float[]{
                0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0, 0,
                0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0, 0,
                0.213f - c * 0.213f - s * 0.787f, 0.715f - c * 0.715f + s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0, 0,
                0, 0, 0, 1, 0};
    }

    private static float[] contrast(float k) {
        float o = 128f * (1 - k);
        return new float[]{k, 0, 0, 0, o, 0, k, 0, 0, o, 0, 0, k, 0, o, 0, 0, 0, 1, 0};
    }

    private static float[] bright(float add) {
        return new float[]{1, 0, 0, 0, add, 0, 1, 0, 0, add, 0, 0, 1, 0, add, 0, 0, 0, 1, 0};
    }

    private static float[] rgb(float r, float g, float b, float add) {
        return new float[]{r, 0, 0, 0, add, 0, g, 0, 0, add * 0.5f, 0, 0, b, 0, 0, 0, 0, 0, 1, 0};
    }

    private static float[] concat(float[] first, float[] then) {
        ColorMatrix m = new ColorMatrix(first);
        m.postConcat(new ColorMatrix(then));
        return m.getArray().clone();
    }

    private static float[] blend(float[] target, float t) {
        float[] r = new float[20];
        for (int i = 0; i < 20; i++) r[i] = ID[i] * (1 - t) + target[i] * t;
        return r;
    }

    // ---------- catálogo ----------
    static ArrayList<Preset> build() {
        ArrayList<Base> bases = new ArrayList<>();
        // Cor
        bases.add(new Base("Brilho +", "Cor", bright(80)));
        bases.add(new Base("Brilho −", "Cor", bright(-80)));
        bases.add(new Base("Contraste +", "Cor", contrast(1.8f)));
        bases.add(new Base("Contraste −", "Cor", contrast(0.5f)));
        bases.add(new Base("Saturação +", "Cor", sat(2.5f)));
        bases.add(new Base("Saturação −", "Cor", sat(0.2f)));
        bases.add(new Base("Matiz 90°", "Cor", hue(90)));
        bases.add(new Base("Matiz 180°", "Cor", hue(180)));
        // Filme
        bases.add(new Base("Preto e branco", "Filme", sat(0)));
        bases.add(new Base("Sépia", "Filme", new float[]{0.393f, 0.769f, 0.189f, 0, 0, 0.349f, 0.686f, 0.168f, 0, 0, 0.272f, 0.534f, 0.131f, 0, 0, 0, 0, 0, 1, 0}));
        bases.add(new Base("Vintage", "Filme", new float[]{0.9f, 0.1f, 0, 0, 20, 0.05f, 0.85f, 0.1f, 0, 15, 0, 0.1f, 0.7f, 0, 10, 0, 0, 0, 1, 0}));
        bases.add(new Base("Fade", "Filme", new float[]{0.8f, 0, 0, 0, 40, 0, 0.8f, 0, 0, 40, 0, 0, 0.8f, 0, 40, 0, 0, 0, 1, 0}));
        bases.add(new Base("Cinema", "Filme", new float[]{1.2f, 0, 0, 0, -10, 0, 1.0f, 0.05f, 0, -5, 0, 0.1f, 0.9f, 0, 5, 0, 0, 0, 1, 0}));
        bases.add(new Base("Noite", "Filme", new float[]{0.5f, 0, 0, 0, 0, 0, 0.6f, 0, 0, 0, 0, 0, 1.0f, 0, 10, 0, 0, 0, 1, 0}));
        bases.add(new Base("Drama", "Filme", concat(contrast(1.5f), sat(0.7f))));
        bases.add(new Base("Polaroid", "Filme", new float[]{1.438f, -0.062f, -0.062f, 0, 0, -0.122f, 1.378f, -0.122f, 0, 0, -0.016f, -0.016f, 1.483f, 0, 0, 0, 0, 0, 1, 0}));
        // Tons
        bases.add(new Base("Quente", "Tons", rgb(1.2f, 1.0f, 0.8f, 10)));
        bases.add(new Base("Frio", "Tons", rgb(0.85f, 1.0f, 1.2f, 0)));
        bases.add(new Base("Vermelho", "Tons", rgb(1.3f, 0.8f, 0.8f, 0)));
        bases.add(new Base("Verde", "Tons", rgb(0.8f, 1.3f, 0.8f, 0)));
        bases.add(new Base("Azul", "Tons", rgb(0.8f, 0.9f, 1.3f, 0)));
        bases.add(new Base("Rosa", "Tons", rgb(1.2f, 0.85f, 1.1f, 10)));
        bases.add(new Base("Dourado", "Tons", rgb(1.2f, 1.05f, 0.7f, 10)));
        // Estilo
        bases.add(new Base("Negativo", "Estilo", new float[]{-1, 0, 0, 0, 255, 0, -1, 0, 0, 255, 0, 0, -1, 0, 255, 0, 0, 0, 1, 0}));
        bases.add(new Base("Neon", "Estilo", concat(sat(2.5f), contrast(1.3f))));
        bases.add(new Base("Alto contraste", "Estilo", concat(contrast(2.2f), sat(1.2f))));

        // Tons extras combináveis (aplicados a 30%)
        String[] tintNames = {null, "Quente", "Frio", "Rosa", "Verde", "Dourado", "Azul", "Roxo"};
        float[][] tints = {null,
                rgb(1.2f, 1.0f, 0.8f, 10), rgb(0.85f, 1.0f, 1.2f, 0), rgb(1.2f, 0.85f, 1.1f, 10),
                rgb(0.8f, 1.3f, 0.8f, 0), rgb(1.2f, 1.05f, 0.7f, 10), rgb(0.8f, 0.9f, 1.3f, 0),
                rgb(1.1f, 0.85f, 1.2f, 10)};
        int[] levels = {20, 40, 60, 80, 100};

        ArrayList<Preset> out = new ArrayList<>();
        for (Base b : bases) {
            for (int lv : levels) {
                float[] base = blend(b.target, lv / 100f);
                for (int t = 0; t < tints.length; t++) {
                    float[] m = tints[t] == null ? base : concat(base, blend(tints[t], 0.3f));
                    String name = b.name + " " + lv + "%" + (tintNames[t] == null ? "" : " · " + tintNames[t]);
                    out.add(new Preset(name, b.category, m));
                }
            }
        }
        return out;
    }
                                                           }
