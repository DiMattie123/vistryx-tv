package be.dextv.remote;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import java.util.Locale;

/**
 * Aanraakvlak in twee vormen: een muismat (je vinger verplaatst de muispijl), of het beeld van DeX (je tikt op de plaats zelf).
 * De opdrachten staan uitgelegd in DexHomeService.obey van DeX TV.
 */
final class TouchView extends View {
    interface Listener { void send(String s); }

    private static final int TAP = 220, HOLD = 500, DOUBLE = 260;

    private final boolean mirror;
    private final Listener out;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF area = new RectF();
    private final float slop, dp;
    private Bitmap image;
    private float live;
    private String hint;

    private float downX, downY, lastX, lastY;
    private long downAt, tapAt = -10000;
    private boolean moved, scrolling, dragging, held;

    TouchView(Context c, boolean mirror, String hint, Listener out) {
        super(c);
        this.mirror = mirror;
        this.hint = hint;
        this.out = out;
        dp = getResources().getDisplayMetrics().density;
        slop = 9 * dp;
        setContentDescription(mirror ? "Beeld van DeX" : "Muismat");
    }

    void image(Bitmap b) { image = b; invalidate(); }
    void hint(String s) { hint = s; invalidate(); }

    /** Vlot beeld ligt als een eigen laag onder deze; dan tekenen we zelf niets. ratio = breedte / hoogte, of 0 zonder beeld. */
    void live(float ratio) { live = ratio; image = null; invalidate(); }

    private final Runnable hold = new Runnable() {
        @Override public void run() {
            held = true;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            out.send(mirror ? "h " + place(downX, downY) : "l");
        }
    };

    private static String n(float v) { return String.format(Locale.ROOT, "%.4f", v); }

    private String place(float x, float y) {
        return n(Math.max(0, Math.min(1, (x - area.left) / area.width()))) + " " + n(Math.max(0, Math.min(1, (y - area.top) / area.height())));
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = 0, y = 0;
        int act = e.getActionMasked(), lifted = act == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1, count = 0;
        for (int i = 0; i < e.getPointerCount(); i++) if (i != lifted) { x += e.getX(i); y += e.getY(i); count++; }
        x /= count;
        y /= count;
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                if (mirror && (image == null && live == 0 || !area.contains(x, y))) return false;
                getParent().requestDisallowInterceptTouchEvent(true);
                downX = lastX = x;
                downY = lastY = y;
                downAt = e.getEventTime();
                moved = scrolling = held = false;
                // Tikken en meteen opnieuw aanraken en bewegen: slepen.
                dragging = !mirror && downAt - tapAt < DOUBLE;
                if (dragging) out.send("d");
                postDelayed(hold, HOLD);
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                removeCallbacks(hold);
                if (!mirror && !dragging) scrolling = true;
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
                if (!mirror) {
                    float dx = x - lastX, dy = y - lastY;
                    if (scrolling) {
                        out.send("s " + n(clip(dx / getHeight() * 1.4f)) + " " + n(clip(dy / getHeight() * 1.4f)));
                    } else {
                        // Traag bewegen is precies, snel bewegen gaat verder.
                        float fast = 1 + Math.min(1.8f, (float) Math.hypot(dx, dy) / (14 * dp));
                        out.send("m " + n(clip(dx / getWidth() * .75f * fast)) + " " + n(clip(dy / getWidth() * .75f * fast)));
                    }
                }
                lastX = x;
                lastY = y;
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if (dragging) out.send("u");
                else if (!held && !moved && !scrolling && (mirror || e.getEventTime() - downAt < TAP)) {
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    out.send(mirror ? "p " + place(downX, downY) : "c");
                    tapAt = e.getEventTime();
                } else if (mirror && moved && !held) {
                    out.send("w " + place(downX, downY) + " " + place(x, y) + " " + Math.max(60, Math.min(1500, e.getEventTime() - downAt)));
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
        if (mirror) {
            float ratio = live > 0 ? live : image == null ? 16 / 9f : image.getWidth() / (float) image.getHeight();
            float iw = Math.min(w, h * ratio), ih = iw / ratio;
            area.set((w - iw) / 2, (h - ih) / 2, (w + iw) / 2, (h + ih) / 2);
        } else area.set(0, 0, w, h);
        if (live > 0) return;
        p.setColor(mirror ? 0xFF000000 : Look.card);
        c.drawRoundRect(area, mirror ? 0 : 20 * dp, mirror ? 0 : 20 * dp, p);
        if (mirror && image != null) {
            p.setColor(0xFFFFFFFF);
            c.drawBitmap(image, null, area, p);
        }
        if (hint == null || mirror && image != null) return;
        p.setColor(mirror ? 0xFF9AA0AA : Look.grey);
        p.setTextSize(14 * dp);
        p.setTextAlign(Paint.Align.CENTER);
        String[] lines = hint.split("\n");
        for (int i = 0; i < lines.length; i++) c.drawText(lines[i], w / 2, h / 2 + (i - lines.length / 2f + .7f) * 21 * dp, p);
    }
}
