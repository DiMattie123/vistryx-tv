// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.remote;

import static be.dextv.link.Taal.t;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import java.util.Calendar;
import java.util.Locale;

/**
 * Een nagebootste tv op de gsm zelf, om de app te bekijken zonder tablet. Begrijpt dezelfde opdrachten als
 * DexHomeService.obey van DeX TV, maar gebruikt geen netwerk en bewaart niets.
 */
final class Demo {
    static final String[] APPS = {"Netflix", "Disney+", "Stremio", "VRT MAX", "Spotify", "YouTube"};
    private static final int[] COLORS = {0xFFB20710, 0xFF0B3BA8, 0xFF6B3FC4, 0xFF1E2A78, 0xFF1DB954, 0xFFC4302B};
    /** Wat je in de simulatie koos voor het tabblad Apps; in het begin alles. */
    java.util.List<String> chosen = all();
    boolean own;

    static java.util.List<String> all() {
        java.util.List<String> l = new java.util.ArrayList<String>();
        for (int i = 0; i < APPS.length; i++) l.add(String.valueOf(i));
        return l;
    }

    /** Dezelfde keuzelijst als DexHomeService.sendChoice. */
    String choice() {
        java.util.List<String> l = new java.util.ArrayList<String>(chosen);
        for (String i : all()) if (!l.contains(i)) l.add(i);
        StringBuilder s = new StringBuilder("choice ").append(own ? 1 : 0);
        for (String i : l) s.append('\n').append(chosen.contains(i) ? 1 : 0).append(' ').append(i).append(' ').append(APPS[Integer.parseInt(i)]);
        return s.toString();
    }

    private static final int W = 960, H = 540, TILE = 270, HIGH = 152, GAP = 24, LEFT = 51, TOP = 156;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int focus, open = -1, volume = 50;
    private boolean mute, paused, pointer;
    private float mx = .5f, my = .5f;
    private String text = "";

    /** Voert een opdracht uit en geeft terug wat er gebeurde, of null als er niets te melden is. */
    String send(String s) {
        String[] f = s.split(" ");
        char c = f[0].charAt(0);
        if (c == 'b') return button(f[1]);
        if (c == 'g') { open(Integer.parseInt(f[1])); return t("{0} openen", APPS[open]); }
        if (c == 't') {
            String[] t = s.split(" ", 3);
            text = text.substring(0, Math.max(0, text.length() - Integer.parseInt(t[1]))) + t[2];
            return t("Typen");
        }
        if (c == 'e') {
            if (f[1].equals("enter")) { text = ""; return t("Enter"); }
            if (!text.isEmpty()) text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
            return t("Wissen");
        }
        if (c == 'm') {
            pointer = true;
            mx = clip(mx + Float.parseFloat(f[1]));
            my = clip(my + Float.parseFloat(f[2]) * W / H);
            return t("Muis bewegen");
        }
        if (c == 'c') { pointer = true; click(); return t("Klikken"); }
        if (c == 'p') { mx = Float.parseFloat(f[1]); my = Float.parseFloat(f[2]); click(); return t("Tikken"); }
        return c == 's' ? t("Scrollen") : c == 'w' ? t("Vegen") : c == 'l' || c == 'h' ? t("Lang drukken") : c == 'd' ? t("Slepen") : null;
    }

    private static float clip(float v) { return Math.max(0, Math.min(1, v)); }

    private void open(int i) { focus = open = i; paused = false; }

    private String button(String b) {
        if (b.equals("volup") || b.equals("voldown")) {
            mute = false;
            volume = Math.max(0, Math.min(100, volume + (b.equals("volup") ? 5 : -5)));
            return t("Volume ") + volume + "%";
        }
        if (b.equals("mute")) { mute = !mute; return mute ? t("Geluid uit") : t("Geluid aan"); }
        if (b.equals("play")) { paused = !paused; return paused ? t("Pauzeren") : t("Afspelen"); }
        if (b.equals("prev")) return t("Vorige");
        if (b.equals("next")) return t("Volgende");
        if (b.equals("menu")) return t("Lang op OK");
        pointer = false;
        if (b.equals("back") || b.equals("home")) { open = -1; return b.equals("back") ? t("Terug") : t("Startscherm"); }
        if (b.equals("ok")) { if (open < 0) open(focus); return "OK"; }
        if (open < 0) {
            if (b.equals("left") && focus % 3 > 0) focus--;
            if (b.equals("right") && focus % 3 < 2) focus++;
            if (b.equals("up") && focus > 2) focus -= 3;
            if (b.equals("down") && focus < 3) focus += 3;
        }
        return b.equals("left") ? t("Links") : b.equals("right") ? t("Rechts") : b.equals("up") ? t("Omhoog") : t("Omlaag");
    }

    private static int x(int i) { return LEFT + i % 3 * (TILE + GAP); }
    private static int y(int i) { return TOP + i / 3 * (HIGH + 34); }

    private void click() {
        if (open >= 0) return;
        for (int i = 0; i < APPS.length; i++) {
            float x = mx * W - x(i), y = my * H - y(i);
            if (x >= 0 && x < TILE && y >= 0 && y < HIGH) { open(i); return; }
        }
    }

    private void text(Canvas c, String s, float x, float y, float size, int color, Paint.Align a) {
        p.setTextAlign(a);
        p.setTextSize(size);
        p.setColor(color);
        c.drawText(s, x, y, p);
    }

    Bitmap tile(int i) {
        Bitmap b = Bitmap.createBitmap(360, 202, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(COLORS[i]);
        text(c, APPS[i], 180, 116, 46, 0xFFFFFFFF, Paint.Align.CENTER);
        return b;
    }

    /** Het beeld van de nagebootste tv. */
    Bitmap picture() {
        Bitmap b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (open >= 0) {
            c.drawColor(COLORS[open]);
            text(c, APPS[open], W / 2f, H / 2f, 72, 0xFFFFFFFF, Paint.Align.CENTER);
            text(c, paused ? t("Gepauzeerd") : t("Speelt af"), W / 2f, H / 2f + 54, 26, 0xCCFFFFFF, Paint.Align.CENTER);
        } else {
            c.drawColor(0xFF0E1526);
            Calendar now = Calendar.getInstance();
            text(c, String.format(Locale.ROOT, "%02d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)), W - LEFT, 68, 26, 0xFFFFFFFF, Paint.Align.RIGHT);
            p.setColor(0xFF232C40);
            c.drawRoundRect(LEFT, 36, LEFT + 480, 84, 24, 24, p);
            String s = text;
            p.setTextSize(24);
            while (p.measureText(s) > 430) s = s.substring(s.offsetByCodePoints(0, 1));
            text(c, s.isEmpty() ? t("Zoeken") : s, LEFT + 24, 68, 24, s.isEmpty() ? 0xFF9AA0AA : 0xFFFFFFFF, Paint.Align.LEFT);
            text(c, t("Jouw apps"), LEFT, 134, 26, 0xFFFFFFFF, Paint.Align.LEFT);
            for (int i = 0; i < APPS.length; i++) {
                int x = x(i), y = y(i);
                if (i == focus) { p.setColor(0xFFFFFFFF); c.drawRoundRect(x - 6, y - 6, x + TILE + 6, y + HIGH + 6, 20, 20, p); }
                p.setColor(COLORS[i]);
                c.drawRoundRect(x, y, x + TILE, y + HIGH, 15, 15, p);
                text(c, APPS[i], x + TILE / 2f, y + HIGH / 2f + 13, 38, 0xFFFFFFFF, Paint.Align.CENTER);
            }
        }
        if (pointer) {
            Path a = new Path();
            float x = mx * W, y = my * H;
            a.moveTo(x, y); a.lineTo(x, y + 34); a.lineTo(x + 9, y + 26); a.lineTo(x + 24, y + 25); a.close();
            p.setColor(0xFFFFFFFF);
            c.drawPath(a, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2);
            p.setColor(0xFF000000);
            c.drawPath(a, p);
            p.setStyle(Paint.Style.FILL);
        }
        return b;
    }
}
