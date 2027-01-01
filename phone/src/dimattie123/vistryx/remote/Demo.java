// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import static dimattie123.vistryx.link.Language.t;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/**
 * An imitation TV on the phone itself, to look at the app without a tablet. Understands the same commands as
 * DexHomeService.obey of VISTRYX TV, but uses no network and saves nothing.
 */
public final class Demo {
    static final String[] APPS = {"remote.demo.films", "remote.demo.series", "remote.demo.music", "remote.demo.photos", "common.games", "remote.demo.news"};
    private static final int[] COLORS = {0xFFB20710, 0xFF0B3BA8, 0xFF6B3FC4, 0xFF1E2A78, 0xFF1DB954, 0xFFC4302B};
    /** What you chose in the simulation for the Apps tab; everything at first. */
    java.util.List<String> chosen = all();
    boolean own;

    static java.util.List<String> all() {
        java.util.List<String> l = new java.util.ArrayList<String>();
        for (int i = 0; i < APPS.length; i++) l.add(String.valueOf(i));
        return l;
    }

    /** The same list to choose from as DexHomeService.sendChoice. */
    String choice() {
        java.util.List<String> l = new java.util.ArrayList<String>(chosen);
        for (String i : all()) if (!l.contains(i)) l.add(i);
        StringBuilder s = new StringBuilder("choice ").append(own ? 1 : 0);
        for (String i : l) s.append('\n').append(chosen.contains(i) ? 1 : 0).append(' ').append(i).append(' ').append(t(APPS[Integer.parseInt(i)]));
        return s.toString();
    }

    /** The separate simulation app uses this to imitate a particular DeX device, see SimActivity. */
    static String does, name;

    /** For the simulation app, which is in another package. */
    public static void imitate(String does, String name, int phone) {
        Demo.does = does;
        Demo.name = name;
        RemoteActivity.sdk = phone;
    }

    boolean inApp() { return open >= 0; }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int focus, open = -1, volume = 50;
    private boolean mute, paused, full;

    /** Carries out a command and returns what happened, or null if there is nothing to report. */
    String send(String s) {
        String[] f = s.split(" ");
        char c = f[0].charAt(0);
        if (c == 'b') return button(f[1]);
        if (c == 'g') { open(Integer.parseInt(f[1])); return t("remote.demo.open", t(APPS[open])); }
        if (c == 't') return t("remote.type.title");
        if (c == 'e') return f[1].equals("enter") ? t("remote.demo.enter") : t("common.clear");
        if (c == 'm') return t("remote.demo.moveMouse");
        if (c == 'c') return t("remote.demo.click");
        return c == 's' ? t("remote.demo.scroll") : c == 'l' ? t("remote.demo.longPress") : c == 'd' ? t("remote.demo.drag") : null;
    }

    private void open(int i) { focus = open = i; paused = full = false; }

    private String button(String b) {
        if (b.equals("volup") || b.equals("voldown")) {
            mute = false;
            volume = Math.max(0, Math.min(100, volume + (b.equals("volup") ? 5 : -5)));
            return t("remote.demo.volumePrefix") + volume + "%";
        }
        if (b.equals("mute")) { mute = !mute; return mute ? t("remote.demo.soundOff") : t("remote.demo.soundOn"); }
        if (b.equals("play")) { paused = !paused; return paused ? t("remote.demo.pause") : t("remote.demo.play"); }
        if (b.equals("full")) { if (open < 0) return t("remote.video.openFirst"); full = !full; return full ? t("remote.video.fullScreen") : t("remote.video.fullScreenOff"); }
        if (b.equals("prev")) return t("remote.media.previous");
        if (b.equals("next")) return t("remote.media.next");
        if (b.equals("menu")) return t("remote.demo.longPressOk");
        if (b.equals("back") || b.equals("home")) { open = -1; return b.equals("back") ? t("common.back") : t("remote.demo.homeScreen"); }
        if (b.equals("ok")) { if (open < 0) open(focus); return "OK"; }
        if (open < 0) {
            if (b.equals("left") && focus % 3 > 0) focus--;
            if (b.equals("right") && focus % 3 < 2) focus++;
            if (b.equals("up") && focus > 2) focus -= 3;
            if (b.equals("down") && focus < 3) focus += 3;
        }
        return b.equals("left") ? t("remote.demo.left") : b.equals("right") ? t("remote.demo.right") : b.equals("up") ? t("remote.demo.up") : t("remote.demo.down");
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
