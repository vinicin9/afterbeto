package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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

    private FrameLayout previewFrame;
    private VideoView videoView;
    private View effectOverlay;

    private TextView placeholder;
    private TextView formatLabel;
    private TextView timeLabel;
    private TextView clipLabel;
    private TextView selectedEffectLabel;

    private SeekBar timelineSeekBar;
    private LinearLayout effectsContainer;

    private final Handler handler = new Handler();

    private int projectWidth = 1920;
    private int projectHeight = 1080;
    private int videoDuration = 0;

    private boolean videoLoaded = false;
    private boolean userSeeking = false;

    private final Runnable timelineUpdater = new Runnable() {
        @Override
        public void run() {
            if (videoView != null && videoLoaded
                    && videoView.isPlaying() && !userSeeking) {

                int position = videoView.getCurrentPosition();

                timelineSeekBar.setProgress(position);
                updateTimeLabel(position);

                handler.postDelayed(this, 200);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        projectWidth = getIntent().getIntExtra("width", 1920);
        projectHeight = getIntent().getIntExtra("height", 1080);

        if (projectWidth <= 0 || projectHeight <= 0) {
            projectWidth = 1920;
            projectHeight = 1080;
        }

        createEditor();
    }

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(6));
        return drawable;
    }

    private void createEditor() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 10, 15));

        // CABEÇALHO

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setBackgroundColor(Color.rgb(17, 17, 23));

        TextView title = new TextView(this);
        title.setText("AFTER BETO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(null, 1);

        formatLabel = new TextView(this);
        formatLabel.setText(getFormatText());
        formatLabel.setTextColor(Color.LTGRAY);
        formatLabel.setTextSize(10);

        header.addView(title);
        header.addView(formatLabel);

        root.addView(header, new LinearLayout.LayoutParams(
                -1, dp(48)
        ));

        // ÁREA DO PREVIEW

        FrameLayout previewStage = new FrameLayout(this);
        previewStage.setBackgroundColor(Color.rgb(4, 4, 8));

        previewFrame = new FrameLayout(this);
        previewFrame.setBackgroundColor(Color.BLACK);

        previewFrame.setLayoutParams(new FrameLayout.LayoutParams(
                -1, -1, Gravity.CENTER
        ));

        placeholder = new TextView(this);
        placeholder.setText(
                "AFTER BETO\n\nImporte um vídeo para começar"
        );
        placeholder.setTextColor(Color.WHITE);
        placeholder.setTextSize(14);
        placeholder.setGravity(Gravity.CENTER);
        placeholder.setBackgroundColor(Color.BLACK);

        previewFrame.addView(placeholder, new FrameLayout.LayoutParams(
                -1, -1
        ));

        videoView = new VideoView(this);
        videoView.setVisibility(View.GONE);

        previewFrame.addView(videoView, new FrameLayout.LayoutParams(
                -1, -1
        ));

        effectOverlay = new View(this);
        effectOverlay.setBackgroundColor(Color.TRANSPARENT);
        effectOverlay.setClickable(false);

        previewFrame.addView(effectOverlay, new FrameLayout.LayoutParams(
                -1, -1
        ));

        previewStage.addView(previewFrame);

        root.addView(previewStage, new LinearLayout.LayoutParams(
                -1, 0, 1f
        ));

        // BOTÕES DE REPRODUÇÃO

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setBackgroundColor(Color.rgb(17, 17, 23));

        Button playButton = makeButton("▶ PLAY");
        Button pauseButton = makeButton("Ⅱ PAUSAR");
        Button importButton = makeButton("IMPORTAR");

        controls.addView(playButton);
        controls.addView(pauseButton);
        controls.addView(importButton);

        root.addView(controls, new LinearLayout.LayoutParams(
                -1, dp(45)
        ));

        playButton.setOnClickListener(v -> {
            if (videoLoaded) {
                videoView.start();
                handler.removeCallbacks(timelineUpdater);
                handler.post(timelineUpdater);
            } else {
                message("Importe um vídeo primeiro.");
            }
        });

        pauseButton.setOnClickListener(v -> {
            if (videoLoaded) {
                videoView.pause();
                handler.removeCallbacks(timelineUpdater);
            }
        });

        importButton.setOnClickListener(v -> openVideoPicker());

        // TIMELINE

        LinearLayout timeline = new LinearLayout(this);
        timeline.setOrientation(LinearLayout.VERTICAL);
        timeline.setPadding(dp(10), dp(3), dp(10), dp(3));
        timeline.setBackgroundColor(Color.rgb(16, 16, 22));

        timeLabel = new TextView(this);
        timeLabel.setText("00:00 / 00:00");
        timeLabel.setTextColor(Color.WHITE);
        timeLabel.setTextSize(11);
        timeLabel.setGravity(Gravity.CENTER);

        timeline.addView(timeLabel);

        timelineSeekBar = new SeekBar(this);
        timelineSeekBar.setMax(1);

        timelineSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && videoLoaded) {
                    updateTimeLabel(progress);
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
                -1, dp(62)
        ));

        // FAIXAS DE VÍDEO E ÁUDIO

        LinearLayout tracks = new LinearLayout(this);
        tracks.setOrientation(LinearLayout.VERTICAL);
        tracks.setPadding(dp(8), dp(4), dp(8), dp(4));
        tracks.setBackgroundColor(Color.rgb(10, 10, 16));

        LinearLayout videoTrack = new LinearLayout(this);
        videoTrack.setGravity(Gravity.CENTER_VERTICAL);

        videoTrack.addView(trackName("VÍDEO"));

        clipLabel = new TextView(this);
        clipLabel.setText("Nenhum vídeo importado");
        clipLabel.setTextColor(Color.WHITE);
        clipLabel.setTextSize(10);
        clipLabel.setGravity(Gravity.CENTER);
        clipLabel.setBackground(rounded(Color.rgb(35, 95, 75)));

        videoTrack.addView(clipLabel, new LinearLayout.LayoutParams(
                0, dp(34), 1
        ));

        tracks.addView(videoTrack);

        LinearLayout audioTrack = new LinearLayout(this);
        audioTrack.setGravity(Gravity.CENTER_VERTICAL);

        audioTrack.addView(trackName("ÁUDIO"));

        TextView audioLabel = new TextView(this);
        audioLabel.setText("Faixa de áudio");
        audioLabel.setTextColor(Color.LTGRAY);
        audioLabel.setTextSize(10);
        audioLabel.setGravity(Gravity.CENTER);
        audioLabel.setBackground(rounded(Color.rgb(35, 55, 80)));

        audioTrack.addView(audioLabel, new LinearLayout.LayoutParams(
                0, dp(28), 1
        ));

        tracks.addView(audioTrack);

        root.addView(tracks, new LinearLayout.LayoutParams(
                -1, dp(76)
        ));

        // FERRAMENTAS

        HorizontalScrollView toolbarScroll =
                new HorizontalScrollView(this);

        toolbarScroll.setHorizontalScrollBarEnabled(false);
        toolbarScroll.setBackgroundColor(Color.rgb(20, 20, 27));

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);

        Button media = makeButton("▣ MÍDIA");
        Button audio = makeButton("♫ ÁUDIO");
        Button text = makeButton("T TEXTO");
        Button effects = makeButton("✦ EFEITOS");
        Button presets = makeButton("PRESETS");
        Button format = makeButton("▢ FORMATO");

        toolbar.addView(media);
        toolbar.addView(audio);
        toolbar.addView(text);
        toolbar.addView(effects);
        toolbar.addView(presets);
        toolbar.addView(format);

        toolbarScroll.addView(toolbar);

        root.addView(toolbarScroll, new LinearLayout.LayoutParams(
                -1, dp(50)
        ));

        media.setOnClickListener(v -> openVideoPicker());

        audio.setOnClickListener(v ->
                message("Importação de áudio será implementada em uma próxima etapa.")
        );

        text.setOnClickListener(v ->
                message("Ferramenta de texto será implementada em uma próxima etapa.")
        );

        effects.setOnClickListener(v -> showEffects());
        presets.setOnClickListener(v -> showPresets());
        format.setOnClickListener(v -> showFormatDialog());

        // BIBLIOTECA DE EFEITOS

        ScrollView effectScroll = new ScrollView(this);

        effectsContainer = new LinearLayout(this);
        effectsContainer.setOrientation(LinearLayout.VERTICAL);
        effectsContainer.setPadding(dp(8), dp(5), dp(8), dp(5));

        effectScroll.addView(effectsContainer);

        root.addView(effectScroll, new LinearLayout.LayoutParams(
                -1, dp(125)
        ));

        selectedEffectLabel = new TextView(this);
        selectedEffectLabel.setText("Nenhum efeito selecionado");
        selectedEffectLabel.setTextColor(Color.WHITE);
        selectedEffectLabel.setTextSize(11);
        selectedEffectLabel.setGravity(Gravity.CENTER);
        selectedEffectLabel.setBackgroundColor(Color.rgb(17, 17, 23));

        root.addView(selectedEffectLabel, new LinearLayout.LayoutParams(
                -1, dp(30)
        ));

        setContentView(root);
        showEffects();
    }

    private Button makeButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(10);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setPadding(dp(7), 0, dp(7), 0);
        button.setBackgroundTintList(ColorStateList.valueOf(
                Color.rgb(43, 43, 54)
        ));
        return button;
    }

    private TextView trackName(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(Color.WHITE);
        label.setTextSize(9);
        label.setGravity(Gravity.CENTER);
        label.setWidth(dp(65));
        return label;
    }

    // FORMATO DO CANVAS

    private void showFormatDialog() {
        String[] names = {
                "Quadrado 1080 × 1080",
                "Horizontal 1920 × 1080",
                "Vertical 1080 × 1920",
                "Retrato 1080 × 1350",
                "Clássico 1440 × 1080",
                "Cinema 2560 × 1080"
        };

        int[][] sizes = {
                {1080, 1080},
                {1920, 1080},
                {1080, 1920},
                {1080, 1350},
                {1440, 1080},
                {2560, 1080}
        };

        new AlertDialog.Builder(this)
                .setTitle("Proporção do projeto")
                .setItems(names, (dialog, which) -> {
                    projectWidth = sizes[which][0];
                    projectHeight = sizes[which][1];

                    previewFrame.requestLayout();
                    formatLabel.setText(getFormatText());

                    message("Proporção atualizada.");
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private String getFormatText() {
        return projectWidth + " × " + projectHeight;
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && previewFrame != null) {
            previewFrame.requestLayout();
        }
    }

    // PREVIEW COM PROPORÇÃO CORRETA

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (previewFrame != null) {
            previewFrame.post(() -> updateCanvasSize());
        }
    }

    private void updateCanvasSize() {
        if (previewFrame == null) return;

        View parent = (View) previewFrame.getParent();
        if (parent == null) return;

        int maxWidth = parent.getWidth();
        int maxHeight = parent.getHeight();

        if (maxWidth <= 0 || maxHeight <= 0) return;

        float ratio = projectWidth / (float) projectHeight;

        int width = maxWidth;
        int height = (int) (width / ratio);

        if (height > maxHeight) {
            height = maxHeight;
            width = (int) (height * ratio);
        }

        FrameLayout.LayoutParams params =
                new FrameLayout.LayoutParams(width, height, Gravity.CENTER);

        previewFrame.setLayoutParams(params);
    }

    // IMPORTAR VÍDEO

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
            int requestCode, int resultCode, Intent data) {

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

        videoLoaded = false;
        videoView.setVisibility(View.VISIBLE);
        placeholder.setVisibility(View.GONE);

        videoView.setVideoURI(uri);

        videoView.setOnPreparedListener(player -> {
            videoDuration = videoView.getDuration();

            timelineSeekBar.setMax(Math.max(1, videoDuration));
            timelineSeekBar.setProgress(0);

            updateTimeLabel(0);

            videoLoaded = true;
            clipLabel.setText("VÍDEO • " + formatTime(videoDuration));

            updateCanvasSize();
            message("Vídeo importado com sucesso.");
        });

        videoView.setOnCompletionListener(player -> {
            handler.removeCallbacks(timelineUpdater);
            timelineSeekBar.setProgress(0);
            updateTimeLabel(0);
        });

        videoView.setOnErrorListener((player, what, extra) -> {
            videoLoaded = false;
            videoView.setVisibility(View.GONE);
            placeholder.setVisibility(View.VISIBLE);
            message("Não foi possível abrir este vídeo.");
            return true;
        });
    }

    // EFEITOS E PRESETS

    private void showEffects() {
        effectsContainer.removeAllViews();
        addPanelTitle("BIBLIOTECA DE EFEITOS");

        List<Effects.Preset> presets = Effects.getAll();

        for (Effects.Preset preset : presets) {
            Button button = makeButton(
                    preset.name + " • " + preset.category
            );

            button.setOnClickListener(v -> applyEffect(preset));

            effectsContainer.addView(button, new LinearLayout.LayoutParams(
                    -1, dp(36)
            ));
        }
    }

    private void showPresets() {
        effectsContainer.removeAllViews();
        addPanelTitle("PRESETS");

        for (Effects.Preset preset : Effects.getAll()) {
            Button button = makeButton(preset.name);
            button.setOnClickListener(v -> applyEffect(preset));

            effectsContainer.addView(button, new LinearLayout.LayoutParams(
                    -1, dp(36)
            ));
        }
    }

    private void applyEffect(Effects.Preset preset) {
        int color = preset.overlayColor;
        int alpha = Math.max(0, Math.min(255,
                Math.round(Color.alpha(color) * preset.intensity)));

        effectOverlay.setBackgroundColor(Color.argb(
                alpha,
                Color.red(color),
                Color.green(color),
                Color.blue(color)
        ));

        selectedEffectLabel.setText(
                "Efeito selecionado: " + preset.name
        );

        message("Preset selecionado: " + preset.name);
    }

    private void addPanelTitle(String title) {
        TextView label = new TextView(this);
        label.setText(title);
        label.setTextColor(Color.WHITE);
        label.setTextSize(14);
        label.setTypeface(null, 1);
        label.setPadding(dp(5), dp(8), dp(5), dp(8));
        effectsContainer.addView(label);
    }

    // TEMPO

    private void updateTimeLabel(int position) {
        timeLabel.setText(
                formatTime(position) + " / " + formatTime(videoDuration)
        );
    }

    private String formatTime(int milliseconds) {
        int seconds = Math.max(0, milliseconds / 1000);
        int minutes = seconds / 60;
        seconds %= 60;

        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds
        );
    }

    private void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();

        handler.removeCallbacks(timelineUpdater);

        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(timelineUpdater);

        if (videoView != null) {
            videoView
