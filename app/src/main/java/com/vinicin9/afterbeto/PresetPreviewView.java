package com.vinicin9.afterbeto;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Mostra um preset animado em loop sobre uma imagem escolhida pelo usuário. */
public class PresetPreviewView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final float[] v = new float[5];
    private Bitmap bitmap;
    private MotionPreset preset = MotionPreset.SHAKE;
    private CurveView curve;

    public PresetPreviewView(Context context) { super(context); }

    public void setBitmap(Bitmap b) { bitmap = b; invalidate(); }
    public void setPreset(MotionPreset p) { preset = p; invalidate(); }
    public void setCurve(CurveView c) { curve = c; }

    @Override
    protected void onDraw(Canvas canvas) {
        if (bitmap == null) return;
        float t = (SystemClock.uptimeMillis() % 1200) / 1200f;
        if (curve != null) t = curve.ease(t);
        preset.sample(t, v);

        float w = getWidth(), h = getHeight();
        float fit = Math.max(w / bitmap.getWidth(), h / bitmap.getHeight());

        canvas.save();
        canvas.clipRect(0, 0, w, h);
        canvas.translate(w / 2 + v[0] * w, h / 2 + v[1] * h);
        canvas.rotate(v[3]);
        canvas.scale(fit * v[2], fit * v[2]);
        canvas.drawBitmap(bitmap, -bitmap.getWidth() / 2f, -bitmap.getHeight() / 2f, paint);
        canvas.restore();

        if (v[4] > 0) {
            int alpha = (int) (Math.min(1, v[4]) * 255);
            canvas.save();
            canvas.clipRect(0, 0, w, h);
            canvas.drawColor((alpha << 24) | 0xFFFFFF);
            canvas.restore();
        }
        postInvalidateOnAnimation();
    }
}
