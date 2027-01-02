// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.os.Looper;
import android.view.*;
import android.widget.TextView;
import java.io.FileOutputStream;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;

/** The simulation app: choose every device, and open the three real screens. On every Android version. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = {26, 29, 31, 33, 34, 35, 36, 37}, qualifiers = "nl-rBE-w411dp-h891dp-port-xxhdpi")
public class SimulatorTest {
    void idle() { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400)); }
    void shot(Activity a, String name) throws Exception {
        View d = a.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("test/out/shots/sim-" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
    static View find(View v, String s) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(s) || String.valueOf(v.getContentDescription()).startsWith(s)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = find(((ViewGroup) v).getChildAt(i), s); if (f != null) return f; }
        return null;
    }
    void tap(Activity a, String s) { View v = find(a.getWindow().getDecorView(), s); assertNotNull(s, v); while (!v.hasOnClickListeners()) v = (View) v.getParent(); v.performClick(); idle(); }
    void pick(Activity a, String card, int n) {
        tap(a, card); AlertDialog d = (AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog(); android.widget.ListView l = d.getListView(); l.performItemClick(l.getAdapter().getView(n, null, l), n, n); idle();
    }
    static String all(Activity a) { Set<String> s = new LinkedHashSet<String>(); every(a.getWindow().getDecorView(), s); return s.toString(); }
    static void every(View v, Set<String> s) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof TextView) s.add(((TextView) v).getText().toString()); if (v.getContentDescription() != null) s.add(v.getContentDescription().toString());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) every(((ViewGroup) v).getChildAt(i), s);
    }

    /** A real phone refuses this without the permission for the network state; Robolectric simply allows it. */
    @Implements(android.net.ConnectivityManager.class) public static class Strict extends org.robolectric.shadows.ShadowConnectivityManager {
        static SecurityException no() { return new SecurityException("ConnectivityService: requires android.permission.ACCESS_NETWORK_STATE"); }
        @Implementation protected android.net.Network getActiveNetwork() { throw no(); }
        @Implementation protected android.net.Network[] getAllNetworks() { throw no(); }
        @Implementation protected android.net.NetworkInfo getActiveNetworkInfo() { throw no(); }
        @Implementation protected android.net.NetworkCapabilities getNetworkCapabilities(android.net.Network n) { throw no(); }
        @Implementation protected android.net.LinkProperties getLinkProperties(android.net.Network n) { throw no(); }
    }

    /** With a finger on the gear, as on a phone. */
    @Test @Config(shadows = Strict.class, qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void gear() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); dimattie123.vistryx.link.Language.set(c, "nl"); new Store(c).intro(0); new Store(c).noticeSeen(true);
        TvTest t = new TvTest(); t.ctx = RuntimeEnvironment.getApplication(); t.app("Chrome", "t.chrome", -1, 0xFF3367D6); t.start();
        View v = find(t.a.getWindow().getDecorView(), "Instellingen"); int[] at = new int[2]; v.getLocationInWindow(at); long now = android.os.SystemClock.uptimeMillis();
        for (int act : new int[] {MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP}) { MotionEvent e = MotionEvent.obtain(now, now + 60 * act, act, at[0] + v.getWidth() / 2f, at[1] + v.getHeight() / 2f, 0); e.setSource(InputDevice.SOURCE_TOUCHSCREEN); t.a.dispatchTouchEvent(e); idle(); }
        assertTrue("venster open", t.a.overlayForTest()); String s = all(t.a); assertTrue(s, s.contains("Wifi-netwerk kiezen") && s.contains("Verbonden via wifi")); shot(t.a, "tandwiel");
        t.ac.pause().stop().destroy();
        // and the gear of the remote, with every line behind it
        dimattie123.vistryx.remote.RemoteActivity r = Robolectric.buildActivity(dimattie123.vistryx.remote.RemoteActivity.class).setup().get(); idle(); tap(r, "Instellingen"); assertTrue(all(r).contains("Trillen bij aanraken")); shot(r, "remote-instellingen");
        for (String x : new String[] {"Volumeknoppen", "Tegel in snelle", "Trillen", "Taal van de app", "Thema", "Wat werkt er", "Licenties"}) { tap(r, x); android.app.Dialog d = org.robolectric.shadows.ShadowDialog.getLatestDialog(); if (d != null) d.dismiss(); idle(); }
        tap(r, "Terug"); for (String x : new String[] {"Muis", "Apps", "Knoppen"}) tap(r, x);
    }

    @Test public void firstLanguage() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); TvTest.fresh(c); SimActivity a = Robolectric.buildActivity(SimActivity.class).setup().get(); idle(); assertNotNull(find(a.getWindow().getDecorView(), "VISTRYX TV Simulation"));
        AlertDialog q = (AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog(); android.widget.ListView l = q.getListView(); assertEquals(5, l.getAdapter().getCount()); l.performItemClick(l.getAdapter().getView(4, null, l), 4, 4); q.getButton(-1).performClick(); idle();
        assertEquals("de", dimattie123.vistryx.link.Language.code()); assertTrue(all(a), all(a).contains("Gerät mit DeX")); shot(a, "duits");
    }

    @Test public void everyDevice() throws Exception {
        assertTrue(RuntimeEnvironment.getApplication() instanceof SimApp); dimattie123.vistryx.link.Language.set(RuntimeEnvironment.getApplication(), "nl");
        SimActivity a = Robolectric.buildActivity(SimActivity.class).setup().get(); idle(); shot(a, "keuze");
        tap(a, "Licenties"); String lic = ((TextView) ((AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog()).findViewById(android.R.id.message)).getText().toString(); for (String[] c : About.credits()) assertTrue(c[1], lic.contains(c[0] + c[1])); assertFalse(lic.contains("[yyyy]")); assertTrue(lic.contains("END OF TERMS")); assertTrue(lic.contains(dimattie123.vistryx.link.AppLicense.NAME)); assertTrue(lic.contains("How to Apply These Terms")); org.robolectric.shadows.ShadowDialog.getLatestDialog().dismiss(); idle();
        int was = SimApp.dex(a);
        for (int n = 0; n < SimApp.DEX.length; n++) {
            SimApp.Device d = SimApp.DEX[n]; pick(a, SimApp.DEX[was].toString(), n); was = n; pick(a, "Bedient het toestel hierboven", n % SimApp.PHONES.length);
            assertEquals(d.sdk, Can.sdk); String t = all(a); assertTrue(t, t.contains("Wat werkt op " + d)); assertEquals(d.sdk < 34, t.contains("✕  Joystick als muis"));
            // the three screens
            tap(a, "Instellen en toestemmingen"); Intent i = shadowOf(a).getNextStartedActivity(); assertEquals(SetupActivity.class.getName(), i.getComponent().getClassName());
            ActivityController<SetupActivity> sc = Robolectric.buildActivity(SetupActivity.class).setup(); idle(); t = all(sc.get()); assertEquals(t, d.sdk < 30 && d.second, t.contains("Weergeven over andere apps  ✓")); if (n % 3 == 0) shot(sc.get(), "instellen-" + d.sdk); sc.pause().stop().destroy();
            tap(a, "Afstandsbediening bekijken"); assertEquals("dimattie123.vistryx.remote.RemoteActivity", shadowOf(a).getNextStartedActivity().getComponent().getClassName());
            ActivityController<dimattie123.vistryx.remote.RemoteActivity> rc = Robolectric.buildActivity(dimattie123.vistryx.remote.RemoteActivity.class).setup(); dimattie123.vistryx.remote.RemoteActivity r = rc.get(); idle(); t = all(r);
            assertTrue(t, t.contains(d.name)); assertEquals(t, d.sdk < 33, t.contains("springen de pijltjes van knop naar knop")); if (n % 3 == 0) shot(r, "remote-" + d.sdk);
            tap(r, "Muis"); assertEquals(d.sdk < 30 && d.second, all(r).contains("Slepen kan niet")); tap(r, "Knoppen"); tap(r, "Instellingen"); assertTrue(all(r).contains("Aangepast aan " + d.name + " met Android " + d.android)); tap(r, "Wat werkt er");
            String w = ((TextView) ((AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog()).findViewById(android.R.id.message)).getText().toString(); assertEquals(w, SimApp.PHONES[n % SimApp.PHONES.length].sdk < 33, w.contains("Enkel de tegel")); tap(r, "Terug");
            r.onBackPressed(); assertTrue(r.isFinishing()); rc.pause().stop().destroy();
        }
        tap(a, "Dienst en toestemmingen: aan"); assertFalse(Can.simService); pick(a, SimApp.DEX[was].toString(), 3); ActivityController<SetupActivity> sc = Robolectric.buildActivity(SetupActivity.class).setup(); idle(); String t = all(sc.get());
        assertTrue(t, t.contains("Toestemming geven") && t.contains("Toegankelijkheid openen")); shot(sc.get(), "instellen-uit"); tap(sc.get(), "Toestemming geven"); assertNull(shadowOf(sc.get()).getNextStartedActivity()); assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().startsWith("Simulatie"));
        assertNull("geen toestemmingen", a.getPackageManager().getPackageInfo(a.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions);
    }

    /** The TV screen with all settings, on an old and a new device; nothing outside the app may open. */
    @Test @Config(shadows = Strict.class, qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void tvScreen() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); dimattie123.vistryx.link.Language.set(c, "nl"); new Store(c).intro(0); new Store(c).noticeSeen(true);
        for (int n : new int[] {0, 3, 9, 10}) {
            SimApp.prefs(c).edit().putInt("dex", n).commit(); SimApp.apply(c); TvTest t = new TvTest(); t.ctx = RuntimeEnvironment.getApplication(); t.app("Netflix", "t.netflix", -1, 0xFFB20710); t.app("Chrome", "t.chrome", -1, 0xFF3367D6); t.start();
            t.key(KeyEvent.KEYCODE_ENTER); Intent s = t.started(); assertNull(String.valueOf(s), s);
            t.walk(new Runnable() { @Override public void run() { } }); while ((s = t.started()) != null) fail("" + s);
            t.menu().main(8); idle(); shot(t.a, "tv-" + SimApp.DEX[n].sdk); t.ac.pause().stop().destroy();
        }
    }

    /** Every device in every language: the screens open, there is no Dutch left in them, and on the TV everything fits in its box. */
    void all(int from, int to) throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); new Store(c).intro(0); new Store(c).noticeSeen(true); int done = 0;
        for (int n = from; n < to; n++) for (String code : dimattie123.vistryx.link.Language.CODES) {
            SimApp.prefs(c).edit().putInt("dex", n).putInt("phone", n % SimApp.PHONES.length).commit(); SimApp.apply(c); dimattie123.vistryx.link.Language.set(c, code); String who = SimApp.DEX[n] + " " + code;
            ActivityController<SetupActivity> sc = Robolectric.buildActivity(SetupActivity.class).setup(); idle(); check(who + " instellen", code, "setup.title", sc.get()); sc.pause().stop().destroy();
            ActivityController<dimattie123.vistryx.remote.RemoteActivity> rc = Robolectric.buildActivity(dimattie123.vistryx.remote.RemoteActivity.class).setup(); idle(); check(who + " remote", code, null, rc.get()); rc.pause().stop().destroy();
            TvTest t = new TvTest(); t.ctx = RuntimeEnvironment.getApplication(); t.app("Netflix", "t.netflix", -1, 0xFFB20710); t.app("Chrome", "t.chrome", -1, 0xFF3367D6); t.start(); Set<String> cut = new TreeSet<String>(); View root = t.a.getWindow().getDecorView();
            check(who + " tv", code, "home.forYou", t.a); TvTest.cut(root, cut); for (int s = 0; s < SettingsMenu.SECTIONS.length; s++) { t.menu().main(s); idle(); TvTest.cut(root, cut); check(who + " rubriek " + s, code, SettingsMenu.SECTIONS[s], t.a); }
            assertTrue(who + " afgekapt: " + cut, cut.isEmpty()); t.ac.pause().stop().destroy(); done++;
        }
        assertEquals((to - from) * 5, done);
    }
    static void check(String who, String code, String key, Activity a) {
        String s = all(a); assertTrue(who, s.length() > 20); if (key != null) assertTrue(who + ": " + s, s.contains(dimattie123.vistryx.link.Language.t(key)));
        if (!code.equals("nl")) for (String w : new String[] {" het ", " een ", " niet ", " wordt ", " jouw ", " toestel "}) assertFalse(who + ": " + s, s.contains(w));
    }
    @Test @Config(shadows = Strict.class, qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void languagesOldest() throws Exception { all(0, 3); }
    @Test @Config(shadows = Strict.class, qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void languagesMiddle() throws Exception { all(3, 6); }
    @Test @Config(shadows = Strict.class, qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void languagesNewest() throws Exception { all(6, 9); }
    @Test @Config(shadows = Strict.class, qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void languagesS26() throws Exception { all(9, SimApp.DEX.length); }

    /** After updating from beta-22 or older: the chosen devices are still there. */
    @Test public void keepsOldSettings() {
        android.content.Context c = RuntimeEnvironment.getApplication(); SimApp.prefs(c).edit().clear().commit(); c.getSharedPreferences("simulatie", 0).edit().putInt("dex", 3).putInt("gsm", 1).putBoolean("rechten", false).commit();
        for (int i = 0; i < 2; i++) { assertEquals(3, SimApp.dex(c)); assertEquals(1, SimApp.phone(c)); assertEquals("{dex=3, permissions=false, phone=1}", new java.util.TreeMap<String, Object>(SimApp.prefs(c).getAll()).toString()); assertTrue(c.getSharedPreferences("simulatie", 0).getAll().isEmpty()); }
        SimApp.prefs(c).edit().clear().commit(); SimApp.apply(c);
    }
}
