// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.animation.PathInterpolator;

/**
 * The floating card: lies over an app as long as it is still in a small window on the new DeX. The tile flies to the
 * middle, a shine runs across it, and as soon as the app is big, the card opens up to the whole screen and you see the
 * app in it. When closing, the tile fades, with a small bar below it; once the app is closed, a check mark comes and
 * everything fades into the home screen.
 */
final class OpeningView extends View {
    /**
     * First the tile lights up briefly at the click, then it leaves. From DARK on, everything behind it is covered and
     * the app may open.
     */
    static final int PRESS = 160, DARK = PRESS + 300;
    static final int OPEN_MS = 420, FADE_MS = 200, HOME_MS = 340, DONE_MS = 950;
    private static final int FLY = 380, TEXT = 420, TEXT_MS = 240, SHINE = 1300, SHARP = 160;
    /** The tests turn this off, otherwise their clock runs along with every frame. */
    static boolean moving = true;

    private final float u, wide, high;
    private final int color, dark;
    private final boolean still;
    private final CharSequence text;
    private final RectF from, card = new RectF();
    private final Paint back = new Paint(), glow = new Paint(), shine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tile = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), sharp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint words = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix place = new Matrix();
    private final Path hole = new Path();
    private final PathInterpolator ease = new PathInterpolator(.65f, 0, .35f, 1);
    private final int bw, bh;
    private Bitmap detail;
    private long start, leave, detailAt, doneAt;
    private boolean closes;
    private CharSequence doneText = "";
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tick = new Path(), part = new Path();
    private final android.graphics.PathMeasure along = new android.graphics.PathMeasure();
    private boolean large;
    private Runnable end;
    /** Not through the view itself: in a layer without a window that never happens. */
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    /** Without from (opened from the phone), the card fades in softly in the middle. */
    OpeningView(Context c, String text, Bitmap small, int color, RectF from, float u, int width, int height) {
        super(c);
        this.u = u;
        this.color = color;
        dark = App.mix(color, 0xFF07080D, .8f);
        bw = small.getWidth();
        bh = small.getHeight();
        wide = 340 * u;
        high = wide * bh / bw;
        still = from == null;
        float x = width / 2f, y = height / 2f;
        this.from = still ? new RectF(x - wide * .42f, y - high * .42f, x + wide * .42f, y + high * .42f) : new RectF(from);
        tile.setShader(new BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        back.setShader(new RadialGradient(x, y, width * .58f, App.mix(color, 0xFF0A0C14, .74f), dark, Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(0, 0, 1, new int[] {(0x66 << 24) | (color & 0xFFFFFF), (0x26 << 24) | (color & 0xFFFFFF), color & 0xFFFFFF}, new float[] {.5f, .7f, 1}, Shader.TileMode.CLAMP));
        words.setTextSize(20 * u);
        words.setColor(0xFFFFFFFF);
        words.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.setTextAlign(Paint.Align.CENTER);
        this.text = TextUtils.ellipsize(text, words, width * .7f, TextUtils.TruncateAt.END);
        setContentDescription(text);
        start = SystemClock.uptimeMillis();
    }

    Bitmap detailForTest() { return detail; }
    int cardWidth() { return Math.round(wide); }

    /** The same tile at full size; until that is ready, we stretch the small one. */
    void detail(Bitmap b) {
        detail = b;
        sharp.setShader(new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        detailAt = SystemClock.uptimeMillis();
        invalidate();
    }

    OpeningView closes() { closes = true; return this; }
    boolean isClosing() { return closes; }

    /** The app is closed. */
    void done(String text) {
        if (doneAt != 0 || leave != 0) return;
        doneAt = SystemClock.uptimeMillis();
        doneText = TextUtils.ellipsize(text, words, getWidth() * .7f, TextUtils.TruncateAt.END);
        setContentDescription(text);
        invalidate();
    }

    private int fade() { return doneAt != 0 ? HOME_MS : FADE_MS; }

    /** If the app is big, the card opens; otherwise we simply fade. */
    void leave(boolean large, Runnable end) {
        if (leave != 0) return;
        this.large = large;
        this.end = end;
        leave = SystemClock.uptimeMillis();
        main.postDelayed(end, large ? OPEN_MS : fade());
        invalidate();
    }

    void stop() { if (end != null) main.removeCallbacks(end); }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float part(long ms, int from, int during) { return Math.max(0, Math.min(1, (ms - from) / (float) during)); }

    private void draw(Canvas c, Paint p, int w, int h, float r, float alpha) {
        if (alpha <= 0) return;
        place.setScale(card.width() / w, card.height() / h);
        place.postTranslate(card.left, card.top);
        p.getShader().setLocalMatrix(place);
        p.setAlpha(Math.round(255 * alpha));
        c.drawRoundRect(card, r, r, p);
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis(), ms = now - start - PRESS;
        float w = getWidth(), h = getHeight(), fly = ease.getInterpolation(part(ms, 0, FLY));
        float gone = leave == 0 ? 0 : Math.min(1, (now - leave) / (float) (large ? OPEN_MS : fade()));
        float open = large ? ease.getInterpolation(gone) : 0, all = large ? 1 : 1 - gone;
        float in = still ? part(ms, 0, 180) : 1;

        float x = mix(from.centerX(), w / 2, fly), y = mix(from.centerY(), h / 2 - 15 * u, fly) + 3 * u * (float) Math.sin(ms / 420.) * part(ms, FLY, 300) * (closes ? 0 : 1 - open);
        float cw = mix(from.width(), wide, fly), ch = mix(from.height(), high, fly);
        card.set(mix(x - cw / 2, 0, open), mix(y - ch / 2, 0, open), mix(x + cw / 2, w, open), mix(y + ch / 2, h, open));
        float r = mix(mix(8, 17, fly) * u, 0, open);
        // Closing: the tile first becomes a bit smaller and darker, and disappears when the app is closed.
        float over = doneAt == 0 ? 0 : ease.getInterpolation(part(now - doneAt, 0, 300)), off = closes ? part(ms, FLY, 700) : 0;
        if (closes) {
            float s = (1 - .06f * ease.getInterpolation(off)) * (1 - .35f * over), mx = card.centerX(), my = card.centerY();
            card.set(mx - card.width() / 2 * s, my - card.height() / 2 * s, mx + card.width() / 2 * s, my + card.height() / 2 * s);
            r *= s;
        }

        c.save();
        if (open > 0) { // you see the app through the hole
            hole.rewind();
            hole.addRoundRect(card, r, r, Path.Direction.CW);
            c.clipOutPath(hole);
        }
        back.setAlpha(Math.round(255 * part(ms, 0, DARK - PRESS) * (1 - open) * all));
        c.drawPaint(back);
        c.restore();

        float light = fly * (1 - Math.min(1, open * 2)) * all * (1 - .6f * off) * (1 - over);
        if (light > 0) {
            c.save();
            c.translate(card.centerX(), card.centerY() + 10 * u);
            c.scale(card.width() * .74f, card.height() * .95f);
            glow.setAlpha(Math.round(255 * light));
            c.drawCircle(0, 0, 1, glow);
            c.restore();
        }

        float see = (1 - Math.min(1, open * 1.6f)) * all * in * (1 - over), crisp = detail == null ? 0 : part(now - detailAt, 0, SHARP);
        if (crisp < 1) draw(c, tile, bw, bh, r, see);
        if (crisp > 0) draw(c, sharp, detail.getWidth(), detail.getHeight(), r, see * crisp);
        if (off > 0 && see > 0) {
            line.setStyle(Paint.Style.FILL);
            line.setColor(0xFF05060A);
            line.setAlpha(Math.round(110 * off * see));
            c.drawRoundRect(card, r, r, line);
        }
        if (!closes && ms > TEXT && see > 0 && open == 0) {
            float s = (ms - TEXT) % SHINE / (float) SHINE, band = 85 * u, at = card.left - 2 * band + (card.width() + 4 * band) * s;
            shine.setShader(new LinearGradient(at - band, card.top, at + band, card.top + 60 * u, new int[] {0x00FFFFFF, 0x52FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            shine.setAlpha(Math.round(255 * see));
            c.drawRoundRect(card, r, r, shine);
        }

        if (ms < 0 && !still) {
            words.setAlpha(Math.round(50 * (float) Math.sin(Math.PI * (ms + PRESS) / PRESS)));
            c.drawRoundRect(card, r, r, words);
        }

        float say = part(ms, TEXT, TEXT_MS) * (1 - Math.min(1, open * 3)) * all * (doneAt == 0 ? 1 : 1 - part(now - doneAt, 0, 140));
        if (closes) closing(c, now, ms, w / 2, h / 2 - 15 * u, all);
        if (say > 0) {
            words.setAlpha(Math.round(255 * say));
            c.drawText(text, 0, text.length(), w / 2, h / 2 - 15 * u + high / 2 + 46 * u + 6 * u * (1 - part(ms, TEXT, TEXT_MS)), words);
        }
        if (moving) postInvalidateOnAnimation();
    }

    /** The small bar below the text as long as it takes, and after that the check mark. */
    private void closing(Canvas c, long now, long ms, float x, float y, float all) {
        float text = y + high / 2 + 46 * u, busy = part(ms, TEXT + 200, 300) * all * (doneAt == 0 ? 1 : 1 - part(now - doneAt, 0, 140));
        line.setColor(0xFFFFFFFF);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        if (busy > 0) {
            float half = 44 * u, at = (float) Math.sin((ms - TEXT) / 380.) * (half - 13 * u), under = text + 24 * u;
            line.setStrokeWidth(3 * u);
            line.setAlpha(Math.round(46 * busy));
            c.drawLine(x - half, under, x + half, under, line);
            line.setAlpha(Math.round(220 * busy));
            c.drawLine(x + at - 13 * u, under, x + at + 13 * u, under, line);
        }
        if (doneAt == 0) return;
        float ring = ease.getInterpolation(part(now - doneAt, 120, 260)), check = ease.getInterpolation(part(now - doneAt, 260, 260));
        if (ring > 0) {
            float r = 34 * u * (.8f + .2f * ring);
            line.setStyle(Paint.Style.FILL);
            line.setAlpha(Math.round(26 * ring * all));
            c.drawCircle(x, y, r, line);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(3 * u);
            line.setAlpha(Math.round(255 * ring * all));
            c.drawCircle(x, y, r, line);
        }
        if (check > 0) {
            tick.rewind();
            tick.moveTo(x - 14 * u, y + u);
            tick.lineTo(x - 4 * u, y + 11 * u);
            tick.lineTo(x + 15 * u, y - 10 * u);
            along.setPath(tick, false);
            part.rewind();
            along.getSegment(0, along.getLength() * check, part, true);
            line.setStrokeWidth(4 * u);
            line.setStrokeJoin(Paint.Join.ROUND);
            line.setAlpha(Math.round(255 * all));
            c.drawPath(part, line);
        }
        float say = part(now - doneAt, 180, 220) * all;
        if (say > 0) {
            words.setAlpha(Math.round(255 * say));
            c.drawText(doneText, 0, doneText.length(), x, text, words);
        }
    }
}
