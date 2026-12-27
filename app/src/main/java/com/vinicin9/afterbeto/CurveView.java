package com.vinicin9.afterbeto;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/** Gráfico de velocidade: curvas prontas ou manual (arraste as alças). */
public class CurveView extends View {
    public static final String[] NAMES = {"Linear", "Suave", "Acelerar", "Frear", "Elástico"};
    private static final float[][] CURVES = {
            {0.33f, 0.33f, 0.66f, 0.66f}, {0.42f, 0f, 0.58f, 1f}, {0.55f, 0f, 1f, 0.45f},
            {0f, 0.55f, 0.45f, 1f}, {0.34f, 1.4f, 0.64f, 1f}};

    private final float[] c = CURVES[1].clone();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private int dragging = 0;

    public CurveView(Context context) { super(context); }

    float[] points() { return c; }

    public void setPreset(int i) {
        System.arraycopy(CURVES[i], 0, c, 0, 4);
        invalidate();
    }

    private static float bezier(float a, float b, float s) {
        float u = 1 - s;
        return 3 * u * u * s * a + 3 * u * s * s * b + s * s * s;
    }

    /** Converte o tempo (0..1) no progresso da curva. */
    public float ease(float x) {
        float lo = 0, hi = 1;
        for (int i = 0; i < 20; i++) {
            float mid = (lo + hi) / 2;
            if (bezier(c[0], c[2], mid) < x) lo = mid; else hi = mid;
        }
        return bezier(c[1], c[3], lo);
    }

    // Margem vertical de 25% para curvas que passam de 0..1
    private float px(float x) { return getWidth() * (0.06f + x * 0.88f); }
    private float py(float y) { return getHeight() * (0.75f - y * 0.5f); }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF101014);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1);
        paint.setColor(0xFF34363F);
        for (int i = 0; i <= 4; i++) {
            canvas.drawLine(px(i / 4f), py(0), px(i / 4f), py(1), paint);
            canvas.drawLine(px(0), py(i / 4f), px(1), py(i / 4f), paint);
        }
        paint.setStrokeWidth(3);
        paint.setColor(0xFF9A9CA8);
        canvas.drawLine(px(0), py(0), px(c[0]), py(c[1]), paint);
        canvas.drawLine(px(1), py(1), px(c[2]), py(c[3]), paint);
        path.reset();
        path.moveTo(px(0), py(0));
        path.cubicTo(px(c[0]), py(c[1]), px(c[2]), py(c[3]), px(1), py(1));
        path.lineTo(px(1), py(0));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x2229D3FF);
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(7);
        paint.setColor(0xFF29D3FF);
        path.reset();
        path.moveTo(px(0), py(0));
        path.cubicTo(px(c[0]), py(c[1]), px(c[2]), py(c[3]), px(1), py(1));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(px(c[0]), py(c[1]), 26, paint);
        canvas.drawCircle(px(c[2]), py(c[3]), 26, paint);
        paint.setTextSize(28);
        canvas.drawText(String.format(java.util.Locale.US, "%.2f, %.2f, %.2f, %.2f",
                c[0], c[1], c[2], c[3]), 16, getHeight() - 10, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (getWidth() == 0 || getHeight() == 0) return false;
        float x = Math.max(0, Math.min(1, (e.getX() / getWidth() - 0.06f) / 0.88f));
        float y = (0.75f - e.getY() / getHeight()) * 2;
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            float d1 = (float) Math.hypot(e.getX() - px(c[0]), e.getY() - py(c[1]));
            float d2 = (float) Math.hypot(e.getX() - px(c[2]), e.getY() - py(c[3]));
            dragging = d1 < d2 ? 0 : 2;
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        c[dragging] = x;
        c[dragging + 1] = y;
        invalidate();
        return true;
    }
}
