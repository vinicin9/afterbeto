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

    private int time;
    private Adjustments adj;
    private boolean resizing, leftEdge;
    private int adjEnd;
    private int adjStart;
    private float zoom = 1, pinch;
    private boolean pinched;
    private final Runnable hold = () -> {
        edge = -1;
        picked = true;
        selected = this.dragRow;
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        invalidate();
    };
    private int dragRow = -1;
    private int startOffset;
    private int edge = -1;
    private int trim;
    private int selected;
    private int position;
    private int max = 1;
    private int startPosition;

    private float downX;
    private float downY;
    private boolean dragging;
    private boolean picked;
    private boolean reordered;
    boolean all;
    private int[] starts;
    private List<String> uriList;
    private List<Integer> valueList;
    private final java.util.TreeSet<Integer> marks = new java.util.TreeSet<>();

    private int total() {
        int end = 0;
        for (int i = 0; i < clips.size(); i++) end = Math.max(end, offset(i) + durations.get(i));
        return end;
    }

    public TimelineView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        density = context.getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.TRANSPARENT);
    }

    public void setLayers(
            List<String> uris,
            List<Integer> values,
            int current) {

        uriList = uris;
        valueList = values;
        clips.clear();
        int end = 0;

        for (int i = 0; i < uris.size(); i++) {
            Adjustments clip = Adjustments.of(uris.get(i));

            if (clip.offset < 0 && values.get(i) > 0) {
                clip.offset = end;
            }

            end = Math.max(
                    end,
                    Math.max(0, clip.offset) + values.get(i)
            );

            clips.add(clip);
        }

        AdjustLayers.CLIPS = clips;
        durations = new ArrayList<>(values);
        selected = current;

        requestLayout();
        invalidate();
    }

    public void setProgress(int value) {
        if (dragging) return;
        position = value;
        time = offset(selected) + value;
        invalidate();
    }

    public void setMax(int value) {
        max = Math.max(1, value);
        invalidate();
    }

    private int offset(int index) {
        return index < clips.size()
                ? Math.max(0, clips.get(index).offset)
                : 0;
    }

    /** Linha da tela do clipe i: as camadas de ajuste acima dele empurram para baixo. */
    private int visual(int i) {
        int rows = i;
        for (Adjustments a : AdjustLayers.LIST) if (Math.min(a.row, clips.size()) <= i) rows++;
        return rows;
    }

    private int visual(Adjustments adjust) {
        int mine = Math.min(adjust.row, clips.size()), rows = mine;
        int at = AdjustLayers.LIST.indexOf(adjust);
        for (int j = 0; j < AdjustLayers.LIST.size(); j++) {
            int other = Math.min(AdjustLayers.LIST.get(j).row, clips.size());
            if (other < mine || (other == mine && j < at)) rows++;
        }
        return rows;
    }

    private int rowAt(float y) {
        return (int) Math.floor((y - dp(26)) / dp(56));
    }

    private int clipAt(float y) {
        for (int i = 0; i < clips.size(); i++) if (visual(i) == rowAt(y)) return i;
        return -1;
    }

    private float dp(float value) {
        return value * density;
    }

    private float pixelsPerMs() {
        return dp(10) * zoom / 1000f;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int rows = Math.max(4, durations.size() + AdjustLayers.LIST.size());

        setMeasuredDimension(
                MeasureSpec.getSize(widthSpec),
                (int) dp(40 + rows * 56)
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float center = getWidth() / 2f;
        float zero = center - time * pixelsPerMs();

        paint.setColor(Color.GRAY);

        for (int ms = 0; ms <= total(); ms += 1000) {
            float x = zero + ms * pixelsPerMs();

            if (x >= 0 && x <= getWidth()) {
                canvas.drawRect(
                        x,
                        dp(ms % 5000 == 0 ? 8 : 15),
                        x + 2,
                        dp(22),
                        paint
                );
            }
        }

        paint.setColor(Color.rgb(245, 197, 66));
        for (int mark : marks) {
            float x = zero + mark * pixelsPerMs();
            canvas.drawCircle(x, dp(5), dp(4), paint);
            canvas.drawRect(x - 1, dp(5), x + 1, getHeight(), paint);
        }

        paint.setTextSize(dp(11));

        for (int i = 0; i < durations.size(); i++) {

            float top = dp(26 + visual(i) * 56);

            float start = zero
                    + offset(i) * pixelsPerMs();

            float end = start
                    + Math.max(1000, durations.get(i))
                    * pixelsPerMs();

            paint.setColor(
                    all || i == selected
                            ? Color.rgb(0, 220, 130)
                            : Color.rgb(35, 75, 68)
            );

            canvas.drawRoundRect(
                    start,
                    top,
                    end,
                    top + dp(50),
                    dp(5),
                    dp(5),
                    paint
            );

            paint.setColor(Color.rgb(30, 32, 48));

            canvas.drawRect(
                    start + dp(2),
                    top + dp(2),
                    end - dp(2),
                    top + dp(48),
                    paint
            );

            paint.setColor(Color.rgb(245, 197, 66));
            for (FxLayer f : clips.get(i).fx) for (int key : f.keys.keySet()) {
                float x = start + key * pixelsPerMs();
                canvas.save();
                canvas.rotate(45, x, top + dp(36));
                canvas.drawRect(x - dp(7), top + dp(29), x + dp(7), top + dp(43), paint);
                canvas.restore();
            }

            paint.setColor(Color.rgb(90, 200, 255));
            for (int key : clips.get(i).keys.keySet())
                canvas.drawCircle(start + key * pixelsPerMs(), top + dp(36), dp(7), paint);

            paint.setColor(Color.WHITE);

            if (picked && i == selected) {

                float left = start
                        + (i == dragRow && edge == 0
                        ? trim * pixelsPerMs() : 0);

                float right = end
                        + (i == dragRow && edge == 2
                        ? trim * pixelsPerMs() : 0);

                canvas.drawRoundRect(
                        left, top,
                        left + dp(7), top + dp(50),
                        dp(3), dp(3), paint
                );

                canvas.drawRoundRect(
                        right - dp(7), top,
                        right, top + dp(50),
                        dp(3), dp(3), paint
                );
            }

            // Nome sem a palavra VIDEO.
            canvas.drawText(
                    "Clipe " + (i + 1),
                    Math.max(start, 0) + dp(8),
                    top + dp(20),
                    paint
            );
        }

        for (int j = 0; j < AdjustLayers.LIST.size(); j++) {
            Adjustments a = AdjustLayers.LIST.get(j);
            float top = dp(26 + visual(a) * 56);
            float start = zero + a.offset * pixelsPerMs();
            float end = start + a.out * pixelsPerMs();
            paint.setColor(a.off ? Color.rgb(70, 70, 85) : Color.rgb(125, 45, 75));
            canvas.drawRoundRect(start, top, end, top + dp(50), dp(5), dp(5), paint);
            paint.setColor(Color.WHITE);
            canvas.drawRect(end - dp(6), top + dp(12), end - dp(3), top + dp(38), paint);
            if (a == AdjustLayers.selected) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setColor(Color.rgb(0, 255, 136));
                canvas.drawRoundRect(start, top, end, top + dp(50), dp(5), dp(5), paint);
                paint.setStyle(Paint.Style.FILL);
            }
            paint.setColor(Color.WHITE);
            canvas.drawRect(start + dp(3), top + dp(12), start + dp(6), top + dp(38), paint);
            canvas.drawText(a.name, Math.max(start, 0) + dp(8), top + dp(20), paint);
            paint.setColor(Color.rgb(245, 197, 66));
            for (FxLayer f : a.fx) for (int key : f.keys.keySet())
                canvas.drawCircle(start + key * pixelsPerMs(), top + dp(36), dp(7), paint);
        }

        // Linha indicadora da posição atual.
        paint.setColor(Color.rgb(255, 65, 45));

        canvas.drawRect(
                center - dp(1),
                0,
                center + dp(1),
                getHeight(),
                paint
        );
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {

        int action = event.getActionMasked();

        if (event.getPointerCount() > 1) {
            removeCallbacks(hold);
            float span = Math.abs(event.getX(0) - event.getX(1));
            if (action == MotionEvent.ACTION_MOVE && pinch > dp(20))
                zoom = Math.max(0.3f, Math.min(12, zoom * span / pinch));
            pinch = span;
            pinched = true;
            dragging = false;
            trim = 0;
            invalidate();
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) { pinched = false; pinch = 0; }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) removeCallbacks(hold);
        if (pinched) return true;

        if (action == MotionEvent.ACTION_DOWN) {
            adj = null;
            for (Adjustments a : AdjustLayers.LIST) {
                if (visual(a) != rowAt(event.getY())) continue;
                float left = getWidth() / 2f + (a.offset - time) * pixelsPerMs();
                float right = left + a.out * pixelsPerMs();
                if (event.getX() >= left && event.getX() <= right) {
                    adj = a;
                    downX = event.getX();
                    downY = event.getY();
                    dragging = false;
                    resizing = right - downX < dp(28);
                    leftEdge = !resizing && downX - left < dp(28);
                    adjStart = resizing ? a.out : a.offset;
                    adjEnd = a.offset + a.out;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                }
            }
        }
        if (adj == null && action == MotionEvent.ACTION_DOWN && AdjustLayers.selected != null)
            AdjustLayers.select((EditorBase) getContext(), null);
        if (adj != null) {
            float moved = event.getX() - downX;
            if (action == MotionEvent.ACTION_MOVE && (dragging || Math.abs(moved) > dp(8)
                    || Math.abs(event.getY() - downY) > dp(16))) {
                dragging = true;
                int value = adjStart + (int) (moved / pixelsPerMs());
                if (resizing) adj.out = Math.max(200, value);
                else if (leftEdge) {
                    int start = Math.max(0, Math.min(adjEnd - 200, value));
                    for (int i = 0; i < adj.fx.size(); i++) adj.fx.set(i, adj.fx.get(i).copy(start - adj.offset));
                    adj.offset = start;
                    adj.out = adjEnd - start;
                }
                else {
                    adj.offset = Math.max(0, value);
                    int wanted = rowAt(event.getY()), best = adj.row, gap = Integer.MAX_VALUE;
                    for (int r = 0; r <= clips.size(); r++) {
                        adj.row = r;
                        if (Math.abs(visual(adj) - wanted) < gap) { gap = Math.abs(visual(adj) - wanted); best = r; }
                    }
                    adj.row = best;
                }
                invalidate();
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                if (!dragging && action == MotionEvent.ACTION_UP)
                    AdjustLayers.select((EditorBase) getContext(), adj);
                else ((EditorBase) getContext()).refreshEffect();
                dragging = false;
                adj = null;
            }
            return true;
        }

        if (action == MotionEvent.ACTION_DOWN) {

            downX = event.getX();
            downY = event.getY();

            startPosition = time;
            dragging = false;
            reordered = false;
            starts = new int[clips.size()];
            for (int i = 0; i < starts.length; i++) starts[i] = offset(i);
            dragRow = -1;
            edge = -1;
            trim = 0;

            int row = clipAt(downY);

            if (row >= 0 && row < clips.size()) {

                float left = getWidth() / 2f
                        + (offset(row) - time) * pixelsPerMs();

                float right = left
                        + Math.max(1000, durations.get(row))
                        * pixelsPerMs();

                if (downX >= left && downX <= right) {

                    dragRow = row;
                    startOffset = offset(row);

                    edge = downX < (left + right) / 2 ? 0 : 2;
                    postDelayed(hold, 400);
                }
            }

            if (getParent() != null && (dragRow >= 0 || downY < dp(24))) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }

            return true;

        } else if (action == MotionEvent.ACTION_MOVE) {

            float moved = event.getX() - downX;
            if (Math.abs(moved) > dp(8) || Math.abs(event.getY() - downY) > dp(8)) removeCallbacks(hold);

            if (dragRow >= 0 && (all || clips.get(dragRow).locked)) {
                if (all && (dragging || Math.abs(moved) > dp(8))) {
                    dragging = true;
                    int delta = (int) (moved / pixelsPerMs());
                    for (int start : starts) delta = Math.max(delta, -start);
                    for (int i = 0; i < starts.length; i++)
                        if (!clips.get(i).locked) clips.get(i).offset = starts[i] + delta;
                    invalidate();
                }
                return true;
            }

            // Arrastar o clipe selecionado para cima ou para baixo troca a camada.
            if (picked && dragRow >= 0 && dragRow == selected && edge < 0) {
                int target = clipAt(event.getY());
                if (target < 0) target = dragRow;
                if (target != dragRow && target >= 0 && target < clips.size()) {
                    java.util.Collections.swap(uriList, dragRow, target);
                    java.util.Collections.swap(valueList, dragRow, target);
                    java.util.Collections.swap(durations, dragRow, target);
                    java.util.Collections.swap(clips, dragRow, target);
                    dragRow = selected = target;
                    reordered = dragging = true;
                }
            }

            if (dragging || Math.abs(moved) > dp(8)) {

                dragging = true;

                int delta = (int) (
                        moved / pixelsPerMs()
                );

                if (edge >= 0) {
                    picked = true;
                    selected = dragRow;

                    trim = delta;

                } else if (picked && dragRow == selected) {

                    clips.get(dragRow).offset =
                            Math.max(0, startOffset + delta);

                } else {

                    time = Math.max(0, Math.min(total(), startPosition - delta));

                    listener.onSeek(time);
                }

                invalidate();
            }

            return true;

        } else if (action == MotionEvent.ACTION_UP) {

            if (dragging && (edge < 0 || dragRow < 0)) {
                dragging = false;
                if (reordered) listener.onSelect(dragRow);
                invalidate();
                return true;
            }

            // Toque na régua: marca ou desmarca a batida na agulha.
            if (downY < dp(24)) {
                Integer near = marks.ceiling(time - 150);
                if (near != null && near <= time + 150) marks.remove(near);
                else marks.add(time);
                invalidate();
                return true;
            }

            if (dragging && dragRow >= 0 && edge >= 0 && !clips.get(dragRow).locked) {
                dragging = false;
                listener.onSelect(dragRow);

                int length = durations.get(dragRow);

                listener.onTrim(
                        dragRow,
                        edge == 0 ? trim : length + trim,
                        edge
                );

                trim = 0;
                edge = -1;

            } else if (dragRow >= 0) {

                picked = true;
                listener.onSelect(dragRow);

            } else {

                // Toque em área vazia.
                picked = all = false;
                listener.onSelect(-1);
            }

            invalidate();
            return true;
        }

        return true;
    }
}
