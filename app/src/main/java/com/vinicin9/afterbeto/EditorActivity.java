
package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

public class EditorActivity extends Activity {

    private static final int REQUEST_VIDEO = 1001;

    private VideoView videoView;
    private FrameLayout canvas;
    private AspectFrame previewFrame;
    private View effectOverlay;
    private TextView placeholder;
    private TextView timeLabel;
    private TextView projectLabel;
    private TextView formatLabel;
    private TextView selectedEffectLabel;
    private TextView clipLabel;
    private SeekBar timelineSeekBar;
    private LinearLayout effectsContainer;

    private final Handler handler = new Handler();

    private int videoDuration = 0;
    private int projectWidth = 1920;
    private int projectHeight = 1080;
    private int projectBackground = Color.BLACK;

    private boolean userSeeking = false;
    private boolean videoLoaded = false;

    private final Runnable timelineUpdater = new Runnable() {
        @Override
        public void run() {
            if (videoView != null && videoLoaded
                    && videoView.isPlaying() && !userSeeking) {

                int position = videoView.getCurrentPosition();

                timelineSeekBar.setProgress(position);
                updateTimeLabel(position, videoDuration);

                handler.postDelayed(this, 200);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        projectWidth = getIntent().getIntExtra("width", 1920);
        projectHeight = getIntent().getIntExtra("height", 1080);
        projectBackground = getIntent().getIntExtra(
                "background", Color.BLACK
        );

        if (projectWidth <= 0 || projectHeight <= 0) {
            projectWidth = 1920;
            projectHeight = 1080;
        }

        createEditorInterface();
    }

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    private void createEditorInterface() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 10, 14));

        // CABEÇALHO
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(8), dp(5), dp(8), dp(5));
        header.setBackgroundColor(Color.rgb(17, 17, 22));

        projectLabel = new TextView(this);
        projectLabel.setText(
                getIntent().getStringExtra("name") != null
                        ? getIntent().getStringExtra("name")
                        : "AFTER BETO"
        );
        projectLabel.setTextColor(Color.WHITE);
        projectLabel.setTextSize(16);
        projectLabel.setTypeface(null, 1);

        formatLabel = new TextView(this);
        formatLabel.setText(getFormatText());
        formatLabel.setTextColor(Color.LTGRAY);
        formatLabel.setTextSize(10);

        header.addView(projectLabel);
        header.addView(formatLabel);

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)
        ));

        // ÁREA DE PREVIEW
        FrameLayout previewStage = new FrameLayout(this);
        previewStage.setBackgroundColor(Color.rgb(5, 5, 8));

        previewFrame = new AspectFrame(this);
        previewFrame.setAspectRatio(
                projectWidth / (float) projectHeight
        );
        previewFrame.setBackgroundColor(projectBackground);

        FrameLayout.LayoutParams canvasParams =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                );

        previewStage.addView(previewFrame, canvasParams);

        placeholder = new TextView(this);
        placeholder.setText(
                "AFTER BETO\n\nImporte um vídeo para começar"
        );
        placeholder.setTextColor(Color.WHITE);
        placeholder.setTextSize(14);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setBackgroundColor(projectBackground);

        previewFrame.addView(placeholder,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));

        videoView = new VideoView(this);
        videoView.setVisibility(View.GONE);

        previewFrame.addView(videoView,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));

        effectOverlay = new View(this);
        effectOverlay.setBackgroundColor(Color.TRANSPARENT);
        effectOverlay.setClickable(false);

        previewFrame.addView(effectOverlay,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));

        root.addView(previewStage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        // CONTROLES DE REPRODUÇÃO
        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setBackgroundColor(Color.rgb(17, 17, 22));
        controls.setPadding(dp(5), dp(3), dp(5), dp(3));

        Button playButton = createButton("▶ PLAY");
        Button pauseButton = createButton("Ⅱ PAUSAR");
        Button importButton = createButton("IMPORTAR VÍDEO");

        controls.addView(playButton);
        controls.addView(pauseButton);
        controls.addView(importButton);

        root.addView(controls, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(45)
        ));

        playButton.setOnClickListener(v -> {
            if (videoLoaded) {
                videoView.start();
                handler.removeCallbacks(timelineUpdater);
                handler.post(timelineUpdater);
            } else {
                showMessage("Importe um vídeo primeiro.");
            }
        });

        pauseButton.setOnClickListener(v -> {
            if (videoLoaded) {
                videoView.pause();
                handler.removeCallbacks(timelineUpdater);
            }
        });

        importButton.setOnClickListener(v -> openVideoPicker());

        // TEMPO E TIMELINE
        LinearLayout timeline = new LinearLayout(this);
        timeline.setOrientation(LinearLayout.VERTICAL);
        timeline.setPadding(dp(10), dp(3), dp(10), dp(3));
        timeline.setBackgroundColor(Color.rgb(15, 15, 20));

        timeLabel = new TextView(this);
        timeLabel.setText("00:00 / 00:00");
        timeLabel.setTextColor(Color.WHITE);
        timeLabel.setTextSize(11);
        timeLabel.setGravity(Gravity.CENTER);

        timeline.addView(timeLabel);

        timelineSeekBar = new SeekBar(this);
        timelineSeekBar.setMax(1);
        timelineSeekBar.setProgress(0);

        timelineSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && videoLoaded) {
                    updateTimeLabel(progress, videoDuration);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                if (videoLoaded) {
                    videoView.seekTo(bar.getProgress());
                }
                userSeeking = false;
            }
        });

        timeline.addView(timelineSeekBar);

        root.addView(timeline, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(65)
        ));

        // FAIXAS DA TIMELINE
        LinearLayout tracks = new LinearLayout(this);
        tracks.setOrientation(LinearLayout.VERTICAL);
        tracks.setPadding(dp(8), dp(4), dp(8), dp(4));
        tracks.setBackgroundColor(Color.rgb(10, 10, 15));

        LinearLayout videoTrack = new LinearLayout(this);
        videoTrack.setGravity(Gravity.CENTER_VERTICAL);

        TextView videoTrackName = createTrackName("VÍDEO");
        videoTrack.addView(videoTrackName);

        clipLabel = new TextView(this);
        clipLabel.setText("Nenhum vídeo importado");
        clipLabel.setTextColor(Color.WHITE);
        clipLabel.setTextSize(10);
        clipLabel.setGravity(Gravity.CENTER);
        clipLabel.setBackground(
                EditorSkin.rounded(
                        Color.rgb(35, 95, 75), dp(5)
                )
        );
        clipLabel.setPadding(dp(8), dp(8), dp(8), dp(8));

        videoTrack.addView(clipLabel,
                new LinearLayout.LayoutParams(
                        0, dp(34), 1
                ));

        tracks.addView(videoTrack);

        LinearLayout audioTrack = new LinearLayout(this);
        audioTrack.setGravity(Gravity.CENTER_VERTICAL);

        audioTrack.addView(createTrackName("ÁUDIO"));

        TextView audioPlaceholder = new TextView(this);
        audioPlaceholder.setText("Faixa de áudio");
        audioPlaceholder.setTextColor(Color.LTGRAY);
        audioPlaceholder.setTextSize(10);
        audioPlaceholder.setGravity(Gravity.CENTER);
        audioPlaceholder.setBackground(
                EditorSkin.rounded(
                        Color.rgb(35, 55, 80), dp(5)
                )
        );

        audioTrack.addView(audioPlaceholder,
                new LinearLayout.LayoutParams(
                        0, dp(28), 1
                ));

        tracks.addView(audioTrack);

        root.addView(tracks, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(78)
        ));

        // FERRAMENTAS INFERIORES
        HorizontalScrollView toolbarScroll =
                new HorizontalScrollView(this);

        toolbarScroll.setHorizontalScrollBarEnabled(false);
        toolbarScroll.setBackgroundColor(Color.rgb(20, 20, 27));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);

        Button mediaButton = createButton("▣ MÍDIA");
        Button audioButton = createButton("♫ ÁUDIO");
        Button textButton = createButton("T TEXTO");
        Button effectsButton = createButton("✦ EFEITOS");
        Button presetsButton = createButton("PRESETS");
        Button formatButton = createButton("▢ FORMATO");

        toolbar.addView(mediaButton);
        toolbar.addView(audioButton);
        toolbar.addView(textButton);
        toolbar.addView(effectsButton);
        toolbar.addView(presetsButton);
        toolbar.addView(formatButton);

        toolbarScroll.addView(toolbar);

        root.addView(toolbarScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ));

        mediaButton.setOnClickListener(v -> openVideoPicker());

        audioButton.setOnClickListener(v ->
                showMessage("Importação de áudio será adicionada em outra etapa.")
        );

        textButton.setOnClickListener(v ->
                showMessage("Ferramenta de texto será adicionada em outra etapa.")
        );

        effectsButton.setOnClickListener(v -> showEffects());
        presetsButton.setOnClickListener(v -> showPresets());
        formatButton.setOnClickListener(v -> showFormatDialog());

        // PAINEL DE EFEITOS
        ScrollView panelScroll = new ScrollView(this);

        effectsContainer = new LinearLayout(this);
        effectsContainer.setOrientation(LinearLayout.VERTICAL);
        effectsContainer.setPadding(dp(10), dp(5), dp(10), dp(5));

        panelScroll.addView(effectsContainer);

        root.addView(panelScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(150)
        ));

        selectedEffectLabel = new TextView(this);
        selectedEffectLabel.setText("Nenhum efeito selecionado");
        selectedEffectLabel.setTextColor(Color.WHITE);
        selectedEffectLabel.setTextSize(11);
        selectedEffectLabel.setGravity(Gravity.CENTER);
        selectedEffectLabel.setBackgroundColor(Color.rgb(17, 17, 22));

        root.addView(selectedEffectLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(32)
        ));

        setContentView(root);

        showEffects();
    }

    private TextView createTrackName(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(Color.WHITE);
        label.setTextSize(9);
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(5), 0, dp(8), 0);
        label.setWidth(dp(65));
        return label;
    }

    private Button createButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(10);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.rgb(43, 43, 54)
                )
        );
        return button;
    }

    // PROPORÇÕES DO PROJETO
    private void showFormatDialog() {

        String[] formats = {
                "Quadrado - 1080 × 1080",
                "Horizontal - 1920 × 1080",
                "Vertical - 1080 × 1920",
                "4:5 - 1080 × 1350",
                "4:3 - 1440 × 1080",
                "21:9 - 2560 × 1080"
        };

        int[][] dimensions = {
                {1080, 1080},
                {1920, 1080},
                {1080, 1920},
                {1080, 1350},
                {1440, 1080},
                {2560, 1080}
        };

        new AlertDialog.Builder(this)
                .setTitle("Formato do projeto")
                .setItems(formats, (dialog, which) -> {

                    projectWidth = dimensions[which][0];
                    projectHeight = dimensions[which][1];

                    previewFrame.setAspectRatio(
                            projectWidth / (float) projectHeight
                    );

                    formatLabel.setText(getFormatText());

                    showMessage("Formato atualizado!");
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private String getFormatText() {
        return projectWidth + " × " + projectHeight;
    }

    // IMPORTAÇÃO DE VÍDEO
    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        startActivityForResult(intent, REQUEST_VIDEO);
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data
    ) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_VIDEO
                && resultCode == RESULT_OK
                && data != null) {

            Uri uri = data.getData();

            if (uri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );
                } catch (Exception ignored) {
                }

                loadVideo(uri);
            }
        }
    }

    private void loadVideo(Uri uri) {

        handler.removeCallbacks(timelineUpdater);

        videoView.setVisibility(View.VISIBLE);
        placeholder.setVisibility(View.GONE);

        videoLoaded = false;
        videoView.setVideoURI(uri);

        videoView.setOnPreparedListener(mediaPlayer -> {

            videoDuration = videoView.getDuration();

            timelineSeekBar.setMax(Math.max(1, videoDuration));
            timelineSeekBar.setProgress(0);

            updateTimeLabel(0, videoDuration);

            videoLoaded = true;

            clipLabel.setText("VÍDEO IMPORTADO • "
                    + formatTime(videoDuration));

            showMessage("Vídeo carregado!");

        });

        videoView.setOnCompletionListener(mediaPlayer -> {

            handler.removeCallbacks(timelineUpdater);

            timelineSeekBar.setProgress(0);
            updateTimeLabel(0, videoDuration);
        });

        videoView.setOnErrorListener((mediaPlayer, what, extra) -> {

            videoLoaded = false;
            videoView.setVisibility(View.GONE);
            placeholder.setVisibility(View.VISIBLE);

            showMessage("Não foi possível reproduzir este vídeo.");

            return true;
        });
    }

    // EFEITOS
    private void showEffects() {

        effectsContainer.removeAllViews();

        addPanelTitle("BIBLIOTECA DE EFEITOS");

        List<Effects.Preset> presets = Effects.getAll();

        for (final Effects.Preset preset : presets) {

            Button button = createButton(
                    preset.name + " • " + preset.category
            );

            button.setOnClickListener(v -> applyEffect(preset));

            effectsContainer.addView(button,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(38)
                    ));
        }
    }

    private void showPresets() {

        effectsContainer.removeAllViews();

        addPanelTitle("PRESETS");

        for (final Effects.Preset preset : Effects.getAll()) {

            Button button = createButton(preset.name);

            button.setOnClickListener(v -> applyEffect(preset));

            effectsContainer.addView(button,
                    new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(38)
                    ));
        }
    }

    private void applyEffect(Effects.Preset preset) {

        int originalColor = preset.overlayColor;

        int alpha = Math.max(
                0,
                Math.min(255, Math.round(
                        Color.alpha(originalColor) * preset.intensity
                ))
        );

        int finalColor = Color.argb(
                alpha,
                Color.red(originalColor),
                Color.green(originalColor),
                Color.blue(originalColor)
        );

        effectOverlay.setBackgroundColor(finalColor);

        selectedEffectLabel.setText(
                "Efeito selecionado: " + preset.name
        );

        showMessage("Efeito selecionado: " + preset.name);
    }

    private void addPanelTitle(String title) {

        TextView label = new TextView(this);
        label.setText(title);
