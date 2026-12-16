
package com.vinicin9.afterbeto;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;

import java.util.ArrayList;

public class EditorActivity extends Activity {

    private static final int PICK_VIDEO = 1001;

    private LinearLayout root;
    private LinearLayout bottomPanel;
    private LinearLayout timeline;
    private VideoView videoView;
    private FrameLayout previewContainer;
    private View effectOverlay;
    private SeekBar timelineSeekBar;
    private TextView timeLabel;
    private TextView selectedEffectLabel;

    private boolean isPlaying = false;
    private String selectedTab = "Efeitos";

    private final int BG = Color.rgb(13, 14, 19);
    private final int PANEL = Color.rgb(24, 25, 32);
    private final int ACCENT = Color.rgb(112, 83, 255);
    private final int WHITE = Color.WHITE;
    private final int GRAY = Color.rgb(155, 157, 170);

    private final ArrayList<EffectItem> effects = new ArrayList<>();

    private static class EffectItem {
        String name;
        int color;

        EffectItem(String name, int color) {
            this.name = name;
            this.color = color;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        loadEffects();
        createInterface();
    }

    private void loadEffects() {
        effects.add(new EffectItem("Original", Color.TRANSPARENT));
        effects.add(new EffectItem("Vintage", 0x44C78B45));
        effects.add(new EffectItem("Preto e branco", 0x99000000));
        effects.add(new EffectItem("Cinemático", 0x334A65A0));
        effects.add(new EffectItem("Vibrante", 0x22FF0080));
        effects.add(new EffectItem("Frio", 0x334499FF));
        effects.add(new EffectItem("Quente", 0x33FF8800));
        effects.add(new EffectItem("Dark", 0x66000000));
        effects.add(new EffectItem("Purple", 0x447700FF));
        effects.add(new EffectItem("Neon", 0x4455FFAA));
        effects.add(new EffectItem("Golden", 0x44FFD700));
        effects.add(new EffectItem("Fade", 0x22777777));
        effects.add(new EffectItem("Dream", 0x44FF99CC));
        effects.add(new EffectItem("Retro", 0x55774422));
        effects.add(new EffectItem("Blue Film", 0x554466AA));
        effects.add(new EffectItem("High Contrast", 0x44000000));
    }

    private void createInterface() {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        setContentView(root);

        createTopBar();
        createPreview();
        createTimeline();
        createBottomNavigation();

        showEffects();
    }

    private GradientDrawable background(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void createTopBar() {

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(12, 12, 12, 12);
        bar.setBackgroundColor(BG);

        TextView back = text("‹", 32, WHITE);
        bar.addView(back, new LinearLayout.LayoutParams(45, 48));

        back.setOnClickListener(v -> finish());

        TextView title = text("AFTER BETO", 17, WHITE);
        title.setTypeface(null, Typeface.BOLD);

        bar.addView(title, new LinearLayout.LayoutParams(
                0, 48, 1
        ));

        Button export = new Button(this);
        export.setText("Exportar");
        export.setTextColor(WHITE);
        export.setTextSize(12);
        export.setBackground(background(ACCENT, 18));

        bar.addView(export, new LinearLayout.LayoutParams(
                105, 42
        ));

        export.setOnClickListener(v ->
                Toast.makeText(this,
                        "Exportação será conectada ao motor de renderização.",
                        Toast.LENGTH_SHORT).show()
        );

        root.addView(bar);
    }

    private void createPreview() {

        previewContainer = new FrameLayout(this);
        previewContainer.setBackgroundColor(Color.BLACK);

        videoView = new VideoView(this);

        FrameLayout.LayoutParams videoParams =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );

        videoParams.gravity = Gravity.CENTER;

        previewContainer.addView(videoView, videoParams);

        effectOverlay = new View(this);
        effectOverlay.setBackgroundColor(Color.TRANSPARENT);
        effectOverlay.setClickable(false);

        previewContainer.addView(effectOverlay,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                ));

        LinearLayout.LayoutParams previewParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        0,
                        1.5f
                );

        previewParams.setMargins(12, 5, 12, 5);

        root.addView(previewContainer, previewParams);

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(5, 8, 5, 8);

        Button play = new Button(this);
        play.setText("▶ / ❚❚");
        play.setTextColor(WHITE);
        play.setBackground(background(PANEL, 15));

        controls.addView(play, new LinearLayout.LayoutParams(
                110, 45
        ));

        play.setOnClickListener(v -> togglePlayback());

        Button importButton = new Button(this);
        importButton.setText("＋ Vídeo");
        importButton.setTextColor(WHITE);
        importButton.setBackground(background(ACCENT, 15));

        LinearLayout.LayoutParams importParams =
                new LinearLayout.LayoutParams(110, 45);

        importParams.setMargins(15, 0, 0, 0);

        controls.addView(importButton, importParams);

        importButton.setOnClickListener(v -> importVideo());

        root.addView(controls);
    }

    private void createTimeline() {

        timeline = new LinearLayout(this);
        timeline.setOrientation(LinearLayout.VERTICAL);
        timeline.setPadding(12, 10, 12, 10);
        timeline.setBackgroundColor(PANEL);

        TextView timelineTitle = text(
                "COMPOSIÇÃO  •  TIMELINE",
                12,
                WHITE
        );

        timelineTitle.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        timeline.addView(timelineTitle);

        timeLabel = text("00:00 / 00:00", 11, GRAY);

        timeline.addView(timeLabel);

        timelineSeekBar = new SeekBar(this);
        timelineSeekBar.setMax(1000);
        timelineSeekBar.setProgress(0);

        timeline.addView(timelineSeekBar);

        TextView videoTrack = text(
                "▰  FAIXA DE VÍDEO",
                12,
                WHITE
        );

        videoTrack.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        videoTrack.setPadding(8, 0, 8, 0);
        videoTrack.setBackground(background(
                Color.rgb(48, 45, 75), 8
        ));

        LinearLayout.LayoutParams trackParams =
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        42
                );

        trackParams.setMargins(0, 5, 0, 5);

        timeline.addView(videoTrack, trackParams);

        root.addView(timeline);

        timelineSeekBar.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {

                    @Override
                    public void onProgressChanged(
                            SeekBar seekBar,
                            int progress,
                            boolean fromUser) {

                        if (fromUser && videoView != null
                                && videoView.isPlaying()) {

                            int duration = videoView.getDuration();

                            if (duration > 0) {
                                videoView.seekTo(
                                        duration * progress / 1000
                                );
                            }
                        }
                    }

                    @Override
                    public void onStartTrackingTouch(SeekBar seekBar) {}

                    @Override
                    public void onStopTrackingTouch(SeekBar seekBar) {

                        if (videoView != null) {
                            int duration = videoView.getDuration();

                            if (duration > 0) {
                                videoView.seekTo(
                                        duration * seekBar.getProgress() / 1000
                                );
                            }
                        }
                    }
                }
        );
    }

    private void createBottomNavigation() {

        LinearLayout navigation = new LinearLayout(this);
        navigation.setGravity(Gravity.CENTER);
        navigation.setBackgroundColor(PANEL);

        String[] tabs = {
                "Efeitos",
                "Presets",
                "Importar vídeo"
        };

        for (String tab : tabs) {

            TextView item = text(tab, 12, WHITE);

            item.setPadding(8, 18, 8, 18);

            navigation.addView(item,
                    new LinearLayout.LayoutParams(
                            0,
                            55,
                            1
                    ));

            item.setOnClickListener(v -> {

                selectedTab = tab;

                if (tab.equals("Efeitos")) {
                    showEffects();
                } else if (tab.equals("Presets")) {
                    showPresets();
                } else {
                    importVideo();
                }
            });
        }

        root.addView(navigation);

        bottomPanel = new LinearLayout(this);
        bottomPanel.setOrientation(LinearLayout.VERTICAL);
        bottomPanel.setBackgroundColor(BG);
        bottomPanel.setPadding(8, 8, 8, 8);

        root.addView(bottomPanel,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        155
                ));
    }

    private void showEffects() {

        bottomPanel.removeAllViews();

        TextView title = text("BIBLIOTECA DE EFEITOS", 13, WHITE);
        title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        bottomPanel.addView(title);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);

        LinearLayout list = new LinearLayout(this);
        list.setGravity(Gravity.CENTER_VERTICAL);

        for (EffectItem effect : effects) {

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(8, 8, 8, 8);
            card.setBackground(background(PANEL, 12));

            TextView icon = text("✦", 25, ACCENT);

            TextView name = text(effect.name, 10, WHITE);

            card.addView(icon);
            card.addView(name);

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(95, 85);

            params.setMargins(5, 8, 5, 5);

            list.addView(card, params);

            card.setOnClickListener(v -> applyEffect(effect));
        }

        scroll.addView(list);

        bottomPanel.addView(scroll);
    }

    private void showPresets() {

        bottomPanel.removeAllViews();

        TextView title = text("PRESETS", 14, WHITE);
        title.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);

        bottomPanel.addView(title);

        HorizontalScrollView scroll = new HorizontalScrollView(this);

        LinearLayout list = new LinearLayout(this);

        String[] presets = {
                "Cinematic",
                "Dark Mood",
                "Blue Film",
                "Vintage",
                "Dream",
                "Neon",
                "Golden",
                "Retro"
        };

        for (String preset : presets) {

            TextView item = text(preset, 12, WHITE);
            item.setBackground(background(PANEL, 12));
            item.setPadding(15, 15, 15, 15);

            LinearLayout.LayoutParams params =
                    new LinearLayout.LayoutParams(
                            115, 65
                    );

            params.setMargins(5, 10, 5, 5);

            list.addView(item, params);

            item.setOnClickListener(v -> {

                for (EffectItem effect : effects) {
                    if (effect.name.equalsIgnoreCase(preset)) {
                        applyEffect(effect);
                        return;
                    }
                }

                Toast.makeText(this,
                        "Preset selecionado: " + preset,
                        Toast.LENGTH_SHORT).show();
            });
        }

        scroll.addView(list);

        bottomPanel.addView(scroll);
    }

    private void applyEffect(EffectItem effect) {

        effectOverlay.setBackgroundColor(effect.color);

        if (effect.color == Color.TRANSPARENT) {
            effectOverlay.setBackgroundColor(Color.TRANSPARENT);
        }

        Toast.makeText(this,
                "Efeito: " + effect.name,
                Toast.LENGTH_SHORT).show();
    }

    private void importVideo() {

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);

        intent.setType("video/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivityForResult(intent, PICK_VIDEO);
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_VIDEO
                && resultCode == RESULT_OK
                && data != null) {

            Uri videoUri = data.getData();

            if (videoUri != null) {

                try {
                    getContentResolver().takePersistableUriPermission(
                            videoUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                    );
                } catch (Exception ignored) {}

                videoView.setVideoURI(videoUri);

                videoView.setOnPreparedListener(mp -> {

                    mp.setLooping(true);

                    int duration = videoView.getDuration();

                    timelineSeekBar.setProgress(0);

                    timeLabel.setText(
                            "00:00 / " + formatTime(duration)
                    );

                    videoView.start();
                    isPlaying = true;

                    updateTimeline();
                });

                Toast.makeText(this,
                        "Vídeo carregado!",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void togglePlayback() {

        if (videoView == null) return;

        if (isPlaying) {
            videoView.pause();
            isPlaying = false;
        } else {
            videoView.start();
            isPlaying = true;
        }
    }

    private void updateTimeline() {

        if (videoView == null) return;

        if (videoView.isPlaying()) {

            int duration = videoView.getDuration();
            int position = videoView.getCurrentPosition();

            if (duration > 0) {

                timelineSeekBar.setProgress(
                        position * 1000 / duration
                );

                timeLabel.setText(
                        formatTime(position)
                                + " / "
                                + formatTime(duration)
                );
            }
        }

        root.postDelayed(this::updateTimeline, 200);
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

    @Override
    protected void onPause() {
        super.onPause();

        if (videoView != null && videoView.isPlaying()) {
            videoView.pause();
            isPlaying = false;
        }
    }
  }
  
