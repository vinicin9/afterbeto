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
        void onTrim(int layer, int time, int mode);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final Listener listener;
    private List<Integer> durations = new ArrayList<>();
    private final List<Adjustments> clips = new ArrayList<>();
    private int time, dragRow = -1, startOffset, edge = -1, trim;
    private int selected, position, max = 1, startPosition;
    private float downX;
    private boolean dragging;

    public TimelineView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        density = context.getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.rgb(12, 12, 24));
    }

    public void setLayers(List<String> uris, List<Integer> values, int current) {
        clips.clear();
        int end = 0;
        for (int i = 0; i < uris.size(); i++) {
            Adjustments clip = Adjustments.of(uris.get(i));
            if (clip.offset < 0 && values.get(i) > 0) clip.offset = end;
            end = Math.max(end, Math.max(0, clip.offset) + values.get(i));
            clips.add(clip);
        }
        durations = new ArrayList<>(values);
        selected = current;
        requestLayout();
        invalidate();
    }

    public void setProgress(int value) {
        position = value;
        time = offset(selected) + value;
        invalidate();
    }

    public void setMax(int value) {
        max = Math.max(1, value);
        invalidate();
    }

    private int offset(int i) {
        return i < clips.size() ? Math.max(0, clips.get(i).offset) : 0;
    }

    private float dp(float value) {
        return value * density;
    }

    private float pixelsPerMs() {
        return dp(10) / 1000f;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int rows = Math.max(3, durations.size());
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) dp(24 + rows * 36));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float center = getWidth() / 2f;
        float zero = center - time * pixelsPerMs();
        paint.setColor(Color.GRAY);
        for (int ms = 0; ms <= time + 60000; ms += 1000) {
            float x = zero + ms * pixelsPerMs();
            if (x >= 0 && x <= getWidth()) {
                canvas.drawRect(x, dp(ms % 5000 == 0 ? 8 : 15), x + 2, dp(22), paint);
            }
        }
        paint.setTextSize(dp(11));
        for (int i = 0; i < durations.size(); i++) {
            float top = dp(26 + i * 36);
            float start = zero + offset(i) * pixelsPerMs();
            float end = start + Math.max(1000, durations.get(i)) * pixelsPerMs();
            paint.setColor(i == selected ? Color.rgb(0, 220, 130) : Color.rgb(35, 75, 68));
            canvas.drawRoundRect(start, top, end, top + dp(32), dp(5), dp(5), paint);
            paint.setColor(Color.rgb(30, 32, 48));
            canvas.drawRect(start + dp(2), top + dp(2), end - dp(2), top + dp(30), paint);
            paint.setColor(Color.WHITE);
            if (i == selected) {
                float l = start + (i == dragRow && edge == 0 ? trim * pixelsPerMs() : 0);
                float r = end + (i == dragRow && edge == 2 ? trim * pixelsPerMs() : 0);
                canvas.drawRoundRect(l, top, l + dp(7), top + dp(32), dp(3), dp(3), paint);
                canvas.drawRoundRect(r - dp(7), top, r, top + dp(32), dp(3), dp(3), paint);
            }
            canvas.drawText("Vídeo " + (i + 1), Math.max(start, 0) + dp(8), top + dp(20), paint);
        }
        paint.setColor(Color.rgb(255, 65, 45));
        canvas.drawRect(center - dp(1), 0, center + dp(1), getHeight(), paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            startPosition = time;
            dragging = false;
            dragRow = -1;
            edge = -1;
            trim = 0;
            int row = (int) Math.floor((event.getY() - dp(26)) / dp(36));
            if (row >= 0 && row < clips.size()) {
                float left = getWidth() / 2f + (offset(row) - time) * pixelsPerMs();
                float right = left + Math.max(1000, durations.get(row)) * pixelsPerMs();
                if (downX >= left && downX <= right) {
                    dragRow = row;
                    startOffset = offset(row);
                    if (row == selected && downX - left < dp(18)) edge = 0;
                    else if (row == selected && right - downX < dp(18)) edge = 2;
                }
            }
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (action == MotionEvent.ACTION_MOVE) {
            float moved = event.getX() - downX;
            if (dragging || Math.abs(moved) > dp(8)) {
                dragging = true;
                int delta = (int) (moved / pixelsPerMs());
                if (edge >= 0) {
                    trim = delta;
                } else if (dragRow >= 0) {
                    clips.get(dragRow).offset = Math.max(0, startOffset + delta);
                } else {
                    time = Math.max(0, startPosition - delta);
                    position = Math.max(0, Math.min(max, time - offset(selected)));
                    listener.onSeek(position);
                }
                invalidate();
            }
        } else if (action == MotionEvent.ACTION_UP && !dragging && dragRow >= 0) {
            listener.onSelect(dragRow);
        } else if (action == MotionEvent.ACTION_UP && edge >= 0) {
            int length = durations.get(dragRow);
            listener.onTrim(dragRow, edge == 0 ? trim : length + trim, edge);
            trim = 0;
            edge = -1;
            invalidate();
        }
        return true;
    }
}
