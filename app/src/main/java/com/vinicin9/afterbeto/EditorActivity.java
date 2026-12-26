package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import java.util.Locale;

public class EditorActivity extends Activity {

    private static final int REQUEST_VIDEO = 1001;

    private static final String KEY_URI = "video_uri";
    private static final String KEY_POSITION = "video_position";
    private static final String KEY_WIDTH = "project_width";
    private static final String KEY_HEIGHT = "project_height";
    private static final String KEY_EFFECT = "effect_name";

    private FrameLayout previewFrame;
    private FrameLayout previewStage;
    private VideoView videoView;
    private View effectOverlay;

    private TextView placeholder;
    private TextView formatLabel;
    private TextView timeLabel;
    private TextView clipLabel;
    private TextView selectedEffectLabel;

    private SeekBar timelineSeekBar;
    private LinearLayout effectsContainer;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private int projectWidth = 1920;
    private int projectHeight = 1080;
    private int videoDuration = 0;
    private int savedPosition = 0;

    private Uri videoUri;
    private String selectedEffectName;

    private boolean videoLoaded = false;
    private boolean userSeeking = false;
    private boolean announceImport = false;

    // Continua agendado enquanto o vídeo estiver carregado; só é
    // removido ao pausar, terminar, falhar ou sair da tela.
    private final Runnable timelineUpdater = new Runnable() {
        @Override
        public void run() {
            if (!videoLoaded) {
                return;
            }

            if (!userSeeking && videoView.isPlaying()) {
                int position = videoView.getCurrentPosition();
                timelineSeekBar.setProgress(position);
                updateTimeLabel(position);
            }

            handler.postDelayed(this, 200);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        projectWidth = getIntent().getIntExtra("width", 1920);
        projectHeight = getIntent().getIntExtra("height", 1080);

        if (savedInstanceState != null) {
            projectWidth = savedInstanceState.getInt(KEY_WIDTH, projectWidth);
            projectHeight = savedInstanceState.getInt(KEY_HEIGHT, projectHeight);
        }

        if (projectWidth <= 0 || projectHeight <= 0) {
            projectWidth = 1920;
            projectHeight = 1080;
        }

        createEditor();

        if (savedInstanceState != null) {
            restoreEffect(savedInstanceState.getString(KEY_EFFECT));

            String uri = savedInstanceState.getString(KEY_URI);
            if (uri != null) {
                loadVideo(Uri.parse(uri),
                        savedInstanceState.getInt(KEY_POSITION, 0), false);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putInt(KEY_WIDTH, projectWidth);
        outState.putInt(KEY_HEIGHT, projectHeight);
        outState.putString(KEY_EFFECT, selectedEffectName);

        if (videoUri != null) {
            outState.putString(KEY_URI, videoUri.toString());
            outState.putInt(KEY_POSITION, savedPosition);
        }
    }

    private int dp(float value) {
        return (int) (value *
                getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(6));
        return drawable;
    }

    // INTERFACE

    private void createEditor() {

        boolean landscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(10, 10, 15));
        // Evita que o conteúdo fique sob as barras do sistema
        root.setFitsSystemWindows(true);

        // CABEÇALHO

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER);
        header.setBackgroundColor(Color.rgb(17, 17, 23));

        TextView title = new TextView(this);
        title.setText("AFTER BETO");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(null, Typeface.BOLD);

        formatLabel = new TextView(this);
        formatLabel.setText(getFormatText());
        formatLabel.setTextColor(Color.LTGRAY);
        formatLabel.setTextSize(10);

        header.addView(title);
        header.addView(formatLabel);

        root.addView(header, new LinearLayout.LayoutParams(-1, dp(48)));

        // PREVIEW

        previewStage = new FrameLayout(this);
        previewStage.setBackgroundColor(Color.rgb(4, 4, 8));

        previewFrame = new FrameLayout(this);
        previewFrame.setBackgroundColor(Color.BLACK);

        previewStage.addView(previewFrame,
                new FrameLayout.LayoutParams(dp(1), dp(1), Gravity.CENTER));

        videoView = new VideoView(this);
        videoView.setVisibility(View.GONE);

        previewFrame.addView(videoView,
                new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

        effectOverlay = new View(this);
        effectOverlay.setBackgroundColor(Color.TRANSPARENT);

        previewFrame.addView(effectOverlay,
                new FrameLayout.LayoutParams(-1, -1));

        placeholder = new TextView(this);
        placeholder.setText("AFTER BETO\n\nImporte um vídeo para começar");
        placeholder.setTextColor(Color.WHITE);
        placeholder.setTextSize(14);
        placeholder.setGravity(Gravity.CENTER);

        previewFrame.addView(placeholder,
                new FrameLayout.LayoutParams(-1, -1));

        // Recalcula a proporção sempre que o tamanho da área mudar
        previewStage.addOnLayoutChangeListener(
                (v, left, top, right, bottom,
                 oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left != oldRight - oldLeft
                    || bottom - top != oldBottom - oldTop) {
                v.post(this::updateCanvasSize);
            }
        });

        if (landscape) {
            int height = Math.max(dp(180),
                    (int) (getResources().getDisplayMetrics().heightPixels * 0.6f));
            root.addView(previewStage,
                    new LinearLayout.LayoutParams(-1, height));
        } else {
            root.addView(previewStage,
                    new LinearLayout.LayoutParams(-1, 0, 1f));
        }

        // CONTROLES

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setBackgroundColor(Color.rgb(17, 17, 23));

        Button playButton = makeButton("▶ PLAY");
        Button pauseButton = makeButton("Ⅱ PAUSAR");
        Button importButton = makeButton("IMPORTAR VÍDEO");

        controls.addView(playButton);
        controls.addView(pauseButton);
        controls.addView(importButton);

        root.addView(controls, new LinearLayout.LayoutParams(-1, dp(48)));

        playButton.setOnClickListener(v -> playVideo());
        pauseButton.setOnClickListener(v -> pauseVideo());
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
        timelineSeekBar.setEnabled(false);

        timelineSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

            @Override
            public void onProgressChanged(
                    SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && videoLoaded) {
                    updateTimeLabel(progress);
                    // Cobre ajustes por teclado e acessibilidade
                    if (!userSeeking) {
                        seekTo(progress);
                    }
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
                if (videoLoaded) {
                    seekTo(bar.getProgress());
                }
                userSeeking = false;
            }
        });

        timeline.addView(timelineSeekBar,
                new LinearLayout.LayoutParams(-1, -2));

        root.addView(timeline, new LinearLayout.LayoutParams(-1, -2));

        // FAIXAS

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

        videoTrack.addView(clipLabel,
                new LinearLayout.LayoutParams(0, dp(34), 1));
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

        audioTrack.addView(audioLabel,
                new LinearLayout.LayoutParams(0, dp(28), 1));
        tracks.addView(audioTrack);

        root.addView(tracks, new LinearLayout.LayoutParams(-1, -2));

        // FERRAMENTAS

        HorizontalScrollView toolbarScroll = new HorizontalScrollView(this);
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

        root.addView(toolbarScroll,
                new LinearLayout.LayoutParams(-1, dp(50)));

        media.setOnClickListener(v -> openVideoPicker());
        audio.setOnClickListener(v ->
                message("Importação de áudio será adicionada em outra etapa."));
        text.setOnClickListener(v ->
                message("Ferramenta de texto será adicionada em outra etapa."));
        effects.setOnClickListener(v -> showLibrary("BIBLIOTECA DE EFEITOS", true));
        presets.setOnClickListener(v -> showLibrary("PRESETS", false));
        format.setOnClickListener(v -> showFormatDialog());

        // BIBLIOTECA

        ScrollView effectScroll = new ScrollView(this);
        effectScroll.setNestedScrollingEnabled(true);

        effectsContainer = new LinearLayout(this);
        effectsContainer.setOrientation(LinearLayout.VERTICAL);
        effectsContainer.setPadding(dp(8), dp(5), dp(8), dp(5));

        effectScroll.addView(effectsContainer);

        root.addView(effectScroll,
                new LinearLayout.LayoutParams(-1, dp(125)));

        selectedEffectLabel = new TextView(this);
        selectedEffectLabel.setText("Nenhum efeito selecionado");
        selectedEffectLabel.setTextColor(Color.WHITE);
        selectedEffectLabel.setTextSize(11);
        selectedEffectLabel.setGravity(Gravity.CENTER);
        selectedEffectLabel.setBackgroundColor(Color.rgb(17, 17, 23));

        root.addView(selectedEffectLabel,
                new LinearLayout.LayoutParams(-1, dp(30)));

        // Em paisagem a tela rola, para nada ficar cortado
        if (landscape) {
            ScrollView page = new ScrollView(this);
            page.setBackgroundColor(Color.rgb(10, 10, 15));
            page.setFitsSystemWindows(true);
            root.setFitsSystemWindows(false);
            page.addView(root, new FrameLayout.LayoutParams(-1, -2));
            setContentView(page);
        } else {
            setContentView(root);
        }

        showLibrary("BIBLIOTECA DE EFEITOS", true);
    }

    private Button makeButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(10);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setPadding(dp(7), 0, dp(7), 0);
        button.setBackgroundTintList(
                ColorStateList.valueOf(Color.rgb(43, 43, 54)));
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

    // FORMATO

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
                    formatLabel.setText(getFormatText());
                    updateCanvasSize();
                    message("Proporção atualizada.");
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private String getFormatText() {
        return projectWidth + " × " + projectHeight;
    }

    // PREVIEW PROPORCIONAL

    private void updateCanvasSize() {

        int maxWidth = previewStage.getWidth();
        int maxHeight = previewStage.getHeight();

        if (maxWidth <= 0 || maxHeight <= 0) {
            return;
        }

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

    // IMPORTAR VÍDEO

    private void openVideoPicker() {

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION |
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        try {
            startActivityForResult(intent, REQUEST_VIDEO);
        } catch (ActivityNotFoundException e) {
            message("Nenhum seletor de arquivos disponível.");
        }
    }

    @Override
    protected void onActivityResult(
            int requestCode, int resultCode, Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode != REQUEST_VIDEO
                || resultCode != RESULT_OK
                || data == null
                || data.getData() == null) {
            return;
        }

        Uri uri = data.getData();

        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Alguns provedores não oferecem permissão persistente
        }

        loadVideo(uri, 0, true);
    }

    private void loadVideo(Uri uri, int startPosition, boolean announce) {

        resetPlayer();

        videoUri = uri;
        savedPosition = startPosition;
        announceImport = announce;

        clipLabel.setText("Carregando vídeo...");
        placeholder.setVisibility(View.GONE);
        videoView.setVisibility(View.VISIBLE);

        // Os listeners são registrados antes de definir o vídeo
        videoView.setOnPreparedListener(player -> {

            videoLoaded = true;
            videoDuration = Math.max(0, videoView.getDuration());

            timelineSeekBar.setEnabled(true);
            timelineSeekBar.setMax(Math.max(1, videoDuration));
            timelineSeekBar.setProgress(savedPosition);
            updateTimeLabel(savedPosition);

            // Mostra um quadro em vez de tela preta
            videoView.seekTo(Math.max(1, savedPosition));

            clipLabel.setText("VÍDEO • " + formatTime(videoDuration));
            updateCanvasSize();

            if (announceImport) {
                announceImport = false;
                message("Vídeo importado com sucesso.");
            }
        });

        videoView.setOnCompletionListener(player -> {
            handler.removeCallbacks(timelineUpdater);
            savedPosition = 0;
            videoView.seekTo(1);
            timelineSeekBar.setProgress(0);
            updateTimeLabel(0);
        });

        videoView.setOnErrorListener((player, what, extra) -> {
            resetPlayer();
            message("Não foi possível abrir este vídeo.");
            return true;
        });

        videoView.setVideoURI(uri);
    }

    private void resetPlayer() {
        handler.removeCallbacks(timelineUpdater);
        videoView.stopPlayback();

        videoUri = null;
        videoLoaded = false;
        userSeeking = false;
        videoDuration = 0;
        sav
