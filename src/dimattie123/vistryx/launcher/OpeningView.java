// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/**
 * Ligt over een app zolang ze op het nieuwe DeX nog in een klein venster staat. Begint precies waar ZoomView eindigt (de
 * tegel die uitgroeide tot het hele scherm), toont dan welke app opent, en vervaagt zodra de app groot is.
 */
final class OpeningView extends View {
    static final int GONE_MS = 260;
    /** Zo lang duurt een ronde van de lichtboog, en zo laat komt de tekst: opent een app meteen, dan flitst er niets voorbij. */
    private static final int ROUND = 1100, TEXT = 180, FADE = 220;

    private final Drawable icon;
    private final float u;
    private final int color, base;
    private final CharSequence text;
    private final Paint back = new Paint(), ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint words = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final long start = SystemClock.uptimeMillis();
    private boolean leaving;

    OpeningView(Context c, String text, Drawable icon, int color, float u, int width) {
        super(c);
        this.icon = icon;
        this.u = u;
        this.color = color;
        base = App.mix(color, 0xFF0E1116, .72f);
        words.setTextSize(19 * u);
        words.setColor(0xFFFFFFFF);
        words.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        words.setTextAlign(Paint.Align.CENTER);
        this.text = TextUtils.ellipsize(text, words, width * .7f, TextUtils.TruncateAt.END);
        setContentDescription(text);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeCap(Paint.Cap.ROUND);
        ring.setStrokeWidth(2.5f * u);
    }

    /** De app is groot: wij lossen op en laten haar zien. */
    void leave(Runnable end) {
        if (leaving) return;
        leaving = true;
        animate().alpha(0).scaleX(1.04f).scaleY(1.04f).setDuration(ValueAnimator.areAnimatorsEnabled() ? GONE_MS : 0).withEndAction(end).start();
    }

    @Override protected void onDraw(Canvas c) {
        long ms = SystemClock.uptimeMillis() - start;
        float show = Math.max(0, Math.min(1, (ms - TEXT) / (float) FADE)), x = getWidth() / 2f, y = getHeight() / 2f, s = 96 * u;
        c.drawColor(base);
        if (show > 0) {
            // Een zachte gloed in de kleur van de app, die rustig ademt.
            float breath = .5f - .5f * (float) Math.cos(ms * 2 * Math.PI / (2 * ROUND)), r = s * (1.9f + .3f * breath);
            back.setShader(new RadialGradient(x, y, r, (Math.round(110 * show) << 24) | (App.mix(color, 0xFFFFFFFF, .25f) & 0xFFFFFF), color & 0xFFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, r, back);
            float turn = ms % ROUND / (float) ROUND * 360, half = s * .78f;
            ring.setColor(Math.round(38 * show) << 24 | 0xFFFFFF);
            c.drawCircle(x, y, half, ring);
            ring.setColor(Math.round(230 * show) << 24 | 0xFFFFFF);
            c.drawArc(x - half, y - half, x + half, y + half, turn - 90, 60 + 50 * breath, false, ring);
            words.setAlpha(Math.round(255 * show));
            c.drawText(text, 0, text.length(), x, y + s * 1.32f + 8 * u * (1 - show), words);
        }
        if (icon != null) {
            icon.setBounds(Math.round(x - s / 2), Math.round(y - s / 2), Math.round(x + s / 2), Math.round(y + s / 2));
            icon.draw(c);
        }
        postInvalidateOnAnimation();
    }
}
