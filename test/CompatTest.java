// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.os.*;
import android.view.*;
import android.widget.TextView;
import java.lang.reflect.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

/** De ene app in een oudere versie en de andere in deze: test/compat.sh zet de klassen van beide versies klaar. Gebruikt enkel wat elke versie heeft. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "nl-rBE-w411dp-h891dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public class CompatTest {
    static final boolean NEW_PHONE = Boolean.getBoolean("nieuwegsm");
    android.app.Application ctx; Remote tv; Store st; ActivityController<? extends Activity> ac; Activity a; int joined; String pin; final List<String> cmd = new ArrayList<String>();
    interface Ok { boolean yes(); }
    static void idle(int ms) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms)); }
    void wait(String what, Ok o) throws Exception { long end = System.nanoTime() + 12000000000L; while (!o.yes()) { if (System.nanoTime() > end) { fail("Kwam niet: " + what + "; scherm: " + texts(a.getWindow().getDecorView())); } idle(10); Thread.sleep(10); } }
    static String texts(View v) { if (v.getVisibility() != View.VISIBLE) return ""; if (v instanceof TextView) return ((TextView) v).getText() + " | "; String s = ""; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) s += texts(((ViewGroup) v).getChildAt(i)); return s; }
    View find(View v, String s) {
        if (v.getVisibility() != View.VISIBLE) return null; if (v instanceof TextView && ((TextView) v).getText().toString().startsWith(s) || String.valueOf(v.getContentDescription()).startsWith(s)) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = find(((ViewGroup) v).getChildAt(i), s); if (f != null) return f; } return null;
    }
    View find(String s) { return find(a.getWindow().getDecorView(), s); }
    void tap(String s) { View v = find(s); assertNotNull(s + "; scherm: " + texts(a.getWindow().getDecorView()), v); while (!v.isClickable()) v = (View) v.getParent(); v.performClick(); idle(300); }

    void up(boolean paired) throws Exception {
        ctx = RuntimeEnvironment.getApplication(); st = new Store(ctx);
        Object host = java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {Remote.Host.class}, new InvocationHandler() {
            public Object invoke(Object p, Method m, Object[] x) { if (m.getName().equals("command")) cmd.add((String) x[0]); if (m.getName().equals("clients") && x[0] != null) joined++; if (m.getName().equals("pin")) pin = (String) x[1]; return null; }
        });
        Constructor<?> k = Remote.class.getDeclaredConstructors()[0]; k.setAccessible(true); tv = (Remote) k.newInstance(ctx, st, new Handler(Looper.getMainLooper()), host);
        Field f = Class.forName("be.dextv.remote.Finder").getDeclaredField("extra"); f.setAccessible(true); f.set(null, "127.0.0.1");
        if (paired) {
            Class<?> t = Class.forName("be.dextv.remote.Tablets"); Constructor<?> tc = t.getDeclaredConstructors()[0]; tc.setAccessible(true); Object ts = tc.newInstance(ctx); Method me = t.getDeclaredMethod("me"); me.setAccessible(true);
            String secret = be.dextv.link.Link.hex(be.dextv.link.Link.random(32)); st.savePhone((String) me.invoke(ts), secret, "Oude gsm");
            ctx.getSharedPreferences("remote", 0).edit().putString("tablets", st.tabletId() + " 127.0.0.1 " + tv.port() + " " + secret + " Tab").putBoolean("auto", true).commit();
        }
        ac = Robolectric.buildActivity(Class.forName("be.dextv.remote.RemoteActivity").asSubclass(Activity.class)).setup(); a = ac.get();
    }
    @After public void down() { ac.pause().stop().destroy(); tv.stop(); idle(100); }

    @Test public void alreadyPaired() throws Exception {
        up(true); wait("verbonden", new Ok() { public boolean yes() { return joined > 0 && find("Verbonden") != null; } }); assertNull(pin); idle(500);
        for (String b : new String[] {"Terug", "Startscherm", "Luider"}) tap(b); wait("knoppen", new Ok() { public boolean yes() { return cmd.size() == 3; } }); assertEquals("[b back, b home, b volup]", cmd.toString()); cmd.clear();
        tv.mirror(true); wait("Scherm", new Ok() { public boolean yes() { return find("Scherm") != null; } }); tap("Scherm"); wait("kijkt", new Ok() { public boolean yes() { return tv.watched(); } });
        tv.field(1); wait("typen", new Ok() { public boolean yes() { return find("Typen op de tv") != null; } }); tap("Apps"); tap("Muis"); tap("Knoppen");
        for (int i = 0; i < 3; i++) { final int was = joined; ac.pause().stop(); idle(100); ac.restart().resume(); wait("terug", new Ok() { public boolean yes() { return joined > was && find("Verbonden") != null; } }); }
        if (NEW_PHONE) {
            cmd.clear(); tap("Instellingen"); tap("Schermmodus"); idle(500); assertNotNull(find("Instellingen")); System.out.println("scherm: " + texts(a.getWindow().getDecorView())); tap("Terug"); wait("weer verbonden", new Ok() { public boolean yes() { return find("Verbonden") != null; } });
            Method ni = Activity.class.getDeclaredMethod("onNewIntent", android.content.Intent.class); ac.newIntent(new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, "https://youtu.be/abc")); idle(4500);
            assertEquals("Delen naar tv vraagt DeX TV 1.23 op je tablet.", ShadowToast.getTextOfLatestToast()); assertFalse(cmd.toString(), cmd.toString().contains("open"));
        } else {
            final android.app.Dialog[] d = {null}; tv.tellAll("newer 1.4"); wait("bijwerken", new Ok() { public boolean yes() { d[0] = ShadowDialog.getLatestDialog(); return d[0] != null && d[0].isShowing(); } });
            System.out.println("update: " + texts(d[0].getWindow().getDecorView())); ((android.app.AlertDialog) d[0]).getButton(-1).performClick(); idle(300);
        }
        assertNotNull(find("Verbonden"));
    }
}
