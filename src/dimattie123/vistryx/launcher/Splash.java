// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.widget.FrameLayout;

/** Plays the startup animation across the whole screen and then fades into the TV screen. */
final class Splash extends FrameLayout implements TextureView.SurfaceTextureListener {
    /** Never be in the way longer than this, also if the playback gets stuck. */
    private static final int MAX_WAIT = 2500, MAX_TOTAL = 7000;

    private final int video;
    private final boolean sound;
    private final Runnable done, playing;
    private MediaPlayer player;
    private Surface surface;
    private boolean ending, begun, prepared;
    /** For the report: was there really an image, and when? */
    private long started;
    private int pictures;

    private final Runnable giveUp = new Runnable() { @Override public void run() { end(); } };

    Splash(Context c, int video, boolean sound, Runnable playing, Runnable done) {
        super(c);
        this.video = video;
        this.sound = sound;
        this.done = done;
        this.playing = playing;
        setBackgroundColor(0xFF000000); // the animations start on black
        setClickable(true);
        TextureView t = new TextureView(c) {
            /** 16:9, as big as fits. */
            @Override protected void onMeasure(int ws, int hs) {
                int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs);
                if (w * 9 > h * 16) w = h * 16 / 9; else h = w * 9 / 16;
                setMeasuredDimension(w, h);
            }
        };
        t.setOpaque(false);
        t.setSurfaceTextureListener(this);
        addView(t, new LayoutParams(-1, -1, Gravity.CENTER));
    }

    /** Up to here the image is black; from now on the animation may play. */
    void begin() {
        if (begun || ending) return;
        begun = true;
        postDelayed(giveUp, MAX_WAIT);
        if (prepared) play();
    }

    private void play() {
        removeCallbacks(giveUp);
        postDelayed(giveUp, MAX_TOTAL);
        started = android.os.SystemClock.uptimeMillis();
        player.start();
        playing.run();
    }

    boolean begunForTest() { return begun; }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
        if (ending) return;
        if (surface != null) surface.release();
        surface = new Surface(st);
        // The window was built again in the meantime: the image continues on the new surface.
        if (player != null) { player.setSurface(surface); return; }
        final MediaPlayer p = new MediaPlayer();
        player = p;
        try {
            AssetFileDescriptor f = getResources().openRawResourceFd(video);
            p.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
            f.close();
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            p.setSurface(surface);
            if (!sound) p.setVolume(0, 0);
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override public void onPrepared(MediaPlayer m) {
                    if (ending) return;
                    prepared = true;
                    if (begun) play();
                }
            });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer m) { end(); }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer m, int what, int extra) { end(); return true; }
            });
            p.prepareAsync();
        } catch (Exception e) {
            Log.w("Vistryx", "Startup animation does not play", e);
            end();
        }
    }

    /** Fades away; may be called several times. */
    void end() {
        if (ending) return;
        ending = true;
        if (started > 0) Report.intro(pictures + " pictures in " + (android.os.SystemClock.uptimeMillis() - started) + " ms, " + getWidth() + "x" + getHeight());
        removeCallbacks(giveUp);
        done.run();
        animate().alpha(0).setDuration(400).withEndAction(new Runnable() {
            @Override public void run() { stop(); }
        }).start();
    }

    /** Away at once, for example because another app comes to the front. */
    void stop() {
        if (!ending) { ending = true; done.run(); }
        removeCallbacks(giveUp);
        animate().cancel();
        if (player != null) { player.release(); player = null; }
        if (surface != null) { surface.release(); surface = null; }
        if (getParent() != null) ((android.view.ViewGroup) getParent()).removeView(this);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_UP) end();
        return true;
    }

    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { if (started > 0) pictures++; }

    int picturesForTest() { return pictures; }
    Surface surfaceForTest() { return surface; }
}
