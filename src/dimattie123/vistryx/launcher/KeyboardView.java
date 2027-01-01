// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** AZERTY-schermtoetsenbord voor controller, muis en aanraking. */
final class KeyboardView extends View {
    interface Listener {
        void text(String s);
        void action(int what);
    }

    static final int TEXT = 0, BACKSPACE = 1, ENTER = 2, LEFT = 3, RIGHT = 4, CLOSE = 5, SWAP = 6, SHIFT = 7, PAGE = 8;

    private static final class Key {
        String label;
        int what;
        float weight;
        final RectF r = new RectF();
        Key(String l, int what, float w) { label = l; this.what = what; weight = w; }
    }

    private static final String[] LETTERS = {"1234567890", "azertyuiop", "qsdfghjklm", "wxcvbn'-."};
    private static final String[] SYMBOLS = {"éèçàùâêîôû", "&\"'(§!)-_€", "/:;?#%+=*|", "ëïöü<>[]~"};
    private static final int COLUMNS = 12;

    private final float u;
    private final Listener out;
    private final Theme th;
    private final String hint;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<List<Key>> rows = new ArrayList<List<Key>>();
    private boolean symbols, shift;
    private int row = 1, col;

    KeyboardView(Context c, float u, Theme th, String hint, Listener out) {
        super(c);
        this.u = u;
        this.out = out;
        this.th = th;
        this.hint = hint;
        p.setTextAlign(Paint.Align.CENTER);
        build();
    }

    private void build() {
        rows.clear();
        String[] src = symbols ? SYMBOLS : LETTERS;
        for (int i = 0; i < 4; i++) {
            List<Key> l = new ArrayList<Key>();
            if (i == 3) l.add(new Key("⇧", SHIFT, 1.5f));
            for (int k = 0; k < src[i].length(); k++) l.add(new Key(src[i].substring(k, k + 1), TEXT, 1));
            if (i == 0) l.add(new Key("⌫", BACKSPACE, 2));
            if (i == 1) l.add(new Key("Enter", ENTER, 2));
            if (i == 2) l.add(new Key(t("common.done"), CLOSE, 2));
            if (i == 3) l.add(new Key("⇅", SWAP, 1.5f));
            rows.add(l);
        }
        List<Key> b = new ArrayList<Key>();
        b.add(new Key(symbols ? "abc" : "éè&", PAGE, 1.5f));
        b.add(new Key("@", TEXT, 1));
        b.add(new Key(",", TEXT, 1));
        b.add(new Key(" ", TEXT, 5.5f));
        b.add(new Key("/", TEXT, 1));
        b.add(new Key("◀", LEFT, 1));
        b.add(new Key("▶", RIGHT, 1));
        rows.add(b);
        layoutKeys();
        invalidate();
    }

    private void layoutKeys() {
        float pad = 10 * u, cell = (getMeasuredWidth() - 2 * pad) / COLUMNS, h = 36 * u;
        for (int i = 0; i < rows.size(); i++) {
            float x = pad;
            for (Key k : rows.get(i)) {
                k.r.set(x + 2 * u, pad + i * h + 2 * u, x + k.weight * cell - 2 * u, pad + (i + 1) * h - 2 * u);
                x += k.weight * cell;
            }
        }
    }

    int wantWidth() { return Math.round(620 * u); }
    int wantHeight() { return Math.round((20 + 5 * 36 + 18) * u); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(wantWidth(), wantHeight());
        layoutKeys();
    }

    void move(int dx, int dy) {
        List<Key> l = rows.get(row);
        if (dx != 0) {
            col = (col + dx + l.size()) % l.size();
        } else {
            float x = l.get(col).r.centerX();
            row = (row + dy + rows.size()) % rows.size();
            float best = Float.MAX_VALUE;
            for (int i = 0; i < rows.get(row).size(); i++) {
                RectF r = rows.get(row).get(i).r;
                float d = x < r.left ? r.left - x : x > r.right ? x - r.right : 0;
                if (d < best) { best = d; col = i; }
            }
        }
        invalidate();
    }

    void press() {
        Key k = rows.get(row).get(col);
        if (k.what == TEXT) type(k.label);
        else if (k.what == SHIFT) { shift = !shift; invalidate(); }
        else if (k.what == PAGE) { symbols = !symbols; build(); }
        else out.action(k.what);
    }

    private String cased(String s) { return shift ? s.toUpperCase(Locale.ROOT) : s; }

    private void type(String s) {
        out.text(cased(s));
        if (shift && !s.equals(" ")) { shift = false; invalidate(); }
    }

    /** Selecteert de toets op deze plaats. */
    boolean hover(float x, float y) {
        for (int i = 0; i < rows.size(); i++) for (int k = 0; k < rows.get(i).size(); k++) {
            if (!rows.get(i).get(k).r.contains(x, y)) continue;
            if (row != i || col != k) { row = i; col = k; invalidate(); }
            return true;
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        boolean hit = hover(e.getX(), e.getY());
        if (hit && e.getActionMasked() == MotionEvent.ACTION_UP) press();
        return true;
    }

    @Override public boolean onHoverEvent(MotionEvent e) {
        hover(e.getX(), e.getY());
        return true;
    }

    String selectedForTest() { return cased(rows.get(row).get(col).label); }

    @Override protected void onDraw(Canvas c) {
        p.setColor(th.light ? 0xF7EEF0F3 : 0xF21E2128);
        c.drawRoundRect(0, 0, getWidth(), getHeight(), 14 * u, 14 * u, p);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        for (int i = 0; i < rows.size(); i++) for (int j = 0; j < rows.get(i).size(); j++) {
            Key k = rows.get(i).get(j);
            boolean sel = i == row && j == col, on = k.what == SHIFT && shift;
            p.setColor(sel ? th.focus : on ? (th.light ? 0xFFA9C4F5 : 0xFF4A6FA5) : k.what == TEXT ? th.key : th.keyAlt);
            c.drawRoundRect(k.r, 6 * u, 6 * u, p);
            p.setColor(sel ? th.onFocus : th.text);
            p.setTextSize((k.label.length() > 1 ? 12 : 16) * u);
            String s = k.what == TEXT ? k.label.equals(" ") ? "spatie" : cased(k.label) : k.label;
            if (k.label.equals(" ")) p.setTextSize(12 * u);
            c.drawText(s, k.r.centerX(), k.r.centerY() - (p.ascent() + p.descent()) / 2, p);
        }
        p.setTypeface(Typeface.DEFAULT);
        p.setTextSize(10.5f * u);
        p.setColor(th.sub);
        c.drawText(hint,
                getWidth() / 2f, getHeight() - 11 * u, p);
    }
}
