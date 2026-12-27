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
    public static final int TRANSFORM = 0, COLOR = 1, OPACITY = 2, SPEED = 3, FILL = 4, PRESETS = 5;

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
            TextView pad = text("");
            pad.setGravity(Gravity.CENTER);
            pad.setTextSize(11);
            pad.setBackgroundColor(Color.rgb(15, 16, 26));
            int[] tool = {0};
            Runnable info = () -> pad.setText("Arraste aqui\n\nX " + Math.round(data.values[2])
                    + "   Y " + Math.round(data.values[3]) + "\nRotação " + Math.round(data.values[1])
                    + "°   Escala " + Math.round(data.values[0]) + "%");
            String[] tabs = {"Mover", "Girar", "Escala"};
            LinearLayout bar = new LinearLayout(activity);
            for (int i = 0; i < 3; i++) {
                int id = i;
                TextView tab = text(tabs[i]);
                tab.setGravity(Gravity.CENTER);
                tab.setTextSize(12);
                tab.setPadding(0, 12, 0, 12);
                tab.setAlpha(i == 0 ? 1 : 0.4f);
                tab.setOnClickListener(v -> {
                    tool[0] = id;
                    for (int j = 0; j < 3; j++) bar.getChildAt(j).animate().alpha(j == id ? 1 : 0.4f);
                });
                bar.addView(tab, new LinearLayout.LayoutParams(0, -2, 1));
            }
            root.addView(bar);
            root.addView(pad, new LinearLayout.LayoutParams(-1, 190));
            float[] last = new float[2];
            pad.setOnTouchListener((v, e) -> {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (e.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                    float dx = e.getX() - last[0], dy = e.getY() - last[1];
                    if (tool[0] == 0) {
                        data.values[2] += dx * 100 / v.getWidth();
                        data.values[3] += dy * 100 / v.getHeight();
                    } else if (tool[0] == 1) {
                        data.values[1] += dx / 3;
                    } else {
                        data.values[0] = Math.max(10, Math.min(500, data.values[0] - dy / 2));
                    }
                    if (!data.keys.isEmpty()) {
                        data.keys.put(video.getCurrentPosition(), java.util.Arrays.copyOf(data.values, 4));
                    }
                    info.run();
                }
                last[0] = e.getX();
                last[1] = e.getY();
                return true;
            });
            info.run();
            Graph graph = new Graph(activity);
            button("◇ Adicionar / remover keyframe", () -> {
                int time = video.getCurrentPosition();
                if (data.keys.remove(time) == null) {
                    data.keys.put(time, java.util.Arrays.copyOf(data.values, 4));
                }
                graph.setVisibility(data.keys.size() < 2 ? View.GONE : View.VISIBLE);
                graph.invalidate();
            });
            graph.setVisibility(data.keys.size() < 2 ? View.GONE : View.VISIBLE);
            root.addView(graph, new LinearLayout.LayoutParams(-1, 240));
        } else if (mode == FILL) {
            int[] colors = {0, 0xFFFFFF, 0x000000, 0xF44336, 0xFF9800, 0xFFEB3B,
                    0x4CAF50, 0x00BCD4, 0x2196F3, 0x3F51B5, 0x9C27B0, 0xE91E63};
            LinearLayout row = null;
            for (int i = 0; i < colors.length; i++) {
                if (i % 6 == 0) {
                    row = new LinearLayout(activity);
                    root.addView(row);
                }
                int color = colors[i];
                TextView swatch = text(color == 0 ? "✕" : "");
                swatch.setGravity(Gravity.CENTER);
                android.graphics.drawable.GradientDrawable circle =
                        new android.graphics.drawable.GradientDrawable();
                circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                circle.setColor(color == 0 ? 0xFF444455 : 0xFF000000 | color);
                circle.setStroke(2, Color.GRAY);
                swatch.setBackground(circle);
                swatch.setOnClickListener(v -> data.fill = color == 0 ? 0 : 0xFF000000 | color);
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(72, 72);
                size.setMargins(14, 8, 14, 8);
                row.addView(swatch, size);
            }
            TextView label = text("Intensidade do preenchimento");
            SeekBar bar = new SeekBar(activity);
            bar.setProgress(data.fillAmount);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                    data.fillAmount = progress;
                }

                @Override public void onStartTrackingTouch(SeekBar s) { }
                @Override public void onStopTrackingTouch(SeekBar s) { }
            });
            root.addView(label);
            root.addView(bar);
        } else if (mode == PRESETS) {
            // zoom inicial, zoom final, rotação inicial, saturação, contraste
            float[][] models = {{100, 140, 0, 100, 100}, {160, 100, 0, 110, 115},
                    {130, 100, -15, 120, 110}, {100, 112, 0, 0, 135}, {100, 108, 0, 75, 120}};
            String[] names = {"Zoom In suave", "Impacto", "Giro de entrada",
                    "Preto e branco dramático", "Cinema"};
            for (int i = 0; i < models.length; i++) {
                float[] m = models[i];
                button(names[i], () -> {
                    int length = video.getDuration();
                    int end = m[0] > m[1] ? Math.min(length, 700) : length;
                    data.keys.clear();
                    data.keys.put(0, new float[]{m[0], m[2], 0, 0});
                    data.keys.put(end, new float[]{m[1], 0, 0, 0});
                    data.values[7] = m[3];
                    data.values[6] = m[4];
                    dialog.dismiss();
                });
            }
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
        window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.rgb(28, 30, 44)));
        window.setWindowAnimations(android.R.style.Animation_InputMethod);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        window.setLayout(-1, activity.getResources().getDisplayMetrics().heightPixels / 3);
    }

    private void button(String name, Runnable action) {
        TextView view = text(name);
        view.setTextSize(12);
        view.setPadding(0, 14, 0, 14);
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
            float w = getWidth() - 60, h = getHeight() - 100;
            float[] c = data.curve;
            float x1 = 30 + c[0] * w, y1 = 40 + h - c[1] * h;
            float x2 = 30 + c[2] * w, y2 = 40 + h - c[3] * h;
            android.graphics.Path line = new android.graphics.Path();
            line.moveTo(30, 40 + h);
            line.cubicTo(x1, y1, x2, y2, 30 + w, 40);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(5);
            paint.setColor(Color.rgb(0, 220, 130));
            canvas.drawPath(line, paint);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.YELLOW);
            canvas.drawLine(30, 40 + h, x1, y1, paint);
            canvas.drawLine(30 + w, 40, x2, y2, paint);
            canvas.drawCircle(x1, y1, 11, paint);
            canvas.drawCircle(x2, y2, 11, paint);
            paint.setTextSize(26);
            canvas.drawText("Curva • keyframes: " + data.keys.size(), 30, getHeight() - 10, paint);
        }

        @Override
        public boolean onTouchEvent(android.view.MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float x = Math.max(0, Math.min(1, (e.getX() - 30) / (getWidth() - 60)));
            float y = Math.max(0, Math.min(1, 1 - (e.getY() - 40) / (getHeight() - 100)));
            int point = x < 0.5f ? 0 : 2;
            data.curve[point] = x;
            data.curve[point + 1] = y;
            invalidate();
            return true;
        }
    }
}
