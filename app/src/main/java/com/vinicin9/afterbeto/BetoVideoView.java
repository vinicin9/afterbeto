package com.vinicin9.afterbeto;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.Surface;
import android.view.TextureView;

public class BetoVideoView extends TextureView implements TextureView.SurfaceTextureListener {
    public Adjustments adjustments = new Adjustments();
    private MediaPlayer player;
    private Surface surface;
    private Uri uri;
    private boolean prepared;
    private MediaPlayer.OnPreparedListener preparedListener;
    private MediaPlayer.OnCompletionListener completionListener;
    private MediaPlayer.OnErrorListener errorListener;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            adjustments.apply(BetoVideoView.this, getCurrentPosition());
            postOnAnimation(this);
        }
    };

    public BetoVideoView(Context context) {
        super(context);
        setSurfaceTextureListener(this);
    }

    public void setOnPreparedListener(MediaPlayer.OnPreparedListener l) { preparedListener = l; }
    public void setOnCompletionListener(MediaPlayer.OnCompletionListener l) { completionListener = l; }
    public void setOnErrorListener(MediaPlayer.OnErrorListener l) { errorListener = l; }

    public void setVideoURI(Uri value) {
        uri = value;
        adjustments = Adjustments.of(value.toString());
        open();
    }

    private void open() {
        if (uri == null || surface == null) {
            return;
        }
        release();
        try {
            player = new MediaPlayer();
            player.setDataSource(getContext(), uri);
            player.setSurface(surface);
            player.setOnPreparedListener(mp -> {
                prepared = true;
                requestLayout();
                if (preparedListener != null) preparedListener.onPrepared(mp);
            });
            player.setOnCompletionListener(completionListener);
            player.setOnErrorListener(errorListener);
            player.prepareAsync();
        } catch (Exception e) {
            if (errorListener != null) errorListener.onError(player, 0, 0);
        }
    }

    private void release() {
        prepared = false;
        if (player != null) {
            player.release();
            player = null;
        }
    }

    public void stopPlayback() {
        release();
        uri = null;
        adjustments = new Adjustments();
    }

    public void start() {
        if (prepared) {
            player.start();
            applySpeed();
        }
    }

    public void applySpeed() {
        if (prepared && player.isPlaying()) {
            try {
                player.setPlaybackParams(player.getPlaybackParams().setSpeed(adjustments.speed));
            } catch (Exception ignored) {
            }
        }
    }

    public void pause() { if (prepared) player.pause(); }
    public void seekTo(int position) { if (prepared) player.seekTo(position); }
    public boolean isPlaying() { return prepared && player.isPlaying(); }
    public int getCurrentPosition() { return prepared ? player.getCurrentPosition() : 0; }
    public int getDuration() { return prepared ? player.getDuration() : 0; }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        if (prepared && player.getVideoWidth() > 0 && player.getVideoHeight() > 0) {
            float ratio = player.getVideoWidth() / (float) player.getVideoHeight();
            if (width / ratio > height) {
                width = Math.round(height * ratio);
            } else {
                height = Math.round(width / ratio);
            }
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        postOnAnimation(frame);
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(frame);
        super.onDetachedFromWindow();
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture texture, int w, int h) {
        surface = new Surface(texture);
        open();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
        release();
        surface.release();
        surface = null;
        return true;
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }
}
