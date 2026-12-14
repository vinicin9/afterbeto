package com.vinicin9.afterbeto;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.util.ArrayList;
import java.util.Locale;

/** Editor - Etapa 1: adicionar vídeos, timeline, tocar, buscar, excluir. */
public class EditorActivity extends Activity {

    private static final int PICK_VIDEO = 1;

    private static class Clip {
        Uri uri;
        long dur;    // duração em ms
        long start;  // início na timeline em ms
        Bitmap thumb;
    }

    private final ArrayList<Clip> clips = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private VideoView video;
    private HorizontalScrollView hscroll;
    private LinearLayout track;
    private TextView timeLabel, playBtn;

    private int current = -1;
    private int selected = -1;
    private boolean playing = false;
    private boolean ignoreScroll = false;
    private int pxPerSec;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!playing) return;
            if (current >= 0 && current < clips.size()) {
                long g = clips.get(current).start + video.getCurrentPosition();
                setTime(g);
                scrollToTime(g);
            }
            handler.postDelayed(this, 40);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pxPerSec = dp(40);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0b0d1a"));
        root.setPadding(0, dp(24), 0, 0);

        // ---- Barra superior ----
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(Color.parseColor("#121629"));
        Button back = new Button(this);
        back.setText("←");
        back.setOnClickListener(v -> finish());
        TextView title = new TextView(this);
        String name = getIntent().getStringExtra("name");
        title.setText(name == null ? "Novo projeto" : name);
        title.setTextColor(Color.WHITE);
        top.addView(back);
        top.addView(title);
        root.addView(top);

        // ---- Preview ----
        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        video = new VideoView(this);
        FrameLayout.LayoutParams vp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        vp.gravity = Gravity.CENTER;
        stage.addView(video, vp);
        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 5f));

        video.setOnCompletionListener(mp -> {
            if (current + 1 < clips.size()) {
                loadClip(current + 1, 0);
            } else {
                pause();
                if (!clips.isEmpty()) setTime(totalMs());
            }
        });

        // ---- Controles ----
        LinearLayout controls = new LinearLayout(this);
        controls.setBackgroundColor(Color.parseColor("#0f1222"));
        controls.addView(ctrl("↶", false, null));
        controls.addView(ctrl("↷", false, null));
        controls.addView(ctrl("⏮", true, v -> { pause(); seekGlobal(0); scrollToTime(0); }));
        playBtn = ctrl("▶", true, v -> togglePlay());
        controls.addView(playBtn);
        controls.addView(ctrl("⏭", true, v -> { pause(); seekGlobal(totalMs()); scrollToTime(totalMs()); }));
        controls.addView(ctrl("⊕", true, v -> pickVideo()));
        controls.addView(ctrl("⛶", true, v -> soon()));
        root.addView(controls);

        // ---- Timeline ----
        FrameLayout timeline = new FrameLayout(this);

        hscroll = new HorizontalScrollView(this);
        hscroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(16), 0, 0);
        int half = getResources().getDisplayMetrics().widthPixels / 2;
        row.addView(new View(this), new LinearLayout.LayoutParams(half, 1));
        track = new LinearLayout(this);
        row.addView(track);
        row.addView(new View(this), new LinearLayout.LayoutParams(half, 1));
        hscroll.addView(row);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
        hp.topMargin = dp(22);
        timeline.addView(hscroll, hp);

        hscroll.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN && playing) pause();
            return false;
        });
        hscroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (ignoreScroll || clips.isEmpty()) return;
            long g = (long) (x / (float) pxPerSec * 1000f);
            seekGlobal(g);
        });

        timeLabel = new TextView(this);
        timeLabel.setText("00:00:00");
        timeLabel.setTextColor(Color.WHITE);
        timeLabel.setTextSize(11);
        timeLabel.setGravity(Gravity.CENTER);
        timeLabel.setBackgroundColor(Color.parseColor("#0f1222"));
        timeline.addView(timeLabel, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(22)));

        View playhead = new View(this);
        playhead.setBackgroundColor(Color.parseColor("#ff3b30"));
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(2), FrameLayout.LayoutParams.MATCH_PARENT);
        pp.gravity = Gravity.CENTER_HORIZONTAL;
        pp.topMargin = dp(22);
        timeline.addView(playhead, pp);

        root.addView(timeline, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 4f));

        // ---- Ferramentas ----
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setBackgroundColor(Color.parseColor("#0f1222"));
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tools = new LinearLayout(this);
        String[] names = {"Adicionar", "Excluir", "IA", "Biblioteca", "Upscale", "Legendas", "Link",
                "Scripts do AE", "Remover BG", "Separar partes", "Colorizar", "Profundidade"};
        for (int i = 0; i < names.length; i++) {
            final String n = names[i];
            Button b = new Button(this);
            b.setText(n);
            b.setAllCaps(false);
            b.setTextSize(11);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setTextColor(i == 0 ? Color.parseColor("#00e676") : Color.parseColor("#9aa3c0"));
            b.setOnClickListener(v -> {
                if (n.equals("Adicionar")) pickVideo();
                else if (n.equals("Excluir")) deleteSelected();
                else soon();
            });
            tools.addView(b);
        }
        hs.addView(tools);
        root.addView(hs);

        setContentView(root);
    }

    // ================= Ações =================

    private void pickVideo() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("video/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(i, PICK_VIDEO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_VIDEO || res != RESULT_OK || data == null) return;
        ArrayList<Uri> uris = new ArrayList<>();
        ClipData cd = data.getClipData();
        if (cd != null) {
            for (int i = 0; i < cd.getItemCount(); i++) uris.add(cd.getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        boolean wasEmpty = clips.isEmpty();
        for (Uri u : uris) addClip(u);
        rebuildTrack();
        if (wasEmpty && !clips.isEmpty()) {
            loadClip(0, 0);
            setTime(0);
            scrollToTime(0);
        }
    }

    private void addClip(Uri uri) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(this, uri);
            String d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            Clip c = new Clip();
            c.uri = uri;
            c.dur = d == null ? 0 : Long.parseLong(d);
            c.start = totalMs();
            Bitmap b = r.getFrameAtTime(0);
            if (b != null) c.thumb = Bitmap.createScaledBitmap(b, 160, 90, true);
            clips.add(c);
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível abrir esse vídeo", Toast.LENGTH_SHORT).show();
        } finally {
            try { r.release(); } catch (Exception ignored) { }
        }
    }

    private void deleteSelected() {
        if (selected < 0 || selected >= clips.size()) {
            Toast.makeText(this, "Toque em um clipe na timeline para selecionar", Toast.LENGTH_SHORT).show();
            return;
        }
        pause();
        clips.remove(selected);
        selected = -1;
        long t = 0;
        for (Clip c : clips) { c.start = t; t += c.dur; }
        rebuildTrack();
        if (clips.isEmpty()) {
            current = -1;
            video.stopPlayback();
            setTime(0);
        } else {
            loadClip(0, 0);
            setTime(0);
            scrollToTime(0);
        }
    }

    private void togglePlay() {
        if (clips.isEmpty()) {
            Toast.makeText(this, "Adicione um vídeo primeiro", Toast.LENGTH_SHORT).show();
            return;
        }
        if (playing) { pause(); return; }
        playing = true;
        playBtn.setText("⏸");
        if (current < 0) loadClip(0, 0);
        else video.start();
        handler.post(tick);
    }

    private void pause() {
        playing = false;
        if (playBtn != null) playBtn.setText("▶");
        if (video != null && video.isPlaying()) video.pause();
        handler.removeCallbacks(tick);
    }

    private void soon() {
        Toast.makeText(this, "Em breve — próxima etapa", Toast.LENGTH_SHORT).show();
    }

    // ================= Vídeo / tempo =================

    private void loadClip(int index, long localMs) {
        current = index;
        video.setVideoURI(clips.get(index).uri);
        video.seekTo((int) localMs);
        if (playing) video.start();
    }

    private void seekGlobal(long g) {
        if (clips.isEmpty()) return;
        g = Math.max(0, Math.min(g, totalMs()));
        int idx = clips.size() - 1;
        for (int i = 0; i < clips.size(); i++) {
            Clip c = clips.get(i);
            if (g < c.start + c.dur) { idx = i; break; }
        }
        long local = Math.max(0, g - clips.get(idx).start);
        if (idx != current) loadClip(idx, local);
        else video.seekTo((int) local);
        setTime(g);
    }

    private long totalMs() {
        if (clips.isEmpty()) return 0;
        Clip l = clips.get(clips.size() - 1);
        return l.start + l.dur;
    }

    private void setTime(long ms) {
        long s = ms / 1000;
        long frames = (ms % 1000) * 30 / 1000;
        timeLabel.setText(String.format(Locale.US, "%02d:%02d:%02d", s / 60, s % 60, frames));
    }

    private void scrollToTime(long ms) {
        ignoreScroll = true;
        hscroll.scrollTo((int) (ms / 1000f * pxPerSec), 0);
        ignoreScroll = false;
    }

    // ================= Timeline =================

    private void rebuildTrack() {
        track.removeAllViews();
        for (int i = 0; i < clips.size(); i++) {
            final int idx = i;
            Clip c = clips.get(i);
            int w = Math.max(dp(20), (int) (c.dur / 1000f * pxPerSec));

            FrameLayout box = new FrameLayout(this);
            box.setPadding(dp(2), dp(2), dp(2), dp(2));
            box.setBackgroundColor(i == selected ? Color.parseColor("#00e676") : Color.parseColor("#2a2f4a"));

            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (c.thumb != null) img.setImageBitmap(c.thumb);
            box.addView(img, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            box.setOnClickListener(v -> { selected = idx; rebuildTrack(); });
            track.addView(box, new LinearLayout.LayoutParams(w, dp(56)));
        }
    }

    // ================= Utilitários =================

    private TextView ctrl(String s, boolean enabled, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextColor(Color.parseColor(enabled ? "#9aa3c0" : "#3a4060"));
        t.setTextSize(22);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(10), 0, dp(10));
        if (l != null) t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    @Override
    protected void onPause() {
        super.onPause();
        pause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(tick);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }
}
