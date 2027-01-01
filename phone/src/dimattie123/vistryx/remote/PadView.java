// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** Ronde pijltjestoets met OK in het midden. Een pijltje ingedrukt houden herhaalt, OK ingedrukt houden opent het menu van een tegel. */
final class PadView extends View {
    interface Listener { void press(String button); }

    private static final String[] NAMES = {"up", "right", "down", "left", "ok"};
    private static final int REPEAT = 110, FIRST = 420, HOLD = 550;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final Listener out;
    private int held = -1;
    private boolean menu;

    PadView(Context c, Listener out) {
        super(c);
        this.out = out;
        setContentDescription(t("remote.pad.arrowsAndOk"));
    }

    private final Runnable again = new Runnable() {
        @Override public void run() {
            if (held < 0) return;
            if (held == 4) { menu = true; Haptics.hold(PadView.this); out.press("menu"); return; }
            out.press(NAMES[held]);
            postDelayed(this, REPEAT);
        }
    };

    private int at(float x, float y) {
        float r = Math.min(getWidth(), getHeight()) / 2f, dx = x - getWidth() / 2f, dy = y - getHeight() / 2f, d = (float) Math.hypot(dx, dy);
        if (d < r * .4f) return 4;
        if (d > r) return -1;
        return Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 1 : 3) : (dy > 0 ? 2 : 0);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            held = at(e.getX(), e.getY());
            if (held < 0) return false;
            getParent().requestDisallowInterceptTouchEvent(true);
            menu = false;
            Haptics.tap(this);
            if (held < 4) out.press(NAMES[held]);
            postDelayed(again, held == 4 ? HOLD : FIRST);
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (held == 4 && !menu && act == MotionEvent.ACTION_UP) out.press("ok");
            release();
        }
        invalidate();
        return true;
    }

    private void release() {
        held = -1;
        removeCallbacks(again);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        release();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Look.pad);
        c.drawCircle(cx, cy, r, p);
        if (held >= 0 && held < 4) {
            p.setColor(Look.padHeld);
            c.drawArc(cx - r, cy - r, cx + r, cy + r, held * 90 - 135, 90, true, p);
        }
        p.setColor(Look.bg);
        c.drawCircle(cx, cy, r * .43f, p);
        p.setColor(held == 4 ? Look.accent : Look.text);
        c.drawCircle(cx, cy, r * .39f, p);
        p.setColor(Look.on);
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setTextSize(r * .2f);
        c.drawText("OK", cx, cy - (p.ascent() + p.descent()) / 2, p);
        p.setColor(Look.text);
        float s = r * .085f;
        for (int i = 0; i < 4; i++) {
            c.save();
            c.rotate(i * 90, cx, cy);
            arrow.rewind();
            arrow.moveTo(cx - s, cy - r * .7f + s * .5f);
            arrow.lineTo(cx, cy - r * .7f - s * .5f);
            arrow.lineTo(cx + s, cy - r * .7f + s * .5f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(r * .035f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            c.drawPath(arrow, p);
            c.restore();
        }
    }
}
