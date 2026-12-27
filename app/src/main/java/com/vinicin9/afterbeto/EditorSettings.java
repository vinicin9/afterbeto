package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

public final class EditorSettings {
    public static final int BG = 0, PANEL = 1, BUTTON = 2, ACCENT = 3;
    private static final String[] NAMES = {"Preto", "Branco", "Natal", "Halloween", "Páscoa"};
    private static final int[][] COLORS = {
            {0xFF15171F, 0xFF222434, 0xFF2B2E42, 0xFFFFC832},
            {0xFFF2F2F5, 0xFF8A8FA3, 0xFF62677D, 0xFFFFD766},
            {0xFF0F2A1D, 0xFF7A1620, 0xFF1F5C3A, 0xFFFFD766},
            {0xFF120A18, 0xFF2D1B3D, 0xFF5A2E0E, 0xFFFF8A1F},
            {0xFF2E2A45, 0xFF6C5B9E, 0xFF3F7F78, 0xFFFFE38A}};

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("editor_settings", Context.MODE_PRIVATE);
    }

    public static int color(Context c, int role) {
        return COLORS[prefs(c).getInt("theme", 0)][role];
    }

    public static int intensity(Context c) {
        return prefs(c).getInt("intensity", 100);
    }

    /** Abra de qualquer tela. onChange pode ser null. */
    public static void show(Activity a, Runnable onChange) {
        new AlertDialog.Builder(a)
                .setTitle("Configurações")
                .setItems(new String[]{"Tema", "Intensidade dos efeitos"}, (d, i) -> {
                    if (i == 0) themes(a);
                    else slider(a, onChange);
                })
                .show();
    }

    private static void themes(Activity a) {
        new AlertDialog.Builder(a)
                .setTitle("Tema")
                .setItems(NAMES, (d, i) -> {
                    prefs(a).edit().putInt("theme", i).apply();
                    a.recreate();
                })
                .show();
    }

    private static void slider(Activity a, Runnable onChange) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 24, 40, 24);
        TextView value = new TextView(a);
        value.setText(intensity(a) + "%");
        SeekBar bar = new SeekBar(a);
        bar.setMax(100);
        bar.setProgress(intensity(a));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean user) {
                value.setText(p + "%");
                prefs(a).edit().putInt("intensity", p).apply();
                if (onChange != null) onChange.run();
            }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        box.addView(value);
        box.addView(bar);
        new AlertDialog.Builder(a).setTitle("Intensidade dos efeitos")
                .setView(box).setPositiveButton("OK", null).show();
    }

    /** Alfinete simples em linha, no mesmo branco dos outros ícones. */
    public static Drawable pin(int size) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(size / 12f);
        Drawable d = new Drawable() {
            @Override public void draw(Canvas c) {
                float s = getBounds().width();
                c.drawCircle(s / 2, s * 0.32f, s * 0.24f, p);
                c.drawLine(s / 2, s * 0.56f, s / 2, s * 0.94f, p);
            }
            @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
            @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
        d.setBounds(0, 0, size, size);
        return d;
    }
}
