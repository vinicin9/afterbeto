package com.vinicin9.afterbeto;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class TimelineView extends View {
    public interface Listener {
        void onSeek(int position);
        void onSelect(int layer);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final Listener listener;
    private List<Integer> durations = new ArrayList<>();
    private int selected, position, max = 1, startPosition;
    private float downX;
    private boolean dragging;

    public TimelineView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        density = context.getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.rgb(12, 12, 24));
    }

    public void setLayers(List<Integer> values, int current) {
        durations = new ArrayList<>(values);
        selected = current;
        requestLayout();
        invalidate();
    }

    public void setProgress(int value) {
        position = value;
        invalidate();
    }

    public void setMax(int value) {
        max = Math.max(1, value);
        invalidate();
    }

    private float dp(float value) {
        return value * density;
    }

    private float pixelsPerMs() {
        return dp(40) / 1000f;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int rows = Math.max(3, durations.size());
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) dp(24 + rows * 36));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float center = getWidth() / 2f;
        float start = center - position * pixelsPerMs();
        paint.setColor(Color.GRAY);
        for (int ms = 0; ms <= max; ms += 500) {
            float x = start + ms * pixelsPerMs();
            if (x >= 0 && x <= getWidth()) {
                canvas.drawRect(x, dp(ms % 1000 == 0 ? 10 : 16), x + 2, dp(22), paint);
            }
        }
        paint.setTextSize(dp(11));
        for (int i = 0; i < durations.size(); i++) {
            float top = dp(26 + i * 36);
            float end = start + Math.max(1000, durations.get(i)) * pixelsPerMs();
            paint.setColor(i == selected ? Color.rgb(0, 220, 130) : Color.rgb(35, 75, 68));
            canvas.drawRoundRect(start, top, end, top + dp(32), dp(5), dp(5), paint);
            paint.setColor(Color.rgb(30, 32, 48));
            canvas.drawRect(start + dp(2), top + dp(2), end - dp(2), top + dp(30), paint);
            paint.setColor(Color.WHITE);
            canvas.drawText("Vídeo " + (i + 1), Math.max(start, 0) + dp(8), top + dp(20), paint);
        }
        paint.setColor(Color.rgb(255, 65, 45));
        canvas.drawRect(center - dp(1), 0, center + dp(1), getHeight(), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            startPosition = position;
            dragging = false;
        } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
            float moved = event.getX() - downX;
            if (dragging || Math.abs(moved) > dp(8)) {
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                int target = startPosition - (int) (moved / pixelsPerMs());
                position = Math.max(0, Math.min(max, target));
                listener.onSeek(position);
                invalidate();
            }
        } else if (event.getAction() == MotionEvent.ACTION_UP && !dragging) {
            int row = (int) ((event.getY() - dp(26)) / dp(36));
            if (event.getY() >= dp(26) && row < durations.size()) {
                listener.onSelect(row);
            }
        }
        return true;
    }
}
