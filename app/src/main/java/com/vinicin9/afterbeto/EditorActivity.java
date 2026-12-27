package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

public class EditorActivity extends EditorBase {
    private static final String KEY_URI = "video_uri";

    private static final String KEY_POSITION = "video_position";

    private static final String KEY_WIDTH = "project_width";

    private static final String KEY_HEIGHT = "project_height";

    private static final String KEY_EFFECT = "effect_name";

    private FrameLayout previewFrame, previewStage;

    private TextView formatLabel;

    private LinearLayout editorToolsPanel;
    private TextView libraryButton;

    private int projectWidth = 1920;

    private int projectHeight = 1080;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        projectWidth = getIntent().getIntExtra("width", 1920);
        projectHeight = getIntent().getIntExtra("height", 1080);
        if (state != null) {
            projectWidth = state.getInt(KEY_WIDTH, projectWidth);
            projectHeight = state.getInt(KEY_HEIGHT, projectHeight);
        }
        if (projectWidth <= 0 || projectHeight <= 0) {
            projectWidth = 1920;
            projectHeight = 1080;
        }
        createEditor();
        if (state == null) return;

        restoreEffect(state.getString(KEY_EFFECT));
        ArrayList<String> oldLayers = state.getStringArrayList("layers");
        ArrayList<Integer> oldDurations = state.getIntegerArrayList("durations");
        if (oldLayers != null && oldDurations != null) {
            layers.addAll(oldLayers);
            durations.addAll(oldDurations);
            currentLayer = state.getInt("layer");
            timelineSeekBar.setLayers(layers, durations, currentLayer);
        }
        String uri = state.getString(KEY_URI);
        if (uri != null) {
            loadVideo(Uri.parse(uri), state.getInt(KEY_POSITION, 0), false);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_WIDTH, projectWidth);
        outState.putInt(KEY_HEIGHT, projectHeight);
        outState.putString(KEY_EFFECT, selectedEffectName);
        outState.putStringArrayList("layers", layers);
        outState.putIntegerArrayList("durations", durations);
        outState.putInt("layer", currentLayer);
        if (videoUri != null) {
            outState.putString(KEY_URI, videoUri.toString());
            outState.putInt(KEY_POSITION, savedPosition);
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(6));
        return drawable;
    }

    private void createEditor() {
        LinearLayout root = box(true, EditorSettings.color(this, EditorSettings.BG));
        root.setFitsSystemWindows(true);

        LinearLayout top = box(false, EditorSettings.color(this, EditorSettings.PANEL));
        top.addView(tool("←", v -> finish()), cell(48, -1, 0));
        formatLabel = label("After Beto  •  " + getFormatText(), 13);
        top.addView(formatLabel, cell(0, -1, 1));
        top.addView(tool("🗑", v -> removeLayer()), cell(48, -1, 0));
        top.addView(tool("⋯", v -> showMenu()), cell(48, -1, 0));
        root.addView(top, cell(-1, 48, 0));

        LinearLayout middle = box(false, EditorSettings.color(this, EditorSettings.BG));
        previewStage = new FrameLayout(this);
        previewFrame = new FrameLayout(this);
        previewFrame.setBackgroundColor(Color.BLACK);
        previewStage.addView(previewFrame,
                new FrameLayout.LayoutParams(dp(1), dp(1), Gravity.CENTER));
        videoView = new BetoVideoView(this);
        videoView.setVisibility(View.GONE);
        previewFrame.addView(videoView,
                new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        effectOverlay = new View(this);
        previewFrame.addView(effectOverlay, new FrameLayout.LayoutParams(-1, -1));

        View grid = new View(this) {
            @Override
            protected void onDraw(Canvas canvas) {
                Paint paint = new Paint();
                paint.setColor(0x88FFFFFF);
                for (int i = 1; i < 3; i++) {
                    float x = getWidth() * i / 3f;
                    float y = getHeight() * i / 3f;
                    canvas.drawLine(x, 0, x, getHeight(), paint);
                    canvas.drawLine(0, y, getWidth(), y, paint);
                }
            }
        };
        grid.setVisibility(View.GONE);
        previewFrame.addView(grid, new FrameLayout.LayoutParams(-1, -1));
        placeholder = label("Toque em + para importar um vídeo", 14);
        previewFrame.addView(placeholder, new FrameLayout.LayoutParams(-1, -1));
        previewStage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) v.post(this::updateCanvasSize);
        });
        middle.addView(previewStage, cell(0, -1, 1));

        LinearLayout side = box(true, Color.BLACK);
        side.addView(tool("◩", v -> showFormatDialog()), cell(-1, 0, 1));
        side.addView(tool("▦", v -> grid.setVisibility(
                grid.getVisibility() == View.GONE ? View.VISIBLE : View.GONE)),
                cell(-1, 0, 1));
        side.addView(tool("◆", v -> showEffects()), cell(-1, 0, 1));
        TextView add = tool("+", v -> openVideoPicker());
        add.setTextSize(28);
        add.setTextColor(EditorSettings.color(this, EditorSettings.ACCENT));
        side.addView(add, cell(-1, 0, 1));
        middle.addView(side, cell(48, -1, 0));

        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        if (landscape) {
            int height = Math.max(dp(180),
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.6f));
            root.addView(middle, new LinearLayout.LayoutParams(-1, height));
        } else {
            root.addView(middle, cell(-1, 0, 1));
        }

        LinearLayout transport = box(false, Color.BLACK);
        playButton = tool("▶", v -> {
            if (videoLoaded && videoView.isPlaying()) pauseVideo();
            else playVideo();
        });
        TextView first = tool("|‹", v -> jump(0));
        TextView last = tool("›|", v -> jump(videoDuration));
        for (TextView t : new TextView[]{soon("↶"), soon("↷"), first, playButton,
                last, soon("≋"), tool("⛶", v -> showFormatDialog())}) {
            t.setTextColor(EditorSettings.color(this, EditorSettings.ACCENT));
            transport.addView(t, cell(0, -1, 1));
        }
        root.addView(transport, cell(-1, 44, 0));

        LinearLayout timeline = box(true, Color.BLACK);
        timeLabel = label("00:00 / 00:00", 11);
        timeline.addView(timeLabel);
        timelineSeekBar = new TimelineView(this, new TimelineView.Listener() {
            @Override
            public void onSeek(int position) {
                if (videoLoaded) {
                    pauseVideo();
                    seekTo(position);
                    updateTimeLabel(position);
                }
            }

            @Override
            public void onTrim(int layer, int time, int mode) {
                trimAt(time, mode);
            }

            @Override
            public void onSelect(int layer) {
                // Toque no vazio: tira a seleção sem mexer na reprodução.
                if (layer < 0) {
                    showPanel(null);
                    return;
                }
                showPanel(editorToolsPanel);
                // Não recarrega o clipe que já está aberto.
                if (layer != currentLayer || !videoLoaded) selectLayer(layer);
            }
        });
        timeline.addView(timelineSeekBar, cell(-1, -2, 0));
        clipLabel = label("Nenhum vídeo importado", 10);
        clipLabel.setBackgroundColor(Color.rgb(60, 63, 82));
        timeline.addView(clipLabel, cell(-1, 30, 0));
        root.addView(timeline, cell(-1, -2, 0));

        // Painel inferior de ferramentas.
        editorToolsPanel = box(true, EditorSettings.color(this, EditorSettings.PANEL));
        editorToolsPanel.setPadding(dp(5), dp(5), dp(5), dp(5));
        LinearLayout panel = editorToolsPanel;
        addRow(panel,
                tool("◔\nVelocidade", v -> adjust(AdjustPanel.SPEED)),
                tool("⌈|\nInício", v -> cut(0)),
                tool("][\nDividir", v -> cut(1)),
                tool("|⌉\nFim", v -> cut(2)),
                tool("🔇\nMudo", v -> toggleMute()));
        addRow(panel,
                tool("◑\nCor e preenchimento", v -> adjust(AdjustPanel.FILL)),
                soon("▣\nBorda e sombra"),
                tool("≋\nOpacidade", v -> adjust(AdjustPanel.OPACITY)));
        addRow(panel,
                tool("✥\nMover e transformar", v -> openTransform()),
                soon("◇\nEditar forma"),
                libraryButton = tool("Biblioteca", v -> openPinterestLibrary()),
                tool("✳\nEfeitos", v -> showEffects()));
        root.addView(panel, cell(-1, -2, 0));
        Icons.apply(root);
        libraryButton.setTextSize(10);
        libraryButton.setPadding(0, dp(14), 0, 0);
        libraryButton.setCompoundDrawables(null, EditorSettings.pin(dp(22)), null, null);
        transformPanel = new TransformPanel(this, videoView,
                () -> showPanel(editorToolsPanel),
                () -> videoView.isPlaying() ? videoView.getCurrentPosition() : savedPosition,
                effectOverlay);
        transformPanel.setBackgroundColor(EditorSettings.color(this, EditorSettings.PANEL));
        root.addView(transformPanel, cell(-1, 220, 0));
        showPanel(null);
        if (landscape) {
            ScrollView page = new ScrollView(this);
            page.setFitsSystemWindows(true);
            root.setFitsSystemWindows(false);
            page.addView(root, new FrameLayout.LayoutParams(-1, -2));
            setContentView(page);
        } else {
            setContentView(root);
        }
    }

    private void showPanel(View panel) {
        for (View v : new View[]{editorToolsPanel, transformPanel}) {
            v.setVisibility(v == panel ? View.VISIBLE : View.GONE);
        }
    }

    private void showMenu() {
        new AlertDialog.Builder(this)
                .setItems(new String[]{"Composição (proporção)", "Configurações",
                        "Exportar (em breve)"}, (d, i) -> {
                    if (i == 0) showFormatDialog();
                    else if (i == 1) EditorSettings.show(this, this::refreshEffect);
                    else message("Exportação ainda não disponível.");
                })
                .show();
    }

    private void openTransform() {
        if (!videoLoaded) {
            message("Importe um vídeo primeiro.");
            return;
        }
        showPanel(transformPanel);
    }

    private void openPinterestLibrary() {
        startActivity(new Intent(this, PinterestLibraryActivity.class));
    }

    private LinearLayout box(boolean vertical, int color) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        layout.setBackgroundColor(color);
        return layout;
    }

    private LinearLayout.LayoutParams cell(int width, int height, float weight) {
        return new LinearLayout.LayoutParams(width > 0 ? dp(width) : width,
                height > 0 ? dp(height) : height, weight);
    }

    private TextView label(String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(Color.WHITE);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView tool(String text, View.OnClickListener action) {
        TextView view = label(text, text.contains("\n") ? 10 : 18);
        view.setOnClickListener(action);
        return view;
    }

    private TextView soon(String text) {
        return tool(text, v -> message("Em breve."));
    }

    private void addRow(LinearLayout panel, TextView... items) {
        LinearLayout row = box(false, Color.TRANSPARENT);
        for (TextView item : items) {
            item.setBackground(rounded(EditorSettings.color(this, EditorSettings.BUTTON)));
            LinearLayout.LayoutParams params = cell(0, -1, 1);
            params.setMargins(dp(2), dp(2), dp(2), dp(2));
            row.addView(item, params);
        }
        panel.addView(row, cell(-1, 72, 0));
    }

    private void jump(int position) {
        if (videoLoaded) {
            seekTo(position);
            timelineSeekBar.setProgress(position);
            updateTimeLabel(position);
        }
    }

    private void toggleMute() {
        muted = !muted;
        applyVolume();
        message(muted ? "Som desligado." : "Som ligado.");
    }

    private void cut(int mode) {
        trimAt(videoView.getCurrentPosition(), mode);
    }

    private void trimAt(int time, int mode) {
        pauseVideo();
        if (videoLoaded && Clips.cut(layers, durations, currentLayer, time, mode)) {
            selectLayer(currentLayer);
        } else {
            message("Posicione o corte dentro do vídeo.");
        }
    }

    private void adjust(int mode) {
        if (!videoLoaded) {
            message("Importe um vídeo primeiro.");
            return;
        }
        AdjustPanel.show(this, videoView, mode);
    }

    private void showEffects() {
        new EffectsBrowser(this, preset -> {
            if (preset == null) clearEffect();
            else applyEffect(preset);
        }).show();
    }

    private void selectLayer(int index) {
        if (index < 0 || index >= layers.size()) return;
        currentLayer = index;
        timelineSeekBar.setLayers(layers, durations, index);
        loadVideo(Uri.parse(layers.get(index)), 0, false);
    }

    private void removeLayer() {
        if (layers.isEmpty()) return;
        layers.remove(currentLayer);
        durations.remove(currentLayer);
        if (layers.isEmpty()) {
            currentLayer = 0;
            resetPlayer();
            timelineSeekBar.setLayers(layers, durations, 0);
            showPanel(null);
        } else {
            selectLayer(Math.min(currentLayer, layers.size() - 1));
        }
    }

    private void showFormatDialog() {
        String[] names = {"Quadrado 1080 × 1080", "Horizontal 1920 × 1080",
                "Vertical 1080 × 1920", "Retrato 1080 × 1350",
                "Clássico 1440 × 1080", "Cinema 2560 × 1080"};
        int[][] sizes = {{1080, 1080}, {1920, 1080}, {1080, 1920},
                {1080, 1350}, {1440, 1080}, {2560, 1080}};
        new AlertDialog.Builder(this)
                .setTitle("Proporção do projeto")
                .setItems(names, (dialog, which) -> {
                    projectWidth = sizes[which][0];
                    projectHeight = sizes[which][1];
                    formatLabel.setText("After Beto  •  " + getFormatText());
                    updateCanvasSize();
                    message("Proporção atualizada.");
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private String getFormatText() {
        return projectWidth + " × " + projectHeight;
    }

    protected void updateCanvasSize() {
        int maxWidth = previewStage.getWidth();
        int maxHeight = previewStage.getHeight();
        if (maxWidth <= 0 || maxHeight <= 0) return;
        float ratio = projectWidth / (float) projectHeight;
        int width = maxWidth;
        int height = Math.round(width / ratio);
        if (height > maxHeight) {
            height = maxHeight;
            width = Math.round(height * ratio);
        }
        previewFrame.setLayoutParams(
                new FrameLayout.LayoutParams(width, height, Gravity.CENTER));
    }
}
