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

/** Vídeo, importação e efeitos do editor. */
abstract class EditorBase extends Activity {
    protected abstract void updateCanvasSize();

    protected static final int REQUEST_VIDEO = 1001;

    protected BetoVideoView videoView;

    protected View effectOverlay;

    protected TextView placeholder, timeLabel, clipLabel, playButton;

    protected TimelineView timelineSeekBar;

    protected TransformPanel transformPanel;

    protected final ArrayList<String> layers = new ArrayList<>();

    protected final ArrayList<Integer> durations = new ArrayList<>();

    protected int currentLayer = 0;

    protected MediaPlayer player;

    protected boolean muted = false;

    protected final Handler handler = new Handler(Looper.getMainLooper());

    protected int videoDuration = 0;

    protected int savedPosition = 0;

    protected Uri videoUri;

    protected String selectedEffectName;
    // Efeito de cada camada (sobrevive à troca de tema).
    protected static final java.util.Map<String, String> clipEffects = new java.util.HashMap<>();

    protected boolean videoLoaded = false;

    protected boolean userSeeking = false;

    protected boolean announceImport = false;

    protected final Runnable timelineUpdater = new Runnable() {
        @Override
        public void run() {
            if (!videoLoaded) return;
            if (!userSeeking && videoView.isPlaying()) {
                int position = videoView.getCurrentPosition();
                timelineSeekBar.setProgress(position);
                updateTimeLabel(position);
            }
            handler.postDelayed(this, 200);
        }
    };

    protected void applyVolume() {
        if (videoLoaded && player != null) {
            float volume = muted ? 0f : 1f;
            player.setVolume(volume, volume);
        }
    }

    protected void openVideoPicker() {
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
        }

        Uri clip = Uri.parse(uri.toString() + "#" + System.nanoTime());
        layers.add(clip.toString());
        durations.add(0);
        currentLayer = layers.size() - 1;
        timelineSeekBar.setLayers(layers, durations, currentLayer);
        loadVideo(clip, 0, true);
    }

    protected void loadVideo(Uri uri, int startPosition, boolean announce) {
        resetPlayer();
        videoUri = uri;
        transformPanel.setClip(uri.toString());
        savedPosition = startPosition;
        announceImport = announce;
        clipLabel.setText("Carregando vídeo...");
        placeholder.setVisibility(View.GONE);
        videoView.setVisibility(View.VISIBLE);
        videoView.setOnPreparedListener(mp -> {
            player = mp;
            videoLoaded = true;
            applyVolume();
            Icons.set(playButton, "▶");
            videoDuration = Math.max(0, videoView.getDuration());
            if (currentLayer < durations.size()) {
                durations.set(currentLayer, videoDuration);
                timelineSeekBar.setLayers(layers, durations, currentLayer);
            }
            timelineSeekBar.setMax(Math.max(1, videoDuration));
            timelineSeekBar.setProgress(savedPosition);
            updateTimeLabel(savedPosition);
            videoView.seekTo(Math.max(1, savedPosition));
            clipLabel.setText("VÍDEO • " + formatTime(videoDuration));
            updateCanvasSize();
            if (announceImport) {
                announceImport = false;
                message("Vídeo importado com sucesso.");
            }
        });
        videoView.setOnCompletionListener(mp -> {
            Icons.set(playButton, "▶");
            handler.removeCallbacks(timelineUpdater);
            savedPosition = 0;
            videoView.seekTo(1);
            timelineSeekBar.setProgress(0);
            updateTimeLabel(0);
        });
        videoView.setOnErrorListener((mp, what, extra) -> {
            resetPlayer();
            message("Não foi possível abrir este vídeo.");
            return true;
        });
        videoView.setVideoURI(uri);
        refreshEffect();
    }

    protected void resetPlayer() {
        handler.removeCallbacks(timelineUpdater);
        videoView.stopPlayback();
        Icons.set(playButton, "▶");
        player = null;
        videoUri = null;
        effectOverlay.setBackgroundColor(Color.TRANSPARENT);
        transformPanel.setClip(null);
        videoLoaded = false;
        userSeeking = false;
        videoDuration = 0;
        savedPosition = 0;
        videoView.setVisibility(View.GONE);
        placeholder.setVisibility(View.VISIBLE);
        timelineSeekBar.setProgress(0);
        timelineSeekBar.setMax(1);
        updateTimeLabel(0);
        clipLabel.setText("Nenhum vídeo importado");
    }

    protected void playVideo() {
        if (!videoLoaded) {
            message("Importe um vídeo primeiro.");
            return;
        }
        videoView.start();
        Icons.set(playButton, "Ⅱ");
        handler.removeCallbacks(timelineUpdater);
        handler.post(timelineUpdater);
    }

    protected void pauseVideo() {
        Icons.set(playButton, "▶");
        handler.removeCallbacks(timelineUpdater);
        if (videoLoaded && videoView.isPlaying()) {
            savedPosition = videoView.getCurrentPosition();
            videoView.pause();
        }
    }

    protected void seekTo(int position) {
        savedPosition = position;
        videoView.seekTo(position);
    }

    protected void applyEffect(Effects.Preset preset) {
        if (videoUri == null) {
            message("Selecione uma camada primeiro.");
            return;
        }
        clipEffects.put(videoUri.toString(), preset.name);
        refreshEffect();
    }

    protected void clearEffect() {
        if (videoUri != null) clipEffects.remove(videoUri.toString());
        refreshEffect();
    }

    protected void restoreEffect(String name) {
        selectedEffectName = name;
    }

    protected void refreshEffect() {
        selectedEffectName = videoUri == null ? null : clipEffects.get(videoUri.toString());
        int result = Color.TRANSPARENT;
        for (Effects.Preset preset : Effects.getAll()) {
            if (preset.name.equals(selectedEffectName)) {
                int c = preset.overlayColor;
                int alpha = Math.max(0, Math.min(255, Math.round(Color.alpha(c)
                        * preset.intensity * EditorSettings.intensity(this) / 100f)));
                result = Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c));
            }
        }
        effectOverlay.setBackgroundColor(result);
    }

    protected void updateTimeLabel(int position) {
        timeLabel.setText(
                formatTime(position) + " / " + formatTime(videoDuration));
    }

    protected String formatTime(int milliseconds) {
        int seconds = Math.max(0, milliseconds / 1000);
        int hours = seconds / 3600;
        int minutes = (seconds / 60) % 60;
        seconds %= 60;
        if (hours > 0) {
            return String.format(Locale.getDefault(),
                    "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.getDefault(),
                "%02d:%02d", minutes, seconds);
    }

    protected void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        if (videoLoaded) {
            savedPosition = videoView.getCurrentPosition();
        }
        pauseVideo();
        super.onPause();
    }

    @Override
    protected void onStop() {
        userSeeking = false;
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        videoView.stopPlayback();
        super.onDestroy();
    }
}
