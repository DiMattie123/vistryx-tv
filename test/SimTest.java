// Gemaakt door DiMattie123 · © 2026
package be.dextv.launcher;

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

/** De simulatie-app: elk toestel kiezen, en de drie echte schermen openen. Op een nieuwe en op een oude gsm. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = {34, 26}, qualifiers = "nl-rBE-w411dp-h891dp-port-xxhdpi")
public class SimTest {
    void idle() { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400)); }
    void shot(Activity a, String name) throws Exception {
        View d = a.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/sim-" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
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

    @Test public void everyDevice() throws Exception {
        assertTrue(RuntimeEnvironment.getApplication() instanceof SimApp); be.dextv.link.Taal.set(RuntimeEnvironment.getApplication(), "nl");
        SimActivity a = Robolectric.buildActivity(SimActivity.class).setup().get(); idle(); shot(a, "keuze");
        int was = SimApp.dex(a);
        for (int n = 0; n < SimApp.DEX.length; n++) {
            SimApp.Device d = SimApp.DEX[n]; pick(a, SimApp.DEX[was].toString(), n); was = n; int old = SimApp.phone(a); pick(a, SimApp.PHONES[old].toString(), n % 4);
            assertEquals(d.sdk, Can.sdk); String t = all(a); assertTrue(t, t.contains("Wat werkt op " + d)); assertEquals(d.sdk < 34, t.contains("✕  Joystick als muis"));
            // de drie schermen
            tap(a, "Instellen en toestemmingen"); Intent i = shadowOf(a).getNextStartedActivity(); assertEquals(SetupActivity.class.getName(), i.getComponent().getClassName());
            ActivityController<SetupActivity> sc = Robolectric.buildActivity(SetupActivity.class).setup(); idle(); t = all(sc.get()); assertEquals(t, d.sdk < 30 && d.second, t.contains("Weergeven over andere apps  ✓")); if (n % 3 == 0) shot(sc.get(), "instellen-" + d.sdk); sc.pause().stop().destroy();
            tap(a, "Afstandsbediening bekijken"); assertEquals("be.dextv.remote.RemoteActivity", shadowOf(a).getNextStartedActivity().getComponent().getClassName());
            ActivityController<be.dextv.remote.RemoteActivity> rc = Robolectric.buildActivity(be.dextv.remote.RemoteActivity.class).setup(); be.dextv.remote.RemoteActivity r = rc.get(); idle(); t = all(r);
            assertTrue(t, t.contains(d.name)); assertEquals(t, d.sdk < 33, t.contains("springen de pijltjes van knop naar knop")); if (n % 3 == 0) shot(r, "remote-" + d.sdk);
            tap(r, "Muis"); assertEquals(d.sdk < 30 && d.second, all(r).contains("Slepen kan niet")); tap(r, "Knoppen"); tap(r, "Instellingen"); assertTrue(all(r).contains("Aangepast aan " + d.name + " met Android " + d.android)); tap(r, "Wat werkt er");
            String w = ((TextView) ((AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog()).findViewById(android.R.id.message)).getText().toString(); assertEquals(w, SimApp.PHONES[n % 4].sdk < 33, w.contains("Enkel de tegel")); tap(r, "Terug");
            r.onBackPressed(); assertTrue(r.isFinishing()); rc.pause().stop().destroy();
        }
        tap(a, "Dienst en toestemmingen: aan"); assertFalse(Can.simService); pick(a, SimApp.DEX[was].toString(), 3); ActivityController<SetupActivity> sc = Robolectric.buildActivity(SetupActivity.class).setup(); idle(); String t = all(sc.get());
        assertTrue(t, t.contains("Toestemming geven") && t.contains("Toegankelijkheid openen")); shot(sc.get(), "instellen-uit"); tap(sc.get(), "Toestemming geven"); assertNull(shadowOf(sc.get()).getNextStartedActivity()); assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().startsWith("Simulatie"));
        assertNull("geen toestemmingen", a.getPackageManager().getPackageInfo(a.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions);
    }

    /** Het tv-scherm met alle instellingen, op een oud en een nieuw toestel; er mag niets buiten de app openen. */
    @Test @Config(qualifiers = "nl-rBE-w891dp-h411dp-land-xxhdpi") public void tvScreen() throws Exception {
        android.content.Context c = RuntimeEnvironment.getApplication(); be.dextv.link.Taal.set(c, "nl"); new Store(c).intro(0); new Store(c).noticeSeen(true);
        for (int n : new int[] {0, 3, 9}) {
            SimApp.prefs(c).edit().putInt("dex", n).commit(); SimApp.apply(c); TvTest t = new TvTest(); t.ctx = RuntimeEnvironment.getApplication(); t.app("Netflix", "t.netflix", -1, 0xFFB20710); t.app("Chrome", "t.chrome", -1, 0xFF3367D6); t.start();
            t.key(KeyEvent.KEYCODE_ENTER); Intent s = t.started(); assertNull(String.valueOf(s), s);
            t.walk(new Runnable() { @Override public void run() { } }); while ((s = t.started()) != null) fail("" + s);
            t.menu().main(8); idle(); shot(t.a, "tv-" + SimApp.DEX[n].sdk); t.ac.pause().stop().destroy();
        }
    }
}
