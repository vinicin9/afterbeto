package com.vinicin9.afterbeto;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Painel de efeito: réguas, keyframes e curva. */
final class FxPanel {
    private static final String[] NAMES = {"Magnitude", "Frequência", "Evolução"};
    private static final float[] MAX = {2, 3, 100};
    private static final int GOLD = 0xFFF5C542;

    private final EditorBase editor;
    private final Adjustments a;
    private final Dialog dialog;
    private final LinearLayout body;
    private final TextView[] values = new TextView[3];
    private final View[] rulers = new View[3];
    private boolean graph;
    private TextView keyButton;

    FxPanel(EditorBase editor, Adjustments a) {
        this.editor = editor;
        this.a = a;
        dialog = new Dialog(editor);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = row();
        LinearLayout side = column();
        side.addView(button("←", v -> dialog.dismiss()), new LinearLayout.LayoutParams(-1, 0, 1));
        keyButton = button("◇+", v -> toggleKey());
        side.addView(keyButton, new LinearLayout.LayoutParams(-1, 0, 1));
        side.addView(button("∿", v -> { graph = !graph; fill(); }), new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(side, new LinearLayout.LayoutParams(dp(48), -1));
        LinearLayout main = column();
        LinearLayout header = row();
        MotionPreset motion = MotionPreset.find(a.motion);
        String title = motion != null ? motion.label : a.dist >= 0 ? Fx.NAMES[a.dist] : "Efeito";
        if (motion != null && a.dist >= 0) title += " + " + Fx.NAMES[a.dist];
        header.addView(button("▼  " + title, null), new LinearLayout.LayoutParams(0, -1, 1));
        TextView trash = button("🗑", v -> {
            a.motion = null;
            a.dist = -1;
            a.fxKeys.clear();
            editor.refreshEffect();
            dialog.dismiss();
        });
        Icons.set(trash, "🗑");
        header.addView(trash, new LinearLayout.LayoutParams(dp(48), -1));
        main.addView(header, new LinearLayout.LayoutParams(-1, dp(40)));
        body = column();
        main.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(main, new LinearLayout.LayoutParams(0, -1, 1));
        dialog.setContentView(root);
        fill();
    }

    void show() {
        dialog.show();
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0xFF2E3149));
        w.setGravity(Gravity.BOTTOM);
        w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
        w.setWindowAnimations(android.R.style.Animation_InputMethod);
        w.getDecorView().setPadding(0, 0, 0, 0);
        w.setLayout(-1, dp(230));
        keyButton.post(new Runnable() {
            public void run() {
                if (!dialog.isShowing()) return;
                refresh();
                keyButton.postDelayed(this, 100);
            }
        });
    }

    private int now() { return editor.videoView.getCurrentPosition(); }

    private Integer keyHere() {
        Integer x = a.fxKeys.floorKey(now() + 80);
        return x != null && x >= now() - 80 ? x : null;
    }

    private void toggleKey() {
        Integer here = keyHere();
        if (here != null) {
            float[] v = a.fxKeys.remove(here);
            if (a.fxKeys.isEmpty()) { a.force = v[0]; a.rate = v[1]; a.seed = v[2]; }
        } else {
            a.fxKeys.put(now(), Fx.params(a, now()));
        }
        editor.timelineSeekBar.invalidate();
        refresh();
    }

    private void set(int i, float value) {
        value = Math.max(0, Math.min(MAX[i], value));
        if (a.fxKeys.isEmpty()) {
            if (i == 0) a.force = value; else if (i == 1) a.rate = value; else a.seed = value;
        } else {
            float[] v = Fx.params(a, now());
            v[i] = value;
            Integer here = keyHere();
            a.fxKeys.put(here != null ? here : now(), v);
            editor.timelineSeekBar.invalidate();
        }
        refresh();
    }

    private void refresh() {
        float[] v = Fx.params(a, now());
        keyButton.setText(keyHere() != null ? "◆−" : "◇+");
        for (int i = 0; i < 3; i++) {
            if (values[i] == null) continue;
            values[i].setText(i == 0 ? String.valueOf(Math.round(v[0] * 50))
                    : String.format(java.util.Locale.getDefault(), i == 1 ? "%.2fx" : "%.2f", v[i]));
            rulers[i].invalidate();
        }
    }

    private void fill() {
        body.removeAllViews();
        if (graph) {
            values[0] = values[1] = values[2] = null;
            CurveView curve = new CurveView(editor) {
                @Override
                public boolean onTouchEvent(MotionEvent e) {
                    boolean used = super.onTouchEvent(e);
                    System.arraycopy(points(), 0, a.fxCurve, 0, 4);
                    return used;
                }
            };
            System.arraycopy(a.fxCurve, 0, curve.points(), 0, 4);
            LinearLayout presets = row();
            for (int i = 0; i < CurveView.NAMES.length; i++) {
                final int index = i;
                presets.addView(button(CurveView.NAMES[i], v -> {
                    curve.setPreset(index);
                    System.arraycopy(curve.points(), 0, a.fxCurve, 0, 4);
                }), new LinearLayout.LayoutParams(0, -1, 1));
            }
            body.addView(presets, new LinearLayout.LayoutParams(-1, dp(36)));
            body.addView(curve, new LinearLayout.LayoutParams(-1, 0, 1));
            return;
        }
        for (int i = 0; i < 3; i++) {
            final int index = i;
            LinearLayout line = row();
            line.addView(button(NAMES[i], null), new LinearLayout.LayoutParams(dp(80), -1));
            rulers[i] = ruler(index);
            line.addView(rulers[i], new LinearLayout.LayoutParams(0, -1, 1));
            values[i] = button("", v -> type(index));
            line.addView(values[i], new LinearLayout.LayoutParams(dp(64), -1));
            body.addView(line, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        refresh();
    }

    private View ruler(int index) {
        Paint paint = new Paint();
        float[] last = new float[1];
        View view = new View(editor) {
            @Override
            protected void onDraw(Canvas c) {
                float step = dp(6), width = MAX[index] / getWidth();
                float shift = (Fx.params(a, now())[index] / width) % step;
                paint.setColor(0x66FFFFFF);
                for (float x = step - shift; x < getWidth(); x += step)
                    c.drawRect(x, getHeight() * .2f, x + 2, getHeight() * .8f, paint);
                paint.setColor(GOLD);
                c.drawRect(getWidth() / 2f - 2, 0, getWidth() / 2f + 2, getHeight(), paint);
            }
        };
        view.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_MOVE)
                set(index, Fx.params(a, now())[index] + (last[0] - e.getX()) * MAX[index] / v.getWidth());
            last[0] = e.getX();
            return true;
        });
        return view;
    }

    private void type(int index) {
        EditText input = new EditText(editor);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        new AlertDialog.Builder(editor).setTitle(NAMES[index]).setView(input)
                .setPositiveButton("OK", (d, w) -> {
                    try {
                        float n = Float.parseFloat(input.getText().toString().replace(',', '.'));
                        set(index, index == 0 ? n / 50 : n);
                    } catch (NumberFormatException e) {
                        editor.message("Digite um número.");
                    }
                }).show();
    }

    private TextView button(String text, View.OnClickListener action) {
        TextView view = new TextView(editor);
        view.setText(text);
        view.setTextColor(Color.WHITE);
        view.setTextSize(text.length() < 3 ? 18 : 11);
        view.setGravity(Gravity.CENTER);
        if (action != null) Icons.press(view);
        if (action != null) view.setOnClickListener(action);
        else {
            GradientDrawable box = new GradientDrawable();
            box.setColor(0x22000000);
            box.setCornerRadius(dp(8));
            view.setBackground(box);
        }
        return view;
    }

    private LinearLayout row() { return new LinearLayout(editor); }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(editor);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private int dp(float v) { return (int) (v * editor.getResources().getDisplayMetrics().density + .5f); }
}
