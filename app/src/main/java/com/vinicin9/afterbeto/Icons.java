package com.vinicin9.afterbeto;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

public class Icons extends Drawable {
    // Caminhos numa grade 24x24: "M x y" move, "L x y" linha, "O x y r" círculo
    private static final String[][] SHAPES = {
            {"←", "M15 4 L7 12 L15 20"}, {"🗑", "M4 7 L20 7 M9 7 L9 4 L15 4 L15 7 M6 7 L7 21 L17 21 L18 7"},
            {"⋯", "O5 12 1 O12 12 1 O19 12 1"}, {"◩", "M3 8 L3 3 L8 3 M16 21 L21 21 L21 16 M6 18 L18 6"},
            {"▦", "M3 3 L21 3 L21 21 L3 21 L3 3 M9 3 L9 21 M15 3 L15 21 M3 9 L21 9 M3 15 L21 15"},
            {"◆", "M12 3 L21 12 L12 21 L3 12 L12 3"}, {"+", "M12 4 L12 20 M4 12 L20 12"},
            {"↶", "M9 5 L4 10 L9 15 M4 10 L15 10 L20 14 L20 19"}, {"↷", "M15 5 L20 10 L15 15 M20 10 L9 10 L4 14 L4 19"},
            {"|‹", "M5 5 L5 19 M19 5 L9 12 L19 19 L19 5"}, {"›|", "M19 5 L19 19 M5 5 L15 12 L5 19 L5 5"},
            {"▶", "M7 4 L20 12 L7 20 L7 4"}, {"Ⅱ", "M8 4 L8 20 M16 4 L16 20"},
            {"≋", "M12 3 L22 8 L12 13 L2 8 L12 3 M2 13 L12 18 L22 13"}, {"⛶", "M3 9 L3 3 L9 3 M15 3 L21 3 L21 9 M21 15 L21 21 L15 21 M9 21 L3 21 L3 15"},
            {"◔", "O12 12 9 M12 12 L16 8"}, {"⌈|", "M6 4 L6 20 M20 12 L10 12 M14 8 L10 12 L14 16"},
            {"][", "M12 2 L12 22 M8 6 L3 6 L3 18 L8 18 M16 6 L21 6 L21 18 L16 18"},
            {"|⌉", "M18 4 L18 20 M4 12 L14 12 M10 8 L14 12 L10 16"},
            {"🔇", "M3 9 L7 9 L12 4 L12 20 L7 15 L3 15 L3 9 M16 9 L22 15 M22 9 L16 15"},
            {"◑", "O12 12 9 M12 3 L12 21 M12 8 L19 8 M12 13 L21 13"}, {"▣", "M3 3 L17 3 L17 17 L3 17 L3 3 M20 8 L21 21 L8 20"},
            {"✥", "M12 2 L12 22 M2 12 L22 12 M9 5 L12 2 L15 5 M9 19 L12 22 L15 19 M5 9 L2 12 L5 15 M19 9 L22 12 L19 15"},
            {"◇", "O7 7 4 M14 14 L21 14 L21 21 L14 21 L14 14 M17 2 L22 10 L12 10 L17 2"},
            {"★", "M12 2 L15 9 L22 9 L16 14 L18 21 L12 17 L6 21 L8 14 L2 9 L9 9 L12 2"},
            {"✳", "M12 2 L14 10 L22 12 L14 14 L12 22 L10 14 L2 12 L10 10 L12 2"}};

    private final Path path = new Path();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float size, lift;

    private Icons(String data, int color, float density, boolean labeled) {
        size = 24 * density;
        lift = labeled ? 10 * density : 0;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(1.8f);
        paint.setColor(color);
        String[] p = data.replaceAll("([MLO])", "$1 ").trim().split(" +");
        for (int i = 0; i < p.length; i += p[i].equals("O") ? 4 : 3) {
            float x = Float.parseFloat(p[i + 1]), y = Float.parseFloat(p[i + 2]);
            if (p[i].equals("M")) path.moveTo(x, y);
            else if (p[i].equals("L")) path.lineTo(x, y);
            else path.addCircle(x, y, Float.parseFloat(p[i + 3]), Path.Direction.CW);
        }
    }

    public static void set(TextView view, String glyph) {
        String[] parts = view.getText().toString().split("\n", 2);
        boolean labeled = parts.length == 2 || view.getTag() != null;
        for (String[] shape : SHAPES) {
            if (!shape[0].equals(glyph)) continue;
            float density = view.getResources().getDisplayMetrics().density;
            view.setForeground(new Icons(shape[1], view.getCurrentTextColor(), density, labeled));
            if (parts.length == 2) {
                view.setTag(true);
                view.setText(parts[1]);
                view.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
                view.setPadding(4, 0, 4, (int) (9 * density));
                GradientDrawable glass = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{0x38FFFFFF, 0x12FFFFFF});
                glass.setCornerRadius(20 * density);
                glass.setStroke((int) density, 0x45FFFFFF);
                view.setBackground(glass);
            } else if (!labeled) {
                view.setText("");
            }
        }
    }

    static void flash(View v, boolean down) {
        v.getOverlay().clear();
        if (down) {
            GradientDrawable light = new GradientDrawable();
            light.setColor(0x40FFFFFF);
            light.setCornerRadius(14 * v.getResources().getDisplayMetrics().density);
            light.setBounds(0, 0, v.getWidth(), v.getHeight());
            v.getOverlay().add(light);
        }
    }

    static void press(View view) {
        view.setOnTouchListener((v, e) -> {
            flash(v, e.getAction() == MotionEvent.ACTION_DOWN || e.getAction() == MotionEvent.ACTION_MOVE);
            return false;
        });
    }

    public static void apply(View view) {
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) apply(group.getChildAt(i));
        } else if (view instanceof TextView && view.hasOnClickListeners()) {
            set((TextView) view, ((TextView) view).getText().toString().split("\n")[0]);
            view.setOnTouchListener((v, e) -> {
                boolean down = e.getAction() == MotionEvent.ACTION_DOWN
                        || e.getAction() == MotionEvent.ACTION_MOVE;
                flash(v, down);
                v.animate().scaleX(down ? 0.9f : 1).scaleY(down ? 0.9f : 1).setDuration(120);
                return false;
            });
        }
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.save();
        canvas.translate(getBounds().exactCenterX() - size / 2, getBounds().exactCenterY() - size / 2 - lift);
        canvas.scale(size / 24, size / 24);
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
