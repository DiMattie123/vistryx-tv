// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import android.content.Context;
import android.graphics.Bitmap;

/** A phone without a screen, for the test with the real service. */
public final class PhoneForTest {
    public static int ignored() { return Conn.ignoredForTest; }
    public interface Events { void on(String s); void image(Bitmap b); }
    private final Context c; private final Events out; private final Tablets store; private Conn conn;
    public PhoneForTest(Context c, Events out) { this.c = c; this.out = out; store = new Tablets(c); Finder.extra = "127.0.0.1"; }
    public void open(String host, int port) { go(new Tablets.Tablet("address", host, host, port, null)); }
    public void again() { go(store.all().get(0)); }
    public void close() { if (conn != null) conn.stop(); }
    public void send(String s) { if (s.startsWith("pin ")) conn.pin(s.substring(4)); else conn.send(s); }
    public void anew() { Tablets.Tablet t = store.all().get(0); go(t.with(null)); }
    public String saved() { StringBuilder b = new StringBuilder(); for (Tablets.Tablet t : store.all()) b.append(t.id).append(' ').append(dimattie123.vistryx.link.Link.hex(t.secret)).append(';'); return b.toString(); }
    public static String kept(Context c) { Tablets s = new Tablets(c); return s.vibrate() + " " + s.langWish() + " " + s.me() + " " + s.all().get(0).name; }
    public void at(String host, int port) { go(store.all().get(0).at(host, port)); }
    public static int sdk() { return RemoteActivity.sdk; }
    public static void sdk(int v) { RemoteActivity.sdk = v; }
    public static void local() { Finder.extra = "127.0.0.1"; }
    public static android.widget.EditText pin(RemoteActivity a) { return a.pinFieldForTest(); }
    public static android.widget.EditText input(RemoteActivity a) { return a.inputForTest(); }
    public static boolean address(String s) { return RemoteActivity.byAddress(s) != null; }
    private void go(Tablets.Tablet t) {
        close();
        conn = new Conn(c, store, t, new Conn.Listener() {
            public void connecting() { out.on("verbinden"); }
            public void connected(Tablets.Tablet t) { out.on("verbonden " + t.name); }
            public void pin(int left) { out.on("pin " + left); }
            public void failed(String why) { out.on("mislukt"); out.on("waarom " + why); }
            public void unknown(Tablets.Tablet t) { out.on("onbekend"); }
            public void text(String s) { out.on(s); }
            public void image(Bitmap b) { out.image(b); }
            public void video(byte[] b) { out.on("video " + b[0] + " " + (b.length - 1)); }
            public void app(String id, String n, Bitmap b) { out.on("app " + id + " " + n + " " + b.getWidth()); }
        });
    }
}
