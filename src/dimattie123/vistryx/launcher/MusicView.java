// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Taal.t;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** De muziekspeler rechts boven de rijen: hoes, titel en artiest, vorige, afspelen of pauze, volgende. */
final class MusicView extends FrameLayout {
    static final int WIDTH = 286, HEIGHT = 98;
    final Cover cover;
    final Key back, play, next;
    private final TextView title, sub;
    private final Line line;
    private Music music;

    MusicView(Context c, float u) {
        super(c);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xB3121419);
        g.setCornerRadius(14 * u);
        g.setStroke(Math.max(1, Math.round(u)), 0x1FFFFFFF);
        setBackground(g);
        cover = new Cover(c, u);
        int side = Math.round(80 * u), gap = Math.round(8 * u);
        LayoutParams cp = new LayoutParams(side, side, Gravity.CENTER_VERTICAL);
        cp.leftMargin = gap;
        addView(cover, cp);
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        LayoutParams lp = new LayoutParams(-1, -1);
        lp.setMargins(side + gap * 2, Math.round(11 * u), Math.round(12 * u), 0);
        addView(l, lp);
        title = text(c, 14 * u, 0xFFFFFFFF, true);
        sub = text(c, 11 * u, 0xFFC4C8CE, false);
        l.addView(title, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = Math.round(3 * u);
        l.addView(sub, sp);
        LinearLayout keys = new LinearLayout(c);
        back = new Key(c, Key.BACK); play = new Key(c, Key.PLAY); next = new Key(c, Key.NEXT);
        back.setContentDescription(t("Vorige nummer"));
        next.setContentDescription(t("Volgende nummer"));
        for (Key k : new Key[] {back, play, next}) {
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(Math.round(30 * u), Math.round(30 * u));
            kp.rightMargin = Math.round(8 * u);
            keys.addView(k, kp);
        }
        LayoutParams bp = new LayoutParams(-2, -2, Gravity.BOTTOM);
        bp.setMargins(side + gap * 2 - Math.round(4 * u), 0, 0, Math.round(14 * u));
        addView(keys, bp);
        line = new Line(c);
        LayoutParams np = new LayoutParams(-1, Math.max(2, Math.round(2 * u)), Gravity.BOTTOM);
        np.setMargins(side + gap * 2, 0, Math.round(12 * u), Math.round(6 * u));
        addView(line, np);
        setVisibility(GONE);
    }

    private static TextView text(Context c, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** De naam van de app mag null zijn. */
    void show(Music m, String app) {
        music = m;
        set(title, m.title != null ? m.title : m.playing ? t("Er speelt muziek") : t("Muziek gepauzeerd"));
        String s = m.artist == null ? app : app == null ? m.artist : m.artist + "  •  " + app;
        set(sub, s == null ? "" : s);
        play.kind(m.playing ? Key.PAUSE : Key.PLAY);
        play.setContentDescription(m.playing ? t("Pauzeren") : t("Afspelen"));
        cover.setContentDescription(app == null ? t("Muziek") : t("{0} openen", app));
        cover.set(m.cover);
        removeCallbacks(move);
        move.run();
    }

    private static void set(TextView v, String s) { if (!s.contentEquals(v.getText())) v.setText(s); }

    private final Runnable move = new Runnable() {
        @Override public void run() {
            float p = music.progress();
            line.set(p);
            if (p >= 0 && music.playing && isShown()) postDelayed(this, 1000);
        }
    };

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(move); }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (move == null) return; // tijdens het opbouwen
        removeCallbacks(move);
        if (visible && music != null) move.run();
    }

    static final class Line extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float at = -1;
        Line(Context c) { super(c); }
        void set(float v) { if (v != at) { at = v; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            if (at < 0) return;
            float h = getHeight(), w = getWidth();
            p.setColor(0x33FFFFFF);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFCDBDFF);
            c.drawRoundRect(0, 0, Math.max(h, w * at), h, h / 2, h / 2, p);
        }
    }

    /** De hoes; kun je de app openen, dan krijgt ze ook de focus. */
    static final class Cover extends View {
        private final Paint img = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path note = new Path();
        private final float u;
        private Bitmap shown;

        Cover(Context c, float u) { super(c); this.u = u; }

        void set(Bitmap b) {
            if (b == shown) return;
            shown = b;
            shader();
            invalidate();
        }

        private void shader() {
            if (shown == null || getWidth() == 0) return;
            float m = 4 * u, s = (getWidth() - 2 * m) / shown.getWidth();
            BitmapShader b = new BitmapShader(shown, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix x = new Matrix();
            x.setScale(s, s);
            x.postTranslate(m, m);
            b.setLocalMatrix(x);
            img.setShader(b);
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            shader();
            p.setShader(new LinearGradient(0, 0, w, h, 0xFF7C5CE0, 0xFF3A2A78, Shader.TileMode.CLAMP));
        }

        @Override protected void onFocusChanged(boolean on, int d, android.graphics.Rect r) {
            super.onFocusChanged(on, d, r);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), m = 4 * u, r = 8 * u;
            Shader back = p.getShader();
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            c.drawRoundRect(m, m, w - m, h - m, r, r, p);
            if (shown != null) c.drawRoundRect(m, m, w - m, h - m, r, r, img);
            p.setShader(null);
            if (shown == null) {
                // Een muzieknoot
                float a = w * .075f;
                c.drawOval(w * .30f, h * .60f, w * .30f + a * 2.2f, h * .60f + a * 1.7f, p);
                c.drawOval(w * .54f, h * .55f, w * .54f + a * 2.2f, h * .55f + a * 1.7f, p);
                note.rewind();
                note.moveTo(w * .425f, h * .33f);
                note.lineTo(w * .705f, h * .27f);
                note.lineTo(w * .705f, h * .62f);
                note.lineTo(w * .665f, h * .62f);
                note.lineTo(w * .665f, h * .37f);
                note.lineTo(w * .465f, h * .413f);
                note.lineTo(w * .465f, h * .67f);
                note.lineTo(w * .425f, h * .67f);
                note.close();
                c.drawPath(note, p);
            }
            if (isFocused()) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * u);
                float e = 1.5f * u;
                c.drawRoundRect(e, e, w - e, h - e, r + 2 * u, r + 2 * u, p);
            }
            p.setShader(back);
        }
    }

    static final class Key extends View {
        static final int BACK = 0, PLAY = 1, PAUSE = 2, NEXT = 3;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        int kind;

        Key(Context c, int kind) { super(c); this.kind = kind; }

        void kind(int k) { if (kind != k) { kind = k; invalidate(); } }

        @Override protected void onFocusChanged(boolean on, int d, android.graphics.Rect r) {
            super.onFocusChanged(on, d, r);
            invalidate();
        }

        @Override protected void onDraw(Canvas c) {
            float m = Math.min(getWidth(), getHeight()), x = getWidth() / 2f, y = getHeight() / 2f, a = m * .2f;
            boolean middle = kind == PLAY || kind == PAUSE;
            if (isFocused() || middle) {
                p.setColor(isFocused() ? 0xFFFFFFFF : 0x2EFFFFFF);
                c.drawCircle(x, y, m / 2, p);
            }
            p.setColor(isFocused() ? 0xFF17191E : 0xFFE8EAED);
            if (kind == PAUSE) {
                float w = m * .085f;
                c.drawRoundRect(x - a * .9f, y - a, x - a * .9f + w, y + a, w / 3, w / 3, p);
                c.drawRoundRect(x + a * .9f - w, y - a, x + a * .9f, y + a, w / 3, w / 3, p);
            } else if (kind == PLAY) {
                triangle(c, x - a * .7f, x + a * 1.1f, y, a * 1.1f);
            } else {
                float s = kind == NEXT ? 1 : -1, w = m * .07f;
                triangle(c, x - s * a, x + s * a * .6f, y, a * .95f);
                float l = x + s * a * .95f;
                c.drawRoundRect(l - w / 2, y - a * .95f, l + w / 2, y + a * .95f, w / 3, w / 3, p);
            }
        }

        private void triangle(Canvas c, float from, float to, float y, float h) {
            path.rewind();
            path.moveTo(from, y - h);
            path.lineTo(to, y);
            path.lineTo(from, y + h);
            path.close();
            c.drawPath(path, p);
        }
    }
}
