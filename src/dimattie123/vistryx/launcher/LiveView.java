// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Tekent een bewegende achtergrond met een shader (assets/live/live6.frag enzovoort) onder het tv-scherm.
 * Een SurfaceView heeft een eigen laag, zodat de rest van het scherm niet bij elk beeld opnieuw getekend wordt.
 * Tot het eerste beeld er is, en als er iets misgaat, toont Backdrop gewoon de stilstaande versie.
 */
final class LiveView extends SurfaceView implements SurfaceHolder.Callback {
    static final String DIR = "live/";
    private static final int FRAME = 33, MAX_TEXTURES = 4;
    /** Kan het toestel niet volgen, dan gaan we een stap kleiner tekenen; na de laatste stap blijft het beeld stil. */
    private static final int[] WIDTHS = {1920, 1280, 960};
    private static int level;

    private final Backdrop still;
    private int scene;
    private boolean running, created;
    private Painter painter;

    LiveView(Context c, Backdrop still) {
        super(c);
        this.still = still;
        getHolder().setFormat(android.graphics.PixelFormat.RGBX_8888);
        getHolder().addCallback(this);
        setVisibility(GONE);
    }

    /** Beweegt dit toestel nu graag? Niet als de batterij gespaard wordt of animaties uit staan. */
    static boolean allowed(Context c) {
        return ValueAnimator.areAnimatorsEnabled() && !c.getSystemService(PowerManager.class).isPowerSaveMode();
    }

    /** Kiest de achtergrond, 0 = geen. */
    void scene(int n) {
        if (n == scene) return;
        release();
        scene = n;
        setVisibility(n == 0 ? GONE : VISIBLE);
        open();
    }

    void run(boolean on) {
        running = on;
        if (painter != null) painter.run(on); else open();
    }

    private void open() {
        if (!running || scene == 0 || painter != null || !created || getWidth() == 0 || level >= WIDTHS.length) return;
        int w = Math.min(WIDTHS[level], getWidth()), h = Math.round(getHeight() * (w / (float) getWidth()));
        android.graphics.Rect now = getHolder().getSurfaceFrame();
        if (now.width() != w || now.height() != h) { getHolder().setFixedSize(w, h); return; } // surfaceChanged volgt
        painter = new Painter(scene, getHolder(), w, h);
        painter.run(true);
    }

    /** Stopt en geeft het geheugen van de grafische chip vrij; de stilstaande achtergrond komt terug. */
    void release() {
        still.reveal(false);
        if (painter != null) { painter.quit(); painter = null; }
    }

    private void tooSlow() {
        Log.i("Vistryx", "Bewegende achtergrond haalt het niet op " + WIDTHS[level] + " breed");
        level++;
        release();
        open();
    }

    @Override public void surfaceCreated(SurfaceHolder h) { created = true; }
    @Override public void surfaceChanged(SurfaceHolder s, int format, int w, int h) {
        release();
        open();
    }
    @Override public void surfaceDestroyed(SurfaceHolder h) {
        created = false;
        release();
    }

    static byte[] read(Context c, String name) throws IOException {
        InputStream in = c.getAssets().open(DIR + name);
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toByteArray();
        } finally { in.close(); }
    }

    /** Alles met OpenGL gebeurt op een eigen draad, zodat het menu vlot blijft. */
    private final class Painter implements Runnable {
        private final int n, w, h;
        private final SurfaceHolder target;
        private final HandlerThread thread = new HandlerThread("achtergrond");
        private final Handler gl;
        // Enkel gebruikt op de draad zelf.
        private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
        private EGLContext context = EGL14.EGL_NO_CONTEXT;
        private EGLSurface surface = EGL14.EGL_NO_SURFACE;
        private int time = -1;
        private boolean on, ready, broken, shown;
        private long last;
        private double seconds;
        /** Aantal beelden, en hoeveel daarvan te lang duurden. */
        private int frames, slow;

        Painter(int n, SurfaceHolder target, int w, int h) {
            this.n = n;
            this.target = target;
            this.w = w;
            this.h = h;
            thread.start();
            gl = new Handler(thread.getLooper());
        }

        void run(final boolean go) {
            gl.post(new Runnable() {
                @Override public void run() {
                    if (go == on) return;
                    on = go;
                    gl.removeCallbacks(Painter.this);
                    last = SystemClock.uptimeMillis();
                    if (on) Painter.this.run();
                }
            });
        }

        /** Wacht tot de draad het oppervlak losgelaten heeft; daarna mag Android het weghalen. */
        void quit() {
            final CountDownLatch done = new CountDownLatch(1);
            gl.removeCallbacksAndMessages(null);
            gl.post(new Runnable() {
                @Override public void run() {
                    on = false;
                    close();
                    done.countDown();
                }
            });
            thread.quitSafely();
            try { done.await(500, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }

        @Override public void run() {
            if (!on || broken) return;
            long start = SystemClock.uptimeMillis();
            try {
                if (!ready) { prepare(); ready = true; last = SystemClock.uptimeMillis(); start = last; }
                seconds = (seconds + (start - last) / 1000.0) % 3600;
                last = start;
                GLES20.glUniform1f(time, (float) seconds);
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
                if (!EGL14.eglSwapBuffers(display, surface)) throw new IllegalStateException("eglSwapBuffers " + EGL14.eglGetError());
            } catch (IOException | RuntimeException | OutOfMemoryError e) {
                Log.w("Vistryx", "Bewegende achtergrond " + n + " stopt", e);
                broken = true;
                close();
                report(false);
                return;
            }
            if (!shown) { shown = true; report(true); }
            long took = SystemClock.uptimeMillis() - start;
            // De eerste beelden tellen niet mee: dan is de tablet nog met het openen bezig.
            if (++frames > 30 && took > FRAME + 5) slow++;
            if (frames == 150) {
                if (slow > 60) {
                    LiveView.this.post(new Runnable() { @Override public void run() { if (painter == Painter.this) tooSlow(); } });
                    return;
                }
                frames = slow = 0;
            }
            gl.postDelayed(this, Math.max(4, FRAME - took));
        }

        private void report(final boolean live) {
            LiveView.this.post(new Runnable() {
                @Override public void run() { if (painter == Painter.this) still.reveal(live); }
            });
        }

        private void prepare() throws IOException {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] v = new int[2];
            check(EGL14.eglInitialize(display, v, 0, v, 1), "eglInitialize");
            EGLConfig[] configs = new EGLConfig[64];
            check(EGL14.eglChooseConfig(display, new int[] {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                    EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                    EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE}, 0, configs, 0, configs.length, v, 0)
                    && v[0] > 0, "eglChooseConfig");
            // Android zet soms een indeling met meer bits vooraan; wij willen precies 8 per kleur.
            int found = v[0], pick = 0;
            for (int i = found - 1; i >= 0; i--) if (bits(configs[i], EGL14.EGL_RED_SIZE) == 8 && bits(configs[i], EGL14.EGL_ALPHA_SIZE) == 8) pick = i;
            context = EGL14.eglCreateContext(display, configs[pick], EGL14.EGL_NO_CONTEXT,
                    new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
            check(context != EGL14.EGL_NO_CONTEXT, "eglCreateContext");
            surface = EGL14.eglCreateWindowSurface(display, configs[pick], target.getSurface(), new int[] {EGL14.EGL_NONE}, 0);
            check(surface != null && surface != EGL14.EGL_NO_SURFACE, "eglCreateWindowSurface");
            check(EGL14.eglMakeCurrent(display, surface, surface, context), "eglMakeCurrent");

            int program = GLES20.glCreateProgram();
            GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, "attribute vec2 p; void main() { gl_Position = vec4(p, 0.0, 1.0); }"));
            GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, new String(read(getContext(), "live" + n + ".frag"), "UTF-8")));
            GLES20.glLinkProgram(program);
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, v, 0);
            check(v[0] != 0, "link: " + GLES20.glGetProgramInfoLog(program));
            GLES20.glUseProgram(program);

            FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
            quad.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
            int[] id = new int[1];
            GLES20.glGenBuffers(1, id, 0);
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0]);
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 32, quad, GLES20.GL_STATIC_DRAW);
            int p = GLES20.glGetAttribLocation(program, "p");
            GLES20.glEnableVertexAttribArray(p);
            GLES20.glVertexAttribPointer(p, 2, GLES20.GL_FLOAT, false, 0, 0);

            String[] files = getContext().getAssets().list(DIR.substring(0, DIR.length() - 1));
            for (int i = 0; i < MAX_TEXTURES && files != null; i++) {
                for (String f : files) if (f.startsWith("live" + n + "_" + i + ".")) texture(program, i, f);
            }
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "u_res"), w, h);
            time = GLES20.glGetUniformLocation(program, "u_t");
            GLES20.glViewport(0, 0, w, h);
            GLES20.glDisable(GLES20.GL_BLEND);
            int e = GLES20.glGetError();
            check(e == GLES20.GL_NO_ERROR, "OpenGL-fout " + e);
        }

        private void texture(int program, int i, String file) throws IOException {
            byte[] data = read(getContext(), file);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            o.inPremultiplied = false; // alfa kan gewone gegevens bevatten
            Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            if (b == null) throw new IOException("Onleesbaar: " + file);
            int[] id = new int[1];
            GLES20.glGenTextures(1, id, 0);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + i);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0]);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0);
            b.recycle();
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "u_tex" + i), i);
        }

        private int shader(int type, String source) {
            int s = GLES20.glCreateShader(type);
            GLES20.glShaderSource(s, source);
            GLES20.glCompileShader(s);
            int[] ok = new int[1];
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
            check(ok[0] != 0, "shader: " + GLES20.glGetShaderInfoLog(s));
            return s;
        }

        private int bits(EGLConfig c, int what) {
            int[] v = new int[1];
            return EGL14.eglGetConfigAttrib(display, c, what, v, 0) ? v[0] : -1;
        }

        private void check(boolean ok, String what) { if (!ok) throw new IllegalStateException(what); }

        private void close() {
            if (display == EGL14.EGL_NO_DISPLAY) return;
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
            if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface);
            if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
            EGL14.eglReleaseThread();
            display = EGL14.EGL_NO_DISPLAY;
            surface = EGL14.EGL_NO_SURFACE;
            context = EGL14.EGL_NO_CONTEXT;
        }
    }
}
