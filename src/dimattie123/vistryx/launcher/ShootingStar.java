// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Laat af en toe op een willekeurig moment een vallende ster over de sterrennacht trekken, soms twee kort na elkaar.
 * Alle maten zijn delen van de beeldhoogte, zoals in het goedgekeurde voorbeeld (achtergronden/bron/live).
 */
final class ShootingStar extends View {
    private static final class Star {
        long start;
        float seconds, bright, thick, x, y, dx, dy, path;
    }

    private final Random random = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path trail = new Path();
    private final List<Star> stars = new ArrayList<Star>();
    private boolean running;
    private int fallen;

    /** De bergen van de foto; daarachter verdwijnt de ster. */
    private Bitmap ridge;
    private boolean asked;
    private final Paint cut = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF frame = new RectF();

    ShootingStar(Context c) {
        super(c);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    }

    private void loadRidge() {
        if (asked) return;
        asked = true;
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    byte[] b = LiveView.read(getContext(), "live7_1.webp");
                    Bitmap full = BitmapFactory.decodeByteArray(b, 0, b.length);
                    final Bitmap shape = full.extractAlpha(); // enkel de vorm, een kwart van het geheugen
                    full.recycle();
                    post(new Runnable() { @Override public void run() { ridge = shape; invalidate(); } });
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    Log.w("Vistryx", "Bergen voor de vallende ster ontbreken", e);
                }
            }
        }).start();
    }

    void run(boolean on) {
        if (on == running) return;
        running = on;
        removeCallbacks(fall);
        if (on) { loadRidge(); postDelayed(fall, 2000 + random.nextInt(6000)); return; }
        stars.clear();
        invalidate();
    }

    private final Runnable fall = new Runnable() {
        @Override public void run() {
            fallen++;
            stars.add(star());
            invalidate();
            postDelayed(this, random.nextFloat() < .18f ? 400 + random.nextInt(900) : 5000 + random.nextInt(13000));
        }
    };

    private Star star() {
        Star s = new Star();
        boolean left = random.nextFloat() < .6f, big = random.nextFloat() < .25f;
        double angle = Math.toRadians(16 + random.nextFloat() * 24);
        s.start = SystemClock.uptimeMillis();
        s.seconds = (big ? 1.1f : .7f) + random.nextFloat() * .5f;
        s.bright = big ? 1 : .55f + random.nextFloat() * .35f;
        s.thick = big ? 1.5f : 1;
        s.x = left ? .55f + random.nextFloat() * 1.1f : .12f + random.nextFloat() * .9f;
        s.y = .02f + random.nextFloat() * .2f;
        s.dx = (left ? -1 : 1) * (float) Math.cos(angle);
        s.dy = (float) Math.sin(angle);
        s.path = (big ? .45f : .28f) + random.nextFloat() * .18f;
        return s;
    }

    int fallenForTest() { return fallen; }

    /** Een ster die over zoveel milliseconden halverwege is. */
    void showForTest(int ms) {
        Star s = star();
        s.start += ms - (long) (s.seconds * 500);
        s.x = 1.05f; s.y = .2f; s.dx = .87f; s.dy = .5f; s.path = .5f; // laag, tot achter de bergen
        stars.clear();
        stars.add(s);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        if (stars.isEmpty()) return;
        // Dezelfde uitsnede als de foto: 16 op 9, gecentreerd.
        float w = getWidth(), h = getHeight(), size = Math.max(w / 16, h / 9) * 9;
        c.save();
        c.translate((w - size * 16 / 9) / 2, (h - size) / 2);
        frame.set(0, 0, size * 16 / 9, size);
        int layer = ridge == null ? -1 : c.saveLayer(frame, null);
        long now = SystemClock.uptimeMillis();
        for (Iterator<Star> i = stars.iterator(); i.hasNext(); ) {
            Star s = i.next();
            float k = (now - s.start) / (s.seconds * 1000);
            if (k > 1.25f) i.remove(); else draw(c, s, k, size);
        }
        if (layer >= 0) {
            c.drawBitmap(ridge, null, frame, cut);
            c.restoreToCount(layer);
        }
        c.restore();
        if (!stars.isEmpty()) postInvalidateOnAnimation();
    }

    private void draw(Canvas c, Star s, float k, float size) {
        float head = s.path * (1 - (float) Math.pow(1 - Math.min(k, 1), 1.4));
        float tail = Math.max(0, head - .22f * Math.min(1, k * 3) * (k > 1 ? 1 - (k - 1) * 4 : 1));
        float bright = s.bright * Math.min(1, k * 6) * (k < .55f ? 1 : Math.max(0, 1 - (k - .55f) / .7f));
        float hx = (s.x + s.dx * head) * size, hy = (s.y + s.dy * head) * size;
        float tx = (s.x + s.dx * tail) * size, ty = (s.y + s.dy * tail) * size;
        if (bright <= 0 || Math.hypot(hx - tx, hy - ty) < .5) return;
        float b = Math.max(size * .0017f * s.thick, .8f);
        p.setShader(new LinearGradient(tx, ty, hx, hy,
                new int[] {0x0096BEFF, alpha(.5f * bright, 0xBED7FF), alpha(bright, 0xFFFFFF)}, new float[] {0, .7f, 1}, Shader.TileMode.CLAMP));
        trail.reset();
        trail.moveTo(tx, ty);
        trail.lineTo(hx - s.dy * b, hy + s.dx * b);
        trail.lineTo(hx + s.dx * b, hy + s.dy * b);
        trail.lineTo(hx + s.dy * b, hy - s.dx * b);
        trail.close();
        c.drawPath(trail, p);
        float r = size * .014f * s.thick;
        p.setShader(new RadialGradient(hx, hy, r, alpha(.6f * bright, 0xDCE8FF), 0x00B4CDFF, Shader.TileMode.CLAMP));
        c.drawCircle(hx, hy, r, p);
    }

    private static int alpha(float a, int rgb) { return Math.round(255 * a) << 24 | rgb; }
}
