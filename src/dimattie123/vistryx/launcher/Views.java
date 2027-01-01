// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** Brede app-tegel met focusrand en naam eronder. */
final class CardView extends View {
    final App app;
    private final int cw, ch, pad;
    private final float u;
    private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final String shown;
    /** Staat de app nog open op de achtergrond? */
    boolean open;

    CardView(Context c, App app, float u, int cw, int ch) {
        super(c);
        this.app = app; this.u = u; this.cw = cw; this.ch = ch;
        pad = Math.round(5 * u);
        BitmapShader s = new BitmapShader(app.card, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        Matrix m = new Matrix();
        m.setScale(cw / (float) app.card.getWidth(), ch / (float) app.card.getHeight());
        m.postTranslate(pad, pad);
        s.setLocalMatrix(m);
        img.setShader(s);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2 * u);
        ring.setColor(0xFFFFFFFF);
        text.setTextSize(11 * u);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        shown = TextUtils.ellipsize(app.label, text, cw - 4 * u, TextUtils.TruncateAt.END).toString();
        setContentDescription(app.label);
    }

    private float update = Updates.NONE, shownUpdate;
    private ValueAnimator filling;
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** Toont hoever de update van deze app staat; zie Updates. */
    void update(float p) {
        if (p == update) return;
        if (update == Updates.NONE) shownUpdate = 0;
        update = p;
        if (filling != null) filling.cancel();
        filling = null;
        if (p != Updates.NONE && Math.min(1, p) != shownUpdate) {
            filling = ValueAnimator.ofFloat(shownUpdate, Math.min(1, p));
            filling.setDuration(p == Updates.DONE ? 200 : 450);
            filling.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator v) { shownUpdate = (Float) v.getAnimatedValue(); invalidate(); }
            });
            filling.start();
        }
        setContentDescription(p == Updates.NONE ? app.label : p == Updates.DONE ? app.label + t("update.doneSuffix")
                : app.label + t("update.busySuffix") + Math.round(p * 100) + "%");
        invalidate();
    }

    float updateForTest() { return update; }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (filling != null) filling.end();
    }

    private void drawUpdate(Canvas c) {
        float x = pad + cw / 2f, y = pad + ch / 2f, r = ch * .27f, round = 8 * u;
        ringPaint.setStyle(Paint.Style.FILL);
        ringPaint.setColor(0xA80E1116);
        c.drawRoundRect(pad, pad, pad + cw, pad + ch, round, round, ringPaint);
        // Donkere schijf, zodat het percentage leesbaar blijft boven elk logo.
        ringPaint.setColor(0xD90E1116);
        c.drawCircle(x, y, r + 5 * u, ringPaint);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeCap(Paint.Cap.ROUND);
        ringPaint.setStrokeWidth(3.2f * u);
        ringPaint.setColor(0x40FFFFFF);
        c.drawCircle(x, y, r, ringPaint);
        ringPaint.setColor(0xFFFFFFFF);
        if (update == Updates.DONE) {
            c.drawCircle(x, y, r, ringPaint);
            c.drawLine(x - r * .38f, y + r * .02f, x - r * .08f, y + r * .32f, ringPaint);
            c.drawLine(x - r * .08f, y + r * .32f, x + r * .42f, y - r * .28f, ringPaint);
            return;
        }
        if (shownUpdate < .01f) {
            // Nog niets binnen: een stukje cirkel dat rustig ronddraait.
            c.drawArc(x - r, y - r, x + r, y + r, android.os.SystemClock.uptimeMillis() % 1400 / 1400f * 360, 70, false, ringPaint);
            postInvalidateOnAnimation();
            return;
        }
        c.drawArc(x - r, y - r, x + r, y + r, -90, 360 * shownUpdate, false, ringPaint);
        ringPaint.setStyle(Paint.Style.FILL);
        ringPaint.setTextAlign(Paint.Align.CENTER);
        ringPaint.setTypeface(text.getTypeface());
        ringPaint.setTextSize(r * .62f);
        c.drawText(Math.round(shownUpdate * 100) + "%", x, y - (ringPaint.ascent() + ringPaint.descent()) / 2, ringPaint);
    }

    /** Plaats van de tegel binnen parent, met de vergroting door de focus erbij. */
    android.graphics.RectF tile(View parent) {
        int[] a = new int[2], b = new int[2];
        getLocationInWindow(a); // houdt al rekening met de schaal
        parent.getLocationInWindow(b);
        float s = getScaleX(), x = a[0] - b[0] + pad * s, y = a[1] - b[1] + pad * s;
        return new android.graphics.RectF(x, y, x + cw * s, y + ch * s);
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(cw + 2 * pad, ch + 2 * pad + Math.round(18 * u));
    }

    @Override protected void onFocusChanged(boolean on, int dir, android.graphics.Rect r) {
        super.onFocusChanged(on, dir, r);
        float s = on ? 1.08f : 1f;
        setPivotX((cw + 2 * pad) / 2f);
        setPivotY(pad + ch / 2f);
        animate().scaleX(s).scaleY(s).setDuration(130).start();
        setZ(on ? 2 : 0);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float r = 8 * u;
        c.drawRoundRect(pad, pad, pad + cw, pad + ch, r, r, img);
        if (open) {
            float x = pad + cw - 11 * u, y = pad + 11 * u;
            ringPaint.setStyle(Paint.Style.FILL);
            ringPaint.setColor(0xCC0E1116);
            c.drawCircle(x, y, 6.5f * u, ringPaint);
            ringPaint.setColor(0xFF6FE08C);
            c.drawCircle(x, y, 3.8f * u, ringPaint);
        }
        if (update != Updates.NONE) drawUpdate(c);
        if (isFocused()) {
            float g = 2.5f * u;
            c.drawRoundRect(pad - g, pad - g, pad + cw + g, pad + ch + g, r + g, r + g, ring);
        }
        text.setColor(isFocused() ? 0xFFFFFFFF : 0xFFB4B9C2);
        c.drawText(shown, pad + cw / 2f, pad + ch + 17 * u, text);
    }
}

/** Achtergrond die de kleur en het icoon van de gekozen app overneemt. */
final class Backdrop extends View {
    private static final int BASE = 0xFF0E1116;
    private final float u;
    private final Paint p = new Paint(Paint.DITHER_FLAG);
    private int from = 0xFF35507A, to = from;
    private Drawable oldIcon, icon;
    private float t = 1, dim;
    private ValueAnimator anim;

    Backdrop(Context c, float u) { super(c); this.u = u; }

    void show(App a) {
        if (a != null && a.icon == icon) return;
        from = App.mix(from, to, t);
        to = a == null ? 0xFF35507A : a.color;
        oldIcon = icon;
        icon = a == null ? null : a.icon;
        if (anim != null) anim.cancel();
        if (picture != null) { t = 1; return; } // niets van te zien, dus ook niet opnieuw tekenen
        anim = ValueAnimator.ofFloat(0, 1);
        anim.setDuration(350);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                t = (Float) v.getAnimatedValue();
                invalidate();
            }
        });
        t = 0;
        anim.start();
    }

    private Bitmap picture;
    private final Paint img = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);

    /** Vaste achtergrond in plaats van de kleur van de app; null zet dat uit. */
    void picture(Bitmap b) {
        if (crossing != null) crossing.cancel();
        crossing = null;
        old = oldClear = clear = null;
        picture = b;
        invalidate();
    }

    /** De vorige foto, zolang ze nog aan het wegvloeien is. */
    private Bitmap old, oldClear;
    private float cross;
    private ValueAnimator crossing;

    /** Vloeit traag over naar een andere foto. clear is de versie zonder verduistering, enkel nodig op het rustscherm. */
    void cross(Bitmap b, Bitmap clear) {
        Bitmap was = picture, wasClear = this.clear;
        picture(b);
        this.clear = clear;
        if (was == null) return;
        old = was;
        oldClear = wasClear;
        cross = 0;
        crossing = ValueAnimator.ofFloat(0, 1);
        crossing.setDuration(2000);
        crossing.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                cross = (Float) v.getAnimatedValue();
                if (cross == 1) old = oldClear = null;
                invalidate();
            }
        });
        crossing.start();
    }

    /** Legt de stilstaande foto rustig over de bewegende versie, en doet dan verder. */
    void cover(final Runnable then) {
        if (still == 1) { then.run(); return; }
        if (reveal != null) reveal.cancel();
        reveal = ValueAnimator.ofFloat(still, 1);
        reveal.setDuration(1000);
        reveal.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { still = (Float) v.getAnimatedValue(); invalidate(); }
        });
        reveal.start();
        postDelayed(then, 1050);
    }

    /** Hoe zichtbaar de stilstaande foto is boven de bewegende versie. */
    private float still = 1;
    private ValueAnimator reveal;

    /** Vloeit over naar de bewegende versie eronder, of toont meteen weer de foto. */
    void reveal(boolean live) {
        if (reveal != null) reveal.cancel();
        reveal = null;
        if (!live) { still = 1; invalidate(); return; }
        reveal = ValueAnimator.ofFloat(still, 0);
        reveal.setDuration(1200);
        reveal.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) { still = (Float) v.getAnimatedValue(); invalidate(); }
        });
        reveal.start();
    }

    /** 1 = enkel de achtergrond: geen verduistering en geen icoon meer. */
    private float rest;
    private Bitmap clear;
    private ValueAnimator resting;

    /** clear is dezelfde foto zonder verduistering, of null als er geen foto is. */
    void rest(final boolean on, Bitmap clear) {
        if (on) this.clear = clear;
        if (resting != null) resting.cancel();
        resting = ValueAnimator.ofFloat(rest, on ? 1 : 0);
        resting.setDuration(on ? 1200 : 250);
        resting.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator v) {
                rest = (Float) v.getAnimatedValue();
                if (rest == 0 && !on) Backdrop.this.clear = oldClear = null;
                invalidate();
            }
        });
        resting.start();
    }

    /** Verduistering links, onderaan en bovenaan houdt titels en namen leesbaar op elke foto. */
    private static void shade(Canvas c, int w, int h, Paint p) {
        p.setShader(new LinearGradient(0, 0, w * .62f, 0, 0xB80E1116, 0x000E1116, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w * .62f, h, p);
        p.setShader(new LinearGradient(0, h * .25f, 0, h, 0x000E1116, 0xE60E1116, Shader.TileMode.CLAMP));
        c.drawRect(0, h * .25f, w, h, p);
        p.setShader(new LinearGradient(0, 0, 0, h * .18f, 0x990E1116, 0x000E1116, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h * .18f, p);
    }

    /** Maakt de foto op maat van het scherm, met de verduistering erin. Duurt even, dus niet op de hoofddraad. */
    static Bitmap bake(Bitmap b, int w, int h) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float s = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight()), pw = b.getWidth() * s, ph = b.getHeight() * s;
        c.drawBitmap(b, null, new android.graphics.RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2),
                new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG));
        shade(c, w, h, new Paint(Paint.DITHER_FLAG));
        out.setHasAlpha(false);
        return out;
    }

    private void photo(Canvas c, int w, int h, Bitmap shaded, Bitmap clear, float alpha) {
        if (rest < 1 || clear == null) fill(c, w, h, shaded, alpha);
        if (rest > 0 && clear != null) fill(c, w, h, clear, alpha * rest);
    }

    private void fill(Canvas c, int w, int h, Bitmap b, float alpha) {
        if (alpha <= 0) return;
        float s = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight()), pw = b.getWidth() * s, ph = b.getHeight() * s;
        img.setAlpha(Math.round(255 * alpha));
        c.drawBitmap(b, null, new android.graphics.RectF((w - pw) / 2, (h - ph) / 2, (w + pw) / 2, (h + ph) / 2), img);
    }

    private void drawPicture(Canvas c, int w, int h) {
        // De verduistering zit al in de foto; enkel boven het bewegende beeld tekenen we ze apart.
        if (still < 1 && rest < 1) {
            p.setAlpha(Math.round(255 * (1 - rest)));
            shade(c, w, h, p);
            p.setAlpha(255);
        }
        photo(c, w, h, picture, clear, still);
        if (old != null) photo(c, w, h, old, oldClear, still * (1 - cross));
        float dark = dim * (1 - rest);
        if (dark > 0) c.drawColor(((int) (0xA0 * dark) << 24) | 0x0E1116);
    }

    /** 0 = volle hero, 1 = rustige achtergrond. */
    void dim(float d) { if (d != dim) { dim = d; invalidate(); } }

    @Override protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        if (picture != null) { drawPicture(c, w, h); return; }
        c.drawColor(BASE);
        int col = App.mix(App.mix(from, to, t), BASE, .35f + .4f * dim);
        p.setShader(new RadialGradient(w * .80f, h * .12f, w * .72f, col, BASE, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        drawIcon(c, oldIcon, (1 - rest) * (1 - t) * (1 - 2.5f * dim));
        drawIcon(c, icon, (1 - rest) * t * (1 - 2.5f * dim));
        p.setShader(new LinearGradient(0, h * .42f, 0, h * .66f, 0x000E1116, BASE, Shader.TileMode.CLAMP));
        c.drawRect(0, h * .42f, w, h, p);
    }

    private void drawIcon(Canvas c, Drawable d, float alpha) {
        if (d == null || alpha <= 0.01f) return;
        int s = Math.round(170 * u), x = getWidth() - s - Math.round(95 * u), y = Math.round(62 * u);
        int save = c.saveLayerAlpha(x, y, x + s, y + s, Math.round(255 * alpha));
        d.setBounds(x, y, x + s, y + s);
        d.draw(c);
        c.restoreToCount(save);
    }
}

/** Balk met een knop die je met de muis versleept; met de controller regelt de rij eromheen de waarde. */
final class SlideBar extends View {
    private final float u;
    private final int color, focusColor;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float at;

    SlideBar(Context c, float u, int color, int focusColor) {
        super(c);
        this.u = u; this.color = color; this.focusColor = focusColor;
        setDuplicateParentStateEnabled(true);
    }

    void at(float v) { at = v; invalidate(); }

    /** Welk deel van de balk bij deze plaats hoort, van 0 tot 1. */
    float part(float x) { return Math.max(0, Math.min(1, (x - 7 * u) / (getWidth() - 14 * u))); }

    @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        int col = color;
        for (int s : getDrawableState()) if (s == android.R.attr.state_focused) col = focusColor;
        float y = getHeight() / 2f, l = 7 * u, r = getWidth() - 7 * u, x = l + (r - l) * at;
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(4 * u);
        p.setColor(col & 0xFFFFFF | 0x40000000);
        c.drawLine(l, y, r, y, p);
        p.setColor(col);
        if (x > l) c.drawLine(l, y, x, y, p);
        c.drawCircle(x, y, 6.5f * u, p);
    }
}

/** Eenvoudige getekende symbolen, zodat er geen icoonbibliotheek nodig is. */
final class Glyph extends View {
    static final int SEARCH = 0, SETTINGS = 1, POWER = 2;
    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Glyph(Context c, int kind) { super(c); this.kind = kind; }

    @Override protected void onFocusChanged(boolean on, int d, android.graphics.Rect r) {
        super.onFocusChanged(on, d, r);
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), m = Math.min(w, h), x = w / 2, y = h / 2;
        boolean on = isFocused() || isSelected();
        if (on) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(isFocused() ? 0xFFFFFFFF : 0x33FFFFFF);
            c.drawCircle(x, y, m / 2, p);
        }
        p.setColor(isFocused() ? 0xFF17191E : 0xFFE8EAED);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(m * .065f);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (kind == SEARCH) {
            c.drawCircle(x - m * .05f, y - m * .05f, m * .16f, p);
            c.drawLine(x + m * .07f, y + m * .07f, x + m * .21f, y + m * .21f, p);
        } else if (kind == POWER) {
            float r = m * .19f;
            c.drawArc(x - r, y - r, x + r, y + r, -52, 284, false, p);
            c.drawLine(x, y - m * .24f, x, y - m * .02f, p);
        } else {
            c.drawCircle(x, y, m * .08f, p);
            c.drawCircle(x, y, m * .17f, p);
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * i / 4;
                float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                c.drawLine(x + dx * m * .19f, y + dy * m * .19f, x + dx * m * .24f, y + dy * m * .24f, p);
            }
        }
    }
}
