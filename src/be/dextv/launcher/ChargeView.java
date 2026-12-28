// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * Melding als de lader ingestoken wordt, of als de batterij vol is. Drie stijlen: Capsule staat linksboven
 * (venster op 0,0), Ring en Origineel staan in het midden (venster met Gravity.CENTER).
 * Loopt op de klok en niet op een Animator, zodat hij ook speelt als Android animaties uitzet (batterijbesparing).
 * Alle maten zijn beeldpunten op een scherm van 1920 breed; s rekent ze om.
 */
final class ChargeView extends View {
    static final int CAPSULE = 0, ORIGINEEL = 1, RING = 2;

    /** Duur in seconden, verdwijnen inbegrepen. */
    private static final float CHARGING = 4.6f, FULL = 3.6f;
    private static final float X = 56, Y = 40, H = 112, R = H / 2, BOX_W = 620, BOX_H = 196;
    /** Venster en vergroting van de twee stijlen in het midden. */
    private static final float MID_W = 1000, MID_H = 760, BIG = 2;
    private static final int PANEL = 0xFF1E2128, WHITE = 0xFFF1F3F4, GREEN = 0xFF6FE08F, DARK = 0xFF10301C;
    private static final float[] BOLT = {.12f, -.5f, -.3f, .08f, -.03f, .08f, -.12f, .5f, .3f, -.1f, .03f, -.1f};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path shape = new Path(), screen = new Path(), bolt = new Path(), check = new Path();
    private final Shader fill, shine, shade;
    private final Shader ringFill = new LinearGradient(-86, 86, 86, -86, 0xFF4FA8FF, 0xFF7DF0C0, Shader.TileMode.CLAMP);
    private final Shader glow = new RadialGradient(0, 0, 26, 0xBFDCFFF4, 0x007DF0C0, Shader.TileMode.CLAMP);
    private final Shader orange = new LinearGradient(0, -100, 0, 100, 0xFFF28D4B, 0xFFD36F2F, Shader.TileMode.CLAMP);
    private final Shader sweep = new LinearGradient(0, -34, 0, 34, new int[] {0x00FFEBD7, 0x38FFEBD7, 0x00FFEBD7}, null, Shader.TileMode.CLAMP);
    private final android.graphics.Matrix move = new android.graphics.Matrix();
    private final float s, wide, length;
    private final int style, level;
    private final boolean full;
    private long begin = -1;

    /** s = schermbreedte / 1920. */
    ChargeView(Context c, float s, int style, int level, boolean full) {
        super(c);
        this.s = s;
        this.style = style;
        this.level = Math.max(0, Math.min(100, level));
        this.full = full;
        wide = full ? 520 : 470;
        length = full ? FULL : CHARGING;
        fill = new LinearGradient(X, 0, X + wide, 0, 0xFF1F6B3D, 0xFF2F8D53, Shader.TileMode.CLAMP);
        shine = new LinearGradient(-90, 0, 90, 0, new int[] {0x00FFFFFF, 0x21FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
        // Schaduw rond de stijlen in het midden, zodat ze ook boven een licht beeld leesbaar blijven.
        shade = new RadialGradient(0, 0, 184, new int[] {0x80000000, 0x70000000, 0x24000000, 0x00000000}, new float[] {0, .55f, .8f, 1}, Shader.TileMode.CLAMP);
        text.setTypeface(style == ORIGINEEL ? outfit(c) : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        superellipse(screen, 140, 98);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    static boolean centered(int style) { return style != CAPSULE; }

    int wantWidth() { return (int) Math.ceil((centered(style) ? MID_W : BOX_W) * s); }
    int wantHeight() { return (int) Math.ceil((centered(style) ? MID_H : BOX_H) * s); }
    int duration() { return Math.round(length * 1000); }

    private static Typeface outfit(Context c) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "outfit-opladen.ttf");
        } catch (RuntimeException e) {
            return Typeface.create("sans-serif-medium", Typeface.NORMAL);
        }
    }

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
        if (style == CAPSULE) { capsule(c, t); return; }
        float away = inOut(part(t, length - .6f, length));
        float a = soft(part(t, 0, .35f)) * (1 - away);
        if (a <= 0) return;
        c.save();
        c.scale(s, s);
        int layer = a < 1 ? c.saveLayerAlpha(0, 0, MID_W, MID_H, Math.round(255 * a)) : -1;
        c.translate(MID_W / 2, MID_H / 2);
        c.scale(BIG, BIG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        p.setShader(shade);
        c.drawCircle(0, 0, 184, p);
        p.setShader(null);
        if (style == RING) ring(c, t, away); else original(c, t, away);
        if (layer >= 0) c.restoreToCount(layer);
        c.restore();
    }

    /** Maten rond het midden (0,0), nog maal BIG. */
    private void ring(Canvas c, float t, float away) {
        float size = (.6f + .4f * out(part(t, 0, .6f))) * (1 - .15f * away);
        float v = inOut(part(t, .55f, full ? 1.45f : 2.1f)), k = inOut(part(t, .5f, 1.05f));
        c.scale(size, size);
        p.setColor(0xFF14171D);
        c.drawCircle(0, 0, 108, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(13);
        p.setColor(0xFF2F343E);
        c.drawCircle(0, 0, 86, p);
        float sweep = 360 * (full ? 1 : level / 100f) * v;
        if (sweep > .5f) {
            p.setColor(0xFF000000);
            p.setShader(ringFill);
            c.drawArc(-86, -86, 86, 86, -90, sweep, false, p);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            double e = Math.toRadians(sweep - 90);
            float x = 86 * (float) Math.cos(e), y = 86 * (float) Math.sin(e);
            float dot = full ? 1 - part(t, 1.45f, 1.7f) : 1;
            c.save();
            c.translate(x, y);
            p.setColor(0xFF000000);
            p.setAlpha(Math.round(255 * dot * (.65f + .35f * (float) Math.sin(t * 4))));
            p.setShader(glow);
            c.drawCircle(0, 0, 26, p);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            p.setAlpha(Math.round(255 * dot));
            c.drawCircle(0, 0, 5, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        if (full) {
            float gone = soft(part(t, 1.1f, 1.35f));
            if (gone < 1) bolt(c, 0, 0, 84 * (1 - .4f * gone), 0xFF7DF0C0, 1 - gone);
            check(c, 0, -12, 1.35f, 0xFF7DF0C0, out(part(t, 1.3f, 1.75f)));
            words(c, t("Opgeladen"), 0, 45, 21, Paint.Align.CENTER, soft(part(t, 1.45f, 1.85f)));
        } else {
            bolt(c, 0, 44 * k, 84 - 52 * k, 0xFF7DF0C0, 1);
            words(c, Math.round(level * v) + "%", 0, 16, 54, Paint.Align.CENTER, soft(part(t, .8f, 1.2f)));
        }
    }

    /** Het tv-scherm op zijn voet uit het logo. Maten rond het midden (0,0), nog maal BIG. */
    private void original(Canvas c, float t, float away) {
        float foot = out(part(t, .05f, .5f)), open = out(part(t, .3f, .95f)), shut = 1 - out(away);
        float v = inOut(part(t, .9f, full ? 1.7f : 2.3f));
        c.translate(0, -12);
        float b = 60 * foot * (.4f + .6f * shut);
        p.setColor(0xFFFFD9B8);
        p.setAlpha(Math.round(255 * foot));
        c.drawRoundRect(-b, 118, b, 127, 4.5f, 4.5f, p);
        float up = open * (.35f + .65f * shut);
        if (up <= .001f) return;
        c.translate(0, 100);
        c.scale(.42f + .58f * open, up);
        c.translate(0, -100);
        p.setColor(0xFF2B1A12);
        c.drawPath(screen, p);
        c.save();
        c.clipPath(screen);
        float part = full ? 1 : level / 100f, top = 100 - 200 * part * v;
        if (v > 0) {
            p.setColor(0xFF000000);
            p.setShader(orange);
            c.drawRect(-142, top, 142, 100, p);
            p.setShader(null);
            if (part * v < .99f) {
                p.setColor(0xFFFFD9B8);
                c.drawRect(-142, top - 1.5f, 142, top + 2.5f, p);
            }
            float y = 100 - (t * .55f) % 1 * 200;
            move.setTranslate(0, y);
            sweep.setLocalMatrix(move);
            p.setColor(0xFF000000);
            p.setShader(sweep);
            if (y + 34 > top) c.drawRect(-142, Math.max(top, y - 34), 142, y + 34, p);
            p.setShader(null);
        }
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor(0xFFF08036);
        c.drawPath(screen, p);
        p.setStyle(Paint.Style.FILL);
        float seen = soft(part(t, .75f, 1.15f));
        if (full) {
            float gone = soft(part(t, 1.2f, 1.45f));
            bolt(c, 0, 0, 84 * (1 - .4f * gone), WHITE, seen * (1 - gone));
            check(c, 0, -20, 1.5f, WHITE, out(part(t, 1.4f, 1.85f)));
            words(c, t("Opgeladen"), 0, 56, 32, Paint.Align.CENTER, soft(part(t, 1.55f, 1.95f)));
        } else {
            String n = Math.round(level * v) + "%";
            text.setTextSize(74);
            float x = -(text.measureText(n) + 48) / 2;
            bolt(c, x + 17, 0, 62, WHITE, seen);
            words(c, n, x + 48, 26, 74, Paint.Align.LEFT, seen);
        }
    }

    private void words(Canvas c, String w, float x, float y, float size, Paint.Align align, float alpha) {
        if (alpha <= 0) return;
        text.setColor(WHITE);
        text.setAlpha(Math.round(255 * alpha));
        text.setTextSize(size);
        text.setTextAlign(align);
        c.drawText(w, x, y, text);
    }

    private static void superellipse(Path path, float a, float b) {
        for (int i = 0; i < 120; i++) {
            double h = 2 * Math.PI * i / 120, x = Math.cos(h), y = Math.sin(h);
            float px = (float) (a * Math.signum(x) * Math.pow(Math.abs(x), 2 / 4.6)), py = (float) (b * Math.signum(y) * Math.pow(Math.abs(y), 2 / 4.6));
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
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
        words(c, full ? t("Volledig opgeladen") : t("Opladen"), X + 128, Y + 70, 38, Paint.Align.LEFT, words);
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
