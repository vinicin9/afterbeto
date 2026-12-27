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
    private boolean prepared, pending;
    private float shownRatio;
    private MediaPlayer.OnPreparedListener preparedListener;
    private MediaPlayer.OnCompletionListener completionListener;
    private MediaPlayer.OnErrorListener errorListener;

    private final Runnable frame = new Runnable() {
        @Override
        public void run() {
            adjustments.apply(BetoVideoView.this, getCurrentPosition());
            if (adjustments.out > 0 && isPlaying() && player.getCurrentPosition() >= adjustments.out) {
                player.pause();
                if (completionListener != null) completionListener.onCompletion(player);
            }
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

    private MediaPlayer ahead;
    private Uri aheadUri;
    private boolean aheadReady;

    /** Deixa o próximo clipe preparado para a troca não travar. */
    void preload(Uri value) {
        dropAhead();
        try {
            ahead = new MediaPlayer();
            aheadUri = value;
            ahead.setDataSource(getContext(), value.buildUpon().fragment(null).build());
            ahead.setOnPreparedListener(mp -> aheadReady = true);
            ahead.prepareAsync();
        } catch (Exception e) {
            dropAhead();
        }
    }

    private void dropAhead() {
        if (ahead != null) ahead.release();
        ahead = null;
        aheadUri = null;
        aheadReady = false;
    }

    private int resume;

    boolean ready() { return prepared; }

    public void setVideoURI(Uri value) {
        resume = 0;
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
            boolean ready = aheadReady && uri.equals(aheadUri);
            if (ready) {
                player = ahead;
                ahead = null;
                dropAhead();
            } else {
                player = new MediaPlayer();
                player.setDataSource(getContext(), uri.buildUpon().fragment(null).build());
            }
            player.setSurface(surface);
            MediaPlayer.OnPreparedListener done = mp -> {
                prepared = true;
                pending = true;
                adjustments.source = mp.getDuration();
                if (preparedListener != null) preparedListener.onPrepared(mp);
                if (resume > 0) mp.seekTo(resume);
                resume = 0;
            };
            player.setOnPreparedListener(done);
            player.setOnCompletionListener(completionListener);
            player.setOnErrorListener(errorListener);
            if (ready) {
                MediaPlayer current = player;
                post(() -> { if (player == current) done.onPrepared(current); });
            } else player.prepareAsync();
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
        dropAhead();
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
    public void seekTo(int position) {
        if (!prepared) return;
        int target = adjustments.in + position;
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            player.seekTo(target, MediaPlayer.SEEK_CLOSEST);
        } else {
            player.seekTo(target);
        }
    }
    public boolean isPlaying() { return prepared && player.isPlaying(); }
    public int getCurrentPosition() {
        return prepared ? Math.max(0, player.getCurrentPosition() - adjustments.in) : 0;
    }
    public int getDuration() {
        if (!prepared) return 0;
        int end = adjustments.out > 0 ? adjustments.out : player.getDuration();
        return end - adjustments.in;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        int height = MeasureSpec.getSize(heightSpec);
        if (shownRatio > 0) {
            if (width / shownRatio > height) width = Math.round(height * shownRatio);
            else height = Math.round(width / shownRatio);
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
        if (prepared) resume = player.getCurrentPosition();
        release();
        surface.release();
        surface = null;
        return true;
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { }
    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture t) {
        // Só muda o tamanho quando o quadro do novo clipe já está na tela.
        if (pending && prepared && player.getVideoHeight() > 0) {
            pending = false;
            shownRatio = player.getVideoWidth() / (float) player.getVideoHeight();
            requestLayout();
        }
    }
}
