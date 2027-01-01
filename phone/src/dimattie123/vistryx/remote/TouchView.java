// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import java.util.Locale;

/**
 * Muismat: je vinger verplaatst de muispijl.
 * De opdrachten staan uitgelegd in DexHomeService.obey van VISTRYX TV.
 */
final class TouchView extends View {
    interface Listener { void send(String s); }

    private static final int TAP = 220, HOLD = 500, DOUBLE = 260;

    private final Listener out;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area = new RectF();
    private final float slop, dp;
    private final String hint;

    private float downX, downY, lastX, lastY;
    private long downAt, tapAt = -10000;
    private boolean moved, scrolling, dragging, held;

    TouchView(Context c, String hint, Listener out) {
        super(c);
        this.hint = hint;
        this.out = out;
        dp = getResources().getDisplayMetrics().density;
        slop = 9 * dp;
        setContentDescription(t("remote.mouse.touchpad"));
    }

    private final Runnable hold = new Runnable() {
        @Override public void run() {
            held = true;
            Haptics.hold(TouchView.this);
            out.send("l");
        }
    };

    private static String n(float v) { return String.format(Locale.ROOT, "%.4f", v); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = 0, y = 0;
        int act = e.getActionMasked(), lifted = act == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1, count = 0;
        for (int i = 0; i < e.getPointerCount(); i++) if (i != lifted) { x += e.getX(i); y += e.getY(i); count++; }
        x /= count;
        y /= count;
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                downX = lastX = x;
                downY = lastY = y;
                downAt = e.getEventTime();
                moved = scrolling = held = false;
                // Tikken en meteen opnieuw aanraken en bewegen: slepen.
                dragging = downAt - tapAt < DOUBLE;
                if (dragging) out.send("d");
                postDelayed(hold, HOLD);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                removeCallbacks(hold);
                if (!dragging) scrolling = true;
                lastX = x;
                lastY = y;
                break;
            case MotionEvent.ACTION_POINTER_UP:
                lastX = x;
                lastY = y;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!moved && !scrolling && Math.hypot(x - downX, y - downY) < slop) break;
                removeCallbacks(hold);
                if (held) break;
                moved = true;
                float dx = x - lastX, dy = y - lastY;
                if (scrolling) {
                    out.send("s " + n(clip(dx / getHeight() * 1.4f)) + " " + n(clip(dy / getHeight() * 1.4f)));
                } else {
                    // Traag bewegen is precies, snel bewegen gaat verder.
                    float fast = 1 + Math.min(1.8f, (float) Math.hypot(dx, dy) / (14 * dp));
                    out.send("m " + n(clip(dx / getWidth() * .75f * fast)) + " " + n(clip(dy / getWidth() * .75f * fast)));
                }
                lastX = x;
                lastY = y;
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if (dragging) out.send("u");
                else if (!held && !moved && !scrolling && e.getEventTime() - downAt < TAP) {
                    Haptics.tap(this);
                    out.send("c");
                    tapAt = e.getEventTime();
                }
                dragging = false;
                break;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(hold);
                if (dragging) out.send("u");
                dragging = false;
                break;
            default:
        }
        return true;
    }

    private static float clip(float v) { return Math.max(-1, Math.min(1, v)); }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        area.set(0, 0, w, h);
        p.setColor(Look.card);
        c.drawRoundRect(area, 20 * dp, 20 * dp, p);
        p.setColor(Look.grey);
        p.setTextSize(14 * dp);
        p.setTextAlign(Paint.Align.CENTER);
        String[] lines = hint.split("\n");
        for (int i = 0; i < lines.length; i++) c.drawText(lines[i], w / 2, h / 2 + (i - lines.length / 2f + .7f) * 21 * dp, p);
    }
}
