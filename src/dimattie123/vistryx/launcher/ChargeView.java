// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Melding als de lader ingestoken wordt, of als de batterij vol is. Een capsule linksboven, met het venster op 0,0.
 * Loopt op de klok en niet op een Animator, zodat hij ook speelt als Android animaties uitzet (batterijbesparing).
 * Alle maten zijn beeldpunten op een scherm van 1920 breed; s rekent ze om.
 */
final class ChargeView extends View {
    /** Duur in seconden, verdwijnen inbegrepen. */
    private static final float CHARGING = 4.6f, FULL = 3.6f;
    private static final float X = 56, Y = 40, H = 112, R = H / 2, BOX_W = 620, BOX_H = 196;
    private static final int PANEL = 0xFF1E2128, WHITE = 0xFFF1F3F4, GREEN = 0xFF6FE08F, DARK = 0xFF10301C;
    private static final float[] BOLT = {.12f, -.5f, -.3f, .08f, -.03f, .08f, -.12f, .5f, .3f, -.1f, .03f, -.1f};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path shape = new Path(), bolt = new Path(), check = new Path();
    private final Shader fill, shine;
    private final android.graphics.Matrix move = new android.graphics.Matrix();
    private final float s, wide, length;
    private final int level;
    private final boolean full;
    private long begin = -1;

    /** s = schermbreedte / 1920. */
    ChargeView(Context c, float s, int level, boolean full) {
        super(c);
        this.s = s;
        this.level = Math.max(0, Math.min(100, level));
        this.full = full;
        wide = full ? 520 : 470;
        length = full ? FULL : CHARGING;
        fill = new LinearGradient(X, 0, X + wide, 0, 0xFF1F6B3D, 0xFF2F8D53, Shader.TileMode.CLAMP);
        shine = new LinearGradient(-90, 0, 90, 0, new int[] {0x00FFFFFF, 0x21FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    int wantWidth() { return (int) Math.ceil(BOX_W * s); }
    int wantHeight() { return (int) Math.ceil(BOX_H * s); }
    int duration() { return Math.round(length * 1000); }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(wantWidth(), wantHeight()); }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (begin < 0) begin = now;
        float t = (now - begin) / 1000f;
        if (t >= length) return;
        frame(c, t);
        postInvalidateOnAnimation();
    }

    /** Een beeld op t seconden. */
    void frame(Canvas c, float t) {
        capsule(c, t);
    }

    private void words(Canvas c, String w, float x, float y, float size, Paint.Align align, float alpha) {
        if (alpha <= 0) return;
        text.setColor(WHITE);
        text.setAlpha(Math.round(255 * alpha));
        text.setTextSize(size);
        text.setTextAlign(align);
        c.drawText(w, x, y, text);
    }

    private void capsule(Canvas c, float t) {
        float a = part(t, 0, .25f) * (1 - part(t, length - .25f, length));
        if (a <= 0) return;
        float grow = spring(part(t, 0, .7f));
        float w = H + (wide - H) * inOut(part(t, .45f, 1.05f)) * (1 - inOut(part(t, length - .7f, length - .2f)));
        float v = out(part(t, .95f, full ? 1.7f : 2.1f));
        float words = soft(part(t, .75f, 1.15f)) * (1 - soft(part(t, length - .8f, length - .55f)));

        c.save();
        c.scale(s, s);
        int layer = a < 1 ? c.saveLayerAlpha(0, 0, BOX_W, BOX_H, Math.round(255 * a)) : -1;
        c.translate(X + R, Y + R);
        c.scale(grow, grow);
        c.translate(-X - R, -Y - R);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0x0D000000);
        for (int i = 6; i > 0; i--) c.drawRoundRect(X - i * 3, Y - i * 3 + 8, X + w + i * 3, Y + H + i * 3 + 8, R + i * 3, R + i * 3, p);

        p.setColor(PANEL);
        c.drawRoundRect(X, Y, X + w, Y + H, R, R, p);
        shape.rewind();
        shape.addRoundRect(X, Y, X + w, Y + H, R, R, Path.Direction.CW);
        c.save();
        c.clipPath(shape);
        if (v > 0) {
            float edge = X + R + (wide - R) * (full ? 1 : level / 100f) * v;
            p.setColor(0xFF000000);
            p.setShader(fill);
            c.drawRect(X, Y, edge, Y + H, p);
            move.setTranslate(X + (t * 260) % (wide + 200) - 100, 0);
            shine.setLocalMatrix(move);
            p.setShader(shine);
            c.drawRect(X, Y, edge, Y + H, p);
            p.setShader(null);
        }
        words(c, full ? t("battery.full") : t("battery.charging"), X + 128, Y + 70, 38, Paint.Align.LEFT, words);
        if (!full) words(c, Math.round(level * v) + "%", X + wide - 40, Y + 71, 42, Paint.Align.RIGHT, words);
        c.restore();

        float x = X + R, y = Y + R, pulse = full ? part(t, 1.25f, 2.05f) : 0;
        if (pulse > 0 && pulse < 1) {
            p.setColor(GREEN);
            p.setAlpha(Math.round(115 * (1 - pulse)));
            c.drawCircle(x, y, 42 + 14 * out(pulse), p);
        }
        p.setColor(GREEN);
        c.drawCircle(x, y, 42, p);
        float gone = full ? soft(part(t, .95f, 1.2f)) : 0;
        if (gone < 1) bolt(c, x, y, 50 * (1 + .18f * (float) Math.sin(Math.PI * part(t, .15f, .6f))) * (1 - .5f * gone), DARK, 1 - gone);
        if (full) check(c, x, y, 1, DARK, out(part(t, 1.1f, 1.55f)));

        if (layer >= 0) c.restoreToCount(layer);
        c.restore();
    }

    private void bolt(Canvas c, float x, float y, float h, int color, float alpha) {
        if (alpha <= 0) return;
        bolt.rewind();
        for (int i = 0; i < BOLT.length; i += 2) {
            if (i == 0) bolt.moveTo(x + BOLT[i] * h, y + BOLT[i + 1] * h);
            else bolt.lineTo(x + BOLT[i] * h, y + BOLT[i + 1] * h);
        }
        bolt.close();
        p.setColor(color);
        p.setAlpha(Math.round(255 * alpha));
        p.setStrokeWidth(h * .06f);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        c.drawPath(bolt, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** Vinkje dat zich tekent: eerst het korte been (24 lang), dan het lange (44). */
    private void check(Canvas c, float x, float y, float k, int color, float v) {
        if (v <= 0) return;
        float d = 68 * v, one = Math.min(1, d / 24), two = Math.max(0, (d - 24) / 44);
        check.rewind();
        check.moveTo(x - 20 * k, y + k);
        check.lineTo(x + (-20 + 15 * one) * k, y + (1 + 16 * one) * k);
        if (two > 0) check.lineTo(x + (-5 + 27 * two) * k, y + (17 - 32 * two) * k);
        p.setColor(color);
        p.setStrokeWidth(9 * k);
        p.setStyle(Paint.Style.STROKE);
        c.drawPath(check, p);
        p.setStyle(Paint.Style.FILL);
    }

    private static float part(float t, float a, float b) { return Math.max(0, Math.min(1, (t - a) / (b - a))); }
    private static float out(float x) { return 1 - (float) Math.pow(1 - x, 4); }
    private static float inOut(float x) { return x < .5f ? 4 * x * x * x : 1 - (float) Math.pow(2 - 2 * x, 3) / 2; }
    private static float soft(float x) { return x * x * (3 - 2 * x); }
    private static float spring(float x) {
        return x <= 0 ? 0 : x >= 1 ? 1 : 1 - (float) (Math.exp(-6 * x) * Math.cos(7.5 * x)) * (1 - x);
    }
}
