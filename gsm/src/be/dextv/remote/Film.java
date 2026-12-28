// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.remote;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;
import android.view.TextureView;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Speelt het vlotte beeld van de tablet af met de videochip van de gsm, met zo weinig mogelijk vertraging. */
final class Film extends TextureView implements TextureView.SurfaceTextureListener {
    interface Listener {
        /** Er is beeld, met deze verhouding. */
        void playing(float ratio);
        /** Eén keer per seconde. */
        void speed(int fps);
        /** De gsm kan dit beeld niet afspelen. */
        void broken();
    }

    private static final int SETUP = 1, KEY = 2;

    private final Listener out;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayBlockingQueue<byte[]> queue = new ArrayBlockingQueue<byte[]>(120);
    private volatile int w, h;
    private volatile Player player;

    Film(Context c, Listener out) {
        super(c);
        this.out = out;
        setSurfaceTextureListener(this);
    }

    /** Op de hoofdthread, telkens als de tablet een nieuwe opname begint. */
    void size(int w, int h) {
        this.w = w;
        this.h = h;
        queue.clear();
        fit();
        restart();
    }

    /** Op de thread van het netwerk. */
    void add(byte[] data) {
        if (w == 0 || queue.offer(data)) return;
        queue.clear(); // de gsm kan niet volgen: verder bij het volgende volledige beeld
        Player p = player;
        if (p != null) p.lost = true;
    }

    private void fit() {
        if (w == 0 || getWidth() == 0) return;
        float ratio = w / (float) h, vw = getWidth(), vh = getHeight(), iw = Math.min(vw, vh * ratio), ih = iw / ratio;
        Matrix m = new Matrix();
        m.setScale(iw / vw, ih / vh, vw / 2, vh / 2);
        setTransform(m);
    }

    private void restart() {
        stop();
        if (w == 0 || !isAvailable()) return;
        player = new Player(new Surface(getSurfaceTexture()), w, h);
        player.start();
    }

    private void stop() {
        Player p = player;
        player = null;
        if (p == null) return;
        p.over = true;
        // Pas verder als de codec het vlak losliet, anders kan een nieuwe er niet op.
        try { p.join(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int vw, int vh) { fit(); restart(); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int vw, int vh) { fit(); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { stop(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture t) {}

    private final class Player extends Thread {
        private final Surface surface;
        private final int w, h;
        volatile boolean over, lost;

        Player(Surface s, int w, int h) {
            super("beeld");
            surface = s;
            this.w = w;
            this.h = h;
        }

        @Override public void run() {
            MediaCodec c = null;
            try {
                c = MediaCodec.createDecoderByType("video/avc");
                MediaFormat f = MediaFormat.createVideoFormat("video/avc", w, h);
                if (Build.VERSION.SDK_INT >= 30) f.setInteger(MediaFormat.KEY_LOW_LATENCY, 1);
                f.setInteger(MediaFormat.KEY_PRIORITY, 0);
                c.configure(f, surface, null, 0);
                c.start();
                play(c);
            } catch (IOException | RuntimeException e) { // MediaCodec meldt fouten als IllegalStateException
                Log.w("DexTVRemote", "Beeld niet af te spelen", e);
                if (!over) main.post(new Runnable() { @Override public void run() { if (player == Player.this) out.broken(); } });
            } finally {
                if (c != null) c.release();
                surface.release();
            }
        }

        private void play(MediaCodec c) {
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            byte[] next = null;
            boolean ready = false, shown = false;
            int count = 0;
            long second = System.nanoTime();
            while (!over) {
                try { if (next == null) next = queue.poll(4, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { return; }
                if (lost) { lost = false; ready = false; }
                if (next != null && next[0] == KEY) ready = true;
                if (next != null && !ready && next[0] != SETUP) next = null; // zonder volledig beeld valt er niets te tonen
                if (next != null) {
                    int i = c.dequeueInputBuffer(4000);
                    if (i >= 0) {
                        ByteBuffer b = c.getInputBuffer(i);
                        b.clear();
                        b.put(next, 1, next.length - 1);
                        c.queueInputBuffer(i, 0, next.length - 1, System.nanoTime() / 1000, next[0] == SETUP ? MediaCodec.BUFFER_FLAG_CODEC_CONFIG : 0);
                        next = null;
                    }
                }
                for (int o; (o = c.dequeueOutputBuffer(info, 0)) != MediaCodec.INFO_TRY_AGAIN_LATER; ) {
                    if (o < 0) continue;
                    c.releaseOutputBuffer(o, true);
                    count++;
                    if (!shown) {
                        shown = true;
                        main.post(new Runnable() { @Override public void run() { if (player == Player.this) out.playing(w / (float) h); } });
                    }
                }
                long now = System.nanoTime();
                if (now - second < 1000000000L) continue;
                final int fps = Math.round(count * 1e9f / (now - second));
                count = 0;
                second = now;
                main.post(new Runnable() { @Override public void run() { if (player == Player.this) out.speed(fps); } });
            }
        }
    }
}
