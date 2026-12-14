package com.vinicin9.afterbeto;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.SurfaceTexture;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

/** Editor - Etapa 2: painéis ajustáveis, seleção de camadas, efeitos, marcador de batida. */
public class EditorActivity extends Activity {

    private static final int PICK_VIDEO = 1;
    private static final int[] GROUP_COLORS = {0xFFFFB300, 0xFF29B6F6, 0xFFEC407A, 0xFFAB47BC, 0xFF66BB6A};

    private static class Clip {
        Uri uri;
        long srcStart;   // ponto inicial dentro do arquivo (ms)
        long dur;        // duração visível (ms)
        long start;      // início na timeline (ms)
        Bitmap thumb;
        boolean selected;
        int group;       // 0 = sem grupo
        float[] fx;      // matriz de cor do efeito (null = sem efeito)
        String fxName;
        Keyframes.Transform tf = new Keyframes.Transform();

        Clip copy() {
            Clip c = new Clip();
            c.uri = uri; c.srcStart = srcStart; c.dur = dur; c.thumb = thumb;
            c.group = group; c.fx = fx; c.fxName = fxName; c.tf = tf.copy();
            return c;
        }
    }

    // ---- dados ----
    private final ArrayList<Clip> clips = new ArrayList<>();
    private final ArrayList<Long> beats = new ArrayList<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int groupCounter = 0;

    // ---- player ----
    private TextureView tv;
    private Surface surface;
    private MediaPlayer mp;
    private boolean prepared = false;
    private long pendingSeek = 0;
    private int vw = 0, vh = 0;
    private int current = -1;
    private boolean playing = false;
    private long globalMs = 0;

    // ---- interface ----
    private LinearLayout root, track, panel;
    private FrameLayout stage, content;
    private HorizontalScrollView hscroll, ctxScroll;
    private MarkerView markerView;
    private TextView timeLabel, playBtn, beatInfo;
    private boolean ignoreScroll = false;
    private int pxPerSec, stageH, panelH;
    private String activeTab = null;

    // ---- efeitos ----
    private final ArrayList<Effects.Preset> allFx = Effects.build();
    private final ArrayList<Effects.Preset> shownFx = new ArrayList<>();
    private ArrayAdapter<String> fxAdapter;
    private String fxCategory = "Todos";
    private TextView fxCount;

    // ---- transformação / keyframes ----
    private final TextView[] tfVal = new TextView[Keyframes.COUNT];
    private final TextView[] tfKey = new TextView[Keyframes.COUNT];
    private final SeekBar[] tfBar = new SeekBar[Keyframes.COUNT];
    private TextView tfMode;
    private boolean tfUpdating = false;
    private final ArrayList<Button> toolBtns = new ArrayList<>();

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!playing) return;
            if (prepared && current >= 0 && current < clips.size()) {
                Clip c = clips.get(current);
                long local = mp.getCurrentPosition() - c.srcStart;
                if (local >= c.dur - 20) {
                    advance();
                } else {
                    long g = c.start + Math.max(0, local);
                    setTime(g);
                    scrollToTime(g);
                }
            }
            handler.postDelayed(this, 40);
        }
    };

    // =====================================================================
    //  Criação da interface
    // =====================================================================
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pxPerSec = dp(40);
        stageH = (int) (getResources().getDisplayMetrics().heightPixels * 0.40f);
        panelH = dp(64);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0b0d1a"));
        root.setPadding(0, dp(24), 0, 0);

        // Barra superior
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

        // Preview (altura ajustável)
        stage = new FrameLayout(this);
        stage.setBackgroundColor(Color.BLACK);
        tv = new TextureView(this);
        stage.addView(tv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        root.addView(stage, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, stageH));
        tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                surface = new Surface(st);
                if (mp != null) mp.setSurface(surface);
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                if (surface != null) { surface.release(); surface = null; }
                return true;
            }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
        });
        stage.addOnLayoutChangeListener((v, a, b, c, d, e, f, g, h) -> tv.post(() -> { fitVideo(); applyLook(); }));
        setupStageGestures();

        // Alça 1: arrastar muda o tamanho do preview
        root.addView(makeHandle(true), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(22)));

        // Controles
        LinearLayout controls = new LinearLayout(this);
        controls.setBackgroundColor(Color.parseColor("#0f1222"));
        controls.addView(ctrl("↶", false, null));
        controls.addView(ctrl("↷", false, null));
        controls.addView(ctrl("⏮", true, v -> { pause(); seekGlobal(0); scrollToTime(0); }));
        playBtn = ctrl("▶", true, v -> togglePlay());
        controls.addView(playBtn);
        controls.addView(ctrl("⏭", true, v -> { pause(); seekGlobal(totalMs()); scrollToTime(totalMs()); }));
        controls.addView(ctrl("⚑", true, v -> addBeat()));
        controls.addView(ctrl("⊕", true, v -> pickVideo()));
        root.addView(controls);

        // Timeline
        FrameLayout timeline = new FrameLayout(this);
        hscroll = new HorizontalScrollView(this);
        hscroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(4), 0, 0);
        int half = getResources().getDisplayMetrics().widthPixels / 2;
        row.addView(new View(this), new LinearLayout.LayoutParams(half, 1));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        markerView = new MarkerView(this);
        col.addView(markerView, new LinearLayout.LayoutParams(1, dp(20)));
        track = new LinearLayout(this);
        col.addView(track);
        row.addView(col);
        row.addView(new View(this), new LinearLayout.LayoutParams(half, 1));
        hscroll.addView(row);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        hp.topMargin = dp(22);
        timeline.addView(hscroll, hp);

        hscroll.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN && playing) pause();
            return false;
        });
        hscroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            if (ignoreScroll || clips.isEmpty()) return;
            seekGlobal((long) (x / (float) pxPerSec * 1000f));
        });

        timeLabel = new TextView(this);
        timeLabel.setText("00:00:00");
        timeLabel.setTextColor(Color.WHITE);
        timeLabel.setTextSize(11);
        timeLabel.setGravity(Gravity.CENTER);
        timeLabel.setBackgroundColor(Color.parseColor("#0f1222"));
        timeline.addView(timeLabel, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(22)));

        View playhead = new View(this);
        playhead.setBackgroundColor(Color.parseColor("#ff3b30"));
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(dp(2), ViewGroup.LayoutParams.MATCH_PARENT);
        pp.gravity = Gravity.CENTER_HORIZONTAL;
        pp.topMargin = dp(22);
        timeline.addView(playhead, pp);
        root.addView(timeline, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Barra de ações da camada selecionada
        ctxScroll = new HorizontalScrollView(this);
        ctxScroll.setBackgroundColor(Color.parseColor("#1b2040"));
        ctxScroll.setHorizontalScrollBarEnabled(false);
        ctxScroll.setVisibility(View.GONE);
        LinearLayout ctxRow = new LinearLayout(this);
        ctxRow.addView(ctxBtn("◀ Mover", v -> moveSelected(-1)));
        ctxRow.addView(ctxBtn("Mover ▶", v -> moveSelected(1)));
        ctxRow.addView(ctxBtn("Dividir", v -> splitAtPlayhead()));
        ctxRow.addView(ctxBtn("Duplicar", v -> duplicateSelected()));
        ctxRow.addView(ctxBtn("Agrupar", v -> groupSelected()));
        ctxRow.addView(ctxBtn("Desagrupar", v -> ungroupSelected()));
        ctxRow.addView(ctxBtn("Excluir", v -> deleteSelected()));
        ctxRow.addView(ctxBtn("✕ Desmarcar", v -> { clearSelection(); rebuildTrack(); updateCtx(); }));
        ctxScroll.addView(ctxRow);
        root.addView(ctxScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        // Alça 2: arrastar muda o tamanho do painel de ferramentas
        root.addView(makeHandle(false), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(22)));

        // Painel de ferramentas (altura ajustável)
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Color.parseColor("#0f1222"));
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout tools = new LinearLayout(this);
        String[] names = {"Adicionar", "Transformar", "Efeitos", "Dividir", "Batida", "IA", "Biblioteca", "Upscale",
                "Legendas", "Link", "Scripts do AE", "Remover BG", "Separar partes", "Colorizar", "Profundidade"};
        String[] icons = {"＋", "⤧", "✦", "✂", "♫", "🤖", "📁", "⬆", "💬", "🔗", "📜", "🧹", "✂", "🎨", "🌊"};
        for (int i = 0; i < names.length; i++) {
            final String n = names[i];
            String ic = i < icons.length ? icons[i] : "•";
            Button b = new Button(this);
            b.setText(ic + "\n" + n);
            b.setTag(n);
            b.setAllCaps(false);
            b.setTextSize(10);
            b.setMinWidth(0);
            b.setMinimumWidth(dp(60));
            b.setMinHeight(0);
            b.setMinimumHeight(0);
            b.setPadding(dp(6), 0, dp(6), 0);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setTextColor(EditorSkin.MUTED);
            b.setOnClickListener(v -> onTool(n));
            toolBtns.add(b);
            tools.addView(b);
        }
        highlightTools();
        hs.addView(tools);
        panel.addView(hs, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        content = new FrameLayout(this);
        content.setVisibility(View.GONE);
        panel.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(panel, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, panelH));

        setContentView(root);
        refreshTimelineWidth();
    }

    // =====================================================================
    //  Painéis ajustáveis
    // =====================================================================
    private View makeHandle(final boolean isStage) {
        TextView h = new TextView(this);
        h.setText("━━━━");
        h.setTextColor(Color.parseColor("#5a6290"));
        h.setGravity(Gravity.CENTER);
        h.setBackgroundColor(Color.parseColor("#151a33"));
        h.setOnTouchListener(new View.OnTouchListener() {
            float last;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        last = e.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dy = e.getRawY() - last;
                        last = e.getRawY();
                        resizePanels(isStage, (int) dy);
                        return true;
                }
                return true;
            }
        });
        return h;
    }

    private void resizePanels(boolean isStage, int dy) {
        int total = root.getHeight();
        int reserve = dp(270); // espaço mínimo para barra, controles e timeline
        if (isStage) {
            int max = Math.max(dp(100), total - panelH - reserve);
            stageH = Math.max(dp(100), Math.min(stageH + dy, max));
            stage.getLayoutParams().height = stageH;
            stage.requestLayout();
        } else {
            int max = Math.max(dp(64), total - stageH - reserve);
            panelH = Math.max(dp(64), Math.min(panelH - dy, max));
            panel.getLayoutParams().height = panelH;
            panel.requestLayout();
            content.setVisibility(activeTab != null && panelH > dp(110) ? View.VISIBLE : View.GONE);
        }
    }

    private void setPanelHeight(int px) {
        panelH = px;
        panel.getLayoutParams().height = panelH;
        panel.requestLayout();
    }

    // =====================================================================
    //  Ferramentas
    // =====================================================================
    private void onTool(String n) {
        switch (n) {
            case "Adicionar": pickVideo(); break;
            case "Dividir": splitAtPlayhead(); break;
            case "Transformar": openTab("Transformar", buildTransformView()); break;
            case "Efeitos": openTab("Efeitos", buildEffectsView()); break;
            case "Batida": openTab("Batida", buildBeatView()); break;
            case "Scripts do AE": openTab("Scripts do AE", buildScriptsView()); break;
            default: Toast.makeText(this, "Em breve — próxima etapa", Toast.LENGTH_SHORT).show();
        }
    }

    private void openTab(String name, View view) {
        if (name.equals(activeTab)) { // toca de novo = fecha
            activeTab = null;
            content.removeAllViews();
            content.setVisibility(View.GONE);
            setPanelHeight(dp(64));
            highlightTools();
            return;
        }
        activeTab = name;
        content.removeAllViews();
        content.addView(view, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        content.setVisibility(View.VISIBLE);
        int total = root.getHeight();
        int want = Math.min(dp(300), Math.max(dp(64), total - stageH - dp(270)));
        if (panelH < want) setPanelHeight(want);
        highlightTools();
        refreshTransformPanel();
    }

    // ---- aba Efeitos ----
    private View buildEffectsView() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);

        HorizontalScrollView chips = new HorizontalScrollView(this);
        chips.setHorizontalScrollBarEnabled(false);
        LinearLayout cr = new LinearLayout(this);
        for (final String cat : Effects.CATEGORIES) {
            Button b = new Button(this);
            b.setText(cat);
            b.setAllCaps(false);
            b.setTextSize(12);
            b.setTextColor(Color.WHITE);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setOnClickListener(x -> { fxCategory = cat; refreshFxList(); });
            cr.addView(b);
        }
        chips.addView(cr);
        v.addView(chips, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        fxCount = new TextView(this);
        fxCount.setTextColor(Color.parseColor("#9aa3c0"));
        fxCount.setTextSize(11);
        fxCount.setPadding(dp(12), 0, 0, dp(4));
        v.addView(fxCount);

        ListView list = new ListView(this);
        fxAdapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, new ArrayList<String>()) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, cv, parent);
                t.setTextColor(Color.WHITE);
                t.setTextSize(14);
                return t;
            }
        };
        list.setAdapter(fxAdapter);
        list.setOnItemClickListener((p, view, pos, id) -> {
            if (pos == 0) applyEffect(null, null);
            else {
                Effects.Preset ps = shownFx.get(pos - 1);
                applyEffect(ps.matrix, ps.name);
            }
        });
        v.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        refreshFxList();
        return v;
    }

    private void refreshFxList() {
        shownFx.clear();
        fxAdapter.clear();
        fxAdapter.add("⦸  Sem efeito");
        for (Effects.Preset p : allFx) {
            if (fxCategory.equals("Todos") || p.category.equals(fxCategory)) {
                shownFx.add(p);
                fxAdapter.add(p.name);
            }
        }
        fxAdapter.notifyDataSetChanged();
        fxCount.setText(shownFx.size() + " efeitos · " + fxCategory
                + " · toque para aplicar na camada selecionada");
    }

    private void applyEffect(float[] m, String name) {
        boolean any = false;
        for (Clip c : clips) {
            if (c.selected) { c.fx = m; c.fxName = name; any = true; }
        }
        if (!any) {
            if (current < 0 || current >= clips.size()) {
                Toast.makeText(this, "Adicione um vídeo primeiro", Toast.LENGTH_SHORT).show();
                return;
            }
            clips.get(current).fx = m;
            clips.get(current).fxName = name;
        }
        if (current >= 0 && current < clips.size()) applyFx(clips.get(current));
        rebuildTrack();
    }

    private void applyFx(Clip c) {
        if (c == null || c.fx == null) {
            tv.setLayerType(View.LAYER_TYPE_NONE, null);
        } else {
            Paint p = new Paint();
            p.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(c.fx)));
            tv.setLayerType(View.LAYER_TYPE_HARDWARE, p);
        }
    }

    // ---- aba Batida ----
    private View buildBeatView() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(12), dp(8), dp(12), dp(8));
        beatInfo = new TextView(this);
        beatInfo.setTextColor(Color.WHITE);
        updateBeatInfo();
        v.addView(beatInfo);
        TextView hint = new TextView(this);
        hint.setTextColor(Color.parseColor("#9aa3c0"));
        hint.setTextSize(12);
        hint.setText("Toque em ⚑ (ou no botão abaixo) no ritmo da música enquanto o vídeo toca.");
        v.addView(hint);
        v.addView(wide("＋ Marcar batida na linha vermelha", x -> addBeat()));
        v.addView(wide("✂ Dividir o vídeo em todas as batidas", x -> splitAllBeats()));
        v.addView(wide("🗑 Limpar batidas", x -> {
            beats.clear();
            markerView.invalidate();
            updateBeatInfo();
        }));
        return v;
    }

    private void updateBeatInfo() {
        if (beatInfo != null) beatInfo.setText(beats.size() + " batidas marcadas");
    }

    private void addBeat() {
        if (clips.isEmpty()) {
            Toast.makeText(this, "Adicione um vídeo primeiro", Toast.LENGTH_SHORT).show();
            return;
        }
        for (long b : beats) if (Math.abs(b - globalMs) < 100) return;
        beats.add(globalMs);
        Collections.sort(beats);
        markerView.invalidate();
        updateBeatInfo();
    }

    private void splitAllBeats() {
        pause();
        int n = 0;
        for (long b : new ArrayList<Long>(beats)) {
            if (splitAt(b)) n++;
        }
        long g = globalMs;
        afterClipsChanged();
        reloadAt(g);
        Toast.makeText(this, n + " cortes", Toast.LENGTH_SHORT).show();
    }

    // ---- aba Scripts do AE ----
    private View buildScriptsView() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(12), dp(8), dp(12), dp(8));
        TextView info = new TextView(this);
        info.setTextColor(Color.parseColor("#9aa3c0"));
        info.setTextSize(12);
        info.setText("Scripts estilo After Effects para a camada selecionada.");
        v.addView(info);
        final String[] scripts = {"Shake", "Wiggle", "Loop", "Bounce", "Glitch", "Zoom pulse", "Fade in/out"};
        ListView list = new ListView(this);
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, scripts) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, cv, parent);
                t.setTextColor(Color.WHITE);
                t.setTextSize(14);
                return t;
            }
        });
        list.setOnItemClickListener((p, view, pos, id) ->
                Toast.makeText(this, scripts[pos] + " — em breve", Toast.LENGTH_SHORT).show());
        v.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return v;
    }

    // =====================================================================
    //  Pequenos helpers de UI
    // =====================================================================
    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView ctrl(String label, boolean enabled, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(20);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(enabled ? Color.WHITE : Color.parseColor("#4a5070"));
        t.setPadding(0, dp(6), 0, dp(6));
        if (l != null) t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private Button ctxBtn(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setOnClickListener(l);
        return b;
    }

    private Button wide(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.parseColor("#1b2040"));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private String fmt(long ms) {
        long m = ms / 60000, s = (ms / 1000) % 60, cs = (ms % 1000) / 10;
        return String.format(Locale.US, "%02d:%02d:%02d", m, s, cs);
    }

    private void setTime(long g) {
        globalMs = g;
        timeLabel.setText(fmt(g));
        applyLook();
        refreshTransformPanel();
    }

    private void scrollToTime(long g) {
        ignoreScroll = true;
        hscroll.scrollTo((int) (g / 1000f * pxPerSec), 0);
        ignoreScroll = false;
    }

    private void fitVideo() {
        if (vw == 0 || vh == 0) return;
        int sw = stage.getWidth(), sh = stage.getHeight();
        if (sw == 0 || sh == 0) return;
        float scale = Math.min(sw / (float) vw, sh / (float) vh);
        int nw = (int) (vw * scale), nh = (int) (vh * scale);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tv.getLayoutParams();
        if (lp.width != nw || lp.height != nh) {
            lp.width = nw;
            lp.height = nh;
            tv.setLayoutParams(lp);
        }
    }

    // =====================================================================
    //  Timeline / camadas
    // =====================================================================
    private long totalMs() {
        long t = 0;
        for (Clip c : clips) t = Math.max(t, c.start + c.dur);
        return t;
    }

    private void relayout() {
        long t = 0;
        for (Clip c : clips) { c.start = t; t += c.dur; }
    }

    private void afterClipsChanged() {
        relayout();
        rebuildTrack();
        refreshTimelineWidth();
        markerView.invalidate();
        updateCtx();
    }

    private void refreshTimelineWidth() {
        int w = Math.max(1, (int) (totalMs() / 1000f * pxPerSec));
        ViewGroup.LayoutParams lp = markerView.getLayoutParams();
        lp.width = w;
        markerView.setLayoutParams(lp);
    }

    private void rebuildTrack() {
        track.removeAllViews();
        for (int i = 0; i < clips.size(); i++) {
            final Clip c = clips.get(i);
            int w = Math.max(1, (int) (c.dur / 1000f * pxPerSec));
            FrameLayout item = new FrameLayout(this);
            int bg;
            if (c.selected) bg = Color.WHITE;
            else if (c.group > 0) bg = GROUP_COLORS[(c.group - 1) % GROUP_COLORS.length];
            else bg = Color.parseColor("#2a3160");
            item.setBackground(EditorSkin.rounded(bg, dp(6)));

            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (c.thumb != null) iv.setImageBitmap(c.thumb);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            ip.setMargins(dp(2), dp(2), dp(2), dp(2));
            item.addView(iv, ip);
            item.addView(new KeyDots(this, c), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            if (c.fxName != null) {
                TextView lb = new TextView(this);
                lb.setText("✦ " + c.fxName);
                lb.setTextSize(9);
                lb.setTextColor(Color.WHITE);
                lb.setSingleLine(true);
                lb.setBackgroundColor(Color.parseColor("#99000000"));
                item.addView(lb, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.START));
            }

            item.setOnClickListener(v -> {
                boolean nv = !c.selected;
                for (Clip k : clips) {
                    if (k == c || (c.group != 0 && k.group == c.group)) k.selected = nv;
                }
                rebuildTrack();
                updateCtx();
            });
            track.addView(item, new LinearLayout.LayoutParams(w, dp(56)));
        }
    }

    private void updateCtx() {
        boolean any = false;
        for (Clip c : clips) if (c.selected) { any = true; break; }
        ctxScroll.setVisibility(any ? View.VISIBLE : View.GONE);
        refreshTransformPanel();
    }

    private void clearSelection() {
        for (Clip c : clips) c.selected = false;
    }

    private void moveSelected(int dir) {
        boolean moved = false;
        if (dir < 0) {
            for (int i = 1; i < clips.size(); i++) {
                if (clips.get(i).selected && !clips.get(i - 1).selected) {
                    Collections.swap(clips, i, i - 1);
                    moved = true;
                }
            }
        } else {
            for (int i = clips.size() - 2; i >= 0; i--) {
                if (clips.get(i).selected && !clips.get(i + 1).selected) {
                    Collections.swap(clips, i, i + 1);
                    moved = true;
                }
            }
        }
        if (!moved) return;
        long g = globalMs;
        afterClipsChanged();
        reloadAt(g);
    }

    private boolean splitAt(long g) {
        for (int i = 0; i < clips.size(); i++) {
            Clip c = clips.get(i);
            long local = g - c.start;
            if (local > 100 && local < c.dur - 100) {
                Clip second = c.copy();
                second.srcStart = c.srcStart + local;
                second.dur = c.dur - local;
                c.dur = local;
                clips.add(i + 1, second);
                relayout();
                return true;
            }
        }
        return false;
    }

    private void splitAtPlayhead() {
        pause();
        if (!splitAt(globalMs)) {
            Toast.makeText(this, "Posicione a linha vermelha dentro de um clipe", Toast.LENGTH_SHORT).show();
            return;
        }
        long g = globalMs;
        afterClipsChanged();
        reloadAt(g);
    }

    private void duplicateSelected() {
        boolean any = false;
        for (int i = clips.size() - 1; i >= 0; i--) {
            if (clips.get(i).selected) {
                clips.add(i + 1, clips.get(i).copy());
                any = true;
            }
        }
        if (!any) return;
        long g = globalMs;
        afterClipsChanged();
        reloadAt(g);
    }

    private void groupSelected() {
        int n = 0;
        for (Clip c : clips) if (c.selected) n++;
        if (n < 2) {
            Toast.makeText(this, "Selecione 2 ou mais camadas", Toast.LENGTH_SHORT).show();
            return;
        }
        groupCounter++;
        for (Clip c : clips) if (c.selected) c.group = groupCounter;
        rebuildTrack();
    }

    private void ungroupSelected() {
        for (Clip s : clips) {
            if (s.selected && s.group != 0) {
                int g = s.group;
                for (Clip k : clips) if (k.group == g) k.group = 0;
            }
        }
        rebuildTrack();
    }

    private void deleteSelected() {
        boolean any = false;
        for (int i = clips.size() - 1; i >= 0; i--) {
            if (clips.get(i).selected) { clips.remove(i); any = true; }
        }
        if (!any) return;
        long g = globalMs;
        afterClipsChanged();
        reloadAt(g);
    }

    // =====================================================================
    //  Importar vídeos
    // =====================================================================
    private void pickVideo() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("video/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(Intent.createChooser(i, "Escolher vídeo"), PICK_VIDEO);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != PICK_VIDEO || res != RESULT_OK || data == null) return;
        ClipData cd = data.getClipData();
        if (cd != null) {
            for (int i = 0; i < cd.getItemCount(); i++) addClip(cd.getItemAt(i).getUri());
        } else if (data.getData() != null) {
            addClip(data.getData());
        }
    }

    private void addClip(final Uri uri) {
        new Thread(() -> {
            long dur = 0;
            Bitmap th = null;
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            try {
                r.setDataSource(this, uri);
                String d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (d != null) dur = Long.parseLong(d);
                Bitmap f = r.getFrameAtTime(0);
                if (f != null && f.getHeight() > 0) {
                    int h = dp(56);
                    int w = Math.max(1, f.getWidth() * h / f.getHeight());
                    th = Bitmap.createScaledBitmap(f, w, h, true);
                }
            } catch (Exception ex) {
                dur = 0;
            } finally {
                try { r.release(); } catch (Exception ignored) { }
            }
            final long fd = dur;
            final Bitmap ft = th;
            handler.post(() -> {
                if (fd <= 0) {
                    Toast.makeText(this, "Não foi possível ler esse vídeo", Toast.LENGTH_SHORT).show();
                    return;
                }
                Clip c = new Clip();
                c.uri = uri;
                c.srcStart = 0;
                c.dur = fd;
                c.thumb = ft;
                clips.add(c);
                afterClipsChanged();
                if (current < 0) loadClip(0, 0);
            });
        }).start();
    }

    // =====================================================================
    //  Player
    // =====================================================================
    private void releasePlayer() {
        prepared = false;
        if (mp != null) {
            try { mp.release(); } catch (Exception ignored) { }
            mp = null;
        }
    }

    private void seekPlayer(long ms) {
        if (mp == null) return;
        if (Build.VERSION.SDK_INT >= 26) mp.seekTo(ms, MediaPlayer.SEEK_CLOSEST);
        else mp.seekTo((int) ms);
    }

    private void loadClip(int idx, long localMs) {
        if (idx < 0 || idx >= clips.size()) return;
        releasePlayer();
        current = idx;
        final Clip c = clips.get(idx);
        pendingSeek = c.srcStart + Math.max(0, localMs);
        try {
            mp = new MediaPlayer();
            mp.setDataSource(this, c.uri);
            if (surface != null) mp.setSurface(surface);
            mp.setOnVideoSizeChangedListener((m, w, h) -> {
                vw = w;
                vh = h;
                tv.post(this::fitVideo);
            });
            mp.setOnPreparedListener(m -> {
                prepared = true;
                seekPlayer(pendingSeek);
                if (playing) m.start();
            });
            mp.setOnCompletionListener(m -> { if (playing) advance(); });
            mp.setOnErrorListener((m, what, extra) -> {
                Toast.makeText(this, "Erro ao reproduzir o vídeo", Toast.LENGTH_SHORT).show();
                return true;
            });
            mp.prepareAsync();
        } catch (Exception ex) {
            Toast.makeText(this, "Não foi possível abrir o vídeo", Toast.LENGTH_SHORT).show();
        }
        applyFx(c);
        applyLook();
    }

    private int indexAt(long g) {
        for (int i = 0; i < clips.size(); i++) {
            Clip c = clips.get(i);
            if (g < c.start + c.dur) return i;
        }
        return clips.size() - 1;
    }

    private void seekGlobal(long g) {
        if (clips.isEmpty()) return;
        g = Math.max(0, Math.min(g, totalMs()));
        int idx = indexAt(g);
        Clip c = clips.get(idx);
        long local = g - c.start;
        globalMs = g;
        if (idx != current || mp == null) {
            loadClip(idx, local);
        } else if (prepared) {
            seekPlayer(c.srcStart + local);
        } else {
            pendingSeek = c.srcStart + local;
        }
        setTime(g);
    }

    private void reloadAt(long g) {
        current = -1;
        if (clips.isEmpty()) {
            releasePlayer();
            applyFx(null);
            setTime(0);
            scrollToTime(0);
            return;
        }
        seekGlobal(g);
    }

    private void togglePlay() {
        if (playing) pause(); else play();
    }

    private void play() {
        if (clips.isEmpty()) {
            Toast.makeText(this, "Adicione um vídeo primeiro", Toast.LENGTH_SHORT).show();
            return;
        }
        if (globalMs >= totalMs() - 50) { seekGlobal(0); scrollToTime(0); }
        playing = true;
        playBtn.setText("⏸");
        if (prepared && mp != null) mp.start();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private void pause() {
        playing = false;
        if (playBtn != null) playBtn.setText("▶");
        handler.removeCallbacks(tick);
        if (prepared && mp != null) {
            try { if (mp.isPlaying()) mp.pause(); } catch (Exception ignored) { }
        }
    }

    private void advance() {
        int n = current + 1;
        if (n >= clips.size()) {
            pause();
            setTime(totalMs());
            scrollToTime(totalMs());
            return;
        }
        loadClip(n, 0);
    }

    @Override
    protected void onPause() {
        pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
        super.onDestroy();
    }

    // =====================================================================
    //  Transformar: posição / zoom / rotação / opacidade + keyframes
    // =====================================================================
    private Clip targetClip() {
        Clip cur = (current >= 0 && current < clips.size()) ? clips.get(current) : null;
        boolean anySel = false;
        for (Clip c : clips) if (c.selected) { anySel = true; break; }
        if (!anySel) return cur;
        if (cur != null && cur.selected) return cur;
        for (Clip c : clips) if (c.selected) return c;
        return cur;
    }

    /** Tempo da linha vermelha dentro do arquivo de origem do clipe. */
    private long srcTimeOf(Clip c) {
        long local = globalMs - c.start;
        if (local < 0) local = 0;
        if (local > c.dur) local = c.dur;
        return c.srcStart + local;
    }

    private float curValue(int prop) {
        Clip c = targetClip();
        if (c == null) return Keyframes.DEFAULTS[prop];
        return c.tf.get(prop, srcTimeOf(c));
    }

    /** Muda uma propriedade. Se ela tem keyframes, cria/atualiza o keyframe na linha vermelha. */
    private void setPropValue(int prop, float val) {
        Clip c = targetClip();
        if (c == null) return;
        val = Math.max(Keyframes.MIN[prop], Math.min(Keyframes.MAX[prop], val));
        Keyframes.Prop p = c.tf.p[prop];
        boolean added = false;
        if (p.animated()) added = p.setKey(srcTimeOf(c), val);
        else p.base = val;
        if (added) rebuildTrack();
        applyLook();
        refreshTransformPanel();
    }

    private void toggleKey(int prop) {
        Clip c = targetClip();
        if (c == null) {
            Toast.makeText(this, "Adicione um vídeo primeiro", Toast.LENGTH_SHORT).show();
            return;
        }
        long t = srcTimeOf(c);
        Keyframes.Prop p = c.tf.p[prop];
        float cur = p.valueAt(t, c.tf.smooth);
        if (p.hasKeyNear(t)) {
            p.removeKeyNear(t);
            if (p.keys.isEmpty()) p.base = cur;
        } else {
            p.setKey(t, cur);
        }
        rebuildTrack();
        applyLook();
        refreshTransformPanel();
    }

    private void resetTransform() {
        Clip c = targetClip();
        if (c == null) return;
        c.tf = new Keyframes.Transform();
        rebuildTrack();
        applyLook();
        refreshTransformPanel();
    }

    private void toggleSmooth() {
        Clip c = targetClip();
        if (c == null) return;
        c.tf.smooth = !c.tf.smooth;
        applyLook();
        refreshTransformPanel();
    }

    /** Aplica no preview a transformação do clipe que está sob a linha vermelha. */
    private void applyLook() {
        if (tv == null || stage == null) return;
        Clip c = (current >= 0 && current < clips.size()) ? clips.get(current) : null;
        if (c == null) {
            tv.setTranslationX(0);
            tv.setTranslationY(0);
            tv.setScaleX(1f);
            tv.setScaleY(1f);
            tv.setRotation(0f);
            tv.setAlpha(1f);
            return;
        }
        long t = srcTimeOf(c);
        float w = stage.getWidth(), h = stage.getHeight();
        float s = c.tf.get(Keyframes.SCALE, t) / 100f;
        tv.setTranslationX(c.tf.get(Keyframes.POS_X, t) / 100f * w);
        tv.setTranslationY(c.tf.get(Keyframes.POS_Y, t) / 100f * h);
        tv.setScaleX(s);
        tv.setScaleY(s);
        tv.setRotation(c.tf.get(Keyframes.ROT, t));
        tv.setAlpha(c.tf.get(Keyframes.OPACITY, t) / 100f);
    }

    /** Arrastar no preview move; pinça dá zoom (só com a aba Transformar aberta). */
    private void setupStageGestures() {
        final ScaleGestureDetector sgd = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(ScaleGestureDetector d) {
                        setPropValue(Keyframes.SCALE, curValue(Keyframes.SCALE) * d.getScaleFactor());
                        return true;
                    }
                });
        stage.setOnTouchListener(new View.OnTouchListener() {
            float lx, ly;
            int mode = 0;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (!"Transformar".equals(activeTab) || targetClip() == null) return false;
                sgd.onTouchEvent(e);
                float x = e.getX(), y = e.getY();
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        lx = x; ly = y; mode = 1;
                        break;
                    case MotionEvent.ACTION_POINTER_DOWN:
                    case MotionEvent.ACTION_POINTER_UP:
                        mode = 0;
                        break;
                    case MotionEvent.ACTION_MOVE:
                        if (e.getPointerCount() == 1 && !sgd.isInProgress()) {
                            if (mode != 1) {
                                mode = 1; lx = x; ly = y;
                            } else {
                                float w = Math.max(1, stage.getWidth());
                                float h = Math.max(1, stage.getHeight());
                                setPropValue(Keyframes.POS_X, curValue(Keyframes.POS_X) + (x - lx) / w * 100f);
                                setPropValue(Keyframes.POS_Y, curValue(Keyframes.POS_Y) + (y - ly) / h * 100f);
                                lx = x; ly = y;
                            }
                        }
                        break;
                    default:
                        break;
                }
                return true;
            }
        });
    }

    private View buildTransformView() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(12), dp(4), dp(12), dp(4));

        TextView hint = new TextView(this);
        hint.setTextColor(EditorSkin.MUTED);
        hint.setTextSize(11);
        hint.setText("Arraste no preview para mover · pinça para zoom · ◇ cria keyframe");
        v.addView(hint);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(chip("Resetar", x -> resetTransform()));
        tfMode = chip("Suave", x -> toggleSmooth());
        bar.addView(tfMode);
        v.addView(bar);

        ScrollView sv = new ScrollView(this);
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < Keyframes.COUNT; i++) rows.addView(buildTfRow(i));
        sv.addView(rows);
        v.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        return v;
    }

    private View buildTfRow(final int prop) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(this);
        name.setText(Keyframes.NAMES[prop]);
        name.setTextColor(EditorSkin.MUTED);
        name.setTextSize(11);
        r.addView(name, new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));

        SeekBar sb = new SeekBar(this);
        sb.setMax(1000);
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sbar, int p, boolean fromUser) {
                if (!fromUser || tfUpdating) return;
                float val = Keyframes.MIN[prop] + (Keyframes.MAX[prop] - Keyframes.MIN[prop]) * p / 1000f;
                setPropValue(prop, val);
            }
            @Override public void onStartTrackingTouch(SeekBar sbar) { }
            @Override public void onStopTrackingTouch(SeekBar sbar) { }
        });
        tfBar[prop] = sb;
        r.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView val = new TextView(this);
        val.setTextColor(Color.WHITE);
        val.setTextSize(12);
        val.setGravity(Gravity.END);
        tfVal[prop] = val;
        r.addView(val, new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView key = new TextView(this);
        key.setText("◇");
        key.setTextSize(22);
        key.setGravity(Gravity.CENTER);
        key.setTextColor(EditorSkin.MUTED);
        key.setOnClickListener(x -> toggleKey(prop));
        tfKey[prop] = key;
        r.addView(key, new LinearLayout.LayoutParams(dp(44), dp(40)));
        return r;
    }

    private void refreshTransformPanel() {
        if (!"Transformar".equals(activeTab) || tfBar[0] == null) return;
        Clip c = targetClip();
        long t = c == null ? 0 : srcTimeOf(c);
        tfUpdating = true;
        for (int i = 0; i < Keyframes.COUNT; i++) {
            float val = c == null ? Keyframes.DEFAULTS[i] : c.tf.get(i, t);
            float frac = (val - Keyframes.MIN[i]) / (Keyframes.MAX[i] - Keyframes.MIN[i]);
            tfBar[i].setProgress(Math.round(frac * 1000f));
            tfVal[i].setText(Math.round(val) + Keyframes.UNITS[i]);
            boolean animated = c != null && c.tf.p[i].animated();
            boolean onKey = c != null && c.tf.p[i].hasKeyNear(t);
            tfKey[i].setText(onKey ? "◆" : "◇");
            tfKey[i].setTextColor(animated ? EditorSkin.KEY : EditorSkin.MUTED);
        }
        if (tfMode != null && c != null) tfMode.setText(c.tf.smooth ? "Suave" : "Linear");
        tfUpdating = false;
    }

    private Button chip(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(Color.WHITE);
        b.setBackground(EditorSkin.rounded(EditorSkin.CARD, dp(14)));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(14), dp(4), dp(14), dp(4));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
        lp.rightMargin = dp(8);
        lp.topMargin = dp(4);
        lp.bottomMargin = dp(4);
        b.setLayoutParams(lp);
        return b;
    }

    private void highlightTools() {
        for (Button b : toolBtns) {
            boolean on = activeTab != null && activeTab.equals(b.getTag());
            b.setTextColor(on ? EditorSkin.ACCENT : EditorSkin.MUTED);
        }
    }

    /** Losangos de keyframe desenhados em cima do clipe na timeline. */
    private class KeyDots extends View {
        private final Clip clip;
        private final Paint dot = new Paint();

        KeyDots(Context ctx, Clip c) {
            super(ctx);
            clip = c;
            dot.setColor(EditorSkin.KEY);
            dot.setAntiAlias(true);
        }

        @Override
        protected void onDraw(Canvas cv) {
            float r = dp(4);
            float cy = getHeight() - dp(10);
            for (int i = 0; i < Keyframes.COUNT; i++) {
                for (Keyframes.Key k : clip.tf.p[i].keys) {
                    if (k.t < clip.srcStart || k.t > clip.srcStart + clip.dur) continue;
                    float x = (k.t - clip.srcStart) / 1000f * pxPerSec;
                    cv.save();
                    cv.rotate(45f, x, cy);
                    cv.drawRect(x - r * 0.7f, cy - r * 0.7f, x + r * 0.7f, cy + r * 0.7f, dot);
                    cv.restore();
                }
            }
        }
    }

    // =====================================================================
    //  Régua do tempo (marcas de segundos + batidas)
    // =====================================================================
    private class MarkerView extends View {
        private final Paint tickPaint = new Paint();
        private final Paint flagPaint = new Paint();

        MarkerView(Context ctx) {
            super(ctx);
            tickPaint.setColor(Color.parseColor("#5a6290"));
            tickPaint.setTextSize(dp(9));
            tickPaint.setAntiAlias(true);
            flagPaint.setColor(Color.parseColor("#FFB300"));
            flagPaint.setStrokeWidth(dp(2));
        }

        @Override
        protected void onDraw(Canvas cv) {
            int h = getHeight();
            long total = totalMs();
            for (int s = 0; s * 1000L <= total; s++) {
                float x = s * (float) pxPerSec;
                boolean big = s % 5 == 0;
                cv.drawLine(x, h - (big ? dp(10) : dp(5)), x, h, tickPaint);
                if (big) cv.drawText(s + "s", x + dp(2), h - dp(11), tickPaint);
            }
            for (long b : beats) {
                float x = b / 1000f * pxPerSec;
                cv.drawLine(x, 0, x, h, flagPaint);
            }
        }
    }
}
