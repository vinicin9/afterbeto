package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class AdjustPanel {
    public static final int TRANSFORM = 0, COLOR = 1, OPACITY = 2, SPEED = 3;

    private final Activity activity;
    private final BetoVideoView video;
    private final Adjustments data;
    private final LinearLayout root;

    public static void show(Activity activity, BetoVideoView video, int mode) {
        new AdjustPanel(activity, video, mode);
    }

    private AdjustPanel(Activity activity, BetoVideoView video, int mode) {
        this.activity = activity;
        this.video = video;
        this.data = video.adjustments;
        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(28, 30, 44));
        root.setPadding(30, 10, 30, 30);

        Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        button("✓ Concluir", () -> dialog.dismiss());

        if (mode == TRANSFORM) {
            float[] now = data.transformAt(video.getCurrentPosition());
            System.arraycopy(now, 0, data.values, 0, 4);
            slider("Zoom %", 0, 10, 400);
            slider("Rotação °", 1, -360, 360);
            slider("Posição X %", 2, -100, 100);
            slider("Posição Y %", 3, -100, 100);
            Graph graph = new Graph(activity);
            button("◆ Keyframe neste tempo", () -> {
                data.keys.put(video.getCurrentPosition(),
                        java.util.Arrays.copyOf(data.values, 4));
                graph.invalidate();
            });
            button("Apagar keyframes", () -> {
                data.keys.clear();
                graph.invalidate();
            });
            String[] names = {"Linear", "Suave (Easy Ease)", "Acelerar", "Desacelerar"};
            for (int i = 0; i < names.length; i++) {
                int type = i;
                button("Curva: " + names[i], () -> {
                    data.easing = type;
                    graph.invalidate();
                });
            }
            root.addView(graph, 1, new LinearLayout.LayoutParams(-1, 240));
        } else if (mode == COLOR) {
            slider("Brilho", 5, -100, 100);
            slider("Contraste %", 6, 0, 200);
            slider("Saturação % (0 = preto e branco)", 7, 0, 200);
            slider("Matiz °", 8, -180, 180);
            slider("Inverter %", 9, 0, 100);
        } else if (mode == OPACITY) {
            slider("Opacidade %", 4, 0, 100);
        } else {
            for (float speed : new float[]{0.25f, 0.5f, 1f, 1.5f, 2f}) {
                button(speed + "x", () -> {
                    data.speed = speed;
                    video.applySpeed();
                    dialog.dismiss();
                });
            }
        }

        ScrollView scroll = new ScrollView(activity);
        scroll.addView(root);
        dialog.setContentView(scroll);
        dialog.show();
        Window window = dialog.getWindow();
        window.setGravity(Gravity.BOTTOM);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        window.setLayout(-1, activity.getResources().getDisplayMetrics().heightPixels * 2 / 5);
    }

    private void button(String name, Runnable action) {
        TextView view = text(name);
        view.setPadding(0, 22, 0, 22);
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(v -> action.run());
        root.addView(view);
    }

    private TextView text(String value) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextColor(Color.WHITE);
        return view;
    }

    private void slider(String name, int index, int min, int max) {
        TextView label = text(name + ": " + Math.round(data.values[index]));
        SeekBar bar = new SeekBar(activity);
        bar.setMax(max - min);
        bar.setProgress(Math.round(data.values[index]) - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                if (!fromUser) return;
                if (index < 4 && !data.keys.isEmpty()) {
                    int time = video.getCurrentPosition();
                    float[] now = data.transformAt(time);
                    now[index] = progress + min;
                    data.keys.put(time, now);
                }
                data.values[index] = progress + min;
                label.setText(name + ": " + (progress + min));
            }

            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        root.addView(label);
        root.addView(bar);
    }

    private class Graph extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Graph(Context context) {
            super(context);
            setBackgroundColor(Color.rgb(15, 16, 26));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth() - 40, h = getHeight() - 60;
            paint.setStrokeWidth(5);
            paint.setColor(Color.rgb(0, 220, 130));
            for (int i = 0; i < 50; i++) {
                float a = i / 50f, b = (i + 1) / 50f;
                canvas.drawLine(20 + a * w, 20 + h - Adjustments.ease(data.easing, a) * h,
                        20 + b * w, 20 + h - Adjustments.ease(data.easing, b) * h, paint);
            }
            paint.setColor(Color.YELLOW);
            paint.setTextSize(26);
            canvas.drawCircle(20, 20 + h, 9, paint);
            canvas.drawCircle(20 + w, 20, 9, paint);
            canvas.drawText("Keyframes: " + data.keys.size(), 20, getHeight() - 10, paint);
        }
    }
}
