
package com.afterbeto.tools;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Locale;

/** After Beto - Ferramenta Reverse */
public class ReverseActivity extends Activity {

    private static final int REQ_VIDEO = 4201;
    private static final int GOLD = 0xFFE6C14F;
    private static final int BG = 0xFF08090B;
    private static final int CARD = 0xFF121318;
    private static final int LINE = 0xFF23252C;
    private static final int GRAY = 0xFF8A8D96;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final TextView[] chips = new TextView[3];
    private final int[] fpsOptions = {24, 30, 60};

    private float d;
    private VideoView video;
    private MediaPlayer player;

    private TextView hint;
    private TextView status;
    private TextView timeText;
    private TextView playBtn;
    private TextView exportBtn;
    private TextView exportStatus;

    private SeekBar seek;
    private ProgressBar progress;

    private int fps = 24;
    private Uri videoUri;
    private int durationMs;
    private int posMs;

    private boolean reversing;
    private boolean exporting;

    private VideoReverser reverser;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        d = getResources().getDisplayMetrics().density;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFitsSystemWindows(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(12), dp(18), dp(40));

        scroll.addView(col);

        TextView back = label("‹ After Beto Tools", 15, GOLD, true);
        back.setOnClickListener(v -> finish());
        col.addView(back);

        TextView eyebrow = label("ENGINE WORKSPACE", 10, GOLD, true);
        eyebrow.setLetterSpacing(0.15f);
        col.addView(eyebrow, lp(-1, -2, 14));

        col.addView(label("Reverse", 30, 0xFFFFFFFF, true),
                lp(-1, -2, 4));

        col.addView(label(
                "Inverta um vídeo quadro a quadro e exporte um novo MP4 de alta qualidade.",
                13, 0xFFC9CBD2, false), lp(-1, -2, 4));

        // Prévia
        FrameLayout card = new FrameLayout(this);
        card.setBackground(box(0xFF101116, 24, LINE));

        video = new VideoView(this);
        video.setVisibility(View.INVISIBLE);

        card.addView(video, new FrameLayout.LayoutParams(
                -1, -1, Gravity.CENTER));

        hint = label(
                "SELECIONAR MÍDIA\nA prévia não altera o original",
                11, 0xFF777A83, true);

        hint.setGravity(Gravity.CENTER);

        card.addView(hint, new FrameLayout.LayoutParams(
                -2, -2, Gravity.CENTER));

        col.addView(card, lp(-1, dp(210), 16));

        video.setOnPreparedListener(mp -> {
            player = mp;
            durationMs = mp.getDuration();
            seek.setMax(durationMs);
            posMs = 0;
            seek.setProgress(0);
            updateTime();
            video.seekTo(1);
        });

        // Barra do player
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(box(CARD, 16, LINE));
        bar.setPadding(dp(12), 0, dp(14), 0);

        playBtn = label("▶", 18, GOLD, true);
        playBtn.setPadding(dp(8), dp(10), dp(12), dp(10));

        playBtn.setOnClickListener(v -> toggleReverse());

        bar.addView(playBtn);

        seek = new SeekBar(this);
        seek.setProgressTintList(ColorStateList.valueOf(GOLD));
        seek.setThumbTintList(ColorStateList.valueOf(GOLD));

        seek.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar s, int p, boolean fromUser) {

                if (!fromUser) return;

                posMs = p;
                updateTime();
                seekPlayer(p);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
                stopReverse();
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {}
        });

        bar.addView(seek,
                new LinearLayout.LayoutParams(0, -2, 1f));

        timeText = label("00:00", 11, 0xFFC9CBD2, false);
        bar.addView(timeText);

        col.addView(bar, lp(-1, dp(48), 8));

        status = label(
                "Nenhum vídeo selecionado", 12, GRAY, false);

        col.addView(status, lp(-1, -2, 10));

        // Escolher vídeo
        TextView choose = label(
                "Escolher vídeo", 15, 0xFFFFFFFF, true);

        choose.setGravity(Gravity.CENTER);
        choose.setPadding(0, dp(16), 0, dp(16));
        choose.setBackground(box(CARD, 16, LINE));
        choose.setOnClickListener(v -> pickVideo());

        col.addView(choose, lp(-1, -2, 12));

        // Opções
        col.addView(label(
                "REVERSÃO DE VÍDEO", 11, GOLD, true),
                lp(-1, -2, 28));

        col.addView(label(
                "Os quadros são lidos do fim ao começo e gravados em um novo MP4 H.264. O vídeo original não é alterado.",
                12, GRAY, false), lp(-1, -2, 8));

        col.addView(label(
                "FPS DE SAÍDA", 11, GOLD, true),
                lp(-1, -2, 18));

        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);

        for (int i = 0; i < 3; i++) {
            final int idx = i;

            TextView chip = label(
                    String.valueOf(fpsOptions[i]),
                    13, 0xFFFFFFFF, true);

            chip.setGravity(Gravity.CENTER);

            chip.setOnClickListener(v -> {
                fps = fpsOptions[idx];
                updateChips();
            });

            LinearLayout.LayoutParams cl =
                    new LinearLayout.LayoutParams(dp(96), dp(38));

            cl.rightMargin = dp(8);

            chipRow.addView(chip, cl);
            chips[i] = chip;
        }

        col.addView(chipRow, lp(-1, -2, 8));
        updateChips();

        // Exportar
        exportBtn = label(
                "Exportar vídeo invertido",
                15, 0xFF1A1405, true);

        exportBtn.setGravity(Gravity.CENTER);
        exportBtn.setPadding(0, dp(18), 0, dp(18));
        exportBtn.setBackground(box(GOLD, 16, 0));

        exportBtn.setOnClickListener(v -> startExport());

        col.addView(exportBtn, lp(-1, -2, 20));

        progress = new ProgressBar(
                this, null,
                android.R.attr.progressBarStyleHorizontal);

        progress.setMax(100);
        progress.setProgressTintList(ColorStateList.valueOf(GOLD));
        progress.setVisibility(View.GONE);

        col.addView(progress, lp(-1, -2, 10));

        exportStatus = label(
                "", 12, 0xFFC9CBD2, false);

        col.addView(exportStatus, lp(-1, -2, 6));

        col.addView(label(
                "A exportação gera um novo vídeo sem áudio. O arquivo original permanece intacto.",
                12, GRAY, false), lp(-1, -2, 10));

        setContentView(scroll);
    }

    private int dp(int v) {
        return (int) (v * d);
    }

    private TextView label(
            String s, int sp, int color, boolean bold) {

        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);

        if (bold) {
            t.setTypeface(
                    t.getTypeface(),
                    android.graphics.Typeface.BOLD);
        }

        return t;
    }

    private GradientDrawable box(
            int fill, int radiusDp, int stroke) {

        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusDp * d);

        if (stroke != 0) {
            g.setStroke((int) d, stroke);
        }

        return g;
    }

    private LinearLayout.LayoutParams lp(
            int w, int h, int topDp) {

        LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(w, h);

        p.topMargin = dp(topDp);
        return p;
    }

    private void updateChips() {
        for (int i = 0; i < 3; i++) {
            boolean on = fpsOptions[i] == fps;

            chips[i].setBackground(box(
                    on ? GOLD : CARD, 14,
                    on ? 0 : LINE));

            chips[i].setTextColor(
                    on ? 0xFF1A1405 : 0xFFFFFFFF);
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    // Selecionar vídeo

    private void pickVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");

        startActivityForResult(i, REQ_VIDEO);
    }

    @Override
    protected void onActivityResult(
            int req, int res, Intent data) {

        super.onActivityResult(req, res, data);

        if (req == REQ_VIDEO
                && res == RESULT_OK
                && data != null
                && data.getData() != null) {

            Uri uri = data.getData();

            try {
                getContentResolver().takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}

            loadVideo(uri);
        }
    }

    private void loadVideo(Uri uri) {
        stopReverse();

        videoUri = uri;
        player = null;

        hint.setVisibility(View.GONE);
        video.setVisibility(View.VISIBLE);
        video.setVideoURI(uri);

        String name = "Vídeo selecionado";
        Cursor c = null;

        try {
            c = getContentResolver().query(
                    uri,
                    new String[]{OpenableColumns.DISPLAY_NAME},
                    null, null, null);

            if (c != null && c.moveToFirst()
                    && c.getString(0) != null) {
                name = c.getString(0);
            }

        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }

        status.setText(name);
    }

    // Prévia reversa

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!reversing) return;

            posMs -= 40;

            if (posMs <= 0) {
                posMs = 0;
                seekTo(0);
                stopReverse();
                return;
            }

            seekTo(posMs);
            handler.postDelayed(this, 40);
        }
    };

    private void toggleReverse() {
        if (videoUri == null || player == null) {
            toast("Escolha um vídeo primeiro");
            return;
        }

        if (reversing) {
            stopReverse();
        } else {
            startReverse();
        }
    }

    private void startReverse() {
        if (posMs <= 50) posMs = durationMs;

        reversing = true;
        playBtn.setText("Ⅱ");

        handler.post(tick);
    }

    private void stopReverse() {
        reversing = false;
        playBtn.setText("▶");
        handler.removeCallbacks(tick);
    }

    private void seekTo(int ms) {
        seek.setProgress(ms);
        updateTime();
        seekPlayer(ms);
    }

    private void seekPlayer(int ms) {
        if (player == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            player.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
        } else {
            video.seekTo(ms);
        }
    }

    private void updateTime() {
        int s = posMs / 1000;

        timeText.setText(String.format(
                Locale.US, "%02d:%02d",
                s / 60, s % 60));
    }

    // Exportação

    private void startExport() {

        if (exporting) {
            if (reverser != null) reverser.cancel();
            return;
        }

        if (videoUri == null) {
            toast("Escolha um vídeo primeiro");
            return;
        }

        stopReverse();

        exporting = true;
        exportBtn.setText("Cancelar exportação");

        progress.setProgress(0);
        progress.setVisibility(View.VISIBLE);

        exportStatus.setText("Preparando exportação...");

        File dir = getExternalFilesDir(null);

        if (dir == null) dir = getCacheDir();

        final File out = new File(
                dir,
                "reverse_" + System.currentTimeMillis() + ".mp4");

        final VideoReverser rv = new VideoReverser();
        reverser = rv;

        final Uri src = videoUri;
        final int outFps = fps;
        final Context appCtx = getApplicationContext();

        new Thread(() -> {

            rv.run(appCtx, src, outFps, out,
                    new VideoReverser.Listener() {

                @Override
                public void onProgress(int p) {
                    runOnUiThread(() -> {
                        progress.setProgress(p);
                        exportStatus.setText(
                                "Exportando... " + p + "%");
                    });
                }

                @Override
                public void onDone(File file) {

                    final String msg = saveResult(file);

                    runOnUiThread(() -> {
                        resetExportUi();
                        exportStatus.setText(msg);
                        toast("Reverse concluído!");
                    });
                }

                @Override
                public void onError(String m) {
                    runOnUiThread(() -> {
                        resetExportUi();
                        exportStatus.setText("Erro: " + m);
                    });
                }
            });

        }).start();
    }

    private void resetExportUi() {
        exporting = false;
        reverser = null;
        exportBtn.setText("Exportar vídeo invertido");
        progress.setVisibility(View.GONE);
    }

    private String saveResult(File f) {

        if (Build.VERSION.SDK_INT < 29) {
            return "Pronto! Arquivo: " + f.getAbsolutePath();
        }

        InputStream is = null;
        OutputStream os = null;
        Uri u = null;

        try {
            ContentValues v = new ContentValues();

            v.put(MediaStore.Video.Media.DISPLAY_NAME, f.getName());
            v.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");

            v.put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MOVIES + "/AfterBeto");

            u = getContentResolver().insert(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);

            if (u == null) {
                return "Pronto! Arquivo: " + f.getAbsolutePath();
            }

            os = getContentResolver().openOutputStream(u);
            is = new FileInputStream(f);

            if (os == null) {
                throw new IllegalStateException(
                        "Não foi possível abrir o arquivo de destino.");
            }

            byte[] buf = new byte[65536];
            int n;

            while ((n = is.read(buf)) > 0) {
                os.write(buf, 0, n);
            }

            os.flush();
            f.delete();

            return "Pronto! Salvo em Filmes/AfterBeto.";

        } catch (Exception e) {

            if (u != null) {
                try {
                    getContentResolver().delete(u, null, null);
                } catch (Exception ignored) {}
            }

            return "Vídeo exportado, mas não foi possível salvar na galeria: "
                    + e.getMessage();

        } finally {
            try {
                if (is != null) is.close();
            } catch (Exception ignored) {}

            try {
                if (os != null) os.close();
            } catch (Exception ignored) {}
        }
    }

    @Override
    protected void onDestroy() {
        stopReverse();

        if (reverser != null) {
            reverser.cancel();
        }

        super.onDestroy();
    }
}


/**
 * Motor de exportação reversa.
 * Codificação MP4 H.264 através do MediaCodec.
 */
class VideoReverser {

    interface Listener {
        void onProgress(int percent);
        void onDone(File file);
        void onError(String message);
    }

    private volatile boolean cancelled = false;

    private MediaCodec enc;
    private MediaMuxer mux;

    private int track = -1;
    private boolean muxStarted = false;

    void cancel() {
        cancelled = true;
    }

    void run(
            Context ctx,
            Uri src,
            int fps,
            File out,
            Listener listener) {

        MediaMetadataRetriever retriever =
                new MediaMetadataRetriever();

        String error = null;
        boolean success = false;

        try {
            retriever.setDataSource(ctx, src);

            String ds = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION);

            long durationMs =
                    ds == null ? 0 : Long.parseLong(ds);

            if (durationMs <= 0) {
                throw new IllegalStateException(
                        "Não consegui ler a duração do vídeo.");
            }

            int total = (int) Math.max(
                    1, durationMs * fps / 1000L);

            Bitmap first = retriever.getFrameAtTime(
                    0, MediaMetadataRetriever.OPTION_CLOSEST);

            if (first == null) {
                throw new IllegalStateException(
                        "Não consegui ler os quadros do vídeo.");
            }

            float scale = Math.min(
                    1f,
                    1920f / Math.max(
                            first.getWidth(), first.getHeight()));

            int width = Math.max(
                    2, ((int) (first.getWidth() * scale)) & ~1);

            int height = Math.max(
                    2, ((int) (first.getHeight() * scale)) & ~1);

            first.recycle();

            MediaFormat format = MediaFormat.createVideoFormat(
                    MediaFormat.MIMETYPE_VIDEO_AVC,
                    width,
                    height);

            format.setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities
                            .COLOR_FormatYUV420Flexible);

            long bitrate = Math.min(
                    40000000L,
                    Math.max(
                            2000000L,
                            (long) width * h
