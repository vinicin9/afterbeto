package com.vinicin9.afterbeto;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** Mover, girar e escalar, com keyframes e curva. Valores: {x, y, escala, graus}. */
public class TransformPanel extends LinearLayout {
    private static class Track {
        final float[] base = {0, 0, 1, 0};
        final TreeMap<Integer, float[]> keys = new TreeMap<>();
        CurveView curve;
    }

    private static final Map<String, Track> tracks = new HashMap<>();
    private final BetoVideoView video;
    private final Clock clock;
    private final View overlay;
    private TextView keyButton;

    public interface Clock { int now(); }
    private final LinearLayout center;
    private final LinearLayout graph;
    private final TextView info;
    private final View pad;
    private Track track = new Track();
    String motion;
    private int mode = 0; // 0 mover, 1 girar, 2 escala
    private float lastX, lastY;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            apply();
            postDelayed(this, 16);
        }
    };

    public TransformPanel(Context context, BetoVideoView video, Runnable onClose,
                          Clock clock, View overlay) {
        super(context);
        this.video = video;
        this.clock = clock;
        this.overlay = overlay;
        setBackgroundColor(Color.rgb(34, 36, 52));

        LinearLayout left = column();
        button(left, "←", v -> onClose.run());
        button(left, "◇+", v -> toggleKey());
        keyButton = (TextView) left.getChildAt(1);
        button(left, "∿", v -> toggleGraph());
        addView(left, new LayoutParams(dp(48), -1));

        center = new LinearLayout(context);
        center.setOrientation(VERTICAL);
        info = text("", 12);
        center.addView(info, new LayoutParams(-1, dp(32)));

        pad = new View(context) {
            private final Paint paint = new Paint();

            @Override
            protected void onDraw(Canvas canvas) {
                paint.setColor(0x55FFFFFF);
                paint.setStrokeWidth(2);
                for (int x = 0; x < getWidth(); x += dp(12)) {
                    canvas.drawLine(x, getHeight() * 0.4f, x, getHeight() * 0.6f, paint);
                }
                paint.setColor(0xFF00FF88);
                canvas.drawLine(getWidth() / 2f, getHeight() * 0.3f,
                        getWidth() / 2f, getHeight() * 0.7f, paint);
            }
        };
        pad.setOnTouchListener((v, e) -> drag(e));
        center.addView(pad, new LayoutParams(-1, 0, 1));

        graph = column();
        graph.setVisibility(GONE);
        center.addView(graph, new LayoutParams(-1, 0, 1));
        addView(center, new LayoutParams(0, -1, 1));

        LinearLayout right = column();
        button(right, "✥", v -> mode = 0);
        button(right, "⟳", v -> mode = 1);
        button(right, "⤢", v -> mode = 2);
        addView(right, new LayoutParams(dp(48), -1));
    }

    static org.json.JSONObject save(String key) throws Exception {
        Track t = tracks.get(key);
        if (t == null) return null;
        org.json.JSONObject keys = new org.json.JSONObject();
        for (Map.Entry<Integer, float[]> e : t.keys.entrySet()) {
            keys.put(String.valueOf(e.getKey()), ProjectSession.array(e.getValue()));
        }
        return new org.json.JSONObject()
                .put("base", ProjectSession.array(t.base)).put("keys", keys);
    }

    /** Zera os valores, mas mantém a curva escolhida. */
    static void clear(String key) {
        Track t = tracks.get(key);
        if (t == null) return;
        t.keys.clear();
        System.arraycopy(new float[]{0, 0, 1, 0}, 0, t.base, 0, 4);
    }

    static void cut(String from, String to, int p, int mode) {
        Track a = tracks.get(from);
        if (a == null || mode == 2) return;
        Track b = new Track();
        System.arraycopy(a.base, 0, b.base, 0, 4);
        for (Map.Entry<Integer, float[]> e : a.keys.entrySet()) b.keys.put(e.getKey() - p, e.getValue().clone());
        b.curve = a.curve;
        tracks.put(to, b);
    }

    static void load(String key, org.json.JSONObject data) throws Exception {
        Track t = tracks.get(key);
        if (t == null) t = new Track();
        t.keys.clear();
        read(data.getJSONArray("base"), t.base);
        org.json.JSONObject keys = data.getJSONObject("keys");
        java.util.Iterator<String> times = keys.keys();
        while (times.hasNext()) {
            String time = times.next();
            float[] value = new float[4];
            read(keys.getJSONArray(time), value);
            t.keys.put(Integer.parseInt(time), value);
        }
        tracks.put(key, t);
    }

    private static void read(org.json.JSONArray a, float[] out) throws Exception {
        for (int i = 0; i < 4; i++) out[i] = (float) a.getDouble(i);
    }

    public void setClip(String key) {
        if (key == null) {
            track = new Track();
        } else {
            Track found = tracks.get(key);
            if (found == null) {
                found = new Track();
                tracks.put(key, found);
            }
            track = found;
        }
        graph.setVisibility(GONE);
        pad.setVisibility(VISIBLE);
        apply();
    }

    private float[] current() {
        if (track.keys.isEmpty()) return track.base;
        int now = clock.now();
        Map.Entry<Integer, float[]> a = track.keys.floorEntry(now);
        Map.Entry<Integer, float[]> b = track.keys.ceilingEntry(now);
        if (a == null) return b.getValue();
        if (b == null || b.getKey().equals(a.getKey())) return a.getValue();
        float t = (now - a.getKey()) / (float) (b.getKey() - a.getKey());
        if (track.curve != null) t = track.curve.ease(t);
        float[] out = new float[4];
        for (int i = 0; i < 4; i++) {
            out[i] = a.getValue()[i] + (b.getValue()[i] - a.getValue()[i]) * t;
        }
        return out;
    }

    private void apply() {
        float[] v = current().clone();
        float[] m = {0, 0, 1, 0, 0};
        MotionPreset fx = MotionPreset.find(motion);
        if (fx != null) Fx.motion(fx, video.adjustments, clock.now(), m);
        Fx.distort((View) video.getParent(), video.adjustments, clock.now());
        overlay.setForeground(new android.graphics.drawable.ColorDrawable(((int) (m[4] * 255) << 24) | 0xFFFFFF));
        float[] own = v.clone();
        v[0] += m[0]; v[1] += m[1]; v[2] *= m[2]; v[3] += m[3];
        View frame = (View) video.getParent();
        if (frame == null) return;
        video.setTranslationX(v[0] * frame.getWidth());
        video.setTranslationY(v[1] * frame.getHeight());
        video.setScaleX(v[2]);
        video.setScaleY(v[2]);
        video.setRotation(v[3]);
        // O efeito acompanha só a camada: mesmo tamanho e transformação do vídeo.
        android.view.ViewGroup.LayoutParams lp = overlay.getLayoutParams();
        if (video.getWidth() > 0 && (lp.width != video.getWidth() || lp.height != video.getHeight())) {
            overlay.setLayoutParams(new android.widget.FrameLayout.LayoutParams(
                    video.getWidth(), video.getHeight(), Gravity.CENTER));
        }
        overlay.setTranslationX(video.getTranslationX());
        overlay.setTranslationY(video.getTranslationY());
        overlay.setScaleX(v[2]);
        overlay.setScaleY(v[2]);
        overlay.setRotation(v[3]);
        keyButton.setText(track.keys.containsKey(nearestTime()) ? "◆−" : "◇+");
        info.setText(String.format(Locale.getDefault(),
                "X %.0f%%  Y %.0f%%  %.0f%%  %.0f°  •  %d keyframes",
                own[0] * 100, own[1] * 100, own[2] * 100, own[3], track.keys.size()));
    }

    private boolean drag(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
        } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
            float dx = (e.getX() - lastX) / Math.max(1, pad.getWidth());
            float dy = (e.getY() - lastY) / Math.max(1, pad.getHeight());
            float[] v = current().clone();
            if (mode == 0) {
                v[0] += dx;
                v[1] += dy;
            } else if (mode == 1) {
                v[3] += dx * 180;
            } else {
                v[2] = Math.max(0.05f, v[2] + dx);
            }
            if (track.keys.isEmpty()) {
                System.arraycopy(v, 0, track.base, 0, 4);
            } else {
                track.keys.put(nearestTime(), v);
            }
            apply();
        }
        lastX = e.getX();
        lastY = e.getY();
        return true;
    }

    /** Reaproveita um keyframe a menos de 80 ms da posição atual. */
    private int nearestTime() {
        int now = clock.now();
        Integer a = track.keys.floorKey(now);
        Integer b = track.keys.ceilingKey(now);
        if (a != null && now - a < 80) return a;
        if (b != null && b - now < 80) return b;
        return now;
    }

    private void toggleKey() {
        int time = nearestTime();
        if (track.keys.containsKey(time)) {
            float[] removed = track.keys.remove(time);
            if (track.keys.isEmpty()) System.arraycopy(removed, 0, track.base, 0, 4);
        } else {
            track.keys.put(time, current().clone());
        }
        apply();
    }

    private void toggleGraph() {
        if (graph.getVisibility() == VISIBLE) {
            graph.setVisibility(GONE);
            pad.setVisibility(VISIBLE);
            return;
        }
        if (track.curve == null) track.curve = new CurveView(getContext());
        graph.removeAllViews();
        LinearLayout row = new LinearLayout(getContext());
        for (int i = 0; i < CurveView.NAMES.length; i++) {
            final int index = i;
            TextView item = text(CurveView.NAMES[i], 11);
            item.setOnClickListener(v -> track.curve.setPreset(index));
            row.addView(item, new LayoutParams(0, -1, 1));
        }
        graph.addView(row, new LayoutParams(-1, dp(32)));
        if (track.curve.getParent() != null) {
            ((LinearLayout) track.curve.getParent()).removeView(track.curve);
        }
        graph.addView(track.curve, new LayoutParams(-1, 0, 1));
        pad.setVisibility(GONE);
        graph.setVisibility(VISIBLE);
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(VERTICAL);
        return layout;
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(getContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private void button(LinearLayout parent, String label, OnClickListener action) {
        TextView view = text(label, 18);
        view.setOnClickListener(action);
        parent.addView(view, new LayoutParams(-1, 0, 1));
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(ticker);
        super.onDetachedFromWindow();
    }
}
