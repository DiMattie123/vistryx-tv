// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import static dimattie123.vistryx.link.Language.t;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * Een nagebootste tv op de gsm zelf, om de app te bekijken zonder tablet. Begrijpt dezelfde opdrachten als
 * DexHomeService.obey van VISTRYX TV, maar gebruikt geen netwerk en bewaart niets.
 */
public final class Demo {
    static final String[] APPS = {"Films", "Series", "Muziek", "Foto's", "Games", "Nieuws"};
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
        for (String i : l) s.append('\n').append(chosen.contains(i) ? 1 : 0).append(' ').append(i).append(' ').append(t(APPS[Integer.parseInt(i)]));
        return s.toString();
    }

    /** De losse simulatie-app doet hiermee een bepaald toestel met DeX na, zie SimActivity. */
    static String does, name;

    /** Voor de simulatie-app, die in een ander pakket zit. */
    public static void imitate(String does, String name, int phone) {
        Demo.does = does;
        Demo.name = name;
        RemoteActivity.sdk = phone;
    }

    boolean inApp() { return open >= 0; }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int focus, open = -1, volume = 50;
    private boolean mute, paused, full;

    /** Voert een opdracht uit en geeft terug wat er gebeurde, of null als er niets te melden is. */
    String send(String s) {
        String[] f = s.split(" ");
        char c = f[0].charAt(0);
        if (c == 'b') return button(f[1]);
        if (c == 'g') { open(Integer.parseInt(f[1])); return t("{0} openen", t(APPS[open])); }
        if (c == 't') return t("Typen");
        if (c == 'e') return f[1].equals("enter") ? t("Enter") : t("Wissen");
        if (c == 'm') return t("Muis bewegen");
        if (c == 'c') return t("Klikken");
        return c == 's' ? t("Scrollen") : c == 'l' ? t("Lang drukken") : c == 'd' ? t("Slepen") : null;
    }

    private void open(int i) { focus = open = i; paused = full = false; }

    private String button(String b) {
        if (b.equals("volup") || b.equals("voldown")) {
            mute = false;
            volume = Math.max(0, Math.min(100, volume + (b.equals("volup") ? 5 : -5)));
            return t("Volume ") + volume + "%";
        }
        if (b.equals("mute")) { mute = !mute; return mute ? t("Geluid uit") : t("Geluid aan"); }
        if (b.equals("play")) { paused = !paused; return paused ? t("Pauzeren") : t("Afspelen"); }
        if (b.equals("full")) { if (open < 0) return t("Open eerst een video in een app op je tv."); full = !full; return full ? t("Volledig scherm van de video") : t("Volledig scherm van de video uit"); }
        if (b.equals("prev")) return t("Vorige");
        if (b.equals("next")) return t("Volgende");
        if (b.equals("menu")) return t("Lang op OK");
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
        text(c, t(APPS[i]), 180, 116, 46, 0xFFFFFFFF, Paint.Align.CENTER);
        return b;
    }

}
