// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.display.DisplayManager;
import android.os.Looper;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import java.io.FileOutputStream;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = 34, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class TvTest {
    Application ctx;
    ActivityController<PreviewActivity> ac;
    TvActivity a;

    static class Letter extends Drawable {
        final String s; final int c; final boolean bg;
        Letter(String s, int c, boolean bg) { this.s = s; this.c = c; this.bg = bg; }
        public void draw(Canvas k) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); Rect b = getBounds();
            p.setColor(c);
            if (bg) { k.drawRect(b, p); return; }
            p.setTextSize(b.height() * .42f); p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
            k.drawText(s, b.exactCenterX(), b.exactCenterY() + b.height() * .15f, p);
        }
        public void setAlpha(int x) {} public void setColorFilter(ColorFilter f) {}
        public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    void app(String label, String pkg, int cat, int color) {
        ActivityInfo ai = new ActivityInfo();
        ai.packageName = pkg; ai.name = pkg + ".Main"; ai.exported = true; ai.nonLocalizedLabel = label;
        ai.applicationInfo = new ApplicationInfo();
        ai.applicationInfo.packageName = pkg; ai.applicationInfo.category = cat;
        ai.applicationInfo.nonLocalizedLabel = label;
        PackageInfo pi = new PackageInfo();
        pi.packageName = pkg; pi.applicationInfo = ai.applicationInfo; pi.activities = new ActivityInfo[] {ai};
        ShadowPackageManager pm = shadowOf(ctx.getPackageManager());
        pm.installPackage(pi);
        pm.addOrUpdateActivity(ai);
        ai.icon = 0x7f990001;
        ResolveInfo ri = new ResolveInfo(); ri.activityInfo = ai; ri.nonLocalizedLabel = label;
        pm.addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), ri);
        Drawable d = label.startsWith("K") ? new Letter(label.substring(0, 1), color, true)
            : new AdaptiveIconDrawable(new Letter("", color, true), new Letter(label.substring(0, 1), -1, false));
        pm.addDrawableResolution(pkg, ai.icon, d);
    }

    @Before public void up() throws Exception {
        for (String n : new String[] {"firstSignal", "lastSignal"}) { // de klok begint per test opnieuw
            java.lang.reflect.Field d = Dex.class.getDeclaredField(n); d.setAccessible(true); d.setLong(null, -12000);
        }
        TvActivity.lastResumed = TvActivity.lastLaunch = -100000; // de klok begint elke test opnieuw
        ShadowLog.stream = new java.io.PrintStream(System.out) {
            @Override public void println(String x) { if (x != null && x.contains("DexTV")) super.println(x); }
        };
        ctx = RuntimeEnvironment.getApplication(); be.dextv.link.Taal.set(ctx, "nl");
        int V = ApplicationInfo.CATEGORY_VIDEO, G = ApplicationInfo.CATEGORY_GAME, U = ApplicationInfo.CATEGORY_UNDEFINED;
        app("Netflix", "t.netflix", U, 0xFFB20710); app("YouTube", "t.yt", V, 0xFFE62117);
        app("VRT MAX", "t.vrt", U, 0xFF1C2B8C); app("VTM GO", "t.vtm", U, 0xFFD6336C);
        app("Disney+", "t.disney", V, 0xFF0B3BA8); app("Spotify", "t.spot", ApplicationInfo.CATEGORY_AUDIO, 0xFF1DB954);
        app("Streamz", "t.streamz", U, 0xFF7B2CBF); app("Kodi", "t.kodi", U, 0xFF17B2E7);
        app("Minecraft", "t.mc", G, 0xFF5B8C3A); app("Stardew Valley", "t.sv", G, 0xFF2E86AB);
        app("Asphalt Legends", "t.as", G, 0xFFD9480F); app("Max Payne", "t.mp", G, 0xFF6B4226);
        app("Één", "t.een", U, 0xFF9C27B0); app("Chrome", "t.chrome", U, 0xFF3367D6);
        app("Foto's", "t.fotos", U, 0xFFF29900); app("Bestanden", "t.files", U, 0xFFF4B400);
        app("Mail", "t.mail", U, 0xFF1A73E8); app("Rekenmachine", "t.calc", U, 0xFF188038);
    }

    boolean intro;
    void start() {
        if (!intro) new Store(ctx).intro(0);
        ac = Robolectric.buildActivity(PreviewActivity.class).setup();
        // Robolectric geeft een nieuw venster heel af en toe breedte 0; dan opnieuw beginnen.
        for (int i = 0; i < 3 && ac.get().getWindow().getDecorView().getWidth() == 0; i++) {
            System.out.println("Venster zonder breedte, opnieuw");
            ac.destroy();
            ac = Robolectric.buildActivity(PreviewActivity.class).setup();
        }
        a = ac.get();
        assertTrue(a.getWindow().getDecorView().getWidth() > 0);
        settle();
        assertNotNull(a.appsForTest());
        ac.windowFocusChanged(true);
        settle();
    }

    void settle() {
        for (int i = 0; i < 60; i++) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(20));
            if (a != null && a.appsForTest() == null) try { Thread.sleep(20); } catch (InterruptedException e) {}
        }
    }

    void ev(int action, int k, int meta) {
        a.dispatchKeyEvent(new KeyEvent(0, 0, action, k, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0));
    }
    void key(int k) { ev(0, k, 0); ev(1, k, 0); settle(); }

    String focus() {
        View v = a.getWindow().getDecorView().findFocus();
        if (v instanceof CardView) return ((CardView) v).app.label;
        if (v instanceof android.widget.TextView) return ((android.widget.TextView) v).getText().toString();
        return v == null ? null : String.valueOf(v.getContentDescription());
    }
    Intent started() { return shadowOf(ctx).getNextStartedActivity(); }

    void shot(String name) {
        settle();
        View d = a.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888);
        d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    @Test public void controllerEndToEnd() {
        start();
        assertEquals("Disney+", focus());
        shot("1-home");
        key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Kodi", focus());
        key(KeyEvent.KEYCODE_BUTTON_A);
        Intent i = started();
        assertEquals("t.kodi", i.getComponent().getPackageName()); back();
        key(KeyEvent.KEYCODE_BUTTON_Y); assertTrue(a.overlayForTest()); assertEquals("Openen", focus());
        shot("2-menu");
        key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); assertEquals("Kodi", focus());
        key(KeyEvent.KEYCODE_DPAD_UP); assertEquals("Voor jou", focus());
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Kodi", focus());
        for (int n = 0; n < 6; n++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        shot("3-gescrold");
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Disney+", focus());
        key(KeyEvent.KEYCODE_BUTTON_R1); assertEquals(TvActivity.APPS, a.tabForTest());
        shot("4-apps");
        key(KeyEvent.KEYCODE_BUTTON_R1); shot("5-games");
        key(KeyEvent.KEYCODE_BUTTON_START); key(KeyEvent.KEYCODE_ESCAPE); key(KeyEvent.KEYCODE_ESCAPE);
        assertEquals(TvActivity.HOME, a.tabForTest()); assertFalse(a.isFinishing());
    }

    @Test public void recentRowAfterReturn() {
        start();
        key(KeyEvent.KEYCODE_ENTER); ac.pause().resume(); settle();
        assertEquals("Disney+", focus());
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Disney+", focus());
        assertEquals("Nog open|t.disney/.Main", a.getWindow().getDecorView().findFocus().getTag());
    }

    void stop(String pkg, boolean on) throws Exception {
        ApplicationInfo i = shadowOf(ctx.getPackageManager()).getInternalMutablePackageInfo(pkg).applicationInfo;
        i.flags = on ? i.flags | ApplicationInfo.FLAG_STOPPED : i.flags & ~ApplicationInfo.FLAG_STOPPED;
    }
    void away() { ac.pause(); ac.windowFocusChanged(false); run(500); ac.resume(); ac.windowFocusChanged(true); settle(); }

    @Test public void openAppsStayAndClose() throws Exception {
        start(); View d = a.getWindow().getDecorView();
        key(KeyEvent.KEYCODE_ENTER); Intent i = started(); assertTrue((i.getFlags() & Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED) != 0); away();
        assertNotNull(d.findViewWithTag("Nog open|t.disney/.Main")); assertNull(d.findViewWithTag("Onlangs geopend|t.disney/.Main"));
        key(KeyEvent.KEYCODE_DPAD_DOWN); shot("85-nog-open"); shot("85-nog-open"); // Robolectric scrolt pas tijdens het tekenen
        key(KeyEvent.KEYCODE_ENTER); i = started(); assertEquals(0, i.getFlags() & Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); away(); // verdergaan
        key(KeyEvent.KEYCODE_MENU); assertEquals("Verdergaan", focus()); shot("86-menu-open"); choose("Uit Nog open halen");
        assertNull(d.findViewWithTag("Nog open|t.disney/.Main")); assertNotNull(d.findViewWithTag("Onlangs geopend|t.disney/.Main"));
        key(KeyEvent.KEYCODE_ENTER); started(); away(); assertNotNull(d.findViewWithTag("Nog open|t.disney/.Main"));
        stop("t.disney", true); away(); assertNull(d.findViewWithTag("Nog open|t.disney/.Main")); stop("t.disney", false);
        // Na een herstart van de tablet staat niets meer open.
        Store st = new Store(ctx); Running.opened(ctx, st, "t.kodi"); assertEquals("t.kodi", Running.list(ctx, st).get(0));
        Running.opened(ctx, st, ctx.getPackageName()); assertEquals("t.kodi", Running.list(ctx, st).get(0));
        android.provider.Settings.Global.putInt(ctx.getContentResolver(), "boot_count", 7); assertTrue(Running.list(ctx, st).isEmpty());
    }
    void clicked(DexHomeService s, int type, String pkg, String desc) {
        AccessibilityEvent e = AccessibilityEvent.obtain(type);
        e.setPackageName(pkg); e.setClassName("android.widget.ImageButton"); e.setContentDescription(desc);
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId", org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, 5));
        s.onAccessibilityEvent(e);
    }
    void toFront(DexHomeService s, String pkg) {
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        e.setPackageName(pkg); e.setClassName(pkg + ".Main");
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId", org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, 5));
        s.onAccessibilityEvent(e); run(100);
    }

    @Test @Config(shadows = ShDex.class) public void seesYouClosingApps() {
        dex = 5; TvActivity.focused = false; Store st = new Store(ctx); st.auto(false); Closing.LOG.clear();
        int C = AccessibilityEvent.TYPE_VIEW_CLICKED; String ui = "com.android.systemui", bar = "com.sec.android.app.desktoplauncher";
        DexHomeService s = service(); List<String> none = new ArrayList<>();
        for (String p : new String[] {"t.kodi", "t.disney"}) { toFront(s, p); Running.opened(ctx, st, p); }
        assertEquals(Arrays.asList("t.disney", "t.kodi"), Running.list(ctx, st));
        // Minimaliseren: het venster verdwijnt, maar de app blijft open.
        clicked(s, C, ui, "Minimize"); toFront(s, "t.kodi"); assertEquals(2, Running.list(ctx, st).size());
        // Kruisje: pas gesloten als er iets anders vooraan komt.
        toFront(s, "t.disney"); clicked(s, C, ui, "Close"); assertEquals(2, Running.list(ctx, st).size());
        toFront(s, "t.kodi"); assertEquals(Arrays.asList("t.kodi"), Running.list(ctx, st));
        // Een sluitknop in de app zelf, waarna je veel later naar een andere app gaat.
        clicked(s, C, "t.kodi", "Close"); run(5000); toFront(s, "t.disney"); Running.opened(ctx, st, "t.disney"); assertEquals(2, Running.list(ctx, st).size());
        // Taakbalk: rechts klikken op een app die niet vooraan staat, dan sluiten.
        clicked(s, AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED, bar, "Kodi"); clicked(s, C, bar, "Close"); assertEquals(Arrays.asList("t.disney"), Running.list(ctx, st));
        clicked(s, C, bar, "Close Disney+"); assertEquals(none, Running.list(ctx, st));
        Running.opened(ctx, st, "t.kodi"); Running.opened(ctx, st, "t.disney"); clicked(s, C, bar, "Close all"); assertEquals(none, Running.list(ctx, st));
        clicked(s, C, "t.mail", "Bericht van mama"); for (String l : Closing.LOG) assertFalse(l, l.contains("mama"));
        AccessibilityEvent m = AccessibilityEvent.obtain(C); m.setPackageName(ui); m.setClassName("android.widget.FrameLayout"); m.getText().add("Bericht van mama");
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(m, "setDisplayId", org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, 5));
        s.onAccessibilityEvent(m); for (String l : Closing.LOG) assertFalse(l, l.contains("mama"));
        for (String x : new String[] {"close", "close app", "disney+ sluiten", "close window"}) assertTrue(x, Closing.close(x));
        for (String x : new String[] {"minimize", "close menu", "closed captions", "disclose", ""}) assertFalse(x, Closing.close(x));
        // Een kruisje in de app en dan de Xbox-knop: de app blijft open.
        toFront(s, "t.mail"); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); clicked(s, C, "t.kodi", "Close");
        s.onKeyEvent(new KeyEvent(0, KeyEvent.KEYCODE_BUTTON_MODE)); s.onKeyEvent(new KeyEvent(1, KeyEvent.KEYCODE_BUTTON_MODE)); toFront(s, "t.mail");
        assertTrue(Running.list(ctx, st).contains("t.kodi"));
        dex = -1; start(); a.closeOverlay(); key(KeyEvent.KEYCODE_BUTTON_START); choose("Ontwikkelaarsopties"); choose("Sluiten herkennen"); shot("87-sluiten-herkennen");
        choose("Wissen"); assertTrue(Closing.LOG.isEmpty());
    }
    @Test public void openRowFollowsAtOnce() {
        start(); Store st = new Store(ctx); Running.opened(ctx, st, "t.kodi"); Running.changed(); settle();
        View d = a.getWindow().getDecorView(); assertNotNull(d.findViewWithTag("Nog open|t.kodi/.Main"));
        Running.forget(st, "t.kodi"); Running.changed(); settle(); assertNull(d.findViewWithTag("Nog open|t.kodi/.Main")); assertNotNull(focus());
    }
    String row(String title) {
        String out = ""; View d = a.getWindow().getDecorView(); List<View> v = new ArrayList<>(); cards(d, v);
        for (View c : v) if (String.valueOf(c.getTag()).startsWith(title + "|")) out += ((CardView) c).app.label + ",";
        return out;
    }
    void cards(View v, List<View> out) {
        if (v instanceof CardView) out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) cards(((ViewGroup) v).getChildAt(i), out);
    }
    @Test public void moveInOtherRows() {
        start(); assertEquals("Asphalt Legends,Max Payne,Minecraft,Stardew Valley,", row("Games"));
        go2("Games|t.mc/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar links verplaatsen"); assertEquals("Naar links verplaatsen", focus());
        assertEquals("Asphalt Legends,Minecraft,Max Payne,Stardew Valley,", row("Games")); shot("88-verplaatsen");
        key(A); key(A); assertEquals("Minecraft,Asphalt Legends,Max Payne,Stardew Valley,", row("Games"));
        key(B); assertEquals("Minecraft", focus());
        go2("Games|t.sv/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar rechts"); key(B);                // al achteraan
        assertEquals("Minecraft,Asphalt Legends,Max Payne,Stardew Valley,", row("Games"));
        // Een verborgen app tussenin telt niet mee, en komt later op haar plaats terug.
        Store st = new Store(ctx); st.save(Store.HIDDEN, new ArrayList<>(Arrays.asList("t.as/.Main"))); a.rebuild(); settle();
        go2("Games|t.mp/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar links"); key(B); assertEquals("Max Payne,Minecraft,Stardew Valley,", row("Games"));
        st.save(Store.HIDDEN, new ArrayList<String>()); a.rebuild(); settle(); assertEquals("Max Payne,Minecraft,Asphalt Legends,Stardew Valley,", row("Games"));
        String other = row("Meer apps"); go2("Meer apps|t.chrome/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar links"); key(B); assertNotEquals(other, row("Meer apps"));
        // Rijen op tijd hebben die keuze niet.
        go2("Games|t.mc/.Main"); key(KeyEvent.KEYCODE_ENTER); started(); away(); go2("Nog open|t.mc/.Main"); key(KeyEvent.KEYCODE_MENU);
        assertNull(find(a.getWindow().getDecorView(), "Naar links verplaatsen")); key(B);
    }
    @Test public void recentRowSwitch() {
        start(); Store st = new Store(ctx); st.addRecent("t.kodi/.Main"); a.rebuild(); settle(); assertEquals("Kodi,", row("Onlangs geopend"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Rij Onlangs geopend: aan"); assertEquals("Rij Onlangs geopend: uit", focus()); shot("89-apps");
        a.closeOverlay(); settle(); assertEquals("", row("Onlangs geopend"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Rij Onlangs geopend: uit"); a.closeOverlay(); settle(); assertEquals("Kodi,", row("Onlangs geopend"));
    }
    void go2(String tag) { a.getWindow().getDecorView().findViewWithTag(tag).requestFocus(); settle(); }

    @Test public void typingSearches() {
        start();
        key(KeyEvent.KEYCODE_V); key(KeyEvent.KEYCODE_R);
        assertEquals("vr", a.queryForTest()); assertEquals("VRT MAX", focus());
        shot("7-zoeken");
        key(KeyEvent.KEYCODE_ENTER); assertEquals("t.vrt", started().getComponent().getPackageName()); back();
        key(KeyEvent.KEYCODE_DEL); assertEquals("v", a.queryForTest());
        key(KeyEvent.KEYCODE_ESCAPE); key(KeyEvent.KEYCODE_E); key(KeyEvent.KEYCODE_E);
        assertEquals("Één", focus());                       // accenten maken niet uit
        key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_Z); key(KeyEvent.KEYCODE_Z);
        assertEquals("Zoek op YouTube", focus());
        key(KeyEvent.KEYCODE_BUTTON_A); assertEquals(Intent.ACTION_SEARCH, started().getAction());
    }

    @Test public void onScreenKeyboard() {
        start();
        key(KeyEvent.KEYCODE_BUTTON_X); assertEquals("a", focus());
        key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("z", focus());
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("s", focus());
        key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("s", a.queryForTest()); assertEquals("s", focus());
        key(KeyEvent.KEYCODE_DPAD_DOWN); key(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals("Spotify", focus());
    }

    @Test public void favoriteHideAndShift() {
        start();
        Store s = new Store(ctx);
        assertEquals(8, s.list(Store.FAV).size());
        key(KeyEvent.KEYCODE_MENU);
        for (int n = 0; n < 3; n++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals("Naar rechts verplaatsen", focus());
        key(KeyEvent.KEYCODE_ENTER);
        assertEquals("t.disney/.Main", s.list(Store.FAV).get(1)); assertEquals("Naar rechts verplaatsen", focus());
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Joystick in deze app: gewoon", focus());
        key(KeyEvent.KEYCODE_ENTER); assertEquals("Joystick in deze app: muis", focus());
        go("Verbergen"); key(KeyEvent.KEYCODE_ENTER);
        assertEquals(1, s.list(Store.HIDDEN).size()); assertFalse(a.overlayForTest()); assertNotNull(focus());
    }

    @Test public void longPressOpensMenuNotApp() {
        start();
        ev(0, KeyEvent.KEYCODE_BUTTON_A, 0); settle();
        assertTrue(a.overlayForTest());
        ev(1, KeyEvent.KEYCODE_BUTTON_A, 0); settle();
        assertTrue(a.overlayForTest()); assertNull(started());
    }

    @Test public void touchOpens() { click(InputDevice.SOURCE_TOUCHSCREEN); }
    @Test public void mouseClickOpens() { click(InputDevice.SOURCE_MOUSE); }
    float[] middle(View v) { android.graphics.Rect r = new android.graphics.Rect(); assertTrue(v.getGlobalVisibleRect(r)); return new float[] {r.exactCenterX(), r.exactCenterY()}; }
    /** De muis van de gsm: wat eronder ligt, wordt uitgelicht, ook in een venster; ernaast blijft het laatste staan. */
    @Test @Config(shadows = ShDex.class) public void phoneMouseHighlights() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi");
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); start(); run(5000); TvActivity.current = a; TvActivity.focused = true;
        for (int i = 0; i < 3 && a.overlayForTest(); i++) key(KeyEvent.KEYCODE_ESCAPE);
        assertFalse(a.overlayForTest()); View first = find(a.getWindow().getDecorView(), "Netflix"); assertNotNull(first); first.requestFocus(); settle();
        String was = focus(); View next = a.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT); float[] to = middle(next);
        Pad.Listener m = org.robolectric.util.ReflectionHelpers.getField(s, "padListener"); m.pointer(0, 0); float[] c = s.cursorForTest(); assertNotNull(c); int w = a.getResources().getDisplayMetrics().widthPixels;
        m.pointer((to[0] - c[0]) / w, (to[1] - c[1]) / w); settle(); assertNotEquals(was, focus()); assertTrue(next.isFocused()); assertEquals(((CardView) next).app.label, focus()); shot("m1-muis");
        c = s.cursorForTest(); m.pointer(0, (3 - c[1]) / w); settle(); assertTrue(next.isFocused());           // naast alles
        key(KeyEvent.KEYCODE_DPAD_LEFT); settle(); assertEquals(was, focus()); // pijltjes gaan van daar verder
        assertTrue(next.performContextClick()); settle(); View f = a.getWindow().getDecorView().findFocus(), below = f.focusSearch(View.FOCUS_DOWN); to = middle(below); c = s.cursorForTest();
        m.pointer((to[0] - c[0]) / w, (to[1] - c[1]) / w); settle(); assertTrue(below.isFocused()); s.onDestroy(); TvActivity.current = null; TvActivity.focused = false; dex = -1;
    }
    /** Een echte muis doet hetzelfde. Robolectric geeft altijd muispositie 0,0, dus rechtstreeks op de tegel. */
    @Test public void realMouseHighlights() {
        start(); View next = a.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT); org.robolectric.util.ReflectionHelpers.setField(TvActivity.class, a, "mouse", true);
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties(); pp.toolType = MotionEvent.TOOL_TYPE_MOUSE; MotionEvent.PointerCoords pc = new MotionEvent.PointerCoords(); pc.x = pc.y = 20;
        for (int act : new int[] {MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE}) next.dispatchGenericMotionEvent(MotionEvent.obtain(0, 10, act, 1, new MotionEvent.PointerProperties[] {pp}, new MotionEvent.PointerCoords[] {pc}, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0));
        settle(); assertTrue(next.isFocused());
    }
    @Test public void rightClickMenu() {
        start();
        View v = a.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT);
        assertTrue(v.performContextClick()); settle();
        assertTrue(a.overlayForTest()); assertEquals("Openen", focus());
        a.onBackPressed(); settle(); assertEquals("Kodi", focus());
    }
    void click(int src) {
        start();
        View v = a.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT);
        int[] p = new int[2]; v.getLocationInWindow(p);
        float x = p[0] + v.getWidth() / 2f, y = p[1] + v.getHeight() / 2f;
        for (int act : new int[] {0, 1}) {
            MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties(); pp.toolType = MotionEvent.TOOL_TYPE_MOUSE;
            MotionEvent.PointerCoords pc = new MotionEvent.PointerCoords(); pc.x = x; pc.y = y; pc.pressure = 1;
            MotionEvent me = (MotionEvent.obtain(0, 10 * act, act, 1, new MotionEvent.PointerProperties[] {pp},
                new MotionEvent.PointerCoords[] {pc}, 0, act == 0 ? 1 : 0, 1, 1, 0, 0, src, 0));
            // Robolectric geeft altijd muispositie 0,0; daarom de muisklik rechtstreeks op de tegel.
            if (src == InputDevice.SOURCE_MOUSE) { me.offsetLocation(-p[0], -p[1]); v.dispatchTouchEvent(me); continue; }
            a.dispatchTouchEvent(me);
        }
        settle();
        assertEquals("t.kodi", started().getComponent().getPackageName());
    }

    /** Loopt in het open paneel naar de regel die zo begint, en drukt. */
    void go(String label) {
        for (int n = 0; n < 15 && !focus().startsWith(label); n++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        for (int n = 0; n < 20 && !focus().startsWith(label); n++) key(KeyEvent.KEYCODE_DPAD_UP);
        if (!focus().startsWith(label) && a.paneForTest()) { // rooster: ook elke rij aflopen
            for (int n = 0; n < 15 && !focus().startsWith(label); n++) {
                for (int m = 0; m < 2 && !focus().startsWith(label); m++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
                if (focus().startsWith(label)) break;
                key(KeyEvent.KEYCODE_DPAD_DOWN);
                for (int m = 0; m < 2 && !focus().startsWith(label); m++) key(KeyEvent.KEYCODE_DPAD_LEFT);
                if (!a.paneForTest()) break;
            }
        }
        assertTrue(label + " maar was " + focus(), focus().startsWith(label));
    }
    void choose(String label) { go(label); key(KeyEvent.KEYCODE_BUTTON_A); }

    @Test public void overscanAndSettings() {
        start();
        key(KeyEvent.KEYCODE_BUTTON_START); shot("6-instellingen");
        choose("Uiterlijk"); choose("Beeldrand: Geen"); choose("Beeldrand");
        assertTrue(focus(), focus().startsWith("Beeldrand: 3%"));
        shot("14-uiterlijk");
        key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(focus(), focus().startsWith("Uiterlijk")); // één stap terug
        key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); assertNotNull(focus());
        shot("8-beeldrand");
    }

    @Test public void themeAndBackgrounds() throws Exception {
        start(); Store s = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Thema van de menu's: Donker");
        assertEquals("Thema van de menu's: Licht", focus()); shot("15-licht");
        choose("Achtergrond"); assertEquals("Kleur van de app  ✓", focus());
        choose(Background.NAMES[1]); assertEquals(2, s.background()); assertEquals(Background.NAMES[1] + "  ✓", focus());
        Thread.sleep(300); shot("16-achtergronden");
        choose("Eigen foto kiezen");
        assertEquals("android.provider.action.PICK_IMAGES", shadowOf(a).getNextStartedActivityForResult().intent.getAction());
        // een te grote foto wordt verkleind en als keuze bewaard
        java.io.File src = new java.io.File(ctx.getCacheDir(), "foto.png");
        Bitmap b = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF3A7D44);
        try (FileOutputStream o = new FileOutputStream(src)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        assertTrue(Background.copy(ctx, android.net.Uri.fromFile(src)));
        Bitmap own = Background.load(ctx, Background.OWN, false);
        assertEquals(1920, own.getWidth()); assertEquals(1440, own.getHeight());
        assertFalse(Background.copy(ctx, android.net.Uri.fromFile(new java.io.File("/bestaat/niet"))));
        assertNotNull(Background.load(ctx, Background.OWN, true));                   // mislukte keuze laat de vorige staan
        a.onActivityResult(7, android.app.Activity.RESULT_OK, new Intent().setData(android.net.Uri.fromFile(src)));
        for (int i = 0; i < 30 && s.background() != Background.OWN; i++) { Thread.sleep(50); run(20); }
        assertEquals(Background.OWN, s.background()); assertEquals("Eigen foto  ✓", focus());
        key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B);
        Thread.sleep(300); shot("17-eigen-foto");
    }

    void icon(String label, String pkg, String file) throws Exception {
        app(label, pkg, ApplicationInfo.CATEGORY_VIDEO, 0xFF336699);
        Bitmap b = android.graphics.BitmapFactory.decodeFile("/tmp/iconen/" + file + ".png"); if (b == null) return; // zonder de echte iconen test de rest nog altijd
        shadowOf(ctx.getPackageManager()).addDrawableResolution(pkg, 0x7f990001, new android.graphics.drawable.BitmapDrawable(ctx.getResources(), b));
    }
    App card(String pkg) { for (App x : a.appsForTest()) if (x.component.getPackageName().equals(pkg)) return x; return null; }
    void apps(int style) throws Exception { for (int i = 0; i < 200 && a.appsForTest().get(0).style != style; i++) { Thread.sleep(50); run(20); } assertEquals(style, a.appsForTest().get(0).style); }

    /** Huidige tegels, A of B: voorbeelden van je eigen apps, en ook apps die later komen passen zich aan. */
    @Test public void tileStyles() throws Exception {
        icon("Spotify", "t.spot", "com.spotify.music"); icon("YouTube", "t.yt", "com.google.android.youtube"); icon("Netflix", "t.netflix", "com.netflix.mediaclient"); icon("Disney+", "t.disney", "com.disney.disneyplus");
        icon("Google TV", "t.gtv", "com.google.android.videos"); icon("Stremio", "t.stremio", "com.stremio.one"); icon("VRT MAX", "t.vrt", "be.vrt.vrtnu");
        Store st = new Store(ctx); assertEquals(App.CURRENT, st.tiles());
        st.save(Store.FAV, Arrays.asList("t.spot/.Main", "t.yt/.Main", "t.disney/.Main", "t.netflix/.Main", "t.gtv/.Main", "t.stremio/.Main", "t.vrt/.Main")); start(); Bitmap was = card("t.spot").card; shot("t0-huidige");
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Tegels van je apps: Huidige"); assertEquals("Huidige  ✓", focus()); for (int i = 0; i < 25; i++) { Thread.sleep(100); run(20); } shot("t1-keuze");
        choose("A: Doorlopend"); assertEquals("A: Doorlopend  ✓", focus()); assertEquals(App.FLOW, st.tiles()); apps(App.FLOW); shot("t2-gekozen");
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Tegels van je apps: A: Doorlopend", focus()); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); shot("t3-startscherm-A");
        App x = card("t.spot"); assertFalse(x.card.sameAs(was)); assertEquals(was.getWidth(), x.card.getWidth()); assertEquals(was.getHeight(), x.card.getHeight()); assertEquals(255, Color.alpha(x.card.getPixel(0, 0)));
        // bewaard: de tweede keer komt ze van de opslag, en ze is gelijk
        java.io.File[] kept = new java.io.File(ctx.getCacheDir(), "tegels").listFiles(); assertTrue("" + kept.length, kept.length >= a.appsForTest().size());
        App again = App.some(ctx, Arrays.asList("t.spot/.Main"), was.getWidth(), was.getHeight()).get(0); assertTrue(again.card.sameAs(x.card)); assertEquals(x.color, again.color);
        // een kapot bewaard bestand geeft gewoon een nieuwe tegel
        for (java.io.File f : kept) try (FileOutputStream o = new FileOutputStream(f)) { o.write(1); } assertTrue(App.some(ctx, Arrays.asList("t.spot/.Main"), was.getWidth(), was.getHeight()).get(0).card.sameAs(x.card));
        // een app die later geïnstalleerd wordt
        icon("Clash", "t.clash", "com.supercell.clashofclans"); List<App> l = App.load(ctx, was.getWidth(), was.getHeight(), a.appsForTest(), new HashSet<String>()); boolean found = false; for (App n : l) if (n.id.equals("t.clash/.Main")) { found = true; assertEquals(App.FLOW, n.style); } assertTrue(found);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Tegels van je apps"); choose("B: Icoon op kleur"); apps(App.ICON); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); shot("t4-startscherm-B"); assertFalse(card("t.spot").card.sameAs(x.card));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Tegels van je apps"); choose("Huidige"); apps(App.CURRENT); assertTrue(card("t.spot").card.sameAs(was));
    }

    /** Een nagemaakte taal die elke vertaalde tekst tussen haken zet; wat zonder haken in beeld komt, is vergeten. */
    static void fakeLanguage() throws Exception {
        java.lang.reflect.Field w = be.dextv.link.Taal.class.getDeclaredField("words"), n = be.dextv.link.Taal.class.getDeclaredField("now"); w.setAccessible(true); n.setAccessible(true);
        w.set(null, new HashMap<String, String>() { @Override public String get(Object k) { return "[" + k + "]"; } }); n.set(null, 1);
    }
    static void texts(View v, Set<String> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        for (CharSequence s : new CharSequence[] {v.getContentDescription(), v instanceof android.widget.TextView ? ((android.widget.TextView) v).getText() : null, v instanceof android.widget.TextView ? ((android.widget.TextView) v).getHint() : null})
            if (s != null && s.toString().replaceAll("(?s)\\[.*?\\]", "").matches("(?s).*[a-zA-Z]{2}.*")) out.add(s.toString().replace("\n", " / "));
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) texts(((android.view.ViewGroup) v).getChildAt(i), out);
    }
    static void clickable(View v, List<View> out) { if (v.isClickable() && v.isFocusable()) out.add(v); if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) clickable(((android.view.ViewGroup) v).getChildAt(i), out); }
    SettingsMenu menu() throws Exception { java.lang.reflect.Field f = TvActivity.class.getDeclaredField("menu"); f.setAccessible(true); return (SettingsMenu) f.get(a); }
    /** Loopt alle instellingen af, twee stappen diep. each krijgt elk scherm te zien. */
    void walk(Runnable each) throws Exception {
        java.lang.reflect.Field o = TvActivity.class.getDeclaredField("overlay"); o.setAccessible(true); each.run();
        for (int s = 0; s < SettingsMenu.SECTIONS.length; s++) {
            menu().main(s); run(60); each.run(); List<View> l = new ArrayList<View>(); clickable((View) o.get(a), l); int n = l.size();
            for (int i = 0; i < n; i++) {
                menu().main(s); run(40); l.clear(); clickable((View) o.get(a), l); if (i >= l.size()) break; String d = String.valueOf(l.get(i).getContentDescription()); l.get(i).performClick(); run(60); if (a.isFinishing()) throw new AssertionError(d); each.run();
                if (!a.overlayForTest()) continue;
                l.clear(); clickable((View) o.get(a), l); int m = Math.min(l.size(), 24); menu();
                for (int j = 10; j < m; j++) { l.clear(); clickable((View) o.get(a), l); if (j >= l.size()) break; l.get(j).performClick(); run(40); each.run(); }
            }
            st().tiles(0); be.dextv.link.Taal.start(ctx);
        }
        a.closeOverlay(); settle(); menu().closed();
    }
    Store st() { return new Store(ctx); }

    /** Teksten die niet in hun vak passen. */
    static void cut(View v, Set<String> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof android.widget.TextView && v.getWidth() > 0) {
            android.widget.TextView x = (android.widget.TextView) v; android.text.Layout l = x.getLayout();
            if (l != null) { boolean e = false; for (int i = 0; i < l.getLineCount(); i++) e |= l.getEllipsisCount(i) > 0; if (e || l.getHeight() > x.getHeight() - x.getPaddingTop() - x.getPaddingBottom() + 3) out.add(x.getText().toString()); }
        }
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) cut(((android.view.ViewGroup) v).getChildAt(i), out);
    }
    void fits(String code) throws Exception {
        be.dextv.link.Taal.set(ctx, code); start(); final Set<String> out = new TreeSet<String>(); final View root = a.getWindow().getDecorView();
        shot("taal-" + code + "-start"); for (int s : new int[] {3, 5, 8}) { menu().main(s); shot("taal-" + code + "-" + s); } key(KeyEvent.KEYCODE_BUTTON_START);
        walk(new Runnable() { @Override public void run() { cut(root, out); } }); key(KeyEvent.KEYCODE_BUTTON_X); shot("taal-" + code + "-zoeken"); cut(root, out);
        for (String s : out) System.out.println("AFGEKAPT " + code + " " + s); be.dextv.link.Taal.set(ctx, "nl");
    }
    @Test public void fitsDutch() throws Exception { fits("nl"); }
    @Test public void fitsEnglish() throws Exception { fits("en"); }
    @Test public void fitsFrench() throws Exception { fits("fr"); }
    @Test public void fitsSpanish() throws Exception { fits("es"); }

    @Test public void nothingForgottenInTranslation() throws Exception {
        fakeLanguage(); new Store(ctx).auto(true); start(); final Set<String> left = new TreeSet<String>(); final View root = a.getWindow().getDecorView();
        walk(new Runnable() { @Override public void run() { if (be.dextv.link.Taal.t("x").equals("[x]")) texts(root, left); else try { fakeLanguage(); } catch (Exception e) { } } });
        key(KeyEvent.KEYCODE_BUTTON_Y); texts(root, left); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_R1); texts(root, left); key(KeyEvent.KEYCODE_BUTTON_R1); texts(root, left); key(KeyEvent.KEYCODE_BUTTON_X); texts(root, left);
        Set<String> names = new HashSet<String>(Arrays.asList(be.dextv.link.Taal.NAMES)); for (App x : a.appsForTest()) names.add(x.label); List<String> bad = new ArrayList<String>();
        for (String s : left) { // namen, datums en maten horen niet vertaald te worden
            String rest = s.replaceAll("\\[[^\\]]*\\]", "").replaceAll("[0-9]+ [A-Z][a-z]+ 20[0-9]{2}|[0-9.,]+ GB|robolectric|DeX TV|Dutch \\(Belgium\\)|[✓·:•,?0-9. ]+$|^[: ]+", "").trim();
            if (rest.replaceAll("[^a-zA-Z]", "").length() > 1 && !names.contains(rest)) bad.add(s);
        }
        assertTrue(bad.toString(), bad.isEmpty()); be.dextv.link.Taal.set(ctx, "nl");
    }

    @Test public void builtInBackgroundsLoad() throws Exception {
        for (int n = 1; n <= Background.IMAGES.length; n++) {
            Bitmap b = Background.load(ctx, n, false);
            assertEquals(1920, b.getWidth()); assertEquals(1080, b.getHeight());
        }
        start();
        for (int n = 1; n <= Background.IMAGES.length; n++) {
            key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Achtergrond"); choose(Background.NAMES[n - 1]);
            if (n == 10) shot("lijst");
            for (int i = 0; i < 3; i++) key(KeyEvent.KEYCODE_BUTTON_B);
            Thread.sleep(300); shot("bg" + n);
        }
    }

    @Test public void ownTiles() {
        java.util.Map<String, String> index = Tiles.index(ctx);
        assertFalse(index.isEmpty());
        for (String file : index.values()) {
            Bitmap b = Tiles.load(ctx, file);
            assertNotNull(file, b); assertEquals(file, 640, b.getWidth()); assertEquals(file, 360, b.getHeight());
            for (int[] p : new int[][] {{0, 0}, {639, 0}, {0, 359}, {639, 359}, {320, 180}})
                assertEquals(file, 255, Color.alpha(b.getPixel(p[0], p[1])));
        }
        assertNull(Tiles.load(ctx, "bestaat-niet.webp")); assertNull(Tiles.load(ctx, null));
        for (String pkg : index.keySet()) app(pkg, pkg, ApplicationInfo.CATEGORY_VIDEO, 0xFF00FF00);
        int own = 0;
        for (App x : App.load(ctx, 300, 168, null, new java.util.HashSet<String>())) {
            String file = index.get(x.component.getPackageName());
            if (file == null) continue;
            int want = Bitmap.createScaledBitmap(Tiles.load(ctx, file), 300, 168, true).getPixel(3, 3);
            assertEquals(file, want, x.card.getPixel(3, 3)); own++;
        }
        assertEquals(index.size(), own);
        start(); shot("21-tegels");
    }

    static final class Asked implements Fast.Ports { volatile int n; public int find(String t, int ms) { n++; return 0; } }

    @Test @Config(shadows = ShDex.class) public void closeFromSettings() {
        String D = "com.sec.android.app.desktoplauncher.Main"; dex = 2; ShDex.on = true; Store st = new Store(ctx); st.intro(0);
        ActivityController<TvActivity> c = Robolectric.buildActivity(TvActivity.class).setup(); a = c.get(); settle();
        c.windowFocusChanged(true); settle(); assertFalse(a.isFinishing());
        DexHomeService s = service(); while (started() != null) { }
        key(KeyEvent.KEYCODE_BUTTON_START); key(KeyEvent.KEYCODE_BUTTON_B);
        for (int n = 0; n < 6; n++) key(KeyEvent.KEYCODE_DPAD_UP);
        for (int n = 0; n < 8 && !"DeX TV afsluiten".equals(focus()); n++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("DeX TV afsluiten", focus()); shot("43-pictogram");
        key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("Annuleren", focus()); shot("42-afsluiten");
        key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.isFinishing()); assertFalse(a.overlayForTest()); assertEquals("DeX TV afsluiten", focus());
        key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Afsluiten", focus()); shot("44-afsluiten-rood");
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertTrue(focus(), focus().contains("Tablet uitschakelen")); shot("45-uitschakelen"); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.isFinishing());
        assertEquals("[6]", shadowOf(s).getGlobalActionsPerformed().toString());
        // gekoppeld: eerst een aparte vraag die op Annuleren staat
        final Asked asked = new Asked(); Fast.portsForTest = asked; st.fastPaired(true);
        run(1500); assertEquals("Oké", focus()); shot("47-kijk-op-tablet"); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.overlayForTest());
        // gekoppeld maar de schakelaar staat uit: enkel het menu van Android; staat dat op de tv, dan geen uitleg
        assertTrue(DexHomeService.powerOff()); assertEquals("[6, 6]", shadowOf(s).getGlobalActionsPerformed().toString()); assertEquals(0, asked.n); assertEquals("DeX TV afsluiten", focus());
        AccessibilityEvent menu = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED); menu.setPackageName("com.android.systemui"); menu.setClassName("android.app.Dialog");
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(menu, "setDisplayId", org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, 2)); s.onAccessibilityEvent(menu); run(1500); assertFalse(a.overlayForTest());
        st.powerDirect(true);
        for (int go = 0; go < 2; go++) {
            key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_DOWN); key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("Annuleren", focus()); assertTrue(a.overlayForTest()); if (go == 0) shot("46-uitschakelen-zeker");
            if (go == 1) key(KeyEvent.KEYCODE_BUTTON_B); else key(KeyEvent.KEYCODE_BUTTON_A);
            assertFalse(a.overlayForTest()); try { Thread.sleep(200); } catch (InterruptedException e) { } assertEquals(0, asked.n);
        }
        android.provider.Settings.Global.putInt(ctx.getContentResolver(), "adb_wifi_enabled", 1);
        key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_DOWN); key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Uitschakelen", focus()); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.overlayForTest());
        for (int i = 0; i < 100 && asked.n == 0; i++) try { Thread.sleep(20); } catch (InterruptedException e) { } assertTrue(asked.n > 0); st.fastPaired(false);
        for (int i = 0; i < 200 && !"Oké".equals(focus()); i++) { run(100); try { Thread.sleep(10); } catch (InterruptedException e) { } } assertEquals("Oké", focus()); assertEquals("[6, 6, 6]", shadowOf(s).getGlobalActionsPerformed().toString()); // lukte niet: menu van Android
        key(KeyEvent.KEYCODE_BUTTON_A); Fast.portsForTest = null;
        key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Afsluiten", focus()); key(KeyEvent.KEYCODE_BUTTON_A);
        assertTrue(a.isFinishing()); assertTrue(st.auto());                             // de instelling blijft zoals ze was
        TvActivity.focused = false; c.pause().stop().destroy();
        desktop(s, D, 2); assertNull(started());                                       // blijft dicht
        SystemClockAdvance(); desktop(s, D, 2); assertNull(started());
        tap(s, KeyEvent.KEYCODE_BUTTON_MODE); assertNotNull(started());                // zelf openen
        st.paused(true); dex = -1; service(); assertFalse(st.paused());                // DeX gestopt: telt niet meer
        dex = 2; SystemClockAdvance(); DexHomeService again = service(); while (started() != null) { }
        SystemClockAdvance(); desktop(again, D, 2); assertNotNull(started());          // nieuwe DeX-start opent weer
        dex = -1; ShDex.on = false;
    }

    static void texts(View v, List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) texts(((ViewGroup) v).getChildAt(i), out);
    }

    @Test public void footer() throws Exception {
        String version = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName;
        String one = "DeX TV is gemaakt door DiMattie123",
            two = "Versie " + version + " · © " + Calendar.getInstance().get(Calendar.YEAR) + " · Licentie: zie LICENSE";
        start(); key(KeyEvent.KEYCODE_BUTTON_START); shot("50-voettekst");
        List<String> t = new ArrayList<>(); texts(a.getWindow().getDecorView(), t);
        assertTrue(t.toString(), t.contains(one) && t.contains(two));
        for (int n = 0; n < 12; n++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals("Ontwikkelaarsopties", focus()); shot("51-voettekst-onder");
        a.dispatchGenericMotionEvent(stick(0, 0, 1, 0, 0)); run(50); a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        new Store(ctx).theme(Theme.LIGHT); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_START); shot("52-voettekst-licht");
        t.clear(); texts(Robolectric.buildActivity(SetupActivity.class).setup().get().getWindow().getDecorView(), t);
        assertTrue(t.contains(one) && t.contains(two));
    }

    @Test @Config(shadows = ShDex.class) public void alwaysOpenCanBeTurnedOff() {
        start(); Store st = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Samsung DeX"); choose("Altijd openen bij Samsung DeX: aan");
        assertEquals("Altijd openen bij Samsung DeX: uit", focus()); assertFalse(st.auto()); shot("20-altijd-uit");
        TvActivity.focused = false; st.joystickMouse(true); dex = 2;
        DexHomeService s = service();
        desktop(s, "com.sec.android.app.desktoplauncher.Main", 2); assertNull(started());   // blijft weg
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main");
        assertTrue(s.wantsStickForTest());                                                  // joystick-muis werkt verder
        tap(s, KeyEvent.KEYCODE_BUTTON_MODE); assertNotNull(started());                     // zelf openen kan altijd
        st.auto(true); SystemClockAdvance();
        desktop(s, "com.sec.android.app.desktoplauncher.Main", 2); assertNotNull(started());
        dex = -1;
    }

    @Test public void soundWithLeftAndRight() {
        start();
        android.media.AudioManager m = a.getSystemService(android.media.AudioManager.class);
        m.setStreamVolume(3, 5, 0);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); assertTrue(focus().startsWith("Volume"));
        key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals(6, m.getStreamVolume(3));
        key(KeyEvent.KEYCODE_DPAD_LEFT); key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals(4, m.getStreamVolume(3));
        shot("18-geluid");
    }

    @Test public void androidScreens() {
        start();
        String[][] all = {
            {"Netwerk", "Wifi-netwerk kiezen", android.provider.Settings.ACTION_WIFI_SETTINGS},
            {"Bluetooth", "Bluetooth-scherm", android.provider.Settings.ACTION_BLUETOOTH_SETTINGS},
            {"Apps", "Alle apps", android.provider.Settings.ACTION_APPLICATION_SETTINGS},
            {"Systeem", "Fysiek toetsenbord", android.provider.Settings.ACTION_HARD_KEYBOARD_SETTINGS}};
        for (String[] x : all) {
            key(KeyEvent.KEYCODE_BUTTON_START); choose(x[0]); choose(x[1]);
            assertEquals(x[2], started().getAction());
            assertTrue(a.overlayForTest());                                          // menu blijft staan voor als je terugkomt
            ac.windowFocusChanged(false); ac.windowFocusChanged(true); settle(); assertTrue(focus(), focus().startsWith(x[1]));
            key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest());
        }
    }

    @Test public void bluetoothPairing() {
        start();
        android.bluetooth.BluetoothAdapter ad = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        shadowOf(ad).setEnabled(true);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Bluetooth"); go("Apparaten zoeken en koppelen");
        shadowOf(ctx).grantPermissions(Bt.PERMISSIONS);
        a.onRequestPermissionsResult(1, Bt.PERMISSIONS, new int[] {0, 0}); settle();
        choose("Nieuw apparaat zoeken"); assertTrue(ad.isDiscovering());
        android.bluetooth.BluetoothDevice d = ShadowBluetoothDevice.newInstance("00:11:22:33:AA:BB");
        shadowOf(d).setName("Xbox Wireless Controller"); shadowOf(d).setCreatedBond(true);
        ctx.sendBroadcast(new Intent(android.bluetooth.BluetoothDevice.ACTION_FOUND).putExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE, d));
        settle(); shot("19-bluetooth");
        choose("Xbox Wireless Controller"); assertEquals("Xbox Wireless Controller: Koppelen…", focus());
        ctx.sendBroadcast(new Intent(android.bluetooth.BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            .putExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE, d).putExtra(android.bluetooth.BluetoothDevice.EXTRA_BOND_STATE, 12));
        settle();
        key(KeyEvent.KEYCODE_DPAD_UP); go("Nieuw apparaat zoeken: Gekoppeld");
        key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(ad.isDiscovering());
    }

    @Test @Config(qualifiers = "nl-rBE-w1280dp-h720dp-land-mdpi") public void tv720() { start(); shot("9-720p"); }

    @Test public void leavesTabletAlone() {
        ActivityController<TvActivity> c = Robolectric.buildActivity(TvActivity.class).setup();
        assertTrue(c.get().isFinishing());                  // niet in DeX: sluit zichzelf
        Robolectric.buildActivity(MainActivity.class).create();
        assertEquals(SetupActivity.class.getName(), started().getComponent().getClassName());
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage("be.dextv.launcher");
        assertTrue(ctx.getPackageManager().queryIntentActivities(home, 0).isEmpty());
    }

    @Test @Config(qualifiers = "nl-rBE-w800dp-h1280dp-port-hdpi") public void setupScreen() {
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().visible().get();
        settle();
        View d = s.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888);
        d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/10-setup.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    // ---- dienst
    static int dex = -1;
    @Implements(value = Dex.class, isInAndroidSdk = false) public static class ShDex {
        static boolean on;
        @Implementation protected static int externalDisplay(Context c) { return dex; }
        @Implementation protected static boolean isDex(Activity a) { return on; }
    }
    DexHomeService service() {
        ServiceController<DexHomeService> c = Robolectric.buildService(DexHomeService.class).create();
        c.get().onServiceConnected();
        app("Bureaublad", "com.sec.android.app.desktoplauncher", -1, 0);
        SystemClockAdvance();
        return c.get();
    }
    void SystemClockAdvance() { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(5)); }
    void desktop(DexHomeService s, String cls, int display) {
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        e.setPackageName("com.sec.android.app.desktoplauncher"); e.setClassName(cls);
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId",
            org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, display));
        s.onAccessibilityEvent(e); run(700);
    }

    @Test @Config(shadows = ShDex.class) public void serviceOpensOnlyOnDexDesktop() {
        String D = "com.sec.android.app.desktoplauncher.Main";
        dex = -1; DexHomeService s = service();
        desktop(s, D, 0); assertNull(started());            // geen DeX
        dex = 2;
        desktop(s, D, 0); assertNull(started());            // tabletscherm
        desktop(s, "android.widget.FrameLayout", 2); assertNull(started()); // taakbalk
        desktop(s, D, 2); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName());
        desktop(s, D, 2); assertNull(started());            // geen lus
        SystemClockAdvance(); new Store(ctx).paused(true);
        desktop(s, D, 2); assertNull(started());            // bureaublad gekozen
        KeyEvent g = new KeyEvent(0, KeyEvent.KEYCODE_BUTTON_MODE);
        assertTrue(s.onKeyEvent(g)); assertTrue(s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_MODE))); assertNotNull(started()); assertFalse(new Store(ctx).paused());
        assertFalse(s.onKeyEvent(new KeyEvent(0, KeyEvent.KEYCODE_A)));
        dex = -1; assertFalse(s.onKeyEvent(g)); assertNull(started()); // Home op tablet blijft gewoon werken
    }

    /** DeX vanaf One UI 8 zonder Samsungs categorie: we leren het scherm uit het bureaublad dat erop verschijnt. */
    void front(DexHomeService s, String pkg, String cls, int display) {
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED); e.setPackageName(pkg); e.setClassName(cls);
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId", org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, display));
        s.onAccessibilityEvent(e); run(700);
    }
    @Test public void learnsNewDex() {
        String H = "com.sec.android.app.launcher"; DexHomeService s = service(); app("Start", H, -1, 0); app("Ander", "t.home", -1, 0);
        ResolveInfo r = new ResolveInfo(); r.activityInfo = new ActivityInfo(); r.activityInfo.packageName = "t.home"; r.activityInfo.name = "t.home.Main"; r.activityInfo.applicationInfo = new ApplicationInfo(); r.activityInfo.applicationInfo.packageName = "t.home";
        shadowOf(ctx.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_SECONDARY_HOME).setPackage("t.home"), r);
        int ext = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); run(5000);
        assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started());              // enkel een scherm erbij kan ook spiegelen zijn
        front(s, H, H + ".Main", 0); assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started()); // startscherm van het toestel
        front(s, "t.kodi", "t.kodi.Main", ext); assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started()); // een gewone app
        front(s, H, H + ".Main", ext); assertEquals(ext, Dex.externalDisplay(ctx)); assertTrue(Dex.learned());
        assertEquals(TvActivity.class.getName(), started().getComponent().getClassName());
        KeyEvent g = new KeyEvent(0, KeyEvent.KEYCODE_BUTTON_MODE); assertTrue(s.onKeyEvent(g)); assertTrue(s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_MODE))); assertNotNull(started());
        String t = Report.text(ctx); assertTrue(t, t.contains("DeX display used: " + ext + " (learned)")); assertTrue(t, t.contains("an app")); assertFalse(t, t.contains("t.kodi"));
        ShadowDisplayManager.removeDisplay(ext); run(100); assertEquals(-1, Dex.externalDisplay(ctx)); assertFalse(s.onKeyEvent(g)); // losgekoppeld
        SystemClockAdvance(); ext = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); front(s, "t.home", "t.home.Main", ext); assertEquals(ext, Dex.externalDisplay(ctx)); // ander startscherm
        ShadowDisplayManager.removeDisplay(ext); run(100); s.onDestroy();
    }
    @Test @Config(qualifiers = "w384dp-h832dp-port-xhdpi") public void reportOnPhone() throws Exception {
        assertTrue(setup().contains("Rapport bekijken"));
        Activity r = Robolectric.buildActivity(Report.class).setup().get(); List<String> l = new ArrayList<>(); texts(r.getWindow().getDecorView(), l);
        assertTrue(l.toString(), l.toString().contains("DeX TV report")); View d = r.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/rapport.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        ((View) find(d, "Kopiëren")).performClick(); assertTrue(ctx.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString().startsWith("DeX TV report"));
    }

    @Implements(value = Dex.class, isInAndroidSdk = false) public static class ShTablet {
        static boolean on;
        @Implementation protected static int externalDisplay(Context c) { return -1; }
        @Implementation protected static boolean onTablet(Context c) { return on; }
    }
    @Test @Config(shadows = ShDex.class) public void neverOverAnOpenWindow() {
        String P = "com.sec.android.app.desktoplauncher", D = P + ".Main";
        dex = 2; DexHomeService s = service(); app("Instellingen", "t.set", -1, 0);
        String page = P + ".TaskbarSettingsActivity";                                // hoort bij het pakket van het bureaublad
        android.content.pm.ActivityInfo x = new android.content.pm.ActivityInfo(); x.name = page; x.packageName = P;
        x.applicationInfo = new android.content.pm.ApplicationInfo(); x.applicationInfo.packageName = P;
        shadowOf(ctx.getPackageManager()).addOrUpdateActivity(x);
        desktop(s, page, 2); run(3000); assertNull(started());
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.set", "t.set.Main"); run(300);
        desktop(s, D, 2); run(3000); assertNull(started());                          // bureaublad flitst even voorbij
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        e.setPackageName(P); e.setClassName(D);
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId",
            org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, 2));
        s.onAccessibilityEvent(e); run(200);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.set", "t.set.Main"); run(3000); assertNull(started()); // app komt erna
        TvActivity.resumed = true; desktop(s, D, 2); assertNull(started()); TvActivity.resumed = false;
        desktop(s, D, 2); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName()); // echt terug naar het bureaublad
        assertFalse(Dex.isDesktop(ctx, "com.sec.android.app.launcher", "com.android.quickstep.RecentsActivity"));
        dex = -1;
    }
    String setup() { List<String> l = new ArrayList<>(); texts(Robolectric.buildActivity(SetupActivity.class).setup().get().getWindow().getDecorView(), l); return l.toString(); }
    @Test public void serviceOffAfterUpdate() {
        start(); run(1500); assertFalse(a.overlayForTest());                    // nooit aangezet: niet zeuren
        new Store(ctx).serviceSeen(true); start(); run(1500);
        assertTrue(a.overlayForTest()); assertTrue(focus(), focus().startsWith("3. Accessibility"));       // simulator: niets beperkt
        android.app.AppOpsManager m = ctx.getSystemService(android.app.AppOpsManager.class);
        String[] step = {"1. Accessibility:", "2. Apps:", "3. Accessibility:"};
        String apps = android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, acc = android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS;
        for (int n = 0; n < 3; n++) {                                           // na elk bezoek staat de volgende stap klaar
            shadowOf(m).setMode("android:access_restricted_settings", android.os.Process.myUid(), ctx.getPackageName(), n == 0 ? 2 : n == 1 ? 1 : 0);
            ac.windowFocusChanged(false); ac.windowFocusChanged(true); settle();
            assertTrue(focus(), focus().startsWith(step[n])); shot("63-dienst-" + (n + 1));
            key(KeyEvent.KEYCODE_BUTTON_A); Intent to = started(); assertEquals(n == 1 ? apps : acc, to.getAction());
            String s = setup(); assertEquals(s, n > 0, s.contains("aan te zetten  ✓")); assertEquals(s, n > 1, s.contains("toestemming  ✓"));
        }
        go("Later"); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.overlayForTest());
        ac.windowFocusChanged(false); ac.windowFocusChanged(true); run(1500); assertFalse(a.overlayForTest()); // één keer
        android.provider.Settings.Secure.putString(ctx.getContentResolver(), "enabled_accessibility_services",
            new android.content.ComponentName(ctx, DexHomeService.class).flattenToString());
        assertTrue(setup().contains("staat aan")); start(); run(1500); assertFalse(a.overlayForTest());
    }
    @Test @Config(shadows = ShTablet.class) public void opensOnTabletScreen() {
        String D = "com.sec.android.app.desktoplauncher.Main";
        ShTablet.on = false; DexHomeService s = service();
        desktop(s, D, 0); assertNull(started());                                    // gewone tablet
        ShTablet.on = true; s.onConfigurationChanged(ctx.getResources().getConfiguration());
        assertNull(started()); run(3000); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName());
        s.onConfigurationChanged(ctx.getResources().getConfiguration()); run(3000); assertNull(started()); // niet opnieuw
        desktop(s, D, 0); assertNotNull(started());                                 // Home in DeX
        SystemClockAdvance(); new Store(ctx).autoInternal(false);
        desktop(s, D, 0); assertNull(started());                                    // uitgezet
        new Store(ctx).autoInternal(true); new Store(ctx).paused(true);
        ShTablet.on = false; s.onConfigurationChanged(ctx.getResources().getConfiguration());
        assertFalse(new Store(ctx).paused()); run(3000); assertNull(started());     // DeX gestopt
        ShTablet.on = true; ctx.sendBroadcast(new Intent(Dex.ENTER));
        run(3000); assertNotNull(started());
        ShTablet.on = false;
    }
    @Test public void taskbarPage() {
        start(); key(KeyEvent.KEYCODE_BUTTON_START);
        choose("Samsung DeX"); go("Dienst van DeX TV: Staat uit"); shot("60-hoofdmenu");
        choose("Taakbalk van DeX"); shot("61-taakbalk");
        key(KeyEvent.KEYCODE_BUTTON_A); Intent to = started();
        assertEquals(android.provider.Settings.ACTION_SETTINGS, to.getAction()); assertTrue((to.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0);
    }

    // ---- controller als muis en schermtoetsenbord
    static KeyEvent up(int k) { return new KeyEvent(1, k); }
    static MotionEvent stick(float lx, float ly, float ry, float hatX, float hatY) {
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties();
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        c.setAxisValue(MotionEvent.AXIS_X, lx); c.setAxisValue(MotionEvent.AXIS_Y, ly); c.setAxisValue(MotionEvent.AXIS_RZ, ry);
        c.setAxisValue(MotionEvent.AXIS_HAT_X, hatX); c.setAxisValue(MotionEvent.AXIS_HAT_Y, hatY);
        return MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 1, new MotionEvent.PointerProperties[] {pp},
            new MotionEvent.PointerCoords[] {c}, 0, 0, 1, 1, 5, 0, InputDevice.SOURCE_JOYSTICK, 0);
    }
    void run(int ms) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms)); }

    @Test public void joystickMouseInLauncher() {
        start();
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Controller"); choose("Joystick en muis: Joystick als pijltjes");
        choose("Joystick als muis: uit"); assertEquals("Joystick als muis: aan", focus());
        go("Gevoeligheid"); key(KeyEvent.KEYCODE_DPAD_RIGHT); key(KeyEvent.KEYCODE_DPAD_RIGHT); key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals(8, new Store(ctx).pointerSpeed()); assertTrue(focus(), focus().contains("8"));
        for (int n = 0; n < 3; n++) key(KeyEvent.KEYCODE_BUTTON_B);
        for (int n = 0; n < 40 && "Disney+".equals(focus()); n++) {
            a.dispatchGenericMotionEvent(stick(0, .5f, 0, 0, 0)); run(16);
        }
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(100);
        String under = focus(); shot("11-muis");
        assertNotEquals("Disney+", under);
        key(KeyEvent.KEYCODE_BUTTON_A); assertNotNull(started()); back();
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 1, 0)); run(50);      // pijltjeskruis blijft werken
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(100);
        assertNotEquals(under, focus());
    }

    // ---- knopindeling, dode zone en trillen
    static final int A = KeyEvent.KEYCODE_BUTTON_A, B = KeyEvent.KEYCODE_BUTTON_B, X = KeyEvent.KEYCODE_BUTTON_X;
    List<String> buzz = new ArrayList<>();
    void motor() {
        Rumble.motor = new Rumble.Motor() {
            @Override public void play(long[] ms, int[] force) { buzz.add(ms.length + "x" + ms[0] + "@" + force[0]); }
            @Override public void stop() { buzz.add("stop"); }
        };
    }

    @Test public void controllerSettings() {
        motor(); start(); Store st = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Controller"); shot("30-controller");
        choose("Dode zone"); go("Linkerstick"); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals(20, st.deadZone(false));
        go("Rechterstick"); key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals(16, st.deadZone(true)); assertEquals(20, st.deadZone(false));
        a.dispatchGenericMotionEvent(stick(.07f, 0, 0, 0, 0)); run(50); shot("31-dode-zone");
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0));
        key(B); assertTrue(focus(), focus().startsWith("Dode zone: Links 20%, rechts 16%"));
        choose("Joystick en muis"); shot("32-joystick"); key(B);
        buzz.clear(); choose("Trillen"); go("Sterkte"); key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals(3, st.rumbleStrength()); assertTrue(buzz.toString(), buzz.contains("3x120@150")); shot("33-trillen");
        choose("Bij typen: aan"); assertFalse(st.rumble(Rumble.TYPE)); key(B);
        choose("Alles van de controller herstellen");
        assertEquals(18, st.deadZone(false)); assertEquals(2, st.rumbleStrength()); assertTrue(st.rumble(Rumble.TYPE));
    }

    @Test public void buttonPresetsAndCustom() {
        start(); Store st = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Controller"); choose("Knoppen: Standaard"); shot("34-knoppen");
        choose("A en B omgewisseld"); assertEquals(1, st.buttons()); assertTrue(focus(), focus().contains("✓"));
        key(A); key(A); key(A); assertFalse(a.overlayForTest());                       // A is nu terug
        shot("35-omgewisseld"); key(B); assertNotNull(started()); back();             // en B opent
        assertEquals("X", Buttons.of(st).keyFor(Buttons.OPTIONS));
        // eigen indeling, vertrekkend van de standaard
        st.buttons(0); key(KeyEvent.KEYCODE_BUTTON_START); choose("Controller"); choose("Knoppen"); choose("Eigen indeling");
        choose("X: Zoeken"); shot("36-taak"); choose("Dempen"); assertTrue(focus(), focus().equals("X: Dempen")); shot("37-eigen");
        choose("LB: Vorig"); choose("Openen"); assertEquals("LB: Openen of klikken", focus());
        choose("A: Openen"); choose("Zoeken"); assertEquals("A: Zoeken", focus());     // mag: LB opent nog
        for (int i = 0; !focus().startsWith("LB"); i++) { assertTrue(i < 20); key(KeyEvent.KEYCODE_DPAD_DOWN); }
        int L = KeyEvent.KEYCODE_BUTTON_L1; key(L);
        for (int i = 0; !focus().startsWith("Niets"); i++) { assertTrue(i < 20); key(KeyEvent.KEYCODE_DPAD_UP); }
        String before = st.customButtons(); key(L);
        Buttons b = Buttons.of(st); assertNotNull(b.keyFor(Buttons.OPEN)); assertNotNull(b.keyFor(Buttons.BACK));  // nooit vastzitten
        // View en Menu samen: altijd terug naar standaard
        ev(0, KeyEvent.KEYCODE_BUTTON_SELECT, 0); ev(0, KeyEvent.KEYCODE_BUTTON_START, 0); run(1500); assertEquals(Buttons.CUSTOM, st.buttons());
        run(1700); assertEquals(0, st.buttons());
        ev(1, KeyEvent.KEYCODE_BUTTON_SELECT, 0); ev(1, KeyEvent.KEYCODE_BUTTON_START, 0);
    }

    @Test public void customNeverLosesOpenOrBack() {
        Store st = new Store(ctx); java.util.Random r = new java.util.Random(5); Buttons.startCustom(st);
        for (int i = 0; i < 3000; i++) {
            Buttons.assign(st, r.nextInt(Buttons.CODES.length), r.nextInt(Buttons.ACTIONS.length));
            Buttons b = Buttons.of(st);
            assertNotNull(b.keyFor(Buttons.OPEN)); assertNotNull(b.keyFor(Buttons.BACK));
        }
        st.customButtons("rommel"); assertEquals("A", Buttons.of(st).keyFor(Buttons.OPEN));
        st.customButtons("0,0,0,0,0,0,0,0,0,0,0,0"); assertEquals("A", Buttons.of(st).keyFor(Buttons.OPEN));
        st.buttons(99); assertEquals("B", Buttons.of(st).keyFor(Buttons.BACK));
    }

    @Test public void deadZonesPerStick() {
        Store st = new Store(ctx); final float[] got = new float[2]; final List<Integer> trig = new ArrayList<>();
        Pad p = new Pad(new Pad.Listener() {
            public void pointer(float dx, float dy) { got[0] += Math.abs(dx) + Math.abs(dy); }
            public void scroll(float x, float y) { got[1] += Math.abs(y); }
            public void arrow(int dx, int dy) {}
            public void trigger(int c, boolean d) { trig.add(d ? c : -c); }
        });
        p.stickIsMouse = true; st.deadZone(false, 30); st.deadZone(true, 10); p.configure(st);
        p.feed(stick(.25f, 0, .2f, 0, 0)); run(100); assertEquals(0, got[0], 0); assertTrue(got[1] > 0);  // enkel rechts voorbij de dode zone
        got[1] = 0; p.feed(stick(.5f, 0, .08f, 0, 0)); run(100); assertTrue(got[0] > 0); assertEquals(0, got[1], 0);
        st.sticksSwapped(true); p.configure(st); got[0] = got[1] = 0;
        p.feed(stick(.25f, .25f, .2f, 0, 0)); run(100); assertTrue(got[0] > 0);
        p.feed(stick(0, 0, 0, 0, 0)); run(100); p.stop();
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties(); MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        for (float v : new float[] {.4f, .8f, .4f, .1f}) {
            c.setAxisValue(MotionEvent.AXIS_BRAKE, v);
            p.feed(MotionEvent.obtain(0, 0, 2, 1, new MotionEvent.PointerProperties[] {pp}, new MotionEvent.PointerCoords[] {c}, 0, 0, 1, 1, 5, 0, InputDevice.SOURCE_JOYSTICK, 0));
        }
        assertEquals(java.util.Arrays.asList(KeyEvent.KEYCODE_BUTTON_L2, -KeyEvent.KEYCODE_BUTTON_L2), trig);
    }

    @Test public void rumbleMoments() {
        motor(); start(); Store st = new Store(ctx);
        buzz.clear(); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertTrue(buzz.toString(), buzz.isEmpty());   // bewegen staat standaard uit
        st.rumble(Rumble.MOVE, true); key(KeyEvent.KEYCODE_BUTTON_Y); assertEquals("1x45@128", buzz.get(0)); key(B);
        key(X); buzz.clear(); a.dispatchGenericMotionEvent(stick(0, 0, 0, 1, 0)); run(50); a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(50); key(A); assertTrue(buzz.toString(), buzz.contains("1x30@83") && buzz.contains("1x22@60"));  // typen en bewegen
        st.rumbleStrength(0); buzz.clear(); key(B); assertTrue(buzz.isEmpty());
        ev(0, KeyEvent.KEYCODE_ENTER, 0); ev(1, KeyEvent.KEYCODE_ENTER, 0); assertTrue(buzz.isEmpty()); // toetsenbord trilt nooit
        st.rumbleStrength(3);
        for (int n : Logo.NUMBERS) {
            buzz.clear(); Rumble.intro(st, Logo.bass(n)); assertEquals(1, buzz.size());
            assertTrue(Logo.bass(n).length() * 60 <= 3600);
        }
    }

    void back() { a.onWindowFocusChanged(false); a.onWindowFocusChanged(true); settle(); }

    @Test public void appOpensFromItsTile() {
        start();
        ev(0, A, 0); ev(1, A, 0);
        assertNotNull(a.zoomForTest()); assertNull(started()); run(140); shotNow("38-openen");
        run(400); Intent i = started(); assertNotNull(i);
        a.dispatchKeyEvent(new KeyEvent(0, A)); a.dispatchKeyEvent(new KeyEvent(1, A)); run(300); assertNull(started()); // geen tweede keer
        shotNow("39-open"); ac.windowFocusChanged(false); ac.pause().stop(); run(5000); assertNotNull(a.zoomForTest());   // blijft klaar voor de terugweg
        ac.start().resume(); ac.windowFocusChanged(true); run(20); run(100); shotNow("40-terug"); run(600);
        assertNull(a.zoomForTest()); assertEquals("Disney+", focus()); shot("41-terug");
        // app in een venster: het tv-scherm erachter herstelt zich
        key(A); assertNotNull(started()); ac.windowFocusChanged(false); run(2000); assertNull(a.zoomForTest());
        ac.windowFocusChanged(true); settle();
        // app komt nooit vooraan
        key(A); run(3500); assertNull(a.zoomForTest());
        android.os.Bundle b = Dex.fullscreen(ctx, 2);
        assertEquals(1, b.getInt("android.activity.windowingMode")); assertEquals(2, b.getInt("android.activity.launchDisplayId"));
        assertTrue(((Rect) b.getParcelable("android:activity.launchBounds")).isEmpty());
    }
    void shotNow(String name) {
        View d = a.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    @Test @Config(shadows = ShDex.class) public void buttonsInOtherApps() {
        motor(); dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false;
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(5000);
        ShadowAccessibilityService sh = shadowOf(s); Store st = new Store(ctx); int W = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        event(s, W, "t.chrome", "t.chrome.Main");
        for (int k : new int[] {A, B, X}) assertFalse(s.onKeyEvent(down(k)));          // standaard: de app krijgt alles
        st.buttons(1); DexHomeService.refresh();
        tap(s, A); assertEquals(Integer.valueOf(1), sh.getGlobalActionsPerformed().get(0));    // terug
        tap(s, B); assertEquals(Integer.valueOf(20), sh.getGlobalActionsPerformed().get(1));   // openen
        event(s, W, "t.mc", "t.mc.Main"); assertFalse(s.onKeyEvent(down(A)));          // game: afblijven
        event(s, W, "t.chrome", "t.chrome.Main"); s.field = true;
        tap(s, KeyEvent.KEYCODE_BUTTON_SELECT); KeyboardView kb = s.keyboardForTest(); assertNotNull(kb);
        kb.measure(0, 0); kb.layout(0, 0, kb.getMeasuredWidth(), kb.getMeasuredHeight());
        buzz.clear(); tap(s, B); assertEquals("a", s.typed.toString()); assertEquals("[1x30@83]", buzz.toString());
        tap(s, X); assertEquals("a ", s.typed.toString());                             // ook X en Y omgewisseld
        tap(s, A); assertNull(s.keyboardForTest());
        assertEquals("B typen  •  Y wissen  •  X spatie  •  Menu enter  •  A sluiten", Buttons.of(st).keyboardHint());
        st.buttons(2); DexHomeService.refresh(); tap(s, KeyEvent.KEYCODE_BUTTON_Y);    // media: dempen
        s.onDestroy();
    }

    @Test public void stickAsArrowsInLauncher() {
        start();
        a.dispatchGenericMotionEvent(stick(.9f, 0, 0, 0, 0)); run(50); assertEquals("Kodi", focus());
        run(500); assertNotEquals("Kodi", focus());                      // vasthouden herhaalt
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(100);
    }

    public static class Fake extends DexHomeService {
        StringBuilder typed = new StringBuilder(); boolean field;
        @Override android.view.inputmethod.EditorInfo textField() {
            if (!field) return null;
            android.view.inputmethod.EditorInfo e = new android.view.inputmethod.EditorInfo(); e.inputType = 1; return e;
        }
        @Override void commit(String s) { typed.append(s); }
        @Override void send(int k) { typed.append('{').append(k).append('}'); }
    }
    void event(DexHomeService s, int type, String pkg, String cls) {
        AccessibilityEvent e = AccessibilityEvent.obtain(type); e.setPackageName(pkg); e.setClassName(cls);
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId",
            org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, dex));
        s.onAccessibilityEvent(e); run(300);
    }
    static KeyEvent down(int k) { return new KeyEvent(0, k); }
    void tap(DexHomeService s, int k) { assertTrue(s.onKeyEvent(down(k))); run(20); assertTrue(s.onKeyEvent(up(k))); run(20); }

    @Test @Config(shadows = ShDex.class) public void mouseAndKeyboardInOtherApps() {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi");
        TvActivity.focused = false;
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(5000);
        ShadowAccessibilityService sh = shadowOf(s);
        int W = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, C = AccessibilityEvent.TYPE_VIEW_CLICKED;
        event(s, W, "t.chrome", "t.chrome.Main");
        assertFalse(s.wantsStickForTest());                              // pijltjesmodus: joystick naar de app
        new Store(ctx).joystickMouse(true); DexHomeService.refresh(); assertTrue(s.wantsStickForTest());
        event(s, W, "t.mc", "t.mc.Main"); assertFalse(s.wantsStickForTest());   // game
        assertTrue(s.onKeyEvent(down(KeyEvent.KEYCODE_BUTTON_MODE))); run(700);
        assertTrue(s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_MODE)));
        assertTrue(s.wantsStickForTest()); assertNull(started());        // ingedrukt houden wisselt, opent niets
        event(s, W, "t.chrome", "t.chrome.Main");

        s.onMotionEvent(stick(1, 0, 0, 0, 0)); run(300); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        float[] c = s.cursorForTest(); assertTrue(c[0] > 1000 && c[0] < 1920); assertEquals(540, c[1], 1);
        tap(s, KeyEvent.KEYCODE_BUTTON_A);
        assertEquals(1, sh.getGesturesDispatched().size());
        s.onMotionEvent(stick(0, 0, 1, 0, 0)); run(20); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        assertEquals(2, sh.getGesturesDispatched().size());              // rechterstick scrolt
        s.onMotionEvent(stick(0, 0, 0, 0, 1)); run(20); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        assertEquals(Integer.valueOf(17), sh.getGlobalActionsPerformed().get(0)); // pijltje omlaag

        event(s, C, "t.chrome", "android.widget.EditText"); assertNull(s.keyboardForTest());
        s.field = true;
        run(3000); event(s, C, "t.chrome", "android.widget.EditText"); assertNull(s.keyboardForTest()); // niet met controller
        assertFalse(s.onKeyEvent(down(KeyEvent.KEYCODE_BUTTON_A)));      // geen muispijl: A gaat naar de app
        event(s, C, "t.chrome", "android.widget.EditText"); KeyboardView kb = s.keyboardForTest(); assertNotNull(kb);
        kb.measure(0, 0); kb.layout(0, 0, kb.getMeasuredWidth(), kb.getMeasuredHeight());
        assertEquals("a", kb.selectedForTest());
        tap(s, KeyEvent.KEYCODE_BUTTON_A);
        s.onMotionEvent(stick(0, 0, 0, 1, 0)); run(20); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        tap(s, KeyEvent.KEYCODE_BUTTON_A); tap(s, KeyEvent.KEYCODE_BUTTON_Y); tap(s, KeyEvent.KEYCODE_BUTTON_X);
        assertEquals("az {67}", s.typed.toString());
        assertEquals(2, sh.getGesturesDispatched().size());              // toetsen klikken niet in de app
        Bitmap b = Bitmap.createBitmap(kb.getWidth(), kb.getHeight(), Bitmap.Config.ARGB_8888); kb.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/12-toetsenbord.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
        KeyEvent real = new KeyEvent(0, 0, 0, KeyEvent.KEYCODE_Q, 0, 0, 7, 0, 0, InputDevice.SOURCE_KEYBOARD);
        assertFalse(s.onKeyEvent(real)); assertNull(s.keyboardForTest()); // echt toetsenbord neemt over
        assertTrue(s.onKeyEvent(down(KeyEvent.KEYCODE_BUTTON_SELECT))); assertNotNull(s.keyboardForTest());
        s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_SELECT));
        tap(s, KeyEvent.KEYCODE_BUTTON_B); assertNull(s.keyboardForTest());
        s.onDestroy();
    }

    // ---- gsm als afstandsbediening
    interface Ok { boolean yes(); }
    static void wait(String what, Ok ok) throws Exception {
        long end = System.nanoTime() + 12000000000L;
        while (!ok.yes()) {
            if (System.nanoTime() > end) fail("Kwam niet: " + what);
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(10)); Thread.sleep(10);
        }
    }
    static class Phone implements be.dextv.remote.PhoneForTest.Events {
        final List<String> got = Collections.synchronizedList(new ArrayList<String>()); Bitmap image;
        public void on(String s) { got.add(s); }
        public void image(Bitmap b) { image = b; got.add("beeld"); }
        boolean has(String s) { return got.contains(s); }
    }
    public static class RemoteFake extends Fake {
        int shots, color = 0xFF204080; int erased;
        @Override void erase(int n) { erased += n; typed.setLength(Math.max(0, typed.length() - n)); }
        @Override void capture(Remote to, int d, java.util.concurrent.Executor on) {
            shots++; Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); b.eraseColor(color); shot(to, small(b), -1);
        }
    }

    /** Vlot beeld van begin tot einde: koppelen met de code, scrcpy klaarzetten en starten, beeld naar de gsm, en foutopsporing weer uit. */
    @Test @Config(shadows = ShDex.class) public void fastPicture() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest(); be.dextv.adb.AdbTest.start(ctx.getFilesDir(), "482913");
        final List<String> asked = Collections.synchronizedList(new ArrayList<String>()); final boolean[] open = {true};
        Fast.portsForTest = new Fast.Ports() { public int find(String t, int ms) { asked.add(t); return !open[0] ? 0 : t.equals(Fast.PAIR) ? be.dextv.adb.AdbTest.pairAt : be.dextv.adb.AdbTest.connectAt; } };
        final android.content.ContentResolver cr = ctx.getContentResolver(); android.provider.Settings.Global.putInt(cr, "adb_wifi_enabled", 1);
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); run(5000);
        final Store st = new Store(ctx); st.remote(true); st.remoteMirror(true); DexHomeService.refresh();
        final Phone p = new Phone(); be.dextv.remote.PhoneForTest ph = new be.dextv.remote.PhoneForTest(ctx, p); ph.open("127.0.0.1", DexHomeService.remote().port());
        wait("pincode", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        ph.send("pin " + ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""));
        wait("verbonden", new Ok() { public boolean yes() { return p.has("fast 0"); } });
        ph.send("adb 482913"); ph.send("v 2"); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); } assertTrue(asked.isEmpty()); assertFalse(DexHomeService.remote().filmed()); // staat uit
        st.fast(true); DexHomeService.refresh(); wait("te koppelen", new Ok() { public boolean yes() { return p.has("fast 1"); } });
        ph.send("adb 111111"); wait("foute code", new Ok() { public boolean yes() { return p.has("adb no Die code klopt niet. Open een nieuwe code op je tablet en probeer het opnieuw."); } }); assertFalse(st.fastPaired());
        open[0] = false; ph.send("adb 482913"); wait("geen venster", new Ok() { public boolean yes() { for (String x : p.got.toArray(new String[0])) if (x.startsWith("adb no Ik vind het venster")) return true; return false; } }); open[0] = true;
        shadowOf((android.app.Application) ctx).grantPermissions("android.permission.WRITE_SECURE_SETTINGS");
        ph.send("adb 482913"); wait("gekoppeld", new Ok() { public boolean yes() { return p.has("adb ok") && p.has("fast 2"); } }); assertTrue(st.fastPaired());
        assertTrue(be.dextv.adb.AdbTest.services.contains("exec:pm grant be.dextv.launcher android.permission.WRITE_SECURE_SETTINGS")); assertEquals(0, android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 9));
        // kijken
        ph.send("v 2"); wait("beeld", new Ok() { public boolean yes() { return p.has("size 960 540") && p.has("video 1 100") && p.has("video 2 101") && p.has("video 0 103"); } });
        assertEquals(1, android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 9)); String run = ""; for (String x : be.dextv.adb.AdbTest.services.toArray(new String[0])) if (x.contains("app_process")) run = x;
        assertTrue(run, run.contains("com.genymobile.scrcpy.Server 5.2 scid=") && run.contains(" display_id=" + dex + " ")); assertEquals(0, s.shots);
        // een tweede gsm-scherm dat later begint krijgt eerst de codec; daarna stoppen en foutopsporing uit
        p.got.clear(); ph.send("v 2"); wait("opnieuw codec", new Ok() { public boolean yes() { return p.has("size 960 540") && p.has("video 1 100"); } }); assertFalse(p.has("video 0 103"));
        ph.send("v 0"); wait("gestopt", new Ok() { public boolean yes() { return !DexHomeService.remote().filmed(); } }); assertEquals(1, android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 9));
        run(61000); wait("uit", new Ok() { public boolean yes() { return android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 9) == 0; } });
        // de tablet uitschakelen: met koppeling meteen, anders of als het niet lukt via het menu van Android
        final ShadowAccessibilityService sh = shadowOf(s); int g = sh.getGlobalActionsPerformed().size(); st.powerDirect(true);
        assertTrue(DexHomeService.powerOff()); wait("uitschakelen", new Ok() { public boolean yes() { return be.dextv.adb.AdbTest.services.contains("exec:svc power shutdown") && android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 9) == 0; } }); wait("onthouden", new Ok() { public boolean yes() { return st.adbLeft(); } });
        for (int i = 0; i < 10; i++) { run(20); Thread.sleep(10); } assertEquals(g, sh.getGlobalActionsPerformed().size()); run(21000); assertEquals(g + 1, sh.getGlobalActionsPerformed().size()); assertEquals(6, (int) sh.getGlobalActionsPerformed().get(g));
        open[0] = false; final int before = sh.getGlobalActionsPerformed().size(); assertTrue(DexHomeService.powerOff()); wait("menu", new Ok() { public boolean yes() { return sh.getGlobalActionsPerformed().size() == before + 1; } }); open[0] = true;
        int calls = Collections.frequency(be.dextv.adb.AdbTest.services, "exec:svc power shutdown"); st.fastPaired(false); g = sh.getGlobalActionsPerformed().size(); assertTrue(DexHomeService.powerOff()); assertEquals(g + 1, sh.getGlobalActionsPerformed().size());
        assertEquals(calls, Collections.frequency(be.dextv.adb.AdbTest.services, "exec:svc power shutdown")); st.fastPaired(true); assertEquals(1, calls);
        // de gsm kiest schermbeeld en soort beeld
        p.got.clear(); ph.send("set picture 0 1"); wait("uit via gsm", new Ok() { public boolean yes() { return p.has("mirror 0") && p.has("fast 0") && p.has("picture 0 1"); } }); assertFalse(st.remoteMirror()); assertTrue(st.fast());
        ph.send("set picture 1 0"); wait("gewoon via gsm", new Ok() { public boolean yes() { return p.has("mirror 1") && p.has("picture 1 0"); } }); assertTrue(st.remoteMirror()); assertFalse(st.fast()); ph.send("set picture 2 1"); ph.send("set picture 1");
        ph.send("set picture 1 1"); wait("vlot via gsm", new Ok() { public boolean yes() { return p.has("fast 2") && p.has("picture 1 1"); } }); assertTrue(st.fast());
        // niet te vinden: de gsm valt terug op het gewone beeld
        open[0] = false; p.got.clear(); ph.send("v 2"); wait("mislukt", new Ok() { public boolean yes() { for (String x : p.got.toArray(new String[0])) if (x.startsWith("nofast Ik vind draadloze")) return true; return false; } }); ph.send("v 1"); wait("gewoon beeld", new Ok() { public boolean yes() { return p.image != null; } });
        java.lang.reflect.Field ff = DexHomeService.class.getDeclaredField("fast"); ff.setAccessible(true); Fast old = (Fast) ff.get(s); ff = Fast.class.getDeclaredField("worker"); ff.setAccessible(true);
        ph.close(); s.onDestroy(); if (old != null) assertTrue(((java.util.concurrent.ExecutorService) ff.get(old)).awaitTermination(20, java.util.concurrent.TimeUnit.SECONDS)); // de vorige dienst ruimt eerst zelf op
        Fast.portsForTest = null; st.adbLeft(true); android.provider.Settings.Global.putInt(cr, "adb_wifi_enabled", 1); RemoteFake t = Robolectric.buildService(RemoteFake.class).create().get(); t.onServiceConnected();
        wait("uit na herstart", new Ok() { public boolean yes() { return android.provider.Settings.Global.getInt(cr, "adb_wifi_enabled", 9) == 0 && !st.adbLeft(); } }); t.onDestroy(); // na een herstart zeker uit
    }

    /** Taal kiezen op de tv en op de gsm: de andere volgt, open instellingen blijven open, en de taal van de tablet blijft. */
    @Test @Config(shadows = ShDex.class) public void languages() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); Remote.resetPauseForTest(); String device = Locale.getDefault().toString() + ctx.getResources().getConfiguration().getLocales();
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); start(); run(5000); TvActivity.current = a; TvActivity.focused = true;
        st().remote(true); DexHomeService.refresh(); final Phone p = new Phone(); be.dextv.remote.PhoneForTest ph = new be.dextv.remote.PhoneForTest(ctx, p); ph.open("127.0.0.1", DexHomeService.remote().port());
        wait("pincode", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        ph.send("pin " + ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""));
        wait("taal bij het verbinden", new Ok() { public boolean yes() { return p.has("lang nl"); } });
        // op de tv, langs het scherm
        final View root = a.getWindow().getDecorView(); menu().main(8); settle(); View v = starts(root, "Taal van de app"); assertNotNull(v); press(v); settle(); v = starts(root, "English"); assertNotNull(v); press(v); settle();
        assertEquals("en", be.dextv.link.Taal.code()); wait("gsm volgt", new Ok() { public boolean yes() { return p.has("lang en"); } }); assertNotNull("rij", starts(root, "English  ✓")); assertTrue(focus(), String.valueOf(root.findFocus().getContentDescription()).startsWith("English")); assertNotNull("venster", starts(root, "Appearance")); assertNotNull("tab", starts(root, "For you")); assertTrue("open", a.overlayForTest());
        // op de gsm
        ph.send("set lang fr"); wait("tv volgt", new Ok() { public boolean yes() { return be.dextv.link.Taal.code().equals("fr") && p.has("lang fr"); } }); settle(); assertNotNull(starts(root, "Pour vous")); assertTrue(a.overlayForTest());
        for (String x : new String[] {"set lang ", "set lang xx", "set lang ../nl", "set lang FR"}) ph.send(x); ph.send("b nix"); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); } assertEquals("fr", be.dextv.link.Taal.code());
        assertEquals("fr", ctx.getSharedPreferences("taal", 0).getString("taal", "")); assertEquals(device, Locale.getDefault().toString() + ctx.getResources().getConfiguration().getLocales());
        // een vers begin leest de bewaarde keuze
        java.lang.reflect.Field n = be.dextv.link.Taal.class.getDeclaredField("started"); n.setAccessible(true); n.set(null, false); be.dextv.link.Taal.start(ctx); assertEquals("Pour vous", be.dextv.link.Taal.t("Voor jou"));
        be.dextv.link.Taal.set(ctx, "nl"); ph.close(); s.onDestroy(); TvActivity.current = null; TvActivity.focused = false; dex = -1;
    }

    @Test @Config(shadows = ShDex.class) public void phoneAsRemote() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest();
        android.provider.Settings.Global.putString(ctx.getContentResolver(), "device_name", "Tab van Tester");
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); run(5000);
        assertNull(DexHomeService.remote());                                          // standaard uit
        Store st = new Store(ctx); st.remote(true); DexHomeService.refresh(); assertNotNull(DexHomeService.remote());
        final int port = DexHomeService.remote().port();
        android.provider.Settings.Global.putString(ctx.getContentResolver(), "device_name", "Gsm Tester");
        final Phone p = new Phone(); be.dextv.remote.PhoneForTest ph = new be.dextv.remote.PhoneForTest(ctx, p);
        ph.open("127.0.0.1", port);
        wait("pincode", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        View pin = s.pinForTest(); assertNotNull(pin);
        android.widget.LinearLayout l = (android.widget.LinearLayout) pin;
        assertEquals("Gsm Tester wil verbinden", ((android.widget.TextView) l.getChildAt(0)).getText().toString());
        String code = ((android.widget.TextView) l.getChildAt(1)).getText().toString().replace(" ", "");
        pin.measure(View.MeasureSpec.makeMeasureSpec(800, 1 << 30), View.MeasureSpec.makeMeasureSpec(380, 1 << 30)); pin.layout(0, 0, 800, 380);
        Bitmap b = Bitmap.createBitmap(800, 380, Bitmap.Config.ARGB_8888); pin.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("/tmp/shots/90-pincode.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        final ShadowAccessibilityService sh = shadowOf(s);
        ph.send("pin 12345x");
        wait("foute pincode", new Ok() { public boolean yes() { return p.has("pin 2"); } });
        assertEquals(0, sh.getGlobalActionsPerformed().size());                        // zonder koppeling geen opdrachten
        ph.send("pin " + code);
        wait("verbonden", new Ok() { public boolean yes() { return p.has("verbonden Tab van Tester"); } });
        assertNull(s.pinForTest()); assertEquals("Gsm Tester", st.phones().get(0)[2]);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main");
        ph.send("b back"); ph.send("b down"); ph.send("b ok");
        wait("knoppen", new Ok() { public boolean yes() { return sh.getGlobalActionsPerformed().size() == 3; } });
        assertEquals("[1, 17, 20]", sh.getGlobalActionsPerformed().toString());
        ph.send("m 0.1 0"); ph.send("c"); ph.send("p 0.5 0.25"); ph.send("w 0.5 0.8 0.5 0.2 200"); ph.send("m NaN 0"); ph.send("x"); ph.send("p"); ph.send("b nep");
        wait("klikken", new Ok() { public boolean yes() { return sh.getGesturesDispatched().size() == 3; } });
        RectF r = new RectF(); sh.getGesturesDispatched().get(1).description().getStroke(0).getPath().computeBounds(r, true);
        assertEquals(960, r.centerX(), 1); assertEquals(270, r.centerY(), 1);
        s.field = true; DexHomeService.refresh();
        wait("tekstveld", new Ok() { public boolean yes() { return p.has("field 1"); } });
        ph.send("t 0 Hallo  wereld é€"); ph.send("t 2 !"); ph.send("e enter");
        wait("typen", new Ok() { public boolean yes() { return s.typed.toString().contains("{"); } });
        assertEquals("Hallo  wereld !{66}", s.typed.toString()); s.field = false;
        // een oudere gsm-app krijgt de nieuwe aangeboden, en pas op vraag het bestand
        int now = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionCode; assertTrue(now > 1);
        ph.send("version 9"); ph.send("version x"); ph.send("version 99999999999"); ph.send("version 0"); wait("nieuwer", new Ok() { public boolean yes() { return p.has("newer 1.8"); } });
        assertEquals(1, Collections.frequency(p.got, "newer 1.8")); java.io.ByteArrayOutputStream apk = new java.io.ByteArrayOutputStream();
        try (java.io.InputStream in = ctx.getAssets().open("gsm-app.apk")) { byte[] buf = new byte[8192]; for (int k; (k = in.read(buf)) > 0; ) apk.write(buf, 0, k); }
        assertArrayEquals(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("gsm/out/remote.apk")), apk.toByteArray());
        final String size = "update " + apk.size(); assertFalse(p.has(size)); ph.send("update"); wait("bestand", new Ok() { public boolean yes() { return p.has(size); } });
        // snelknoppen: enkel wat in Jouw apps staat
        st.save(Store.FAV, Arrays.asList("t.kodi/.Main", "t.weg/.Main", "t.netflix/.Main")); ph.send("q");
        wait("tegels", new Ok() { public boolean yes() { return p.has("app t.netflix/.Main Netflix 360"); } });
        assertTrue(p.has("apps 2")); assertTrue(p.has("app t.kodi/.Main Kodi 360"));
        while (started() != null) { }
        ph.send("g t.chrome/.Main"); ph.send("g t.netflix/.Main"); final Intent[] got = {null};
        wait("app open", new Ok() { public boolean yes() { got[0] = started(); return got[0] != null; } });
        assertEquals("t.netflix", got[0].getComponent().getPackageName()); assertNull(started()); assertEquals("t.netflix/.Main", st.list(Store.RECENT).get(0));
        // zelf kiezen voor de gsm: de rij op de tv blijft, en enkel echte apps tellen
        assertTrue(p.has("can open")); assertTrue(p.has("can choose")); p.got.clear(); ph.send("list"); wait("keuzelijst", new Ok() { public boolean yes() { return p.has("app ?t.chrome/.Main Chrome 160"); } });
        String list = null; for (String g : new ArrayList<String>(p.got)) if (g.startsWith("choice ")) list = g; System.out.println(list);
        assertTrue(list, list.startsWith("choice 0\n1 t.kodi/.Main Kodi\n1 t.netflix/.Main Netflix\n0 ")); assertTrue(list, list.contains("\n0 t.chrome/.Main Chrome")); assertFalse(list, list.contains("be.dextv.launcher"));
        List<String> fav = st.list(Store.FAV); p.got.clear(); ph.send("choose t.chrome/.Main t.weg/.Main t.netflix/.Main t.chrome/.Main"); ph.send("q");
        wait("eigen tegels", new Ok() { public boolean yes() { return p.has("app t.netflix/.Main Netflix 360"); } }); assertTrue(p.has("apps 2")); assertTrue(p.has("app t.chrome/.Main Chrome 360"));
        assertEquals(Arrays.asList("t.chrome/.Main", "t.netflix/.Main"), new Store(ctx).phoneApps()); assertEquals(fav, st.list(Store.FAV));
        ph.send("g t.kodi/.Main"); ph.send("g t.chrome/.Main"); got[0] = null; wait("gekozen app open", new Ok() { public boolean yes() { got[0] = started(); return got[0] != null; } }); assertEquals("t.chrome", got[0].getComponent().getPackageName());
        p.got.clear(); ph.send("choose"); ph.send("q"); wait("leeg", new Ok() { public boolean yes() { return p.has("apps 0"); } }); assertTrue(st.ownPhoneApps());
        p.got.clear(); ph.send("follow"); ph.send("q"); wait("weer de rij", new Ok() { public boolean yes() { return p.has("app t.kodi/.Main Kodi 360"); } }); assertFalse(st.ownPhoneApps());
        p.got.clear(); st.tiles(App.ICON); DexHomeService.tilesChanged(); wait("tegels in de nieuwe stijl", new Ok() { public boolean yes() { return p.has("app t.kodi/.Main Kodi 360"); } }); st.tiles(App.CURRENT);
        // beeld: pas na de schakelaar, en enkel zolang je kijkt
        ph.send("v 1"); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); } assertEquals(0, s.shots);
        st.remoteMirror(true); DexHomeService.refresh(); wait("schakelaar", new Ok() { public boolean yes() { return p.has("mirror 1"); } });
        ph.send("v 1"); wait("beeld", new Ok() { public boolean yes() { return p.image != null; } });
        assertEquals(1280, p.image.getWidth()); assertEquals(720, p.image.getHeight());
        final int before = Collections.frequency(p.got, "beeld"); s.color = 0xFF802040;
        wait("nieuw beeld", new Ok() { public boolean yes() { return Collections.frequency(p.got, "beeld") > before; } });
        ph.send("v 0"); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); } int n = s.shots; run(3000); assertEquals(n, s.shots);
        // een gedeelde YouTube-link opent op de tv; iets anders niet
        while (shadowOf((android.app.Application) ctx).getNextStartedActivity() != null) { } p.got.clear();
        ph.send("open https://slecht.be/x"); ph.send("open intent://youtube.com/x"); ph.send("open youtu.be/zonder"); ph.send("open https://youtu.be/abc?si=1"); wait("video", new Ok() { public boolean yes() { return p.has("opened"); } });
        Intent vi = shadowOf((android.app.Application) ctx).getNextStartedActivity(); assertEquals("https://youtu.be/abc?si=1", vi.getDataString()); assertEquals("com.google.android.youtube", vi.getPackage()); assertNull(shadowOf((android.app.Application) ctx).getNextStartedActivity());
        // app dicht en weer open: meteen terug, zonder pincode; tien keer na elkaar
        for (int i = 0; i < 10; i++) {
            ph.close(); p.got.clear(); long t = System.nanoTime(); ph.again();
            wait("opnieuw " + i, new Ok() { public boolean yes() { return p.has("verbonden Tab van Tester"); } });
            assertFalse(p.has("pin 0")); assertTrue((System.nanoTime() - t) / 1000000 < 1500);
        }
        // DeX valt weg en komt terug (eventueel op een andere poort): vanzelf opnieuw verbonden
        p.got.clear(); st.remote(false); DexHomeService.refresh(); assertNull(DexHomeService.remote());
        wait("weg", new Ok() { public boolean yes() { return p.has("verbinden"); } });
        st.remote(true); DexHomeService.refresh();
        wait("terug", new Ok() { public boolean yes() { return p.has("verbonden Tab van Tester"); } });
        // op de tablet vergeten: opnieuw een pincode
        p.got.clear(); DexHomeService.remote().forget(st.phones().get(0)[0]);
        wait("vergeten", new Ok() { public boolean yes() { return p.has("onbekend"); } }); assertFalse(p.has("pin 0")); assertNull(s.pinForTest()); ph.anew();
        wait("nieuwe pincode", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        for (int i = 0; i < 3; i++) { ph.send("pin abc"); final int left = 2 - i; if (left > 0) wait("fout " + i, new Ok() { public boolean yes() { return p.has("pin " + left); } }); }
        wait("te vaak fout", new Ok() { public boolean yes() { return p.has("mislukt"); } });
        assertNull(s.pinForTest()); p.got.clear(); ph.open("127.0.0.1", port);
        wait("pauze", new Ok() { public boolean yes() { return p.has("mislukt"); } }); assertNull(s.pinForTest());
        Remote.resetPauseForTest(); ph.close(); s.onDestroy(); assertNull(DexHomeService.remote());
    }

    @Test public void onlySameNetwork() throws Exception {
        byte[] me = {(byte) 192, (byte) 168, 0, 10};
        assertTrue(Remote.samePrefix(me, new byte[] {(byte) 192, (byte) 168, 0, (byte) 200}, 24));
        assertFalse(Remote.samePrefix(me, new byte[] {(byte) 192, (byte) 168, 1, 10}, 24));
        assertTrue(Remote.samePrefix(me, new byte[] {(byte) 192, (byte) 168, 1, 10}, 23));
        assertFalse(Remote.samePrefix(me, new byte[] {8, 8, 8, 8}, 0));
        assertFalse(Remote.sameNetwork(java.net.InetAddress.getByName("8.8.8.8")));
    }

    @Test @Config(shadows = ShDex.class) public void phoneSettingsAndOwnScreen() throws Exception {
        start(); key(KeyEvent.KEYCODE_BUTTON_START); choose("Gsm"); 
        choose("Gsm als afstandsbediening: uit"); assertTrue(new Store(ctx).remote()); assertEquals("Gsm als afstandsbediening: aan", focus());
        choose("Schermbeeld op je gsm: uit"); assertTrue(new Store(ctx).remoteMirror()); shot("91-gsm-dienst-uit");
        choose("Gsm als afstandsbediening: aan"); assertFalse(new Store(ctx).remote());
        assertNull(find(a.getWindow().getDecorView(), "Schermbeeld op je gsm: aan"));
        a.closeOverlay(); settle();
        a.typeFromPhone(0, "net"); settle(); assertEquals("net", a.queryForTest()); assertEquals("Netflix", focus());
        a.typeFromPhone(1, "f"); assertEquals("nef", a.queryForTest());
    }

    @Test public void homeStaysWhenSettingsScroll() throws Exception {
        start(); View d = a.getWindow().getDecorView();
        android.widget.ScrollView home = org.robolectric.util.ReflectionHelpers.getField(a, "scroll");
        wheel(-3, d); assertTrue(home.getScrollY() > 0); home.scrollTo(0, 0);            // zonder venster scrolt ze wel
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Gsm");                              // korte pagina, niets te scrollen
        for (int i = 0; i < 5; i++) wheel(-3, d);
        assertEquals(0, home.getScrollY());
        key(KeyEvent.KEYCODE_BUTTON_B); choose("Uiterlijk"); for (int i = 0; i < 15; i++) wheel(-3, d); assertEquals(0, home.getScrollY());  // voorbij het einde
        // zonder de rem op het venster komt de fout van 1.17 terug
        View o = org.robolectric.util.ReflectionHelpers.getField(a, "overlay"); o.setOnGenericMotionListener(null);
        for (int i = 0; i < 5; i++) wheel(-3, d); assertTrue(home.getScrollY() > 0);
    }
    void wheel(float y, View d) {
        MotionEvent.PointerProperties[] pp = {new MotionEvent.PointerProperties()}; pp[0].toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords[] pc = {new MotionEvent.PointerCoords()}; pc[0].x = d.getWidth() * .55f; pc[0].y = d.getHeight() * .6f;
        pc[0].setAxisValue(MotionEvent.AXIS_VSCROLL, y);
        a.dispatchGenericMotionEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_SCROLL, 1, pp, pc, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0)); run(400);
    }

    @Test public void batteryNextToClock() {
        power(64, 0); start(); View d = a.getWindow().getDecorView();
        assertNotNull(find(d, "Batterij 64%")); shot("92-batterij");
        power(64, 1); run(50); assertNotNull(find(d, "Batterij 64%, lader aangesloten")); shot("93-lader");
        power(9, 0); run(50); assertNotNull(find(d, "Batterij 9%")); shot("94-bijna-leeg");
    }
    @Test public void chooseChargeAnimation() {
        start(); key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Oplaadanimatie: Capsule"); assertTrue(focus(), focus().startsWith("Capsule  ✓"));
        choose("Ring"); assertTrue(focus(), focus().startsWith("Ring  ✓")); assertEquals(ChargeView.RING, new Store(ctx).charge()); shot("95-oplaadkeuze");
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Oplaadanimatie: Ring", focus());
    }
    @Test public void noticesChargerAndFull() {
        final List<String> got = new ArrayList<String>();
        Charging c = new Charging(new Charging.Listener() { public void show(int l, boolean f) { got.add(l + (f ? " vol" : "")); } });
        c.first(bat(40, 1, 2)); c.onReceive(ctx, bat(41, 1, 2)); assertEquals("[]", got.toString());      // stak al in
        c.onReceive(ctx, bat(41, 0, 3)); run(9000); c.onReceive(ctx, bat(41, 1, 2)); assertEquals("[41]", got.toString());
        c.onReceive(ctx, bat(41, 0, 3)); c.onReceive(ctx, bat(41, 1, 2)); assertEquals("[41]", got.toString()); // wiebelen
        c.onReceive(ctx, bat(100, 1, 2)); c.onReceive(ctx, bat(100, 1, 5)); c.onReceive(ctx, bat(99, 1, 2)); c.onReceive(ctx, bat(100, 1, 5));
        assertEquals("[41, 100 vol]", got.toString());
        c.onReceive(ctx, bat(100, 0, 3)); run(9000); c.onReceive(ctx, bat(80, 1, 2)); c.onReceive(ctx, bat(80, 1, 5));
        c.onReceive(ctx, bat(74, 1, 2)); c.onReceive(ctx, bat(80, 1, 5));
        assertEquals("[41, 100 vol, 80, 80 vol]", got.toString());
    }
    static Intent bat(int level, int plugged, int status) {
        return new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", level).putExtra("scale", 100).putExtra("plugged", plugged).putExtra("status", status);
    }
    @SuppressWarnings("deprecation") @Test @Config(shadows = ShDex.class) public void chargingShowsOverApps() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; ctx.sendStickyBroadcast(bat(64, 0, 3));
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(20000);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.vrt", "t.vrt.Main"); assertNull(s.chargeForTest());
        ctx.sendStickyBroadcast(bat(64, 1, 2)); run(50); ChargeView v = s.chargeForTest(); assertNotNull(v);
        int w = v.wantWidth(), h = v.wantHeight(); v.layout(0, 0, w, h);
        for (int i = 0; i < 6; i++) {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF33506B); v.draw(new Canvas(b)); run(v.duration() / 7);
            try (FileOutputStream o = new FileOutputStream("/tmp/shots/c" + i + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        }
        run(3000); assertNull(s.chargeForTest());
        ctx.sendStickyBroadcast(bat(100, 1, 5)); run(50); v = s.chargeForTest(); assertNotNull(v); v.layout(0, 0, w, h);
        for (int i = 0; i < 5; i++) {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF33506B); v.draw(new Canvas(b)); run(v.duration() / 6);
            try (FileOutputStream o = new FileOutputStream("/tmp/shots/v" + i + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        }
        run(6000); assertNull(s.chargeForTest());
        // boven andere apps altijd de capsule; in DeX TV zelf je keuze, in het midden
        for (int st = 1; st < 3; st++) {
            new Store(ctx).charge(st); assertTrue(DexHomeService.previewCharging(64)); v = s.chargeForTest();
            assertEquals(0, ((WindowManager.LayoutParams) v.getLayoutParams()).x);
            TvActivity.current = Robolectric.buildActivity(PreviewActivity.class).get(); TvActivity.focused = true;
            assertTrue(DexHomeService.previewCharging(64)); v = s.chargeForTest();
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) v.getLayoutParams();
            assertEquals(960, p.x + p.width / 2, 1); assertEquals(540, p.y + p.height / 2, 1); v.layout(0, 0, p.width, p.height);
            for (int i = 0; i < 6; i++) {
                Bitmap b = Bitmap.createBitmap(p.width, p.height, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF33506B); v.draw(new Canvas(b)); run(v.duration() / 7);
                try (FileOutputStream o = new FileOutputStream("/tmp/shots/m" + st + i + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            }
            TvActivity.current = null; TvActivity.focused = false; run(6000); assertNull(s.chargeForTest());
        }
        s.onDestroy();
    }
    static void volumeSays(Context ctx, int stream) { ctx.sendBroadcast(new Intent("android.media.VOLUME_CHANGED_ACTION").putExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", stream)); }
    static Bitmap paint(VolumeView v) { Bitmap b = Bitmap.createBitmap(v.wantWidth(), v.wantHeight(), Bitmap.Config.ARGB_8888); v.layout(0, 0, b.getWidth(), b.getHeight()); v.draw(new Canvas(b)); return b; }
    static int inked(Bitmap b, boolean edges) { int w = b.getWidth(), h = b.getHeight(), n = 0; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (b.getPixel(x, y) != 0 && (!edges || x == 0 || y == 0 || x == w - 1 || y == h - 1)) n++; return n; }
    @Test public void chooseVolumeAnimation() {
        start(); key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Volumeanimatie: Capsule"); assertTrue(focus(), focus().startsWith("Capsule  ✓"));
        choose("Balkje"); assertTrue(focus(), focus().startsWith("Balkje  ✓")); assertEquals(VolumeView.BALKJE, new Store(ctx).volumeStyle()); shot("96-volumekeuze");
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Volumeanimatie: Balkje", focus());
    }
    @Test @Config(shadows = ShDex.class) public void volumeShowsOverApps() throws Exception {
        android.media.AudioManager m = ctx.getSystemService(android.media.AudioManager.class); int max = m.getStreamMaxVolume(3); m.setStreamVolume(3, 5, 0);
        Fake off = Robolectric.buildService(Fake.class).create().get(); dex = -1; off.onServiceConnected();
        assertFalse(DexHomeService.showsVolume()); Buttons.media(ctx, Buttons.VOLUME_UP); assertNull(off.volumeForTest()); off.onDestroy(); m.setStreamVolume(3, 5, 0);
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; ctx.sendStickyBroadcast(bat(64, 0, 3));
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(20000);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.vrt", "t.vrt.Main"); assertNull(s.volumeForTest());
        volumeSays(ctx, 3); run(50); assertNull(s.volumeForTest());                                   // niets veranderd
        for (int st = 0; st < 2; st++) {
            new Store(ctx).volumeStyle(st); m.setStreamVolume(3, 5, 0); volumeSays(ctx, 3); run(50);
            { VolumeView q = s.volumeForTest(); for (int i = 0; q != null && i < 80 && s.volumeForTest() != null; i++) { paint(q); run(100); } } assertNull(s.volumeForTest());
            Buttons.media(ctx, Buttons.VOLUME_UP); assertEquals(6, m.getStreamVolume(3)); VolumeView v = s.volumeForTest(); assertNotNull(v); assertEquals(st, v.style());
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) v.getLayoutParams();
            if (st == 0) { assertEquals(0, p.x); assertEquals(0, p.y); } else { assertEquals(960, p.x + p.width / 2, 1); assertEquals(1010, p.y + p.height - 36, 1); }
            volumeSays(ctx, 3); run(50); assertSame(v, s.volumeForTest());
            VolumeView w = new VolumeView(ctx, 1, st, 33, new Runnable() { public void run() {} });
            String[] name = {"open", "vol", "stil"}; int[] to = {40, 100, 100};
            for (int i = 0; i < 3; i++) {
                w.set(to[i], i == 2, i == 1 ? 1 : 0); for (int k = 0; k < (i == 0 ? 14 : 50); k++) w.step(.016f);
                Bitmap b = Bitmap.createBitmap(w.wantWidth(), w.wantHeight(), Bitmap.Config.ARGB_8888); w.frame(new Canvas(b)); assertTrue(inked(b, false) > 1000); assertEquals("rand", 0, inked(b, true));
                Bitmap t = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888); t.eraseColor(0xFF33506B); new Canvas(t).drawBitmap(b, 0, 0, null);
                try (FileOutputStream o = new FileOutputStream("/tmp/shots/vol" + st + name[i] + ".png")) { t.compress(Bitmap.CompressFormat.PNG, 100, o); }
            }
            // elke druk verlengt hem, daarna verdwijnt hij vanzelf
            for (int i = 0; i < 4; i++) { paint(v); run(40); } Buttons.media(ctx, Buttons.VOLUME_DOWN); assertSame(v, s.volumeForTest()); assertTrue(inked(paint(v), false) > 0);
            for (int i = 0; i < 80 && s.volumeForTest() != null; i++) { paint(v); run(100); } assertNull(s.volumeForTest());
            m.setStreamVolume(3, max, 0); volumeSays(ctx, 3); run(50); assertNotNull(s.volumeForTest()); // toetsenbord of andere app
            Buttons.media(ctx, Buttons.VOLUME_UP); assertEquals(max, m.getStreamVolume(3)); assertNotNull(s.volumeForTest());
            Buttons.media(ctx, Buttons.MUTE); assertNotNull(s.volumeForTest());                      // Robolectric kent zelf geen wisselen van dempen
            m.adjustStreamVolume(3, android.media.AudioManager.ADJUST_MUTE, 0); if (m.isStreamMute(3)) { volumeSays(ctx, 3); run(50); assertNotNull(s.volumeForTest()); m.adjustStreamVolume(3, android.media.AudioManager.ADJUST_UNMUTE, 0); } else System.out.println("dempen niet getest");
            v = s.volumeForTest(); for (int i = 0; i < 80 && s.volumeForTest() != null; i++) { paint(v); run(100); } assertNull(s.volumeForTest());
        }
        volumeSays(ctx, 2); run(50); assertNull(s.volumeForTest());                                   // belvolume telt niet
        // samen met de oplaadmelding: eronder
        new Store(ctx).volumeStyle(0); ctx.sendStickyBroadcast(bat(64, 1, 2)); run(50); assertNotNull(s.chargeForTest());
        Buttons.media(ctx, Buttons.VOLUME_DOWN); assertEquals(132, ((WindowManager.LayoutParams) s.volumeForTest().getLayoutParams()).y);
        s.onDestroy(); assertNull(s.volumeForTest());
    }
    @SuppressWarnings("deprecation") void power(int level, int plugged) {
        ctx.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", level).putExtra("scale", 100).putExtra("plugged", plugged));
    }

    /** Het ene icoon dat de tablet van onze app toont. */
    String launcherIcon() {
        List<ResolveInfo> l = ctx.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER).setPackage(ctx.getPackageName()), 0);
        assertEquals(1, l.size());
        return l.get(0).activityInfo.name;
    }
    boolean icon(int n) {
        int st = ctx.getPackageManager().getComponentEnabledSetting(new ComponentName(ctx, "be.dextv.launcher.Logo" + n));
        return st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    @Test public void historyAndPicture() {
        start(); List<be.dextv.link.History> h = be.dextv.link.History.read(ctx); assertEquals(28, h.size()); assertEquals(About.version(ctx), h.get(0).version); assertEquals("1.0", h.get(27).version);
        for (be.dextv.link.History x : h) assertTrue(x.version, x.added.size() + x.changed.size() > 0);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Ontwikkelaarsopties"); choose("Updatelog"); shot("a1-log"); choose("DeX TV 1.18"); shot("a2-versie"); key(KeyEvent.KEYCODE_BACK); assertTrue(focus(), focus().startsWith("DeX TV 1.18"));
        key(KeyEvent.KEYCODE_BACK); key(KeyEvent.KEYCODE_BACK); choose("Gsm"); Store st = new Store(ctx); st.remote(true); st.remoteMirror(true); key(KeyEvent.KEYCODE_BACK); choose("Gsm"); shot("a3-gsm");
        choose("Soort beeld"); choose("Vlot met scrcpy"); assertTrue(st.fast()); shot("a4-vlot"); st.fastPaired(true); choose("Vlot met scrcpy"); shot("a5-gekoppeld"); choose("Koppeling wissen"); assertFalse(st.fastPaired()); choose("Gewoon"); assertFalse(st.fast());
    }

    @Test public void introPlaysAndSkips() {
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true);
        assertEquals(9, new Store(ctx).logo());
        assertNotNull(a.splashForTest());
        ev(0, KeyEvent.KEYCODE_BUTTON_A, 0); assertNull(a.splashForTest()); ev(1, KeyEvent.KEYCODE_BUTTON_A, 0);
        settle(); assertNull(started()); assertEquals("Disney+", focus());     // overslaan opent geen app
    }

    @Test public void introNeverBlocks() {
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true);
        run(1500 + 2600); assertNull(a.splashForTest());                       // wacht hooguit 1,5 s op de apps, en animatie laadt niet: toch verder
        ActivityController<PreviewActivity> again = Robolectric.buildActivity(PreviewActivity.class).setup(new android.os.Bundle());
        assertNull(again.get().splashForTest());                               // herstel: geen animatie
    }

    @Test @Config(shadows = ShDex.class) public void introWaitsForSamsung() {
        ShDex.on = true; dex = 2; new Store(ctx).intro(1);
        DexHomeService s = service(); started();
        s.onDisplayAdded(2);                                                   // DeX start
        ActivityController<TvActivity> c = Robolectric.buildActivity(TvActivity.class).setup(); a = c.get();
        c.windowFocusChanged(true);
        assertNotNull(a.splashForTest()); run(1000); assertFalse(a.splashForTest().begunForTest());
        run(2000); assertNull(started());                                      // al open: niet nog eens openen
        desktop(s, "com.sec.android.app.desktoplauncher.Main", 2); assertNull(started());
        c.pause(); assertNull(a.splashForTest()); c.newIntent(new Intent()); c.resume(); c.windowFocusChanged(true);
        assertNotNull(a.splashForTest());                                      // onderbroken: opnieuw
        run(1500); assertTrue(a.splashForTest().begunForTest());
        run(2600); assertNull(a.splashForTest());
        c.pause(); c.resume(); c.windowFocusChanged(true); assertNull(a.splashForTest()); // gewoon terug uit een app
        run(10000); c.pause();
        s.onDisplayAdded(2); c.newIntent(new Intent()); c.resume();            // zelfde scherm, nieuwe start van DeX
        c.windowFocusChanged(true); assertNotNull(a.splashForTest());
        c.windowFocusChanged(false); run(5000); assertFalse(a.splashForTest().begunForTest()); // Samsung ligt er nog over
        c.windowFocusChanged(true); run(100); assertTrue(a.splashForTest().begunForTest());
        run(3000); c.pause(); c.stop(); c.destroy(); ShDex.on = false; dex = -1; a = null;
    }

    static void press(View v) { while (!v.isClickable()) v = (View) v.getParent(); v.performClick(); }
    static View starts(View v, String d) {
        if (v.getVisibility() == View.VISIBLE && (String.valueOf(v.getContentDescription()).startsWith(d) || v instanceof android.widget.TextView && ((android.widget.TextView) v).getText().toString().startsWith(d))) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = starts(((ViewGroup) v).getChildAt(i), d); if (f != null) return f; }
        return null;
    }
    View find(View v, String d) {
        if (d.equals(String.valueOf(v.getContentDescription()))) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = find(((ViewGroup) v).getChildAt(i), d); if (f != null) return f; }
        return null;
    }
    void click(String d) {
        View v = find(a.getWindow().getDecorView(), d); assertNotNull(d, v); int[] p = new int[2]; v.getLocationInWindow(p);
        for (int act = 0; act < 2; act++) { MotionEvent e = MotionEvent.obtain(0, act * 40, act, p[0] + v.getWidth() / 2f, p[1] + v.getHeight() / 2f, 0); a.dispatchTouchEvent(e); }
        settle();
    }

    @Test public void settingsWindow() {
        start(); String home = focus();
        key(KeyEvent.KEYCODE_BUTTON_START); assertEquals("Netwerk", focus()); assertFalse(a.paneForTest());
        for (int n = 1; n < SettingsMenu.SECTIONS.length; n++) {
            key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(SettingsMenu.SECTIONS[n], focus());
            assertNotNull(find(a.getWindow().getDecorView(), new String[] {"", "Bluetooth-scherm van Android: Uitzetten, verbinden of vergeten", "Controller koppelen: Via bluetooth", "Gsm als afstandsbediening: uit",
                "Dempen: uit", "Logo: Origineel", "Alle apps beheren: Opent Android", "Taakbalk van DeX: Verbergen of tonen in apps", "Datum en tijd", "Sluiten herkennen: Testpagina: wat DeX TV ziet als je een app sluit"}[n]));
            shot("80-venster-" + n);
        }
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Ontwikkelaarsopties", focus());
        for (int n = 0; n < 4; n++) key(KeyEvent.KEYCODE_DPAD_UP);
        key(KeyEvent.KEYCODE_DPAD_RIGHT); assertTrue(a.paneForTest()); assertTrue(focus(), focus().startsWith("Thema"));
        key(KeyEvent.KEYCODE_DPAD_UP); assertTrue(a.paneForTest());                       // blijft op de pagina
        key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("Uiterlijk", focus());
        key(KeyEvent.KEYCODE_BUTTON_A); choose("Logo"); key(KeyEvent.KEYCODE_DPAD_RIGHT); shot("81-logos");
        key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(focus(), focus().startsWith("Logo"));
        key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); assertEquals(home, focus());
        // aanraken en muis
        key(KeyEvent.KEYCODE_BUTTON_START); click("Geluid"); assertTrue(a.overlayForTest());
        click("Opstartanimatie: Uit"); assertEquals("Opstartanimatie: Met geluid", focus()); click("Uiterlijk"); click("Achtergrond: Kleur van de app");
        assertTrue(focus(), focus().contains("✓")); click("Systeem"); assertNotNull(find(a.getWindow().getDecorView(), "Datum en tijd"));
        Store po = new Store(ctx); assertFalse(po.powerDirect()); click("Rechtstreeks uitschakelen: uit"); assertNotNull(find(a.getWindow().getDecorView(), "Vlot met scrcpy: Experimentele functie, tot 60 beelden per seconde")); assertFalse(po.powerDirect()); // eerst koppelen
        po.fastPaired(true); click("Systeem"); click("Rechtstreeks uitschakelen: uit"); assertTrue(po.powerDirect()); shot("48-systeem"); click("Rechtstreeks uitschakelen: aan"); assertFalse(po.powerDirect());
        po.powerDirect(true); Fast.forget(ctx, po); assertFalse(po.powerDirect());
        key(KeyEvent.KEYCODE_BUTTON_START); assertFalse(a.overlayForTest());
    }

    @Test public void showAndHideApps() {
        start(); Store st = new Store(ctx); String home = focus();
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Apps tonen of verbergen: Alles is zichtbaar"); shot("82-apps");
        choose("Netflix: aan"); assertEquals("Netflix: uit", focus()); assertEquals(1, st.list(Store.HIDDEN).size()); shot("83-apps");
        choose("Kodi: aan"); assertEquals(2, st.list(Store.HIDDEN).size());
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Apps tonen of verbergen: 2 apps verborgen", focus());
        key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); assertEquals(home, focus());
        assertNull(find(a.getWindow().getDecorView(), "Netflix")); assertNotNull(find(a.getWindow().getDecorView(), "Spotify"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Apps tonen"); choose("Kodi: uit"); choose("Alles tonen");
        assertTrue(st.list(Store.HIDDEN).isEmpty()); for (int n = 0; n < 3; n++) key(KeyEvent.KEYCODE_BUTTON_B);
        assertNotNull(find(a.getWindow().getDecorView(), "Netflix"));
    }

    /** De titels van de rijen waarin een app staat. */
    String rows(String label) {
        String out = "";
        for (String r : new String[] {"Jouw apps", "Streaming en muziek", "Games", "Meer apps"}) for (App x : a.appsForTest())
            if (x.label.equals(label) && a.getWindow().getDecorView().findViewWithTag(r + "|" + x.id) != null) out += r;
        return out;
    }

    @Test public void chooseStreaming() {
        start(); Store st = new Store(ctx); st.save(Store.FAV, new ArrayList<String>()); a.rebuild(); settle();
        assertEquals("Meer apps", rows("Chrome")); assertEquals("Games", rows("Minecraft")); assertEquals("Streaming en muziek", rows("Netflix"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Streaming en muziek: "); shot("84-streaming");
        tapRow("Chrome: uit"); assertEquals("Chrome: aan", focus()); tapRow("Minecraft: uit"); tapRow("Netflix: aan");
        key(B); assertTrue(focus(), focus().startsWith("Streaming en muziek: ")); a.closeOverlay(); settle();
        assertEquals("Streaming en muziek", rows("Chrome")); assertEquals("Streaming en muziek", rows("Minecraft")); assertEquals("Meer apps", rows("Netflix"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Streaming en muziek: "); tapRow("Minecraft: aan"); choose("Automatisch kiezen");
        a.closeOverlay(); settle();
        assertEquals("Meer apps", rows("Chrome")); assertEquals("Games", rows("Minecraft")); assertEquals("Streaming en muziek", rows("Netflix"));
    }

    /** Zet de keuze op deze regel, waar ze ook staat, en drukt. */
    void tapRow(String label) {
        View v = find(a.getWindow().getDecorView(), label); assertNotNull(label, v);
        v.requestFocus(); assertEquals(label, focus()); key(KeyEvent.KEYCODE_BUTTON_A);
    }

    @Test public void updateProgress() throws Exception {
        String D = "com.disney.disneyplus", N = "com.netflix.mediaclient";
        app("Disney+ ", D, ApplicationInfo.CATEGORY_VIDEO, 0xFF0A3AA9); app("Netflix ", N, ApplicationInfo.CATEGORY_VIDEO, 0xFFB20710);
        new Store(ctx).save(Store.FAV, java.util.Arrays.asList(D + "/.Main", N + "/.Main")); start();
        android.content.pm.PackageInstaller pi = a.getPackageManager().getPackageInstaller();
        android.content.pm.PackageInstaller.SessionParams sp = new android.content.pm.PackageInstaller.SessionParams(1);
        sp.setAppPackageName(D); int one = pi.createSession(sp); sp.setAppPackageName(N); int two = pi.createSession(sp);
        CardView d = (CardView) find(a.getWindow().getDecorView(), "Disney+"), n = (CardView) find(a.getWindow().getDecorView(), "Netflix");
        settle(); assertEquals(Updates.NONE, d.updateForTest(), 0);                       // aangemaakt maar nog niet bezig
        shadowOf(pi).setSessionActiveState(one, true); shadowOf(pi).setSessionProgress(one, .43f); shadowOf(pi).setSessionActiveState(two, true); settle();
        assertEquals(.43f, d.updateForTest(), .001f); shot("90-update");
        ac.pause().stop(); assertEquals(Updates.NONE, d.updateForTest(), 0); ac.start().resume(); settle();
        assertEquals(.43f, ((CardView) a.getWindow().getDecorView().findFocus()).updateForTest(), .001f);   // na terugkeer opnieuw opgehaald
        for (int id : new int[] {one, two}) pi.openSession(id).commit(android.app.PendingIntent.getBroadcast(ctx, id, new Intent("x"), android.app.PendingIntent.FLAG_IMMUTABLE).getIntentSender());
        shadowOf(pi).setSessionSucceeds(one); shadowOf(pi).setSessionFails(two); run(400);
        d = (CardView) a.getWindow().getDecorView().findFocus(); assertEquals(Updates.DONE, d.updateForTest(), 0);
        run(2000); assertEquals(Updates.NONE, d.updateForTest(), 0); assertEquals("Disney+", d.getContentDescription());
        assertNotNull(find(a.getWindow().getDecorView(), "Netflix"));
    }

    @Test public void livingBackgrounds() throws Exception {
        Store st = new Store(ctx); st.background(Background.STARS); start();
        assertTrue(Background.moves(ctx, 7)); assertFalse(Background.moves(ctx, 1)); for (int n : new int[] {6, 8, 9}) assertTrue(Background.moves(ctx, n));
        for (String f : ctx.getAssets().list("live")) assertTrue(f, LiveView.read(ctx, f).length > 0);
        run(90000); int seen = a.starForTest().fallenForTest(); assertTrue(seen > 0);
        a.starForTest().showForTest(1200); shot("70-ster");
        ac.pause(); seen = a.starForTest().fallenForTest(); run(200000); assertEquals(seen, a.starForTest().fallenForTest()); ac.resume();
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Achtergrond: Sterrennacht");
        assertNotNull(find(a.getWindow().getDecorView(), "Blauwe planeet · beweegt"));
        assertEquals("Sterrennacht · beweegt  ✓", focus());
        key(KeyEvent.KEYCODE_BUTTON_B); choose("Bewegende achtergronden: aan"); assertEquals("Bewegende achtergronden: uit", focus()); assertFalse(st.liveBackground()); shot("71-beweging-uit");
        seen = a.starForTest().fallenForTest(); run(200000); assertEquals(seen, a.starForTest().fallenForTest());
    }

    @Test public void restScreen() throws Exception {
        new Store(ctx).background(8); start();
        run(50000); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Kodi", focus());
        run(50000); assertFalse(a.restingForTest());
        run(11000); waitForRest(); shot("72-rust");
        // De eerste toets maakt enkel wakker, ook als je ze ingedrukt houdt.
        ev(0, A, 0); assertFalse(a.restingForTest()); ev(1, A, 0); settle(); assertNull(started()); assertEquals("Kodi", focus());
        shot("73-wakker");
        // Een stick die binnen haar dode zone afwijkt, houdt niet wakker; een echte duw wel, zonder te bewegen.
        for (int n = 0; n < 7; n++) { run(10000); a.dispatchGenericMotionEvent(stick(.1f, 0, 0, 0, 0)); }
        waitForRest();
        ev(0, KeyEvent.KEYCODE_VOLUME_UP, 0); ev(1, KeyEvent.KEYCODE_VOLUME_UP, 0); assertTrue(a.restingForTest());
        a.dispatchGenericMotionEvent(stick(1, 0, 0, 0, 0)); run(600); assertFalse(a.restingForTest()); assertEquals("Kodi", focus());
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); a.dispatchGenericMotionEvent(stick(1, 0, 0, 0, 0)); run(100);
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); assertNotEquals("Kodi", focus());
        // Ook met de instellingen open, en die staan er daarna nog.
        key(KeyEvent.KEYCODE_BUTTON_START); run(61000); waitForRest(); shot("74-rust-instellingen");
        MotionEvent t = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 5, 5, 0); a.dispatchTouchEvent(t);
        t.setAction(MotionEvent.ACTION_UP); a.dispatchTouchEvent(t); settle();
        assertFalse(a.restingForTest()); assertTrue(a.overlayForTest()); shot("75-instellingen-wakker");
        choose("Uiterlijk"); choose("Rustscherm: aan"); assertEquals("Rustscherm: uit", focus());
        run(200000); assertFalse(a.restingForTest());
        choose("Rustscherm: uit"); ac.pause(); run(200000); assertFalse(a.restingForTest());
    }

    void waitForRest() throws Exception {
        assertTrue(a.restingForTest());
        Thread.sleep(1200); run(1500); // de foto laadt op een eigen draad
    }

    @Test public void controlSounds() {
        final List<String> heard = new ArrayList<String>(); Sounds.Speaker was = Sounds.speaker;
        Sounds.speaker = new Sounds.Speaker() { public void load(Context c, String s) {} public void play(Context c, String s, int k, float v) { heard.add(s + k); } };
        try {
            start(); List<Ambient.Kind> all = Sounds.styles(ctx); assertEquals(5, all.size());
            for (Ambient.Kind k : all) for (String f : new String[] {"verplaats", "einde", "typen", "open", "terug", "thuis"}) try (java.io.InputStream in = ctx.getAssets().open("bediening/" + k.file + "-" + f + ".wav")) { assertTrue(in.available() > 1000); } catch (java.io.IOException e) { fail(k.file + f); }
            key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("[]", heard.toString());                    // standaard uit
            key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Geluidseffecten: Uit"); shot("m3-effecten"); choose("Steam, diep");
            choose("Alles beluisteren"); run(3000); assertEquals("[steam10, steam13, steam14, steam15, steam11, steam12]", heard.toString()); heard.clear(); assertEquals("", new Store(ctx).sounds());
            choose("Terug"); assertEquals("[steam14]", heard.toString()); shot("m4-effect"); go("Deze stijl"); heard.clear(); key(A); assertEquals("steam1", new Store(ctx).sounds()); assertEquals("[steam13]", heard.toString());
            choose("Alles beluisteren"); heard.clear(); key(B); assertEquals("[steam14]", heard.toString()); assertTrue(focus(), focus().contains("✓")); heard.clear();
            go("Sterkte"); heard.clear(); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("[steam13]", heard.toString()); assertEquals(8, new Store(ctx).soundsStrength());
            while (a.overlayForTest()) key(B); key(KeyEvent.KEYCODE_ESCAPE); heard.clear();
            key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("[steam10]", heard.toString()); heard.clear(); key(KeyEvent.KEYCODE_DPAD_LEFT); key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("[steam10, steam11]", heard.toString()); heard.clear();
            key(KeyEvent.KEYCODE_MENU); assertEquals("[steam13]", heard.toString()); heard.clear(); key(KeyEvent.KEYCODE_BACK); assertEquals("[steam14]", heard.toString()); heard.clear();
            key(KeyEvent.KEYCODE_V); assertEquals("[steam12]", heard.toString()); heard.clear(); key(KeyEvent.KEYCODE_BACK); assertEquals("[steam14]", heard.toString()); heard.clear();
            for (int i = 0; i < 5; i++) { Sounds.play(Sounds.MOVE); shadowOf(Looper.getMainLooper()).idle(); } assertEquals("[steam10]", heard.toString()); heard.clear(); run(200); // ingedrukt houden ratelt niet
            ac.newIntent(new Intent()); settle(); assertEquals("[steam15]", heard.toString());
            key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Geluidseffecten: Steam, diep"); choose("Uit"); heard.clear(); key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("[]", heard.toString());
        } finally { Sounds.speaker = was; }
    }

    @Test public void ambientSound() {
        start();
        android.media.AudioManager m = a.getSystemService(android.media.AudioManager.class);
        List<Ambient.Kind> kinds = Ambient.kinds(ctx); assertTrue(kinds.size() > 1);
        assertNull(a.ambientForTest().playingForTest());
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Achtergrondgeluid: Uit"); assertTrue(focus().startsWith("Uit"));
        key(KeyEvent.KEYCODE_DPAD_DOWN); key(A);
        assertEquals(kinds.get(0).file, a.ambientForTest().playingForTest()); assertTrue(focus(), focus().contains("✓")); shot("76-achtergrondgeluid");
        go("Sterkte"); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals(8, new Store(ctx).ambientStrength());
        key(B); assertEquals("Achtergrondgeluid: " + kinds.get(0).name, focus()); a.closeOverlay(); settle();
        // Een andere app neemt het geluid over.
        a.ambientForTest().onAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS); shadowOf(m).setIsMusicActive(true);
        run(30000); assertNull(a.ambientForTest().playingForTest());
        shadowOf(m).setIsMusicActive(false); run(2000); assertNotNull(a.ambientForTest().playingForTest());
        key(A); assertNotNull(started()); assertNull(a.ambientForTest().playingForTest());
        ac.pause(); ac.windowFocusChanged(false); run(3000); ac.resume(); ac.windowFocusChanged(true); run(3000);
        assertNotNull(a.ambientForTest().playingForTest());
        ac.pause(); assertNull(a.ambientForTest().playingForTest());
    }

    /** Laat de tijd lopen en geeft de draad die foto's laadt de kans om klaar te zijn. */
    void minutes(int m) throws Exception { run(m * 60000); Thread.sleep(1500); run(6000); }

    @Test public void rotatingBackgrounds() throws Exception {
        Store st = new Store(ctx); start();
        minutes(70); assertEquals(0, st.background());
        key(KeyEvent.KEYCODE_BUTTON_START); if (!a.overlayForTest()) key(KeyEvent.KEYCODE_BUTTON_START);
        choose("Uiterlijk"); choose("Achtergronden afwisselen: uit"); assertEquals("Achtergronden afwisselen: aan", focus());
        assertEquals(1, st.background());
        go("Wisselen om de"); assertEquals("Wisselen om de: 10 minuten", focus()); shot("77-afwisselen");
        for (int n = 0; n < 12; n++) key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("Wisselen om de: 1 minuut", focus());
        key(A); assertEquals(6, st.rotateMinutes());
        for (int n = 0; n < 70; n++) { ev(0, KeyEvent.KEYCODE_DPAD_RIGHT, 0); ev(1, KeyEvent.KEYCODE_DPAD_RIGHT, 0); }
        settle(); assertEquals("Wisselen om de: 60 minuten", focus());
        SlideBar bar = bar(a.getWindow().getDecorView());
        bar.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, bar.getWidth() / 2f, 5, 0)); settle();
        assertTrue(focus(), Math.abs(st.rotateMinutes() - 30) < 2);
        for (int n = 0; n < 40; n++) { ev(0, KeyEvent.KEYCODE_DPAD_LEFT, 0); ev(1, KeyEvent.KEYCODE_DPAD_LEFT, 0); }
        settle(); assertEquals(1, st.rotateMinutes());
        go("Logo"); key(A); key(B); assertTrue(focus(), focus().startsWith("Logo"));
        a.closeOverlay(); settle();
        for (int n = 0; n < 12 && st.background() < 3; n++) minutes(1);
        assertEquals(3, st.background()); shot("78-afgewisseld");
        assertTrue(a.restingForTest());
        ac.pause(); int was = st.background(); minutes(30); assertEquals(was, st.background());
        ac.resume(); minutes(0); minutes(0); assertEquals(was + 1, st.background());
        assertEquals(1, Background.after(ctx, 10)); assertEquals(1, Background.after(ctx, Background.OWN));
    }

    SlideBar bar(View v) {
        if (v instanceof SlideBar) return (SlideBar) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            SlideBar b = bar(((ViewGroup) v).getChildAt(i)); if (b != null) return b;
        }
        return null;
    }

    @Test public void chooseLogo() {
        assertEquals("be.dextv.launcher.Logo9", launcherIcon());
        start(); new Store(ctx).intro(2);
        key(KeyEvent.KEYCODE_BUTTON_START);
        choose("Uiterlijk"); choose("Logo: Origineel"); assertEquals("Origineel  ✓", focus()); shot("13-logos");
        key(KeyEvent.KEYCODE_DPAD_RIGHT); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Echo", focus());
        ev(0, KeyEvent.KEYCODE_BUTTON_A, 0); ev(1, KeyEvent.KEYCODE_BUTTON_A, 0);
        assertNotNull(a.splashForTest()); settle(); run(2600); assertNull(a.splashForTest());
        assertEquals(7, new Store(ctx).logo()); assertEquals("Echo  ✓", focus());
        assertEquals("be.dextv.launcher.Logo7", launcherIcon()); assertTrue(icon(7)); for (int n : new int[] {5, 8, 9}) assertFalse(icon(n));
        for (int n = 0; n < 3; n++) key(KeyEvent.KEYCODE_BUTTON_B);
        assertFalse(a.overlayForTest()); assertEquals("Disney+", focus());
    }

    @Test public void removedLogoFallsBackAfterUpdate() {
        // zoals 1.2 het achterliet: logo 6 gekozen, de iconen van de andere uit
        ctx.getSharedPreferences("tv", 0).edit().putInt("logo", 6).commit();
        PackageManager pm = ctx.getPackageManager();
        for (int n : Logo.NUMBERS) pm.setComponentEnabledSetting(new ComponentName(ctx, "be.dextv.launcher.Logo" + n),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        assertEquals(9, new Store(ctx).logo());
        ctx.sendBroadcast(new Intent(Intent.ACTION_MY_PACKAGE_REPLACED).setPackage(ctx.getPackageName())); run(50);
        assertEquals("be.dextv.launcher.Logo9", launcherIcon());
    }
}
