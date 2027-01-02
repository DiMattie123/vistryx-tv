// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlertDialog;
import android.os.Looper;
import android.view.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

/** Endurance test: many random buttons, taps and messages. Anything that crashes or hangs makes the test fail; the seed is in the output. On every Android version. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {26, 29, 31, 33, 34, 35, 36, 37}, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class FuzzTest {
    static final int SEED = Integer.getInteger("zaad", 1), STEPS = Integer.getInteger("stappen", 2500);
    final AtomicReference<Throwable> broken = new AtomicReference<Throwable>();
    TvTest t; Random r;

    @Before public void up() throws Exception {
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { public void uncaughtException(Thread th, Throwable e) { broken.compareAndSet(null, e); } });
        t = new TvTest(); t.up(); TvTest.realDevice(); r = new Random(SEED);
    }
    @After public void down() throws Exception { t.down(); }
    void ok(String where) { Throwable e = broken.get(); if (e != null) throw new AssertionError("Zaad " + SEED + ", " + where, e); }
    static void idle(int ms) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms)); }

    static final int[] KEYS = {KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT,
        KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_SELECT,
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_MENU,
        KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE};

    /** All screens and settings of VISTRYX TV, with controller, keyboard and mouse mixed. */
    @Test public void launcher() {
        t.start(); int restarts = 0; Set<String> seen = new TreeSet<String>();
        for (int i = 0; i < STEPS; i++) {
            String step = "";
            try {
                int what = r.nextInt(100);
                if (what < 78) {
                    int k = KEYS[r.nextInt(KEYS.length)]; step = KeyEvent.keyCodeToString(k); t.ev(0, k, 0); if (r.nextInt(12) == 0) idle(700); t.ev(1, k, 0);
                } else if (what < 95) {
                    float x = r.nextInt(1920), y = r.nextInt(1080); step = "tik " + x + "," + y; long hold = r.nextInt(8) == 0 ? 700 : 40;
                    t.a.dispatchTouchEvent(MotionEvent.obtain(0, 0, 0, x, y, 0)); idle((int) hold); if (r.nextInt(5) == 0) t.a.dispatchTouchEvent(MotionEvent.obtain(0, 20, 2, x, y - 300, 0)); t.a.dispatchTouchEvent(MotionEvent.obtain(0, hold, 1, x, y, 0));
                } else if (what < 97) { step = "weg en terug"; t.ac.windowFocusChanged(false); t.ac.pause(); if (r.nextBoolean()) { t.ac.stop(); idle(200); t.ac.restart(); } t.ac.resume(); t.ac.windowFocusChanged(true);
                } else if (what < 99) { step = "lang wachten"; idle(65000);
                } else { step = "batterij"; t.power(r.nextInt(101), r.nextInt(2)); }
                idle(r.nextInt(5) == 0 ? 400 : 30);
                if (t.a.isFinishing()) { restarts++; t.ac.pause().stop().destroy(); t.start(); }
                String f = t.focus(); if (f != null && f.length() < 60) seen.add(f);
                if (i % 50 == 0) t.a.getWindow().getDecorView().draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(1920, 1080, android.graphics.Bitmap.Config.ARGB_8888)));
            } catch (Throwable e) { throw new AssertionError("Zaad " + SEED + ", stap " + i + ": " + step + ", bij " + t.focus(), e); }
            ok("stap " + i + ": " + step);
        }
        t.settle(); t.key(KeyEvent.KEYCODE_DPAD_DOWN); assertNotNull("Geen keuze meer op het scherm", t.focus());
        System.out.println("launcher zaad " + SEED + ": " + STEPS + " stappen, " + restarts + " keer afgesloten, " + seen.size() + " verschillende plaatsen");
    }

    static String number(Random r) { String[] odd = {"NaN", "-1", "1e9", "", "x", "Infinity", "-0", "999999999999", "0.5"}; return r.nextInt(6) == 0 ? odd[r.nextInt(odd.length)] : String.valueOf(r.nextFloat() * 2 - .5f); }
    static String line(Random r) {
        String[] b = {"up", "down", "left", "right", "ok", "back", "menu", "home", "play", "next", "prev", "volup", "voldown", "mute", "full", "nep"};
        String n = " " + number(r), m = " " + number(r);
        switch (r.nextInt(23)) {
            case 0: case 1: case 2: return "b " + b[r.nextInt(b.length)];
            case 3: return "m" + n + m; case 4: return "s" + n + m; case 5: return "p" + n + m; case 6: return "h" + n + m;
            case 7: return "w" + n + m + " " + number(r) + " " + number(r) + " " + number(r);
            case 8: return "t " + r.nextInt(5) + " " + (r.nextBoolean() ? "é😀 x" : ""); case 9: return "t" + n; case 10: return "e " + (r.nextBoolean() ? "enter" : "back");
            case 11: return "v " + r.nextInt(4); case 12: return "set picture " + r.nextInt(3) + " " + r.nextInt(2); case 13: return "q";
            case 14: return "g t.netflix/" + r.nextInt(3); case 15: return "open " + (r.nextBoolean() ? "https://youtu.be/a" + r.nextInt(9) : "file:///x"); case 16: return "adb " + r.nextInt(1000000); case 17: return "version " + r.nextLong();
            case 18: return new String[] {"c", "l", "d", "u", "o", "", " ", "b", "g", "open", "set"}[r.nextInt(11)];
            case 19: return "list"; case 20: return r.nextBoolean() ? "follow" : "choose"; case 21: return "choose t.netflix/.Main x  " + number(r) + " t.kodi/.Main";
            default: char[] c = new char[r.nextInt(300)]; for (int i = 0; i < c.length; i++) c[i] = (char) r.nextInt(r.nextBoolean() ? 128 : 65536); return new String(c);
        }
    }

    /** A paired phone that sends nonsense, and strangers on the network that send junk. The service has to keep working. */
    @Test @Config(shadows = TvTest.ShDex.class) public void network() throws Exception { PortLock.take();
        TvTest.dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest();
        final TvTest.RemoteFake s = Robolectric.buildService(TvTest.RemoteFake.class).create().get(); s.onServiceConnected(); idle(5000);
        Store st = new Store(t.ctx); st.remote(true); DexHomeService.refresh(); final int port = DexHomeService.remote().port();
        final TvTest.Phone p = new TvTest.Phone(); dimattie123.vistryx.remote.PhoneAccess ph = new dimattie123.vistryx.remote.PhoneAccess(t.ctx, p); ph.open("127.0.0.1", port);
        TvTest.wait("pincode", new TvTest.Ok() { public boolean yes() { return p.has("pin 0"); } });
        ph.send("pin " + ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""));
        TvTest.wait("verbonden", new TvTest.Ok() { public boolean yes() { return p.has("can open"); } });
        for (int i = 0; i < STEPS; i++) {
            ph.send(line(r)); if (i % 4 == 0) { idle(r.nextInt(300)); Thread.sleep(1); } if (i % 200 == 0) ok("bericht " + i);
        }
        idle(3000); Thread.sleep(300); idle(1000); ok("berichten");
        // strangers: junk, half messages, too many connections
        List<java.net.Socket> open = new ArrayList<java.net.Socket>();
        for (int i = 0; i < 300; i++) {
            java.net.Socket x = new java.net.Socket("127.0.0.1", port);
            try {
                java.io.DataOutputStream o = new java.io.DataOutputStream(x.getOutputStream()); byte[] junk = new byte[r.nextInt(400)]; r.nextBytes(junk);
                if (r.nextBoolean()) { o.writeInt(0x44585458); o.writeByte(r.nextInt(3)); }
                o.write(junk); if (r.nextInt(4) == 0) o.writeInt(Integer.MAX_VALUE);
            } catch (java.io.IOException e) { /* refused */ }
            if (r.nextInt(3) == 0) open.add(x); else x.close(); if (i % 20 == 0) idle(50);
            try (java.net.DatagramSocket u = new java.net.DatagramSocket()) { byte[] junk = new byte[r.nextInt(1200)]; r.nextBytes(junk); u.send(new java.net.DatagramPacket(junk, junk.length, java.net.InetAddress.getByName("127.0.0.1"), dimattie123.vistryx.link.Link.FIND_PORT)); }
        }
        for (java.net.Socket x : open) x.close(); Thread.sleep(500); idle(500); ok("rommel op het netwerk");
        assertNotNull(DexHomeService.remote()); ph.close(); p.got.clear(); ph.again();
        TvTest.wait("weer verbonden", new TvTest.Ok() { public boolean yes() { return p.has("can open"); } });
        ShadowAccessibilityService sh = shadowOf(s); final int was = sh.getGlobalActionsPerformed().size(); st.paused(false); ph.send("b back"); final ShadowAccessibilityService z = sh;
        TvTest.wait("knop werkt nog", new TvTest.Ok() { public boolean yes() { return z.getGlobalActionsPerformed().size() > was; } });
        ph.close(); s.onDestroy(); ok("einde"); System.out.println("netwerk zaad " + SEED + ": " + STEPS + " berichten, 300 vreemde verbindingen");
    }

    /** This test shows the phone app inside the TV app, which only has its own texts: add the Dutch ones of the phone app. */
    @SuppressWarnings("unchecked")
    static void phoneTexts() throws Exception {
        java.lang.reflect.Field w = dimattie123.vistryx.link.Language.class.getDeclaredField("words"); w.setAccessible(true);
        for (String l : java.nio.file.Files.readAllLines(java.nio.file.Paths.get("phone/assets/translations.txt"))) {
            String[] p = l.split("\t", -1);
            if (p.length == 6) ((java.util.Map<String, String>) w.get(null)).put(p[0], p[1].replace("\\n", "\n"));
        }
    }

    /** The phone app: tapping everywhere, swiping, rotating, away and back, windows, and strange answers from a tablet. */
    @Test @Config(qualifiers = "nl-rBE-w411dp-h891dp-xxhdpi") public void phone() throws Exception { PortLock.take();
        phoneTexts();
        final Store st = new Store(t.ctx); Remote.resetPauseForTest(); final String[] pin = {null}; final int[] got = {0};
        final Remote[] tv = {null};
        tv[0] = new Remote(t.ctx, st, new android.os.Handler(Looper.getMainLooper()), new Remote.Host() { @Override public boolean pinFailed() { return false; }
            public void command(String l) { got[0]++; } public void clients(String n) {} public void pin(String n, String p) { pin[0] = p; }
            public void language(String c) { tv[0].language(c); }
        });
        dimattie123.vistryx.remote.PhoneAccess.local(); PhoneTest x = new PhoneTest(); x.ctx = t.ctx; x.ac = Robolectric.buildActivity(dimattie123.vistryx.remote.RemoteActivity.class).setup(); x.a = x.ac.get();
        final PhoneTest y = x; TvTest.wait("tablet gevonden", new TvTest.Ok() { public boolean yes() { return hasNew(y); } });
        System.out.println("koppelen met " + first(y)); y.tap(first(y)); TvTest.wait("pincode", new TvTest.Ok() { public boolean yes() { return pin[0] != null && y.find("Op je tv staat") != null; } }); dimattie123.vistryx.remote.PhoneAccess.pin(x.a).setText(pin[0]); TvTest.wait("verbonden", new TvTest.Ok() { public boolean yes() { return y.find("Verbonden") != null; } });
        int taps = 0, linked = 0; Set<String> seen = new TreeSet<String>();
        String[] told = {"can full", "nofull", "nofull home", "mirror 1", "mirror 0", "picture 1 1", "picture 0 0", "fast 2", "fast 1", "fast 0", "field 1", "field 2", "field 3", "field 0", "nofast weg", "adb ok", "adb no fout", "noapp", "opened", "size 960 540", "shot 1", "newer 9.9", "can open", "can choose", "choice 1\n1 a/.B A\n0 c/.D Een naam\n\nx\n1 a", "choice 0", "choice ", "nieuw woord", ""};
        for (int i = 0; i < STEPS; i++) {
            String step = "";
            try {
                AlertDialog d = x.dialog(); if (d != null && !d.getWindow().getDecorView().isAttachedToWindow()) d = null; // it disappeared together with its screen
                View root = d != null ? d.getWindow().getDecorView() : x.a.getWindow().getDecorView(); int what = r.nextInt(100);
                if (pin[0] != null && dimattie123.vistryx.remote.PhoneAccess.pin(x.a) != null && dimattie123.vistryx.remote.PhoneAccess.pin(x.a).isEnabled() && r.nextInt(3) == 0) { step = "pincode"; dimattie123.vistryx.remote.PhoneAccess.pin(x.a).setText(r.nextInt(4) == 0 ? "000000" : pin[0]); Remote.resetPauseForTest(); }
                else if (what < 62) {
                    List<View> all = new ArrayList<View>(); clickable(root, all); if (!all.isEmpty()) { View v = all.get(r.nextInt(all.size())); if (d == null && r.nextInt(3) == 0) for (View z : all) if (name(z).startsWith("robolectric:")) v = z; step = "tik " + name(v); seen.add(name(v)); taps++; if (v instanceof android.widget.EditText) ((android.widget.EditText) v).setText(r.nextBoolean() ? "vrt 😀" : "482913"); else if (r.nextInt(10) == 0) v.performLongClick(); else v.performClick(); }
                } else if (what < 76) {
                    float px = r.nextInt(1233), py = r.nextInt(2673), qx = r.nextInt(1233), qy = r.nextInt(2673); step = "veeg"; int fingers = r.nextInt(5) == 0 ? 1 : 0;
                    root.dispatchTouchEvent(MotionEvent.obtain(0, 0, 0, px, py, 0)); if (r.nextInt(5) == 0) idle(700); for (int k = 1; k < 4; k++) root.dispatchTouchEvent(MotionEvent.obtain(0, k * 15, 2, px + (qx - px) * k / 4, py + (qy - py) * k / 4, 0)); root.dispatchTouchEvent(MotionEvent.obtain(0, 80, fingers == 1 ? 3 : 1, qx, qy, 0));
                } else if (what < 86) { step = "van de tablet"; String s = told[r.nextInt(told.length)]; step += " " + s; tv[0].tellAll(s);
                } else if (what < 89) { step = "terug"; if (d != null) d.dismiss(); else x.a.onBackPressed();
                } else if (what < 92) { step = "weg en terug"; x.ac.pause().stop(); idle(100); x.ac.restart().resume();
                } else if (what < 94) { step = "draaien"; RuntimeEnvironment.setQualifiers(r.nextBoolean() ? "+land" : "+port"); x.a.onConfigurationChanged(x.a.getResources().getConfiguration());
                } else if (what < 96) { step = "delen"; x.ac.pause(); x.ac.newIntent(x.share(r.nextBoolean() ? "https://youtu.be/abc" : "niets")); x.ac.resume();
                } else if (what < 97) { step = "tegel"; x.ac.pause(); x.ac.newIntent(new android.content.Intent("dimattie123.vistryx.remote.OPEN")); x.ac.resume();
                } else if (what < 98) { step = "volume"; int k = KeyEvent.KEYCODE_VOLUME_UP; x.a.onKeyDown(k, new KeyEvent(0, k)); x.a.onKeyUp(k, new KeyEvent(1, k));
                } else if (what < 99) { step = "opnieuw gestart"; x.ac.pause().stop().destroy(); x.ac = Robolectric.buildActivity(dimattie123.vistryx.remote.RemoteActivity.class).setup(); x.a = x.ac.get();
                } else { step = "vergeten op de tablet"; if (!st.phones().isEmpty()) tv[0].forget(st.phones().get(0)[0]); }
                idle(r.nextInt(6) == 0 ? 600 : 20); if (i % 5 == 0) Thread.sleep(2); if (x.find("Verbonden") != null) linked++;
                if (x.a.isFinishing()) { x.ac.pause().stop().destroy(); x.ac = Robolectric.buildActivity(dimattie123.vistryx.remote.RemoteActivity.class).setup(); x.a = x.ac.get(); }
                if (i % 50 == 0) { View w = x.a.getWindow().getDecorView(); w.draw(new android.graphics.Canvas(android.graphics.Bitmap.createBitmap(1233, 2673, android.graphics.Bitmap.Config.ARGB_8888))); }
            } catch (Throwable e) { throw new AssertionError("Zaad " + SEED + ", stap " + i + ": " + step, e); }
            ok("stap " + i + ": " + step);
        }
        assertTrue("nooit verbonden", linked > 0);
        System.out.println("gsm zaad " + SEED + ": " + STEPS + " stappen, " + taps + " tikken, " + linked + " keer verbonden gezien, " + got[0] + " opdrachten, " + seen.size() + " verschillende knoppen " + seen);
        x.ac.pause().stop().destroy(); tv[0].stop();
    }
    static String first(PhoneTest y) { List<View> l = new ArrayList<View>(); clickable(y.a.getWindow().getDecorView(), l); for (View v : l) if (name(v).contains("Nieuw, koppelen")) return name(v); return null; }
    static boolean hasNew(PhoneTest y) { List<View> l = new ArrayList<View>(); clickable(y.a.getWindow().getDecorView(), l); for (View v : l) if (name(v).contains("Nieuw, koppelen")) return true; return false; }
    static String name(View v) { return v.getContentDescription() != null ? v.getContentDescription().toString() : v instanceof android.widget.TextView ? ((android.widget.TextView) v).getText().toString() : v.getClass().getSimpleName(); }
    static void clickable(View v, List<View> to) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v.isClickable() && v.isEnabled()) to.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) clickable(((ViewGroup) v).getChildAt(i), to);
    }
}
