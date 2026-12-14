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

        Clip copy() {
            Clip c = new Clip();
            c.uri = uri; c.srcStart = srcStart; c.dur = dur; c.thumb = thumb;
            c.group = group; c.fx = fx; c.fxName = fxName;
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
        stage.addOnLayoutChangeListener((v, a, b, c, d, e, f, g, h) -> tv.post(this::fitVideo));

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
        String[] names = {"Adicionar", "Efeitos", "Dividir", "Batida", "IA", "Biblioteca", "Upscale",
                "Legendas", "Link", "Scripts do AE", "Remover BG", "Separar partes", "Colorizar", "Profundidade"};
        for (int i = 0; i < names.length; i++) {
            final String n = names[i];
            Button b = new Button(this);
            b.setText(n);
            b.setAllCaps(false);
            b.setTextSize(11);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setTextColor(i == 0 ? Color.parseColor("#00e676") : Color.parseColor("#9aa3c0"));
            b.setOnClickListener(v -> onTool(n));
            tools.addView(b);
        }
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
        v.addView(wide("🗑 Limpar 
