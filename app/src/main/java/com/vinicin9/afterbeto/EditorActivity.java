
package com.vinicin9.afterbeto;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.MediaController;
import android.widget.ScrollView;
import android.widget.Toast;

import java.util.List;

public class EditorActivity extends Activity {

    private static final int REQUEST_VIDEO = 1001;

    private VideoView videoView;
    private View effectOverlay;
    private SeekBar timelineSeekBar;
    private TextView timeLabel;
    private TextView selectedEffectLabel;
    private LinearLayout effectsContainer;

    private final Handler handler = new Handler();
    private boolean userSeeking = false;
    private int videoDuration = 0;

    private final Runnable timelineUpdater = new Runnable() {
        @Override
        public void run() {
            if (videoView != null && videoView.isPlaying() && !userSeeking) {
                int position = videoView.getCurrentPosition();

                timelineSeekBar.setProgress(position);
                updateTimeLabel(position, videoDuration);

                handler.postDelayed(this, 300);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        createEditorInterface();
    }

    private void createEditorInterface() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 15, 18));

        // Cabeçalho
        TextView header = new TextView(this);
        header.setText("AFTER BETO");
        header.setTextColor(Color.WHITE);
        header.setTextSize(20);
        header.setGravity(Gravity.CENTER);
        header.setPadding(10, 18, 10, 18);
        header.setTypeface(null, 1);

        root.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));

        // Área de vídeo
        FrameLayout previewContainer = new FrameLayout(this);
        previewContainer.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);

        FrameLayout.LayoutParams videoParams =
                new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                );

        previewContainer.addView(videoView, videoParams);

        effectOverlay = new View(this);
        effectOverlay.setBackgroundColor(Color.TRANSPARENT);
        effectOverlay.setClickable(false);

        previewContainer.addView(effectOverlay, videoParams);

        root.addView(previewContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1.4f
        ));

        // Controles do vídeo
        LinearLayout videoControls = new LinearLayout(this);
        videoControls.setOrientation(LinearLayout.HORIZONTAL);
        videoControls.setGravity(Gravity.CENTER);
        videoControls.setPadding(8, 8, 8, 8);

        Button playButton = createButton("PLAY");
        Button pauseButton = createButton("PAUSAR");
        Button importButton = createButton("IMPORTAR VÍDEO");

        playButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (videoView.getDuration() > 0) {
                    videoView.start();
                    handler.removeCallbacks(timelineUpdater);
                    handler.post(timelineUpdater);
                } else {
                    showMessage("Importe um vídeo primeiro.");
                }
            }
        });

        pauseButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                videoView.pause();
                handler.removeCallbacks(timelineUpdater);
            }
        });

        importButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openVideoPicker();
            }
        });

        videoControls.addView(playButton);
        videoControls.addView(pauseButton);
        videoControls.addView(importButton);

        root.addView(videoControls);

        // Linha do tempo
        timeLabel = new TextView(this);
        timeLabel.setText("00:00 / 00:00");
        timeLabel.setTextColor(Color.WHITE);
        timeLabel.setGravity(Gravity.CENTER);
        timeLabel.setPadding(5, 8, 5, 2);

        root.addView(timeLabel);

        timelineSeekBar = new SeekBar(this);
        timelineSeekBar.setMax(1000);
        timelineSeekBar.setProgress(0);

        timelineSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser
                    ) {
                        if (fromUser && videoDuration > 0) {
                            int position = progress;
                            updateTimeLabel(position, videoDuration);
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {
                        userSeeking = true;
                    }

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {
                        if (videoDuration > 0) {
                            videoView.seekTo(seekBar.getProgress());
                        }

                        userSeeking = false;
                    }
                }
        );

        root.addView(timelineSeekBar);

        // Navegação inferior
        LinearLayout navigation = new LinearLayout(this);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setGravity(Gravity.CENTER);
        navigation.setBackgroundColor(Color.rgb(25, 25, 30));

        Button effectsTab = createButton("EFEITOS");
        Button presetsTab = createButton("PRESETS");
        Button importTab = createButton("IMPORTAR");

        navigation.addView(effectsTab, new LinearLayout.LayoutParams(
                0, 55, 1
        ));

        navigation.addView(presetsTab, new LinearLayout.LayoutParams(
                0, 55, 1
        ));

        navigation.addView(importTab, new LinearLayout.LayoutParams(
                0, 55, 1
        ));

        root.addView(navigation);

        // Painel inferior
        ScrollView scrollView = new ScrollView(this);

        effectsContainer = new LinearLayout(this);
        effectsContainer.setOrientation(LinearLayout.VERTICAL);
        effectsContainer.setPadding(12, 10, 12, 10);

        scrollView.addView(effectsContainer);

        root.addView(scrollView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                0.8f
        ));

        selectedEffectLabel = new TextView(this);
        selectedEffectLabel.setText("Nenhum efeito selecionado");
        selectedEffectLabel.setTextColor(Color.WHITE);
        selectedEffectLabel.setGravity(Gravity.CENTER);
        selectedEffectLabel.setPadding(8, 10, 8, 10);

        root.addView(selectedEffectLabel);

        effectsTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEffects();
            }
        });

        presetsTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showPresets();
            }
        });

        importTab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openVideoPicker();
            }
        });

        setContentView(root);

        showEffects();
    }

    private Button createButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(11);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        Color.rgb(45, 45, 55)
                )
        );
        return button;
    }

    private void openVideoPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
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

            Uri videoUri = data.getData();

            if (videoUri != null) {
                try {
                    getContentResolver().takePersistableUriPermission(
                            videoUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );
                } catch (Exception ignored) {
                    // A permissão pode não ser persistível em alguns provedores.
                }

                loadVideo(videoUri);
            }
        }
    }

    private void loadVideo(Uri uri) {
        handler.removeCallbacks(timelineUpdater);

        videoView.setVideoURI(uri);

        videoView.setOnPreparedListener(
                new android.media.MediaPlayer.OnPreparedListener() {
                    @Override
                    public void onPrepared(
                            android.media.MediaPlayer mediaPlayer
                    ) {
                        videoDuration = videoView.getDuration();

                        timelineSeekBar.setMax(videoDuration);
                        timelineSeekBar.setProgress(0);

                        updateTimeLabel(0, videoDuration);

                        showMessage("Vídeo carregado!");
                    }
                }
        );

        videoView.setOnCompletionListener(
                new android.media.MediaPlayer.OnCompletionListener() {
                    @Override
                    public void onCompletion(
                            android.media.MediaPlayer mediaPlayer
                    ) {
                        handler.removeCallbacks(timelineUpdater);
                        timelineSeekBar.setProgress(0);
                        updateTimeLabel(0, videoDuration);
                    }
                }
        );
    }

    private void showEffects() {
        effectsContainer.removeAllViews();

        addPanelTitle("BIBLIOTECA DE EFEITOS");

        List<Effects.Preset> presets = Effects.getAll();

        for (final Effects.Preset preset : presets) {
            Button button = createButton(
                    preset.name + "  •  " + preset.category
            );

            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    applyEffect(preset);
                }
            });

            effectsContainer.addView(button);
        }
    }

    private void showPresets() {
        effectsContainer.removeAllViews();

        addPanelTitle("PRESETS");

        List<Effects.Preset> presets = Effects.getAll();

        for (final Effects.Preset preset : presets) {
            Button button = createButton(preset.name);

            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    applyEffect(preset);
                }
            });

            effectsContainer.addView(button);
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
        TextView textView = new TextView(this);
        textView.setText(title);
        textView.setTextColor(Color.WHITE);
        textView.setTextSize(16);
        textView.setTypeface(null, 1);
        textView.setPadding(5, 10, 5, 15);

        effectsContainer.addView(textView);
    }

    private void updateTimeLabel(int position, int duration) {
        timeLabel.setText(
                formatTime(position) + " / " + formatTime(duration)
        );
    }

    private String formatTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        int minutes = seconds / 60;
        seconds = seconds % 60;

        return String.format(
                java.util.Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds
        );
    }

    private void showMessage(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onPause() {
        super.onPause();

        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
        }

        handler.removeCallbacks(timelineUpdater);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(timelineUpdater);

        if (videoView != null) {
            videoView.stopPlayback();
        }

        super.onDestroy();
    }
            }
