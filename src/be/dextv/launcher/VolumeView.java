// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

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
 * Toont het volume terwijl je het aanpast: Capsule linksboven of Balkje onderaan in het midden.
 * Blijft staan zolang je bezig bent; elke nieuwe druk verlengt hem. Het geluidssymbool zelf beweegt niet.
 * Loopt op de klok, zoals ChargeView. Alle maten zijn beeldpunten op een scherm van 1920 breed; s rekent ze om.
 */
final class VolumeView extends View {
    static final int CAPSULE = 0, BALKJE = 1;

    /** Seconden dat hij blijft staan na de laatste druk. */
    private static final float STAY = 1.7f;
    private static final float X = 56, Y = 40, H = 112, R = H / 2, WIDE = 520;
    private static final float EDGE = 36, BAR_W = 760, BAR_H = 104, LINE = 470, THICK = 12;
    private static final int PANEL = 0xFF1E2128, WHITE = 0xFFF1F3F4;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path shape = new Path(), horn = new Path();
    private final Shader blue = new LinearGradient(X, 0, X + WIDE, 0, 0xFF24508F, 0xFF3B78CF, Shader.TileMode.CLAMP);
    private final Shader mint = new LinearGradient(EDGE + 124, 0, EDGE + 124 + LINE, 0, 0xFF7DF0C0, 0xFF5FB0FF, Shader.TileMode.CLAMP);
    private final float s;
    private final int style;
    private final Runnable gone;
    private float target, shown, open, muted, since, limit = 9;
    private int way = 1;
    private boolean mute, ended;
    private long last = -1;

    /** s = schermbreedte / 1920, from = volume voor deze druk (0..100), gone = als hij helemaal weg is. */
    VolumeView(Context c, float s, int style, int from, Runnable gone) {
        super(c);
        this.s = s;
        this.style = style;
        this.gone = gone;
        target = shown = from;
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setColor(WHITE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeCap(Paint.Cap.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    int style() { return style; }
    int wantWidth() { return (int) Math.ceil((style == CAPSULE ? X + WIDE + 52 : BAR_W + 2 * EDGE) * s); }
    int wantHeight() { return (int) Math.ceil((style == CAPSULE ? Y + H + 44 : BAR_H + 2 * EDGE) * s); }
    /** Afstand van de onderkant van Balkje tot de rand van het scherm, zonder de ruimte voor zijn schaduw. */
    static int bottom(float s) { return Math.round((70 - EDGE) * s); }

    /** Nieuwe stand. end: -1 of 1 als je al op 0% of 100% stond en verder duwt, anders 0. */
    void set(int percent, boolean mute, int end) {
        target = percent;
        this.mute = mute;
        since = 0;
        if (end != 0) { way = end; limit = 0; }
        invalidate();
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(wantWidth(), wantHeight()); }

    @Override protected void onDraw(Canvas c) {
        if (ended) return;
        long now = SystemClock.uptimeMillis();
        if (last >= 0) step(Math.min(100, now - last) / 1000f);
        last = now;
        if (open <= 0 && since >= STAY) {
            ended = true;
            post(gone);
            return;
        }
        frame(c);
        postInvalidateOnAnimation();
    }

    void step(float dt) {
        since += dt;
        limit += dt;
        shown += (target - shown) * (1 - (float) Math.exp(-13 * dt));
        if (Math.abs(target - shown) < .05f) shown = target;
        muted += ((mute ? 1 : 0) - muted) * (1 - (float) Math.exp(-14 * dt));
        open = Math.max(0, Math.min(1, open + (since < STAY ? dt / .5f : -dt / .4f)));
    }

    void frame(Canvas c) {
        float a = style == CAPSULE ? part(open, 0, .3f) : soft(part(open, 0, .6f));
        if (a <= 0) return;
        c.save();
        c.scale(s, s);
        int layer = a < 1 ? c.saveLayerAlpha(0, 0, wantWidth() / s, wantHeight() / s, Math.round(255 * a)) : -1;
        if (style == CAPSULE) capsule(c); else balkje(c);
        if (layer >= 0) c.restoreToCount(layer);
        c.restore();
    }

    private void capsule(Canvas c) {
        float stretch = limit < 1 ? (float) (Math.sin(limit * 17) * Math.exp(-limit * 6)) * way * 16 : 0;
        float w = H + (WIDE - H) * inOut(part(open, .3f, 1)) + stretch;
        box(c, X, Y, w, H, R);
        shape.rewind();
        shape.addRoundRect(X, Y, X + w, Y + H, R, R, Path.Direction.CW);
        c.save();
        c.clipPath(shape);
        float edge = X + R + (w - R) * shown / 100, dim = 1 - .75f * muted;
        paint(0xFF000000, dim);
        p.setShader(blue);
        c.drawRect(X, Y, edge, Y + H, p);
        p.setShader(null);
        if (shown > 1 && shown < 99) {
            paint(0xFFBEDAFF, (.25f + .6f * flash()) * dim);
            c.drawRect(edge - 5, Y, edge, Y + H, p);
        }
        float words = soft(part(open, .6f, 1));
        words(c, t("Volume"), X + 132, Y + 70, 38, Paint.Align.LEFT, words);
        words(c, label(), X + WIDE - 40, Y + 71, 42, Paint.Align.RIGHT, words);
        c.restore();
        paint(mute ? 0xFFAAB0BA : 0xFFA9CBFF, 1);
        c.drawCircle(X + R, Y + R, 42, p);
        speaker(c, X + R, Y + R, 50, 0xFF10233F);
    }

    private void balkje(Canvas c) {
        float y = EDGE + BAR_H / 2, x = EDGE + 124, r = THICK / 2;
        box(c, EDGE, EDGE, BAR_W, BAR_H, BAR_H / 2);
        speaker(c, EDGE + 68, y, 56, mute ? 0xFF8D949F : WHITE);
        paint(0xFF3A404C, 1);
        c.drawRoundRect(x, y - r, x + LINE, y + r, r, r, p);
        float f = LINE * shown / 100 * out(part(open, .1f, 1)), a = (1 - .7f * muted) * Math.min(1, f / THICK);
        if (a > 0) {
            paint(0xFF000000, a);
            p.setShader(mint);
            c.drawRoundRect(x, y - r, x + Math.max(THICK, f), y + r, r, r, p);
            p.setShader(null);
            paint(0xFFFFFFFF, .35f * flash() * a);
            c.drawRoundRect(x, y - r, x + Math.max(THICK, f), y + r, r, r, p);
        }
        words(c, label(), EDGE + BAR_W - 40, y + 14, 40, Paint.Align.RIGHT, 1);
    }

    private String label() { return mute ? t("Stil") : Math.round(shown) + "%"; }

    /** Licht kort op bij elke druk. */
    private float flash() { return since < .35f ? (float) Math.sin(Math.PI * since / .35f) : 0; }

    private void paint(int color, float alpha) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setAlpha(Math.round(255 * alpha));
    }

    private void box(Canvas c, float x, float y, float w, float h, float r) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x0D000000);
        for (int i = 6; i > 0; i--) c.drawRoundRect(x - i * 3, y - i * 3 + 8, x + w + i * 3, y + h + i * 3 + 8, r + i * 3, r + i * 3, p);
        p.setColor(PANEL);
        c.drawRoundRect(x, y, x + w, y + h, r, r, p);
    }

    /** Staat stil: de bogen worden enkel helderder of doffer, bij dempen verschijnt een kruisje. */
    private void speaker(Canvas c, float x, float y, float h, int color) {
        x -= .07f * h;
        horn.rewind();
        horn.moveTo(x - .4f * h, y - .14f * h);
        horn.lineTo(x - .2f * h, y - .14f * h);
        horn.lineTo(x + .03f * h, y - .35f * h);
        horn.lineTo(x + .03f * h, y + .35f * h);
        horn.lineTo(x - .2f * h, y + .14f * h);
        horn.lineTo(x - .4f * h, y + .14f * h);
        horn.close();
        paint(color, 1);
        p.setStrokeWidth(.075f * h);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        c.drawPath(horn, p);
        for (int i = 0; i < 3; i++) {
            float on = i == 0 ? part(shown, 0, 7) : i == 1 ? part(shown, 30, 40) : part(shown, 63, 73), r = (.2f + .16f * i) * h;
            paint(color, (1 - muted) * (.18f + .82f * on));
            p.setStyle(Paint.Style.STROKE);
            c.drawArc(x + .03f * h - r, y - r, x + .03f * h + r, y + r, -43, 86, false, p);
        }
        if (muted > 0) {
            float q = .15f * h, m = x + .37f * h;
            paint(color, muted);
            p.setStyle(Paint.Style.STROKE);
            c.drawLine(m - q, y - q, m + q, y + q, p);
            c.drawLine(m + q, y - q, m - q, y + q, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void words(Canvas c, String w, float x, float y, float size, Paint.Align align, float alpha) {
        if (alpha <= 0) return;
        text.setAlpha(Math.round(255 * alpha));
        text.setTextSize(size);
        text.setTextAlign(align);
        c.drawText(w, x, y, text);
    }

    private static float part(float t, float a, float b) { return Math.max(0, Math.min(1, (t - a) / (b - a))); }
    private static float out(float x) { return 1 - (float) Math.pow(1 - x, 4); }
    private static float inOut(float x) { return x < .5f ? 4 * x * x * x : 1 - (float) Math.pow(2 - 2 * x, 3) / 2; }
    private static float soft(float x) { return x * x * (3 - 2 * x); }
}
