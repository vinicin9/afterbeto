package com.vinicin9.afterbeto;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Barra inferior e painel "Adicionar" com os vídeos do aparelho. */
final class MediaPanel {
    private static final int BAR = 0xFF151827, PANEL = 0xFF16282C, ACCENT = 0xFF00FF88;

    static View bar(EditorBase e, Runnable effects, Runnable format) {
        LinearLayout row = new LinearLayout(e);
        tab(e, row, 0, "Adicionar", () -> open(e));
        tab(e, row, 1, "Biblioteca", e::openVideoPicker);
        tab(e, row, 2, "Efeitos", effects);
        tab(e, row, 3, "Ajuste", () -> AdjustLayers.create(e));
        tab(e, row, 4, "Camadas", () -> Layers.menu(e));
        tab(e, row, 5, "Formato", format);
        HorizontalScrollView bar = new HorizontalScrollView(e);
        bar.setHorizontalScrollBarEnabled(false);
        bar.setBackgroundColor(BAR);
        bar.addView(row, new ViewGroup.LayoutParams(-2, -1));
        android.widget.HorizontalScrollView tools = new HorizontalScrollView(e);
        tools.setBackgroundColor(BAR);
        tools.setVisibility(View.GONE);
        AdjustLayers.strip = new LinearLayout(e);
        tools.addView(AdjustLayers.strip, new ViewGroup.LayoutParams(-2, -1));
        AdjustLayers.selected = null;
        FrameLayout holder = new FrameLayout(e);
        holder.addView(bar, new FrameLayout.LayoutParams(-1, -1));
        holder.addView(tools, new FrameLayout.LayoutParams(-1, -1));
        return holder;
    }

    private static void tab(EditorBase e, LinearLayout row, int icon, String name, Runnable action) {
        boolean main = icon == 0;
        LinearLayout tab = new LinearLayout(e);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        View image = new View(e);
        image.setBackground(new Glyph(icon, dp(e, 1)));
        tab.addView(image, new LinearLayout.LayoutParams(dp(e, 32), dp(e, 32)));
        TextView label = new TextView(e);
        label.setText(name);
        label.setTextSize(10);
        label.setSingleLine(true);
        label.setTextColor(main ? ACCENT : 0xFF9AA0B4);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(e, 4), 0, 0);
        tab.addView(label);
        tab.setOnClickListener(v -> action.run());
        Icons.press(tab);
        row.addView(tab, new LinearLayout.LayoutParams(dp(e, 64), -1));
    }

    /** Ícones desenhados numa grade de 32 x 32. */
    private static final class Glyph extends android.graphics.drawable.Drawable {
        private final int kind;
        private final float unit;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        Glyph(int kind, float unit) {
            this.kind = kind;
            this.unit = unit;
        }

        @Override
        public void draw(android.graphics.Canvas c) {
            c.save();
            c.scale(unit, unit);
            paint.setStrokeWidth(2);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setColor(0xFF9AA0B4);
            if (kind == 0) {
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(ACCENT);
                c.drawRoundRect(0, 0, 32, 32, 9, 9, paint);
                paint.setColor(0xFF07140D);
                c.drawRect(9, 15, 23, 17, paint);
                c.drawRect(15, 9, 17, 23, paint);
            } else if (kind == 1) {
                c.drawRoundRect(7, 7, 25, 25, 3, 3, paint);
                c.drawLine(8, 22, 14, 16, paint);
                c.drawLine(14, 16, 24, 24, paint);
                c.drawCircle(20, 12, 1.5f, paint);
            } else if (kind == 2) {
                c.drawLine(7, 25, 20, 12, paint);
                c.drawLine(23, 6, 23, 10, paint);
                c.drawLine(21, 8, 25, 8, paint);
                c.drawLine(12, 7, 12, 9, paint);
                c.drawLine(24, 18, 26, 18, paint);
            } else if (kind == 3) {
                for (int i = 0; i < 3; i++) {
                    c.drawLine(7, 9 + i * 7, 25, 9 + i * 7, paint);
                    c.drawCircle(i == 1 ? 20 : 12, 9 + i * 7, 2.5f, paint);
                }
            } else if (kind == 4) {
                android.graphics.Path top = new android.graphics.Path();
                top.moveTo(16, 6);
                top.lineTo(26, 12);
                top.lineTo(16, 18);
                top.lineTo(6, 12);
                top.close();
                c.drawPath(top, paint);
                c.drawLine(6, 19, 16, 25, paint);
                c.drawLine(16, 25, 26, 19, paint);
            } else {
                c.drawRoundRect(6, 9, 26, 23, 2, 2, paint);
                c.drawLine(10, 13, 10, 16, paint);
                c.drawLine(10, 13, 13, 13, paint);
                c.drawLine(22, 19, 22, 16, paint);
                c.drawLine(22, 19, 19, 19, paint);
            }
            c.restore();
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static void open(EditorBase e) {
        String permission = Build.VERSION.SDK_INT >= 33
                ? Manifest.permission.READ_MEDIA_VIDEO : Manifest.permission.READ_EXTERNAL_STORAGE;
        boolean allowed = e.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
        if (Build.VERSION.SDK_INT >= 34) allowed |= e.checkSelfPermission(
                "android.permission.READ_MEDIA_VISUAL_USER_SELECTED") == PackageManager.PERMISSION_GRANTED;
        if (!allowed) {
            e.requestPermissions(new String[]{permission}, 2001);
            e.message("Libere os vídeos e toque em Adicionar de novo.");
            return;
        }

        List<Uri> videos = new ArrayList<>();
        try (Cursor c = e.getContentResolver().query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.Video.Media._ID}, null, null,
                MediaStore.Video.Media.DATE_ADDED + " DESC")) {
            while (c != null && c.moveToNext())
                videos.add(ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(0)));
        }

        Dialog d = new Dialog(e);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(e);
        LinearLayout main = new LinearLayout(e);
        main.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(e);
        title.setText(videos.isEmpty() ? "Nenhum vídeo encontrado" : "Mídia");
        title.setTextColor(ACCENT);
        title.setPadding(32, 24, 32, 16);
        main.addView(title);

        ExecutorService worker = Executors.newFixedThreadPool(2);
        GridView grid = new GridView(e);
        int cell = dp(e, 96);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(cell);
        grid.setHorizontalSpacing(dp(e, 4));
        grid.setVerticalSpacing(dp(e, 4));
        grid.setAdapter(new BaseAdapter() {
            public int getCount() { return videos.size(); }
            public Object getItem(int i) { return videos.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                ImageView image = old != null ? (ImageView) old : new ImageView(e);
                image.setLayoutParams(new AbsListView.LayoutParams(-1, cell));
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                image.setBackgroundColor(0xFF0C0C18);
                image.setImageDrawable(null);
                Uri uri = videos.get(i);
                image.setTag(uri);
                worker.execute(() -> {
                    Bitmap thumb = thumbnail(e, uri);
                    image.post(() -> { if (uri.equals(image.getTag())) image.setImageBitmap(thumb); });
                });
                return image;
            }
        });
        grid.setOnItemClickListener((p, v, i, id) -> {
            d.dismiss();
            add(e, videos.get(i));
        });
        main.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(main, new LinearLayout.LayoutParams(0, -1, 1));

        LinearLayout side = new LinearLayout(e);
        side.setOrientation(LinearLayout.VERTICAL);
        side.addView(item(e, "⚙", "Ajuste", Color.WHITE, () -> { d.dismiss(); AdjustLayers.create(e); }), tall());
        side.addView(item(e, "▤", "Arquivos", Color.WHITE, () -> { d.dismiss(); e.openVideoPicker(); }), tall());
        side.addView(item(e, "✕", "Fechar", Color.WHITE, d::dismiss), tall());
        root.addView(side, new LinearLayout.LayoutParams(dp(e, 72), -1));

        d.setContentView(root);
        d.setOnDismissListener(x -> worker.shutdown());
        d.show();
        Window w = d.getWindow();
        GradientDrawable back = new GradientDrawable();
        back.setColor(PANEL);
        back.setCornerRadius(dp(e, 14));
        w.setBackgroundDrawable(back);
        w.getDecorView().setPadding(0, 0, 0, 0);
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, dp(e, 300));
    }

    /** Usa o mesmo caminho de importação do seletor de arquivos. */
    private static void add(EditorBase e, Uri uri) {
        e.onActivityResult(EditorBase.REQUEST_VIDEO, Activity.RESULT_OK, new Intent().setData(uri));
    }

    @SuppressWarnings("deprecation")
    private static Bitmap thumbnail(EditorBase e, Uri uri) {
        try {
            if (Build.VERSION.SDK_INT >= 29)
                return e.getContentResolver().loadThumbnail(uri, new Size(256, 256), null);
            return MediaStore.Video.Thumbnails.getThumbnail(e.getContentResolver(),
                    ContentUris.parseId(uri), MediaStore.Video.Thumbnails.MINI_KIND, null);
        } catch (Exception error) {
            return null;
        }
    }

    private static TextView item(EditorBase e, String icon, String name, int color, Runnable action) {
        TextView view = new TextView(e);
        view.setText(icon + "\n" + name);
        view.setTextColor(color);
        view.setTextSize(12);
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(v -> action.run());
        Icons.press(view);
        return view;
    }

    private static LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, -1, 1); }

    private static LinearLayout.LayoutParams tall() { return new LinearLayout.LayoutParams(-1, 0, 1); }

    private static int dp(EditorBase e, int v) {
        return Math.round(v * e.getResources().getDisplayMetrics().density);
    }
}
