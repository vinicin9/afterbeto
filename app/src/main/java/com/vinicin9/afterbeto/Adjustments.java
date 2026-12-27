package com.vinicin9.afterbeto;

import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

public class Adjustments {
    private static final Map<String, Adjustments> ALL = new HashMap<>();

    // 0 zoom, 1 rotação, 2 X, 3 Y, 4 opacidade, 5 brilho, 6 contraste, 7 saturação, 8 matiz, 9 inverter
    public final float[] values = {100, 0, 0, 0, 100, 0, 100, 100, 0, 0};
    public final TreeMap<Integer, float[]> keys = new TreeMap<>();
    public float speed = 1f;
    public final float[] curve = {0.42f, 0f, 0.58f, 1f};
    public int offset = -1;
    public int in, out, fill;
    public int fillAmount = 50;
    private int lastFill;
    private float[] lastColor;
    public String motion;
    String name;
    boolean off;
    int row;
    final java.util.List<FxLayer> fx = new java.util.ArrayList<>();
    public final TreeMap<Integer, float[]> fxKeys = new TreeMap<>();
    public final float[] fxCurve = {0.42f, 0f, 0.58f, 1f};
    public int source;
    public boolean locked;
    public int dist = -1;
    public float force = 1, rate = 1, seed = 0, volume = 1;

    public static Adjustments of(String uri) {
        Adjustments found = ALL.get(uri);
        if (found == null) {
            found = new Adjustments();
            ALL.put(uri, found);
        }
        return found;
    }

    public static float ease(float[] c, float t) {
        float low = 0, high = 1, u = t;
        for (int i = 0; i < 20; i++) {
            u = (low + high) / 2;
            float x = 3 * u * (1 - u) * ((1 - u) * c[0] + u * c[2]) + u * u * u;
            if (x < t) low = u;
            else high = u;
        }
        return 3 * u * (1 - u) * ((1 - u) * c[1] + u * c[3]) + u * u * u;
    }

    public float[] transformAt(int time) {
        if (keys.isEmpty()) return Arrays.copyOf(values, 4);
        Map.Entry<Integer, float[]> a = keys.floorEntry(time);
        Map.Entry<Integer, float[]> b = keys.ceilingEntry(time);
        if (a == null) return b.getValue().clone();
        if (b == null || a.getKey().equals(b.getKey())) return a.getValue().clone();
        float t = ease(curve, (time - a.getKey()) / (float) (b.getKey() - a.getKey()));
        float[] out = new float[4];
        for (int i = 0; i < 4; i++) {
            out[i] = a.getValue()[i] + (b.getValue()[i] - a.getValue()[i]) * t;
        }
        return out;
    }

    public void apply(BetoVideoView view, int time) {
        view.setAlpha(values[4] / 100f);

        float[] color = Arrays.copyOfRange(values, 5, 10);
        int tint = fill * 101 + fillAmount;
        if (tint == lastFill && Arrays.equals(color, lastColor) && view.getTag() == this) return;
        lastFill = tint;
        lastColor = color;
        view.setTag(this);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(matrix()));
        view.setLayerPaint(paint);
    }

    private ColorMatrix matrix() {
        ColorMatrix result = new ColorMatrix();
        result.setSaturation(values[7] / 100f);

        double angle = Math.toRadians(values[8]);
        float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
        float r = 0.213f, g = 0.715f, b = 0.072f;
        result.postConcat(new ColorMatrix(new float[]{
                r + c * (1 - r) - s * r, g - c * g - s * g, b - c * b + s * (1 - b), 0, 0,
                r - c * r + s * 0.143f, g + c * (1 - g) + s * 0.14f, b - c * b - s * 0.283f, 0, 0,
                r - c * r - s * (1 - r), g - c * g + s * g, b + c * (1 - b) + s * b, 0, 0,
                0, 0, 0, 1, 0}));

        float k = values[6] / 100f;
        float shift = 127.5f * (1 - k) + values[5] * 2.55f;
        result.postConcat(new ColorMatrix(new float[]{
                k, 0, 0, 0, shift, 0, k, 0, 0, shift, 0, 0, k, 0, shift, 0, 0, 0, 1, 0}));

        float n = values[9] / 100f;
        float m = 1 - 2 * n;
        result.postConcat(new ColorMatrix(new float[]{
                m, 0, 0, 0, 255 * n, 0, m, 0, 0, 255 * n, 0, 0, m, 0, 255 * n, 0, 0, 0, 1, 0}));
        if (fill != 0) {
            float f = fillAmount / 100f, q = 1 - f;
            result.postConcat(new ColorMatrix(new float[]{
                    q, 0, 0, 0, ((fill >> 16) & 255) * f, 0, q, 0, 0, ((fill >> 8) & 255) * f,
                    0, 0, q, 0, (fill & 255) * f, 0, 0, 0, 1, 0}));
        }
        return result;
    }
}
