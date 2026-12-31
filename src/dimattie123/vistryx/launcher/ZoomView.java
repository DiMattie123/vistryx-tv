// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.PathInterpolator;

/** Laat een tegel uitgroeien tot het hele scherm als je een app opent, en krimpen als je terugkomt. */
final class ZoomView extends View {
    static final int OPEN_MS = 300, CLOSE_MS = 320;

    final App app;
    private final float u;
    private final RectF tile, now = new RectF();
    private final Path clip = new Path();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final int color;
    private float t;
    private ValueAnimator anim;

    ZoomView(Context c, App app, RectF tile, float u) {
        super(c);
        this.app = app;
        this.u = u;
        this.tile = new RectF(tile);
        color = App.mix(app.color, 0xFF0E1116, .72f);
        setClickable(true); // geen klikken naar wat eronder ligt
    }

    /** Meteen het eindbeeld: de zwevende kaart lag erover. */
    void full() { t = 1; setVisibility(VISIBLE); invalidate(); }

    void open(Runnable end) { run(1, OPEN_MS, end); }

    /** Krimpt terug naar de tegel, of vervaagt als die er niet meer is. */
    void close(RectF to, Runnable end) {
        if (to != null) { tile.set(to); run(0, CLOSE_MS, end); return; }
        if (anim != null) anim.cancel();
        animate().alpha(0).setDuration(CLOSE_MS).withEndAction(end).start();
    }

    private void run(float to, int ms, final Runnable end) {
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(t, to);
        anim.setDuration(ms);
        anim.setInterpolator(new PathInterpolator(.3f, 0, .1f, 1));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) { t = (Float) a.getAnimatedValue(); invalidate(); }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override public void onAnimationCancel(Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(Animator a) { if (!cancelled) end.run(); }
        });
        anim.start();
    }

    void stop() {
        if (anim != null) anim.cancel();
        animate().cancel();
    }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }

    @Override protected void onDraw(Canvas c) {
        now.set(mix(tile.left, 0, t), mix(tile.top, 0, t), mix(tile.right, getWidth(), t), mix(tile.bottom, getHeight(), t));
        float r = 8 * u * (1 - t);
        clip.reset();
        clip.addRoundRect(now, r, r, Path.Direction.CW);
        c.save();
        c.clipPath(clip);
        c.drawBitmap(app.card, null, now, p);
        float cover = Math.min(1, t * 1.8f);
        c.drawColor((Math.round(255 * cover) << 24) | (color & 0xFFFFFF));
        Drawable d = app.icon;
        float show = Math.max(0, (t - .35f) / .65f);
        if (d != null && show > 0) {
            float s = 96 * u * (.8f + .2f * show), x = now.centerX(), y = now.centerY();
            int save = c.saveLayerAlpha(x - s / 2, y - s / 2, x + s / 2, y + s / 2, Math.round(255 * show));
            d.setBounds(Math.round(x - s / 2), Math.round(y - s / 2), Math.round(x + s / 2), Math.round(y + s / 2));
            d.draw(c);
            c.restoreToCount(save);
        }
        c.restore();
    }
}
