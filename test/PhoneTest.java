// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Application;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.TextView;
import dimattie123.vistryx.remote.*;
import java.io.FileOutputStream;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

/** De gsm-app met haar echte scherm, tegen de echte kant van de tablet (Remote). Draait met APP=gsm. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = 34, qualifiers = "nl-rBE-w411dp-h891dp-port-xxhdpi")
public class PhoneTest {
    Application ctx; Remote tv; Store st; ActivityController<RemoteActivity> ac; RemoteActivity a;
    final List<String> cmd = new ArrayList<String>(), sets = new ArrayList<String>(), spoken = new ArrayList<String>(); String pin, code; int joined;

    interface Ok { boolean yes(); }
    void wait(String what, Ok ok) throws Exception {
        long end = System.nanoTime() + 15000000000L;
        while (!ok.yes()) {
            if (System.nanoTime() > end) { shot("99-vast"); fail("Kwam niet: " + what); }
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(10)); Thread.sleep(10);
        }
    }
    void shot(String name) throws Exception {
        View d = a.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
    View find(View v, String s) {
        if (v.getVisibility() != View.VISIBLE) return null;
        String t = v instanceof TextView ? ((TextView) v).getText().toString() : "", d = String.valueOf(v.getContentDescription());
        if (t.startsWith(s) || d.startsWith(s)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = find(((ViewGroup) v).getChildAt(i), s); if (f != null) return f; }
        return null;
    }
    View find(String s) { return find(a.getWindow().getDecorView(), s); }
    void tap(String s) { View v = find(s); assertNotNull(s, v); v.performClick(); idle(); }
    android.app.AlertDialog dialog() { android.app.Dialog d = org.robolectric.shadows.ShadowDialog.getLatestDialog(); return d instanceof android.app.AlertDialog && d.isShowing() ? (android.app.AlertDialog) d : null; }
    static String message(android.app.AlertDialog d) { return ((TextView) d.findViewById(android.R.id.message)).getText().toString(); }
    android.content.SharedPreferences.Editor up() { return RuntimeEnvironment.getApplication().getSharedPreferences("bijwerken", 0).edit(); }
    void idle() { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(300)); }
    void touch(View v, int act, float x, float y, long t) { v.dispatchTouchEvent(MotionEvent.obtain(0, t, act, x * v.getWidth(), y * v.getHeight(), 0)); }

    android.content.Intent share(String s) { return new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, s); }

    @Test public void videoLinks() {
        String[][] ok = {{"https://youtu.be/abc", "https://youtu.be/abc"}, {"Titel\nhttps://m.youtube.com/shorts/a-b_c?feature=share", "https://m.youtube.com/shorts/a-b_c?feature=share"}, {"\"https://www.youtube.com/playlist?list=PL1\"", "https://www.youtube.com/playlist?list=PL1"}, {"youtu.be/abc", "https://youtu.be/abc"}};
        for (String[] x : ok) assertEquals(x[1], dimattie123.vistryx.link.Video.find(x[0]));
        for (String x : new String[] {null, "", "hallo", "https://youtube.com.slecht.be/x", "https://slecht.be/youtu.be/x", "https://slecht.be?u=youtube.com/x", "https://nepyoutube.com/x", "https://a@youtu.be/x", "intent://youtube.com/x", "https://www.youtube.com/redirect?q=https://slecht.be", "https://youtube.com/@kanaal", "https://youtube.com", "file:///x"}) assertNull(x, dimattie123.vistryx.link.Video.find(x));
    }

    void tablet() throws Exception {
        android.provider.Settings.Global.putString(ctx.getContentResolver(), "device_name", "Mijn tablet");
        tv = new Remote(ctx, st, new Handler(Looper.getMainLooper()), new Remote.Host() {
            public void command(String l) { cmd.add(l); }
            public void clients(String n) { if (n != null) joined++; }
            public void pin(String n, String p) { pin = p; }
            public void language(String c) { spoken.add(c); dimattie123.vistryx.link.Taal.set(org.robolectric.RuntimeEnvironment.getApplication(), c); tv.language(c); }
        });
        tv.field(0);
        android.provider.Settings.Global.putString(ctx.getContentResolver(), "device_name", "Mijn gsm");
    }

    void language(int n) { tap(dimattie123.vistryx.link.Taal.t("Taal van de app")); android.widget.ListView lv = dialog().getListView(); lv.performItemClick(lv.getAdapter().getView(n, null, lv), n, n); idle(); }
    interface Look { void at(String page) throws Exception; }
    /** Langs elke pagina van de app, zonder tablet. */
    void pages(Look l) throws Exception {
        ctx = RuntimeEnvironment.getApplication(); ctx.getSharedPreferences("remote", 0).edit().clear().commit(); ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get(); idle(); l.at("start");
        String set = tr("Instellingen"); tap(set); l.at("instellingen");
        for (String d : new String[] {"Thema", "Taal van de app"}) { tap(tr(d)); if (dialog() != null) { l.at("venster"); dialog().dismiss(); idle(); } }
        tap(tr("Licenties")); if (dialog() != null) { l.at("licenties"); dialog().dismiss(); idle(); } else { l.at("licenties"); a.onBackPressed(); idle(); } tap(tr("Simulatiemodus")); l.at("knoppen");
        for (String p : new String[] {"Muis", "Typen", "Apps", "Apps kiezen"}) { tap(tr(p)); l.at(p); }
        ac.pause().stop().destroy();
    }
    static String tr(String s) { return dimattie123.vistryx.link.Taal.t(s); }

    @Test public void nothingForgottenInTranslation() throws Exception {
        TvTest.fakeLanguage(); final java.util.Set<String> left = new java.util.TreeSet<String>();
        pages(new Look() { public void at(String p) {
            TvTest.texts(a.getWindow().getDecorView(), left); if (dialog() != null) TvTest.texts(dialog().getWindow().getDecorView(), left);
        } });
        dimattie123.vistryx.link.Taal.set(ctx, "nl"); for (String s : left) System.out.println("ZONDER " + s);
    }
    void fits(final String code) throws Exception {
        dimattie123.vistryx.link.Taal.set(RuntimeEnvironment.getApplication(), code); final java.util.Set<String> out = new java.util.TreeSet<String>();
        pages(new Look() { public void at(String p) throws Exception { shot("gsm-" + code + "-" + p.replace(" ", "")); TvTest.cut(a.getWindow().getDecorView(), out); } });
        dimattie123.vistryx.link.Taal.set(ctx, "nl"); for (String s : out) System.out.println("AFGEKAPT " + code + " " + s);
    }
    @Test public void fitsAll() throws Exception { for (String c : dimattie123.vistryx.link.Taal.CODES) fits(c); }

    /** De eerste keer: Engels, met de vraag welke taal je wil. */
    @Test public void firstLanguage() throws Exception {
        ctx = RuntimeEnvironment.getApplication(); ctx.getSharedPreferences("taal", 0).edit().clear().commit(); java.lang.reflect.Field n = dimattie123.vistryx.link.Taal.class.getDeclaredField("started"); n.setAccessible(true); n.set(null, false);
        ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get(); idle(); assertEquals("en", dimattie123.vistryx.link.Taal.code()); assertNotNull(find("Settings")); shot("p-taalvraag"); android.app.AlertDialog q = dialog(); assertNotNull(q);
        android.widget.ListView l = q.getListView(); assertEquals(5, l.getAdapter().getCount()); l.performItemClick(l.getAdapter().getView(4, null, l), 4, 4); q.getButton(-1).performClick(); idle(); a = ac.get(); idle();
        assertEquals("de", dimattie123.vistryx.link.Taal.code()); assertNotNull(find("Einstellungen")); assertFalse("de tv beslist bij het verbinden", ctx.getSharedPreferences("remote", 0).getBoolean("taalwens", false)); dimattie123.vistryx.link.Taal.set(ctx, "nl");
    }

    /** Elke gsm met elk toestel met DeX, oud en nieuw door elkaar: koppelen met pincode, wat het toestel kan, een opdracht en de taal. */
    @Test public void oldAndNew() throws Exception {
        ctx = RuntimeEnvironment.getApplication(); int was = Can.sdk, phone = dimattie123.vistryx.remote.PhoneForTest.sdk(); boolean second = Can.second; int done = 0;
        try {
            for (int dex : new int[] {26, 27, 28, 29, 30, 31, 33, 34, 35, 36, 37}) for (int gsm : new int[] {26, 29, 31, 36, 37}) {
                String who = "gsm " + gsm + " met DeX op " + dex; Can.sdk = dex; Can.second = dex >= 27; dimattie123.vistryx.remote.PhoneForTest.sdk(gsm); pin = null; cmd.clear(); spoken.clear();
                for (String n : new String[] {"remote", "tv", "geheim"}) ctx.getSharedPreferences(n, 0).edit().clear().commit(); dimattie123.vistryx.link.Taal.set(ctx, "nl"); st = new Store(ctx); Remote.resetPauseForTest(); tablet(); final String does = Can.does(ctx); tv.does(does); PhoneForTest.local();
                ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get(); wait(who + " gevonden", new Ok() { public boolean yes() { return find("Mijn tablet: ") != null; } }); if (find("Mijn tablet: Nieuw") != null) { tap("Mijn tablet: Nieuw");
                    wait(who + " pincode", new Ok() { public boolean yes() { return pin != null && find("Op je tv staat") != null; } }); PhoneForTest.pin(a).setText(pin); } else fail(who + " was al gekoppeld");
                wait(who + " verbonden", new Ok() { public boolean yes() { return find("Verbonden") != null; } }); idle();
                final boolean jumps = !(" " + does + " ").contains(" arrows "); assertEquals(who, dex < 33, jumps); wait(who + " past zich aan", new Ok() { public boolean yes() { return (find("In andere apps springen") != null) == jumps; } });
                View pad = find("Pijltjes en OK"); touch(pad, 0, .5f, .5f, 0); touch(pad, 1, .5f, .5f, 50); wait(who + " OK", new Ok() { public boolean yes() { return cmd.contains("b ok"); } }); tv.language("de"); wait(who + " Duits", new Ok() { public boolean yes() { return find("Verbunden") != null; } });
                ac.pause().stop().destroy(); tv.stop(); idle(); done++;
            }
        } finally { Can.sdk = was; Can.second = second; dimattie123.vistryx.remote.PhoneForTest.sdk(phone); dimattie123.vistryx.link.Taal.set(ctx, "nl"); }
        assertEquals(55, done);
    }

    /** De taal gaat naar beide kanten mee, ook als ze zonder tablet gekozen is; die van het toestel blijft. */
    @Test public void languages() throws Exception {
        ctx = RuntimeEnvironment.getApplication(); dimattie123.vistryx.link.Taal.set(ctx, "nl"); String device = java.util.Locale.getDefault().toString() + ctx.getResources().getConfiguration().getLocales();
        st = new Store(ctx); Remote.resetPauseForTest(); tablet(); PhoneForTest.local(); ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get();
        wait("tablet", new Ok() { public boolean yes() { return find("Mijn tablet: Nieuw") != null; } }); tap("Mijn tablet: Nieuw");
        wait("pincode", new Ok() { public boolean yes() { return pin != null && find("Op je tv staat") != null; } }); PhoneForTest.pin(a).setText(pin);
        wait("verbonden", new Ok() { public boolean yes() { return find("Verbonden") != null; } }); idle(); assertTrue(spoken.isEmpty());
        tv.language("en"); wait("Engels van de tablet", new Ok() { public boolean yes() { return find("Connected") != null && find("Mouse") != null; } }); assertTrue(spoken.isEmpty());
        ac.pause().stop(); idle(); ac.restart().resume(); final int j = joined; wait("terug", new Ok() { public boolean yes() { return joined > j || find("Connected") != null; } });
        // op de gsm gekozen, met verbinding
        tap("Settings"); language(2); wait("Frans naar de tablet", new Ok() { public boolean yes() { return spoken.toString().equals("[fr]"); } }); assertNotNull(find("Paramètres"));
        wait("wens vervuld", new Ok() { public boolean yes() { return !ctx.getSharedPreferences("remote", 0).getBoolean("taalwens", true); } });
        // zonder verbinding gekozen: de tablet volgt bij het verbinden, ook al zegt hij eerst zijn eigen taal
        tv.stop(); final int w = joined; idle(); language(3); assertNotNull(find("Ajustes")); assertTrue(ctx.getSharedPreferences("remote", 0).getBoolean("taalwens", false));
        a.onBackPressed(); idle(); spoken.clear(); tablet(); tv.language("fr"); dimattie123.vistryx.link.Taal.set(ctx, "es");
        for (int i = 0; i < 40 && joined == w; i++) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1)); Thread.sleep(50); }
        wait("Spaans naar de tablet", new Ok() { public boolean yes() { return spoken.toString().equals("[es]") && !ctx.getSharedPreferences("remote", 0).getBoolean("taalwens", true); } });
        assertEquals("es", dimattie123.vistryx.link.Taal.code()); assertEquals(device, java.util.Locale.getDefault().toString() + ctx.getResources().getConfiguration().getLocales());
        dimattie123.vistryx.link.Taal.set(ctx, "nl"); ac.pause().stop().destroy(); tv.stop();
    }

    @Test public void wholeRoute() throws Exception {
        ctx = RuntimeEnvironment.getApplication(); st = new Store(ctx); Remote.resetPauseForTest(); tablet(); PhoneForTest.local();
        ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get();
        wait("tablet gevonden, met naam", new Ok() { public boolean yes() { return find("Mijn tablet: Nieuw") != null; } });
        shot("p1-lijst");
        tap("Mijn tablet: Nieuw");
        wait("pincode", new Ok() { public boolean yes() { return pin != null && find("Op je tv staat") != null; } }); shot("p2-pincode");
        PhoneForTest.pin(a).setText("00000" + (pin.endsWith("1") ? "2" : "1"));
        wait("fout", new Ok() { public boolean yes() { return find("Die pincode klopt niet") != null; } });
        PhoneForTest.pin(a).setText(pin);
        wait("verbonden", new Ok() { public boolean yes() { return find("Verbonden") != null; } }); idle(); shot("p3-knoppen");
        assertNull(find("Scherm"));                                                   // geen beeld in de testversie
        View pad = find("Pijltjes en OK");
        touch(pad, 0, .5f, .15f, 0); touch(pad, 1, .5f, .15f, 50); touch(pad, 0, .5f, .5f, 100); touch(pad, 1, .5f, .5f, 150); tap("Terug"); tap("Startscherm"); tap("Luider");
        a.onKeyDown(KeyEvent.KEYCODE_VOLUME_DOWN, new KeyEvent(0, KeyEvent.KEYCODE_VOLUME_DOWN));
        wait("knoppen", new Ok() { public boolean yes() { return cmd.size() == 6; } });
        assertEquals("[b up, b ok, b back, b home, b volup, b voldown]", cmd.toString()); cmd.clear();
        tap("Muis"); shot("p4-muis"); View m = find("Muismat");
        touch(m, 0, .5f, .5f, 0); touch(m, 1, .5f, .5f, 60); touch(m, 0, .5f, .5f, 1000); touch(m, 2, .7f, .5f, 1030); touch(m, 1, .7f, .5f, 1060);
        wait("muis", new Ok() { public boolean yes() { return cmd.size() >= 2; } }); assertEquals("c", cmd.get(0)); assertTrue(cmd.get(1).startsWith("m 0.")); cmd.clear();
        // typen, met autocorrectie
        tv.field(1); wait("typen", new Ok() { public boolean yes() { return find("Typen op de tv") != null; } });
        android.widget.EditText e = PhoneForTest.input(a); e.setText("vrt"); e.setText("vrt nws"); e.setText("VRT"); shot("p5-typen");
        wait("tekst", new Ok() { public boolean yes() { return cmd.size() == 3; } }); assertEquals("[t 0 vrt, t 0  nws, t 7 VRT]", cmd.toString()); cmd.clear();
        tv.field(3); wait("wachtwoord", new Ok() { public boolean yes() { return find("Wachtwoord op de tv") != null; } });
        assertEquals("", PhoneForTest.input(a).getText().toString()); tv.field(0);
        // snelknoppen
        tap("Apps"); wait("vraag", new Ok() { public boolean yes() { return cmd.contains("q"); } });
        List<byte[]> tiles = new ArrayList<byte[]>(); int[] col = {0xFFB20710, 0xFF0B3BA8, 0xFF1DB954}; String[] nm = {"Netflix", "Disney+", "Spotify"};
        for (int i = 0; i < 3; i++) {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); java.io.DataOutputStream d = new java.io.DataOutputStream(o);
            d.writeUTF("t." + i + "/.Main"); d.writeUTF(nm[i]); Bitmap b = Bitmap.createBitmap(360, 202, Bitmap.Config.ARGB_8888); b.eraseColor(col[i]);
            b.compress(Bitmap.CompressFormat.JPEG, 85, o); tiles.add(o.toByteArray());
        }
        tv.apps(tiles); wait("tegels", new Ok() { public boolean yes() { return find("Spotify openen") != null; } }); idle(); shot("p8-apps");
        cmd.clear(); tap("Disney+ openen"); wait("open", new Ok() { public boolean yes() { return cmd.contains("g t.1/.Main"); } });
        // zelf kiezen
        cmd.clear(); tap("Apps kiezen"); wait("lijst gevraagd", new Ok() { public boolean yes() { return cmd.contains("list"); } }); assertNotNull(find("Apps laden"));
        StringBuilder many = new StringBuilder("choice 0\n1 t.0/.Main Netflix\n1 t.1/.Main Disney+\n1 t.2/.Main Spotify"); for (String n : new String[] {"Bestanden", "Chrome", "Een app met een heel erg lange naam die niet past", "Gmail", "Kodi", "Rekenmachine", "Stremio", "VRT MAX", "YouTube"}) many.append("\n0 t.").append(n.split(" ")[0]).append("/.Main ").append(n);
        tv.tellAll(many.toString()); wait("keuzelijst", new Ok() { public boolean yes() { return find("Kodi, niet gekozen") != null; } });
        assertNotNull(find("Netflix, gekozen")); assertNull(find("Zelfde apps"));
        for (int i = 0; i < 3; i++) { java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); java.io.DataOutputStream d = new java.io.DataOutputStream(o); d.writeUTF("?t." + i + "/.Main"); d.writeUTF(nm[i]); Bitmap b = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888); b.eraseColor(col[i]); b.compress(Bitmap.CompressFormat.JPEG, 85, o); tv.apps(Collections.singletonList(o.toByteArray())); }
        cmd.clear(); tap("Kodi, niet"); tap("Disney+, gekozen"); wait("keuze", new Ok() { public boolean yes() { return cmd.size() == 2; } }); assertEquals("[choose t.0/.Main t.1/.Main t.2/.Main t.Kodi/.Main, choose t.0/.Main t.2/.Main t.Kodi/.Main]", cmd.toString());
        assertNotNull(find("Disney+, niet gekozen")); assertNotNull(find("Zelfde apps")); idle(); shot("s1-kiezen"); cmd.clear(); tap("Zelfde apps"); wait("volgen", new Ok() { public boolean yes() { return cmd.contains("follow"); } });
        cmd.clear(); tap("Klaar"); wait("terug naar Apps", new Ok() { public boolean yes() { return cmd.contains("q"); } }); assertNotNull(find("Spotify openen")); shot("s2-apps");
        tv.apps(new ArrayList<byte[]>()); wait("leeg", new Ok() { public boolean yes() { return find("Hier komen") != null; } }); cmd.clear();
        // volumeknoppen uit en aan
        tap("Knoppen"); cmd.clear();
        KeyEvent vk = new KeyEvent(0, KeyEvent.KEYCODE_VOLUME_UP); tap("Instellingen"); shot("t2-instellingen"); assertNotNull(find("Volumeknoppen: Aan")); tap("Volumeknoppen"); tap("Terug"); cmd.clear();
        assertFalse(a.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, vk)); tap("Instellingen"); tap("Volumeknoppen"); tap("Terug"); assertTrue(a.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, vk)); wait("volume", new Ok() { public boolean yes() { return cmd.contains("b volup"); } }); cmd.remove("q"); assertEquals("[b volup]", cmd.toString()); cmd.clear();
        // delen naar tv: verbonden, vanuit de instellingen, en terwijl de app dicht was
        String yt = "https://youtu.be/dQw4w9WgXcQ?si=a_B-1"; ac.newIntent(share("Kijk eens: " + yt)); wait("link", new Ok() { public boolean yes() { return cmd.size() > 0; } }); assertEquals("[open " + yt + "]", cmd.toString()); cmd.clear();
        ac.newIntent(share("https://voorbeeld.be/x")); idle(); assertEquals("Je kan enkel een YouTube-link naar je tv sturen.", org.robolectric.shadows.ShadowToast.getTextOfLatestToast()); assertTrue(cmd.isEmpty());
        tap("Instellingen"); ac.newIntent(share("http://WWW.youtube.com/watch?v=abc&t=5")); wait("link 2", new Ok() { public boolean yes() { return cmd.size() > 0; } }); assertEquals("open https://www.youtube.com/watch?v=abc&t=5", cmd.get(0)); assertNotNull(find("Verbonden")); cmd.clear();
        ac.pause().stop(); idle(); ac.newIntent(share(yt)); ac.restart().resume(); wait("link 3", new Ok() { public boolean yes() { return cmd.contains("open " + yt); } }); cmd.clear();
        // de tegel verbindt meteen, ook als je zelf naar de lijst ging
        tap("Toestellen"); assertNull(find("Verbonden")); ac.newIntent(new android.content.Intent("dimattie123.vistryx.remote.OPEN")); wait("tegel", new Ok() { public boolean yes() { return find("Verbonden") != null; } }); assertTrue(cmd.isEmpty()); cmd.clear();
        // app naar de achtergrond en terug, en helemaal opnieuw
        for (int i = 0; i < 5; i++) {
            final int was = joined; ac.pause().stop(); idle();
            long t = System.nanoTime(); ac.restart().resume();
            wait("terug", new Ok() { public boolean yes() { return joined > was && find("Verbonden") != null; } });
            System.out.println("opnieuw verbonden na ms: " + (System.nanoTime() - t) / 1000000);
        }
        final int was = joined; ac.pause().stop().destroy(); ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get();
        wait("nieuwe start", new Ok() { public boolean yes() { return joined > was && find("Verbonden") != null; } });
        // DeX stopt: de app blijft bruikbaar en komt vanzelf terug
        tv.stop(); wait("weg", new Ok() { public boolean yes() { return find("Verbinden met") != null; } });
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(8));
        wait("uitleg", new Ok() { public boolean yes() { return find("Mijn tablet antwoordt niet") != null; } }); shot("p7-weg");
        tablet(); final int w2 = joined; wait("weer daar", new Ok() { public boolean yes() { return joined > w2 && find("Verbonden") != null; } });
        // bijwerken: vragen, toestemming van Android, bestand, bevestiging van Android
        final byte[] apk = new byte[90000]; new Random(1).nextBytes(apk); Remote.apkForTest = apk;
        final android.content.pm.PackageInstaller pi = a.getPackageManager().getPackageInstaller(); final List<String> made = new ArrayList<String>();
        pi.registerSessionCallback(new android.content.pm.PackageInstaller.SessionCallback() {
            public void onCreated(int id) { made.add(pi.getSessionInfo(id).getAppPackageName()); }
            public void onBadgingChanged(int id) {} public void onActiveChanged(int id, boolean b) {} public void onProgressChanged(int id, float f) {} public void onFinished(int id, boolean ok) { made.add("klaar " + ok); }
        }, new Handler(Looper.getMainLooper()));
        tv.tellAll("newer 1.1"); wait("vraag", new Ok() { public boolean yes() { return dialog() != null; } }); android.app.AlertDialog q = dialog();
        View dv = q.getWindow().getDecorView(); Bitmap db = Bitmap.createBitmap(Math.max(1, dv.getWidth()), Math.max(1, dv.getHeight()), Bitmap.Config.ARGB_8888); dv.draw(new Canvas(db));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/q6-bijwerken.png")) { db.compress(Bitmap.CompressFormat.PNG, 100, o); }
        while (shadowOf(ctx).getNextStartedActivity() != null) { }
        q.getButton(-1).performClick(); idle(); android.content.Intent al = shadowOf(ctx).getNextStartedActivity();
        assertEquals("android.settings.MANAGE_UNKNOWN_APP_SOURCES", al.getAction()); assertEquals("package:dimattie123.vistryx.remote", al.getDataString()); assertTrue(made.isEmpty());
        final int w3 = joined; ac.pause().stop(); idle(); shadowOf(ctx.getPackageManager()).setCanRequestPackageInstalls(true); ac.restart().resume();
        wait("terug", new Ok() { public boolean yes() { return joined > w3 && find("Verbonden") != null; } });
        tv.tellAll("newer 1.1"); wait("sessie", new Ok() { public boolean yes() { return made.size() > 0; } }); idle();
        assertEquals("dimattie123.vistryx.remote", made.get(0)); final int had = made.size();
        if (dialog() != null) dialog().dismiss(); up().clear().commit(); // de nagemaakte installatie antwoordt meteen, zonder status
        ac.pause(); // het venster van Android komt ervoor
        while (shadowOf(ctx).getNextStartedActivity() != null) { }
        new Updater().onReceive(ctx, new android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_PENDING_USER_ACTION).putExtra(android.content.Intent.EXTRA_INTENT, new android.content.Intent("bevestig")));
        assertEquals("bevestig", shadowOf(ctx).getNextStartedActivity().getAction());
        tv.tellAll("newer 1.1"); idle(); idle(); assertNull(dialog()); assertEquals(had, made.size());
        // de afloop altijd tonen: tegengehouden, geen antwoord, te weinig plaats, gelukt
        final long mine = ctx.getPackageManager().getPackageInfo("dimattie123.vistryx.remote", 0).versionCode; ac.resume();
        up().putLong("van", mine).commit();
        new Updater().onReceive(ctx, new android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_FAILURE_ABORTED)); idle();
        assertTrue(message(dialog()).contains("Auto Blocker")); final int m0 = made.size(); dialog().getButton(-1).performClick(); // Opnieuw
        wait("opnieuw", new Ok() { public boolean yes() { return made.size() > m0; } }); idle(); if (dialog() != null) dialog().dismiss(); up().clear().putLong("van", mine).commit(); ac.pause(); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(30)); assertNull(dialog());
        ac.resume(); idle(); assertNull(dialog()); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11)); assertTrue(message(dialog()).contains("Auto Blocker")); dialog().getButton(-2).performClick(); idle();
        ac.pause().resume(); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(11)); assertNull(dialog()); // één keer
        up().putLong("van", mine).commit(); ac.pause();
        new Updater().onReceive(ctx, new android.content.Intent().putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS, android.content.pm.PackageInstaller.STATUS_FAILURE_STORAGE)); assertNull(dialog());
        ac.resume(); idle(); assertTrue(message(dialog()).contains("opslagruimte")); dialog().getButton(-2).performClick(); idle();
        up().putLong("van", mine - 1).commit(); ac.pause().resume(); idle(); assertTrue(message(dialog()).contains("Je gebruikt nu")); dialog().getButton(-1).performClick(); idle();
        final Ok back = new Ok() { public boolean yes() { return find("Verbonden") != null; } }; wait("nog verbonden", back); Remote.apkForTest = null;   // niet blijven vragen
        // op de tablet vergeten
        tv.forget(st.phones().get(0)[0]); wait("melding", new Ok() { public boolean yes() { return dialog() != null; } }); assertNull(pin); dialog().getButton(-1).performClick(); wait("nieuwe pincode", new Ok() { public boolean yes() { return pin != null && find("Op je tv staat") != null; } });
        tap("Annuleren"); wait("lijst", new Ok() { public boolean yes() { return find("Zelf een adres") != null && pin == null; } });
        ac.pause().stop().destroy(); tv.stop();
    }

    @Test public void simulation() throws Exception {
        ctx = RuntimeEnvironment.getApplication(); ac = Robolectric.buildActivity(RemoteActivity.class).setup(); a = ac.get(); idle();
        assertNotNull(find("Testversie test-13 · werkt enkel met de testversie van VISTRYX TV")); shot("p0-start"); tap("Instellingen"); assertNotNull(find("VISTRYX TV Remote, gemaakt door DiMattie123")); assertNotNull(find("Werkt enkel met de testversie van VISTRYX TV. Geen product van Samsung")); assertNull(find("Schermmodus")); assertNull(find("Updatelog")); shot("p9-instellingen"); assertNotNull(find("Trillen bij aanraken: Aan"));
        tap("Thema"); android.widget.ListView lv = dialog().getListView(); lv.performItemClick(lv.getAdapter().getView(1, null, lv), 1, 1); idle(); assertNotNull(find("Thema: Licht")); shot("r2-licht");
        tap("Simulatiemodus"); shot("r3-licht-knoppen"); tap("Muis"); shot("r4-licht-muis"); tap("Apps"); shot("r5-licht-apps"); a.onBackPressed(); idle();
        tap("Thema"); lv = dialog().getListView(); lv.performItemClick(lv.getAdapter().getView(0, null, lv), 0, 0); idle(); assertNotNull(find("Thema: Donker"));
        tap("Simulatiemodus"); assertNull(find("Scherm")); tap("Instellingen"); assertNull(find("Simulatiemodus")); tap("Terug");
        assertNotNull(find("Simulatie, niet verbonden")); shot("q1-knoppen");
        View pad = find("Pijltjes en OK"); touch(pad, 0, .85f, .5f, 0); touch(pad, 1, .85f, .5f, 50); idle(); assertNotNull(find("Simulatie: Rechts"));
        for (String b : new String[] {"Terug", "Startscherm", "Vorige", "Afspelen", "Volgende", "Zachter", "Dempen", "Luider"}) { tap(b); assertNotNull(b, find("Simulatie: ")); }
        a.onKeyDown(KeyEvent.KEYCODE_VOLUME_UP, new KeyEvent(0, KeyEvent.KEYCODE_VOLUME_UP)); assertNotNull(find("Simulatie: Volume 55%"));
        tap("Muis"); View m = find("Muismat"); touch(m, 0, .5f, .5f, 0); touch(m, 2, .7f, .5f, 30); touch(m, 1, .7f, .5f, 60); assertNotNull(find("Simulatie: Muis"));
        tap("Typen"); PhoneForTest.input(a).setText("vrt nws"); assertNotNull(find("Simulatie: Typen"));
        
        tap("Apps"); shot("q4-apps"); tap("Muziek openen"); assertNotNull(find("Simulatie: Muziek"));
        tap("Apps kiezen"); assertNotNull(find("Muziek, gekozen")); assertNull(find("Zelfde apps")); tap("Muziek, gekozen"); tap("Films, gekozen"); tap("Muziek, niet gekozen"); shot("s3-simulatie"); a.onBackPressed(); idle(); assertNull(find("Films openen")); assertNotNull(find("Muziek openen")); assertNotNull(find("Voorbeeld-tv"));
        tap("Apps kiezen"); tap("Zelfde apps"); assertNotNull(find("Films, gekozen")); assertNull(find("Zelfde apps")); tap("Klaar"); assertNotNull(find("Films openen"));
        ac.pause().stop(); idle(); ac.restart().resume(); idle(); assertNotNull(find("Voorbeeld-tv"));  // andere app en terug
        a.onBackPressed(); idle(); assertNotNull(find("Simulatiemodus")); tap("Terug"); assertNotNull(find("Zelf een adres"));
        // trillen: aan, uit en weer aan
        for (int want : new int[] {3, -1, 3}) {
            tap("Instellingen"); if (find("Trillen bij aanraken: " + (want == 3 ? "Aan" : "Uit")) == null) tap("Trillen bij aanraken"); assertNotNull(find("Trillen bij aanraken: " + (want == 3 ? "Aan" : "Uit")));
            tap("Simulatiemodus"); for (String n : new String[] {"Pijltjes en OK", "Startscherm", "Muis"}) { View v = find(n); touch(v, 0, .5f, .5f, 0); assertEquals(n, want, shadowOf(v).lastHapticFeedbackPerformed()); touch(v, 3, .5f, .5f, 50); idle(); }
            tap("Muis"); View v = find("Muismat"); touch(v, 0, .5f, .5f, 0); assertEquals(-1, shadowOf(v).lastHapticFeedbackPerformed()); touch(v, 1, .5f, .5f, 50); assertEquals(want, shadowOf(v).lastHapticFeedbackPerformed()); tap("Knoppen"); a.onBackPressed(); idle(); tap("Terug");
        }
        assertNull(find("Voorbeeld-tv")); assertEquals("", ctx.getSharedPreferences("remote", 0).getString("tablets", ""));  // niets bewaard
        ac.pause().stop().destroy();
    }


    @org.junit.Before public void dutch() { dimattie123.vistryx.link.Taal.set(RuntimeEnvironment.getApplication(), "nl"); }

    @Test public void addresses() {
        for (String s : new String[] {"192.168.0.25", " 10.0.0.4:8766 ", "172.20.1.1"}) assertTrue(s, PhoneForTest.address(s));
        for (String s : new String[] {"", "8.8.8.8", "192.168.0.300", "tablet", "192.168.0.1:99999", "172.32.0.1"}) assertFalse(s, PhoneForTest.address(s));
    }
}
