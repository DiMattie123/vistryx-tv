// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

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

/**
 * All tests of VISTRYX TV. This class runs them on the newest Android; the TvAndroid…Test classes run the same tests on an older one.
 * A newer Android? Change the version here, and make a TvAndroid…Test for the one that was here.
 */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = 37, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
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

    private boolean smooth;
    /**
     * The imitation of Android 16 and 17 moves the clock forward itself with every frame, each time by another amount. Waiting times are then
     * over, or animations busy forever, before the test can look. This stops that, and run() lets the time pass in small steps: in one big step
     * Android 16 sometimes runs tasks too late. Below API level from it does nothing.
     */
    private void realClock(int from) {
        if (android.os.Build.VERSION.SDK_INT < from) return;
        ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(15)); smooth = true;
    }

    /** As on a real device with this Android version. Before Android 11, "Appear on top" has to be allowed too. */
    static void realDevice() {
        int v = android.os.Build.VERSION.SDK_INT; Can.sdk = v; Can.sim = false; Can.second = v >= 28;
        if (v < 30) ShadowSettings.setCanDrawOverlays(true);
    }

    /** The service lives in a static field, so a test that leaves it behind would disturb the next one. */
    @After public void down() throws Exception {
        java.lang.reflect.Field f = DexHomeService.class.getDeclaredField("instance"); f.setAccessible(true); DexHomeService left = (DexHomeService) f.get(null);
        if (left != null) left.onDestroy();
        PortLock.free();
    }

    @Before public void up() throws Exception {
        for (String n : new String[] {"firstSignal", "lastSignal"}) { // the clock starts again for every test
            java.lang.reflect.Field d = Dex.class.getDeclaredField(n); d.setAccessible(true); d.setLong(null, -12000);
        }
        TvActivity.shownOn = -1; TvActivity.resumed = false; TvActivity.lastResumed = TvActivity.lastLaunch = -100000; // the clock starts again every test
        ShadowLog.stream = new java.io.PrintStream(System.out) {
            @Override public void println(String x) { if (x != null && x.contains("Vistryx")) super.println(x); }
        };
        ctx = RuntimeEnvironment.getApplication(); dimattie123.vistryx.link.Language.set(ctx, "nl"); new Store(ctx).noticeSeen(true);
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
        // Very rarely, Robolectric gives a new window width 0; then start again.
        for (int i = 0; i < 12 && ac.get().getWindow().getDecorView().getWidth() == 0; i++) {
            System.out.println("Window without a width, again");
            ac.destroy();
            ac = Robolectric.buildActivity(PreviewActivity.class).setup();
        }
        a = ac.get();
        assertTrue(a.getWindow().getDecorView().getWidth() > 0);
        for (int i = 0; i < 400 && a.appsForTest() == null; i++) { run(5); try { Thread.sleep(40); } catch (InterruptedException e) {} } // the tiles are made on another thread
        settle();
        assertNotNull(a.appsForTest());
        ac.windowFocusChanged(true);
        settle();
    }

    /** Waits for the apps, which load on another thread, without moving the clock of the test. */
    void loaded() {
        for (int i = 0; i < 1000 && a.appsForTest() == null; i++) { shadowOf(Looper.getMainLooper()).idle(); try { Thread.sleep(10); } catch (InterruptedException e) {} }
        assertNotNull("apps loaded", a.appsForTest());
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
        try (FileOutputStream o = new FileOutputStream("test/out/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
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
        shot("3-scrolled");
        key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Disney+", focus());
        key(KeyEvent.KEYCODE_BUTTON_R1); assertEquals(TvActivity.APPS, a.tabForTest());
        shot("4-apps");
        key(KeyEvent.KEYCODE_BUTTON_R1); shot("5-games");
        key(KeyEvent.KEYCODE_BUTTON_START); key(KeyEvent.KEYCODE_ESCAPE); key(KeyEvent.KEYCODE_ESCAPE);
        assertEquals(TvActivity.HOME, a.tabForTest()); assertFalse(a.isFinishing());
    }

    @Test public void recentRowAfterReturn() throws Exception {
        start();
        key(KeyEvent.KEYCODE_ENTER); ac.pause().resume(); settle(); settle(); // the app didn't cover us here; after 2.5 s the screen listens again
        assertEquals("Disney+", focus());
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Disney+", focus());
        assertEquals("Nog open|t.disney/.Main", a.getWindow().getDecorView().findFocus().getTag());
    }

    void stop(String pkg, boolean on) throws Exception {
        ApplicationInfo i = shadowOf(ctx.getPackageManager()).getInternalMutablePackageInfo(pkg).applicationInfo;
        i.flags = on ? i.flags | ApplicationInfo.FLAG_STOPPED : i.flags & ~ApplicationInfo.FLAG_STOPPED;
    }
    void away() { ac.pause(); ac.windowFocusChanged(false); run(500); ac.resume(); ac.windowFocusChanged(true); settle(); }

    /** The row can be turned off, the dot and closing from the tile stay. */
    @Test public void openRowCanGo() {
        start(); View d = a.getWindow().getDecorView(); new Store(ctx).openRow(true); Running.opened(ctx, new Store(ctx), "t.disney"); Running.changed(); settle(); assertNotNull(d.findViewWithTag("Nog open|t.disney/.Main"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Rij \"Nog open\" tonen: aan"); assertEquals("Rij \"Nog open\" tonen: uit", focus()); shot("87-row-off"); key(B); key(B); key(B); settle();
        assertNull(d.findViewWithTag("Nog open|t.disney/.Main")); assertEquals("Disney+, nog open", String.valueOf(focused2().getContentDescription())); shot("88-dot"); key(KeyEvent.KEYCODE_MENU); choose("App sluiten"); assertNotNull("without the service: Android's page", started()); new Store(ctx).openRow(true);
    }
    View focused2() { return a.getWindow().getDecorView().findFocus(); }

    @Test public void openAppsStayAndClose() throws Exception {
        start(); View d = a.getWindow().getDecorView();
        key(KeyEvent.KEYCODE_ENTER); Intent i = started(); assertTrue((i.getFlags() & Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED) != 0); away();
        assertNotNull(d.findViewWithTag("Nog open|t.disney/.Main"));
        key(KeyEvent.KEYCODE_DPAD_DOWN); shot("85-still-open"); shot("85-still-open"); // Robolectric only scrolls while drawing
        key(KeyEvent.KEYCODE_ENTER); i = started(); assertEquals(0, i.getFlags() & Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED); away(); // continue
        key(KeyEvent.KEYCODE_MENU); assertEquals("Verdergaan", focus()); shot("86-menu-open"); choose("Uit \"Nog open\" halen");
        assertNull(d.findViewWithTag("Nog open|t.disney/.Main"));
        key(KeyEvent.KEYCODE_ENTER); started(); away(); assertNotNull(d.findViewWithTag("Nog open|t.disney/.Main"));
        stop("t.disney", true); away(); assertNull(d.findViewWithTag("Nog open|t.disney/.Main")); stop("t.disney", false);
        // After a restart of the tablet nothing is open any more.
        Store st = new Store(ctx); Running.opened(ctx, st, "t.kodi"); assertEquals("t.kodi", Running.list(ctx, st).get(0));
        Running.opened(ctx, st, ctx.getPackageName()); assertEquals("t.kodi", Running.list(ctx, st).get(0));
        android.provider.Settings.Global.putInt(ctx.getContentResolver(), "boot_count", 7); assertTrue(Running.list(ctx, st).isEmpty());
    }
    void clicked(DexHomeService s, int type, String pkg, String desc) {
        AccessibilityEvent e = AccessibilityEvent.obtain(type);
        e.setPackageName(pkg); e.setClassName("android.widget.ImageButton"); e.setContentDescription(desc);
        on(e, 5);
        s.onAccessibilityEvent(e);
    }
    void toFront(DexHomeService s, String pkg) {
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        e.setPackageName(pkg); e.setClassName(pkg + ".Main");
        on(e, 5);
        s.onAccessibilityEvent(e); run(100);
    }

    @Test @Config(shadows = ShDex.class) public void seesYouClosingApps() {
        dex = 5; TvActivity.focused = false; Store st = new Store(ctx); st.auto(false);
        int C = AccessibilityEvent.TYPE_VIEW_CLICKED; String ui = "com.android.systemui", bar = "com.sec.android.app.desktoplauncher";
        DexHomeService s = service(); List<String> none = new ArrayList<>();
        for (String p : new String[] {"t.kodi", "t.disney"}) { toFront(s, p); Running.opened(ctx, st, p); }
        assertEquals(Arrays.asList("t.disney", "t.kodi"), Running.list(ctx, st));
        // Minimising: the window disappears, but the app stays open.
        clicked(s, C, ui, "Minimize"); toFront(s, "t.kodi"); assertEquals(2, Running.list(ctx, st).size());
        // Cross: only closed when something else comes to the front.
        toFront(s, "t.disney"); clicked(s, C, ui, "Close"); assertEquals(2, Running.list(ctx, st).size());
        toFront(s, "t.kodi"); assertEquals(Arrays.asList("t.kodi"), Running.list(ctx, st));
        // A close button in the app itself, after which you go to another app much later.
        clicked(s, C, "t.kodi", "Close"); run(5000); toFront(s, "t.disney"); Running.opened(ctx, st, "t.disney"); assertEquals(2, Running.list(ctx, st).size());
        // Taskbar: right-click an app that is not in front, then close.
        clicked(s, AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED, bar, "Kodi"); clicked(s, C, bar, "Close"); assertEquals(Arrays.asList("t.disney"), Running.list(ctx, st));
        clicked(s, C, bar, "Close Disney+"); assertEquals(none, Running.list(ctx, st));
        Running.opened(ctx, st, "t.kodi"); Running.opened(ctx, st, "t.disney"); clicked(s, C, bar, "Close all"); assertEquals(none, Running.list(ctx, st));
        for (String x : new String[] {"close", "close app", "disney+ sluiten", "close window"}) assertTrue(x, Closing.close(x));
        for (String x : new String[] {"minimize", "close menu", "closed captions", "disclose", ""}) assertFalse(x, Closing.close(x));
        // A cross in the app and then the Xbox button: the app stays open.
        toFront(s, "t.mail"); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); clicked(s, C, "t.kodi", "Close");
        s.onKeyEvent(new KeyEvent(0, KeyEvent.KEYCODE_BUTTON_MODE)); s.onKeyEvent(new KeyEvent(1, KeyEvent.KEYCODE_BUTTON_MODE)); toFront(s, "t.mail");
        assertTrue(Running.list(ctx, st).contains("t.kodi"));
        s.onDestroy(); dex = -1;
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
        assertEquals("Asphalt Legends,Minecraft,Max Payne,Stardew Valley,", row("Games")); shot("88-move");
        key(A); key(A); assertEquals("Minecraft,Asphalt Legends,Max Payne,Stardew Valley,", row("Games"));
        key(B); assertEquals("Minecraft", focus());
        go2("Games|t.sv/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar rechts"); key(B);                // already at the back
        assertEquals("Minecraft,Asphalt Legends,Max Payne,Stardew Valley,", row("Games"));
        // A hidden app in between doesn't count, and comes back in its place later.
        Store st = new Store(ctx); st.save(Store.HIDDEN, new ArrayList<>(Arrays.asList("t.as/.Main"))); a.rebuild(); settle();
        go2("Games|t.mp/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar links"); key(B); assertEquals("Max Payne,Minecraft,Stardew Valley,", row("Games"));
        st.save(Store.HIDDEN, new ArrayList<String>()); a.rebuild(); settle(); assertEquals("Max Payne,Minecraft,Asphalt Legends,Stardew Valley,", row("Games"));
        String other = row("Meer apps"); go2("Meer apps|t.chrome/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Naar links"); key(B); assertNotEquals(other, row("Meer apps"));
        // Rows by time don't have that choice.
        go2("Games|t.mc/.Main"); key(KeyEvent.KEYCODE_ENTER); started(); away(); go2("Nog open|t.mc/.Main"); key(KeyEvent.KEYCODE_MENU);
        assertNull(find(a.getWindow().getDecorView(), "Naar links verplaatsen")); key(B);
    }
    /** A second start screen, only for TVs. */
    ActivityInfo tvScreen(String pkg, String name) {
        ActivityInfo ai = new ActivityInfo(); ai.packageName = pkg; ai.name = pkg + name; ai.exported = true;
        ai.applicationInfo = new ApplicationInfo(); ai.applicationInfo.packageName = pkg;
        ResolveInfo ri = new ResolveInfo(); ri.activityInfo = ai;
        shadowOf(ctx.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER), ri);
        return ai;
    }
    @Test public void opensTvScreen() throws Exception {
        tvScreen("t.disney", ".Tv"); tvScreen("t.kodi", ".Main"); tvScreen("t.vrt", ".Tv").exported = false;
        tvScreen("t.vtm", ".Alias").targetActivity = "t.vtm.Main"; start(); Store st = new Store(ctx);
        for (App x : a.appsForTest()) assertEquals(x.id, x.id.equals("t.disney/.Main"), x.tv != null);
        key(KeyEvent.KEYCODE_ENTER); Intent i = started(); assertEquals("t.disney.Tv", i.getComponent().getClassName());
        assertEquals(java.util.Collections.singleton(Intent.CATEGORY_LEANBACK_LAUNCHER), i.getCategories()); assertEquals(0, i.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK);
        away();
        assertTrue(String.valueOf(org.robolectric.shadows.ShadowToast.getTextOfLatestToast()).startsWith("Werkt het tv-scherm")); assertFalse(st.tvHint("t.disney"));
        go2("Nog open|t.disney/.Main"); key(KeyEvent.KEYCODE_MENU); choose("Tv-scherm van deze app: aan"); assertEquals("Tv-scherm van deze app: uit", focus()); shot("97-tv-menu");
        key(B); key(KeyEvent.KEYCODE_ENTER); i = started(); assertEquals("t.disney.Main", i.getComponent().getClassName()); assertTrue((i.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0); away();
        key(KeyEvent.KEYCODE_ENTER); i = started(); assertEquals(0, i.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK); away();
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Tv-schermen van apps: 1 app"); shot("98-tv-screens"); choose("Disney+"); assertTrue(st.tvScreen("t.disney")); shot("98-tv-screens");
        key(B); assertEquals("Tv-schermen van apps: 1 app", focus()); shot("99-tv-apps");
        assertEquals("t.kodi.Main", App.start(ctx, st, new ComponentName("t.kodi", "t.kodi.Main"), false).getComponent().getClassName());
    }
    @Test public void noTvScreens() {
        start(); key(KeyEvent.KEYCODE_BUTTON_START); choose("Apps"); choose("Tv-schermen van apps: Geen app met een apart tv-scherm"); assertEquals("Terug", focus()); shot("100-no-tv"); key(A); assertTrue(focus(), focus().startsWith("Tv-schermen"));
    }
    void go2(String tag) { a.getWindow().getDecorView().findViewWithTag(tag).requestFocus(); settle(); }

    @Test public void typingSearches() {
        start();
        key(KeyEvent.KEYCODE_V); key(KeyEvent.KEYCODE_R);
        assertEquals("vr", a.queryForTest()); assertEquals("VRT MAX", focus());
        shot("7-search");
        key(KeyEvent.KEYCODE_ENTER); assertEquals("t.vrt", started().getComponent().getPackageName()); back();
        key(KeyEvent.KEYCODE_DEL); assertEquals("v", a.queryForTest());
        key(KeyEvent.KEYCODE_ESCAPE); key(KeyEvent.KEYCODE_E); key(KeyEvent.KEYCODE_E);
        assertEquals("Één", focus());                       // accents don't matter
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
        if (Can.stick()) { key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Joystick in deze app: gewoon", focus()); key(KeyEvent.KEYCODE_ENTER); assertEquals("Joystick in deze app: muis", focus()); }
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
    /** The mouse of the phone: what is under it is highlighted, also in a window; next to it the last one stays. */
    @Test @Config(shadows = ShDex.class) public void phoneMouseHighlights() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi");
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); start(); run(5000); TvActivity.current = a; TvActivity.focused = true;
        for (int i = 0; i < 3 && a.overlayForTest(); i++) key(KeyEvent.KEYCODE_ESCAPE);
        assertFalse(a.overlayForTest()); View first = find(a.getWindow().getDecorView(), "Netflix"); assertNotNull(first); first.requestFocus(); settle();
        String was = focus(); View next = a.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT); float[] to = middle(next);
        Pad.Listener m = org.robolectric.util.ReflectionHelpers.getField(s, "padListener"); m.pointer(0, 0); float[] c = s.cursorForTest(); assertNotNull(c); int w = a.getResources().getDisplayMetrics().widthPixels;
        m.pointer((to[0] - c[0]) / w, (to[1] - c[1]) / w); settle(); assertNotEquals(was, focus()); assertTrue(next.isFocused()); assertEquals(((CardView) next).app.label, focus()); shot("m1-mouse");
        c = s.cursorForTest(); m.pointer(0, (3 - c[1]) / w); settle(); assertTrue(next.isFocused());           // next to everything
        key(KeyEvent.KEYCODE_DPAD_LEFT); settle(); assertEquals(was, focus()); // arrows continue from there
        assertTrue(next.performContextClick()); settle(); View f = a.getWindow().getDecorView().findFocus(), below = f.focusSearch(View.FOCUS_DOWN); to = middle(below); c = s.cursorForTest();
        m.pointer((to[0] - c[0]) / w, (to[1] - c[1]) / w); settle(); assertTrue(below.isFocused()); s.onDestroy(); TvActivity.current = null; TvActivity.focused = false; dex = -1;
    }
    /** A real mouse does the same. Robolectric always gives mouse position 0,0, so directly on the tile. */
    @Test public void realMouseHighlights() {
        start(); View next = a.getWindow().getDecorView().findFocus().focusSearch(View.FOCUS_RIGHT); org.robolectric.util.ReflectionHelpers.setField(TvActivity.class, a, "mouse", true);
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties(); pp.toolType = MotionEvent.TOOL_TYPE_MOUSE; MotionEvent.PointerCoords pc = new MotionEvent.PointerCoords(); pc.x = pc.y = 20;
        for (int act : new int[] {MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE}) next.dispatchGenericMotionEvent(MotionEvent.obtain(0, 10, act, 1, new MotionEvent.PointerProperties[] {pp}, new MotionEvent.PointerCoords[] {pc}, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_MOUSE, 0));
        settle(); assertTrue(next.isFocused());
    }
    boolean arrowGone() { return android.view.PointerIcon.getSystemIcon(ctx, android.view.PointerIcon.TYPE_NULL).equals(((View) org.robolectric.util.ReflectionHelpers.getField(a, "root")).getPointerIcon()); }
    /** The pointer of a USB mouse disappears at the first press on the controller and comes back as soon as the mouse moves. */
    @Test public void padHidesMouseArrow() {
        start(); assertFalse(arrowGone());
        a.dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 300, 200)); a.dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 340, 220)); settle(); assertFalse(arrowGone());
        key(KeyEvent.KEYCODE_BUTTON_R1); assertTrue(arrowGone()); key(KeyEvent.KEYCODE_BUTTON_L1); assertTrue(arrowGone());
        a.dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 340, 220)); assertTrue("mouse standing still", arrowGone());
        a.dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 380, 240)); assertFalse(arrowGone());
        key(KeyEvent.KEYCODE_BUTTON_R1); assertTrue(arrowGone()); a.rebuildLanguage(); settle(); assertTrue("also after building again", arrowGone());
        key(KeyEvent.KEYCODE_DPAD_RIGHT); a.dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 420, 260)); assertFalse(arrowGone());
    }
    /** The language is at the very top of the setup screen; choosing changes the text there right away, and also the TV screen. */
    @Test public void languageOnSetup() {
        start(); TvActivity.current = a; SetupActivity x = Robolectric.buildActivity(SetupActivity.class).setup().get();
        for (int n : new int[] {1, 4, 2, 3, 0}) {
            List<String> l = new ArrayList<>(); texts(x.getWindow().getDecorView(), l); assertTrue(l.toString(), l.get(0).startsWith("\uD83C\uDF10")); assertTrue(l.get(0), l.get(0).endsWith(dimattie123.vistryx.link.Language.NAMES[dimattie123.vistryx.link.Language.index()]));
            press(starts(x.getWindow().getDecorView(), "\uD83C\uDF10")); settle(); android.app.AlertDialog d = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog(); assertTrue(d.isShowing()); assertEquals(5, d.getListView().getCount());
            d.getListView().performItemClick(null, n, n); settle(); assertFalse(d.isShowing()); assertEquals(n, dimattie123.vistryx.link.Language.index());
            l.clear(); texts(x.getWindow().getDecorView(), l); assertTrue(l.toString(), l.contains(dimattie123.vistryx.link.Language.t("setup.title"))); assertEquals(l.toString(), n == 0, l.contains("Bediening"));
            l.clear(); texts(a.getWindow().getDecorView(), l); assertTrue(l.toString(), l.toString().contains(dimattie123.vistryx.link.Language.t("home.forYou")));
        }
        TvActivity.current = null;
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
            // Robolectric always gives mouse position 0,0; that is why the mouse click goes directly to the tile.
            if (src == InputDevice.SOURCE_MOUSE) { me.offsetLocation(-p[0], -p[1]); v.dispatchTouchEvent(me); continue; }
            a.dispatchTouchEvent(me);
        }
        settle();
        assertEquals("t.kodi", started().getComponent().getPackageName());
    }

    /** Walks in the open panel to the line that starts like this, and presses. */
    void go(String label) {
        for (int n = 0; n < 15 && !focus().startsWith(label); n++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        for (int n = 0; n < 20 && !focus().startsWith(label); n++) key(KeyEvent.KEYCODE_DPAD_UP);
        if (!focus().startsWith(label) && a.paneForTest()) { // grid: walk past every row too
            for (int n = 0; n < 15 && !focus().startsWith(label); n++) {
                for (int m = 0; m < 2 && !focus().startsWith(label); m++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
                if (focus().startsWith(label)) break;
                key(KeyEvent.KEYCODE_DPAD_DOWN);
                for (int m = 0; m < 2 && !focus().startsWith(label); m++) key(KeyEvent.KEYCODE_DPAD_LEFT);
                if (!a.paneForTest()) break;
            }
        }
        assertTrue(label + " but was " + focus(), focus().startsWith(label));
    }
    void choose(String label) { go(label); key(KeyEvent.KEYCODE_BUTTON_A); }

    @Test public void overscanAndSettings() {
        start();
        key(KeyEvent.KEYCODE_BUTTON_START); shot("6-settings");
        choose("Uiterlijk"); choose("Beeldrand: Geen"); choose("Beeldrand");
        assertTrue(focus(), focus().startsWith("Beeldrand: 3%"));
        shot("14-appearance");
        key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(focus(), focus().startsWith("Uiterlijk")); // one step back
        key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); assertNotNull(focus());
        shot("8-screen-edge");
    }

    @Test public void themeAndBackgrounds() throws Exception {
        start(); Store s = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Thema van de menu's: Donker");
        assertEquals("Thema van de menu's: Licht", focus()); shot("15-light");
        choose("Achtergrond"); assertTrue(focus(), focus().startsWith(dimattie123.vistryx.link.Language.t(Background.NAMES[0])) && focus().endsWith("✓"));
        choose(dimattie123.vistryx.link.Language.t(Background.NAMES[1])); assertEquals(2, s.background()); assertEquals(dimattie123.vistryx.link.Language.t(Background.NAMES[1]) + "  ✓", focus());
        Thread.sleep(300); shot("16-backgrounds");
    }

    void icon(String label, String pkg, String file) throws Exception {
        app(label, pkg, ApplicationInfo.CATEGORY_VIDEO, 0xFF336699);
        Bitmap b = android.graphics.BitmapFactory.decodeFile("test/.cache/iconen/" + file + ".png"); if (b == null) return; // without the real icons the rest still gets tested
        shadowOf(ctx.getPackageManager()).addDrawableResolution(pkg, 0x7f990001, new android.graphics.drawable.BitmapDrawable(ctx.getResources(), b));
    }
    App card(String pkg) { for (App x : a.appsForTest()) if (x.component.getPackageName().equals(pkg)) return x; return null; }
    void apps(int style) throws Exception { for (int i = 0; i < 200 && a.appsForTest().get(0).style != style; i++) { Thread.sleep(50); run(20); } assertEquals(style, a.appsForTest().get(0).style); }

    /** Tiles A or B: examples of your own apps, and apps that come later adapt too. */
    @Test public void tileStyles() throws Exception {
        icon("Spotify", "t.spot", "com.spotify.music"); icon("YouTube", "t.yt", "com.google.android.youtube"); icon("Netflix", "t.netflix", "com.netflix.mediaclient"); icon("Disney+", "t.disney", "com.disney.disneyplus");
        icon("Google TV", "t.gtv", "com.google.android.videos"); icon("Stremio", "t.stremio", "com.stremio.one"); icon("VRT MAX", "t.vrt", "be.vrt.vrtnu");
        Store st = new Store(ctx); assertEquals(App.FLOW, st.tiles()); // without a choice always A, never a tile with a brand of ours
        st.save(Store.FAV, Arrays.asList("t.spot/.Main", "t.yt/.Main", "t.disney/.Main", "t.netflix/.Main", "t.gtv/.Main", "t.stremio/.Main", "t.vrt/.Main")); start(); apps(App.FLOW); shot("t3-home-A");
        App x = card("t.spot"); Bitmap was = x.card; assertEquals(255, Color.alpha(x.card.getPixel(0, 0)));
        // saved: the second time it comes from storage, and it is equal
        java.io.File[] kept = new java.io.File(ctx.getCacheDir(), "tiles").listFiles(); { Set<String> icons = new HashSet<String>(); for (App k : a.appsForTest()) icons.add(k.component.getPackageName()); assertTrue(kept.length + " of " + icons, kept.length >= icons.size() - 1); } // Spotify and Stremio have the same imitation icon here
        App again = App.some(ctx, Arrays.asList("t.spot/.Main"), was.getWidth(), was.getHeight()).get(0); assertTrue(again.card.sameAs(x.card)); assertEquals(x.color, again.color);
        // a broken saved file simply gives a new tile
        for (java.io.File f : kept) try (FileOutputStream o = new FileOutputStream(f)) { o.write(1); } assertTrue(App.some(ctx, Arrays.asList("t.spot/.Main"), was.getWidth(), was.getHeight()).get(0).card.sameAs(x.card));
        // an app that is installed later
        icon("Clash", "t.clash", "com.supercell.clashofclans"); List<App> l = App.load(ctx, was.getWidth(), was.getHeight(), a.appsForTest(), new HashSet<String>()); boolean found = false; for (App n : l) if (n.id.equals("t.clash/.Main")) { found = true; assertEquals(App.FLOW, n.style); } assertTrue(found);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Tegels van je apps: A: Doorlopend"); assertEquals("A: Doorlopend  ✓", focus()); for (int i = 0; i < 25; i++) { Thread.sleep(100); run(20); } shot("t1-choice");
        choose("B: Icoon op kleur"); assertEquals("B: Icoon op kleur  ✓", focus()); assertEquals(App.ICON, st.tiles()); apps(App.ICON); key(KeyEvent.KEYCODE_BUTTON_B); assertEquals("Tegels van je apps: B: Icoon op kleur", focus()); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); shot("t4-home-B"); assertFalse(card("t.spot").card.sameAs(was));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Tegels van je apps"); choose("A: Doorlopend"); apps(App.FLOW); assertTrue(card("t.spot").card.sameAs(was));
    }

    /**
     * An imitation language that puts every translated text between brackets; whatever appears without brackets was
     * forgotten.
     */
    static void fakeLanguage() throws Exception {
        java.lang.reflect.Field w = dimattie123.vistryx.link.Language.class.getDeclaredField("words"), n = dimattie123.vistryx.link.Language.class.getDeclaredField("now"); w.setAccessible(true); n.setAccessible(true);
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
    /** Walks through all settings, two steps deep. each gets to see every screen. */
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
            st().tiles(App.FLOW); dimattie123.vistryx.link.Language.start(ctx);
        }
        a.closeOverlay(); settle(); menu().closed();
    }
    Store st() { return new Store(ctx); }

    /** Texts that don't fit in their box. */
    static void cut(View v, Set<String> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof android.widget.TextView && v.getWidth() > 0) {
            android.widget.TextView x = (android.widget.TextView) v; android.text.Layout l = x.getLayout();
            if (l != null) { boolean e = false; for (int i = 0; i < l.getLineCount(); i++) e |= l.getEllipsisCount(i) > 0; if (e || l.getHeight() > x.getHeight() - x.getPaddingTop() - x.getPaddingBottom() + 3) out.add(x.getText().toString()); }
        }
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) cut(((android.view.ViewGroup) v).getChildAt(i), out);
    }
    void fits(String code) throws Exception {
        dimattie123.vistryx.link.Language.set(ctx, code); start(); final Set<String> out = new TreeSet<String>(); final View root = a.getWindow().getDecorView();
        shot("language-" + code + "-start"); for (int s : new int[] {3, 5, 8}) { menu().main(s); shot("language-" + code + "-" + s); } key(KeyEvent.KEYCODE_BUTTON_START);
        walk(new Runnable() { @Override public void run() { cut(root, out); } }); key(KeyEvent.KEYCODE_BUTTON_X); shot("language-" + code + "-search"); cut(root, out);
        for (String s : out) System.out.println("CUT OFF " + code + " " + s); dimattie123.vistryx.link.Language.set(ctx, "nl");
    }
    @Test public void fitsDutch() throws Exception { fits("nl"); }
    @Test public void fitsEnglish() throws Exception { fits("en"); }
    @Test public void fitsFrench() throws Exception { fits("fr"); }
    @Test public void fitsSpanish() throws Exception { fits("es"); }
    @Test public void fitsGerman() throws Exception { fits("de"); }

    /** As after installing: no language chosen yet. */
    static void fresh(android.content.Context c) throws Exception {
        c.getSharedPreferences("language", 0).edit().clear().commit(); java.lang.reflect.Field n = dimattie123.vistryx.link.Language.class.getDeclaredField("started"); n.setAccessible(true); n.set(null, false); dimattie123.vistryx.link.Language.start(c);
    }
    private void firstStart() throws Exception {
        fresh(ctx); assertEquals("en", dimattie123.vistryx.link.Language.code()); assertFalse(dimattie123.vistryx.link.Language.chosen(ctx));
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true); for (int i = 0; i < 60 && a.appsForTest() == null; i++) { run(20); Thread.sleep(40); } settle();
        assertTrue(a.overlayForTest()); assertNull("first the language, then the animation", a.splashForTest()); assertEquals("English", focus());
    }

    /**
     * The very first time: English as the base, first choose the language, then the animation in that language, and
     * only then the home screen.
     */
    @Test public void firstLanguage() throws Exception {
        String[] codes = dimattie123.vistryx.link.Language.CODES; int[] order = dimattie123.vistryx.link.Language.ORDER; assertEquals(codes.length, order.length);
        String[] videos = {"start_nl", "start_en", "start_fr", "start_es", "start_de"}, home = {"Voor jou", "For you", "Pour vous", "Para ti", "Für dich"};
        for (int n = 0; n < order.length; n++) {
            firstStart(); View d = a.getWindow().getDecorView(); assertNotNull(starts(a.getWindow().getDecorView(), "Choose your language")); if (n == 0) shot("language-question");
            // nothing but a choice helps
            for (int k : new int[] {KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_Q}) {
                key(k); assertTrue(KeyEvent.keyCodeToString(k), a.overlayForTest() && !a.isFinishing()); assertEquals("English", focus()); assertEquals(TvActivity.HOME, a.tabForTest()); }
            ac.newIntent(new Intent()); a.closeOverlay(); assertTrue(a.overlayForTest()); assertEquals("English", focus());
            if (n == 1) { ac.windowFocusChanged(false); ac.pause().stop(); ac.restart().resume(); ac.windowFocusChanged(true); settle(); assertTrue(a.overlayForTest()); assertNull(a.splashForTest()); assertEquals("English", focus()); }
            if (n == 2) { a.build(); settle(); assertTrue(a.overlayForTest()); assertEquals("English", focus()); }
            for (int i = 0; i < n; i++) key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(dimattie123.vistryx.link.Language.NAMES[order[n]], focus());
            ev(0, KeyEvent.KEYCODE_BUTTON_A, 0); ev(1, KeyEvent.KEYCODE_BUTTON_A, 0); run(20);
            assertEquals(codes[order[n]], dimattie123.vistryx.link.Language.code()); assertTrue(dimattie123.vistryx.link.Language.chosen(ctx)); assertFalse(a.overlayForTest()); assertNotNull("animation after the choice", a.splashForTest());
            assertEquals(videos[order[n]], ctx.getResources().getResourceEntryName(Logo.video()));
            ev(0, KeyEvent.KEYCODE_BUTTON_A, 0); ev(1, KeyEvent.KEYCODE_BUTTON_A, 0); assertNull(a.splashForTest()); settle(); assertNull(started()); assertNotNull(home[order[n]], starts(a.getWindow().getDecorView(), home[order[n]])); assertFalse(a.overlayForTest());
            ac.pause().stop().destroy();
        }
        // no question any more the second time
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true); assertFalse(a.overlayForTest()); assertNotNull(a.splashForTest()); ac.pause().stop().destroy();
        // without the animation straight to the home screen, and then the ordinary welcome question
        new Store(ctx).intro(0); new Store(ctx).noticeSeen(false); firstStart(); key(KeyEvent.KEYCODE_ENTER); run(1500); assertNull(a.splashForTest()); assertNotNull(starts(a.getWindow().getDecorView(), "Welcome to the VISTRYX TV beta version")); ac.pause().stop().destroy();
        // chosen on the phone or in the setup screen in the meantime
        new Store(ctx).noticeSeen(true); firstStart(); dimattie123.vistryx.link.Language.set(ctx, "fr"); TvActivity.languageChanged(); if (a.overlayForTest()) { ac.pause(); ac.resume(); } settle(); assertFalse(a.overlayForTest()); assertNotNull(starts(a.getWindow().getDecorView(), "Pour vous"));
    }

    /** The setup screen on the device itself asks it too, if that is the first thing you open. */
    @Test public void setupAsksLanguage() throws Exception {
        fresh(ctx); SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().get(); run(300);
        android.app.AlertDialog q = (android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog(); assertTrue(q.isShowing()); assertFalse(shadowOf(q).isCancelable()); android.widget.ListView l = q.getListView();
        assertEquals("[English, Nederlands, Français, Español, Deutsch]", Arrays.asList(l.getAdapter().getItem(0), l.getAdapter().getItem(1), l.getAdapter().getItem(2), l.getAdapter().getItem(3), l.getAdapter().getItem(4)).toString()); assertEquals(0, l.getCheckedItemPosition());
        l.performItemClick(l.getAdapter().getView(4, null, l), 4, 4); run(100); assertFalse("only after OK", dimattie123.vistryx.link.Language.chosen(ctx)); q.getButton(-1).performClick(); run(300); assertEquals("de", dimattie123.vistryx.link.Language.code());
        assertNotNull(starts(s.getWindow().getDecorView(), "VISTRYX TV einrichten")); org.robolectric.shadows.ShadowDialog.reset(); Robolectric.buildActivity(SetupActivity.class).setup(); run(300); assertNull(org.robolectric.shadows.ShadowDialog.getLatestDialog());
        // the other choice: simply OK is English
        fresh(ctx); Robolectric.buildActivity(SetupActivity.class).setup(); run(300); ((android.app.AlertDialog) org.robolectric.shadows.ShadowDialog.getLatestDialog()).getButton(-1).performClick(); run(100); assertTrue(dimattie123.vistryx.link.Language.chosen(ctx)); assertEquals("en", dimattie123.vistryx.link.Language.code());
    }

    @Test public void nothingForgottenInTranslation() throws Exception {
        fakeLanguage(); new Store(ctx).auto(true); start(); final Set<String> left = new TreeSet<String>(); final View root = a.getWindow().getDecorView();
        walk(new Runnable() { @Override public void run() { if (dimattie123.vistryx.link.Language.t("x").equals("[x]")) texts(root, left); else try { fakeLanguage(); a.rebuildLanguage(); } catch (Exception e) { } } });
        key(KeyEvent.KEYCODE_BUTTON_Y); texts(root, left); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_R1); texts(root, left); key(KeyEvent.KEYCODE_BUTTON_R1); texts(root, left); key(KeyEvent.KEYCODE_BUTTON_X); texts(root, left);
        Set<String> names = new HashSet<String>(Arrays.asList(dimattie123.vistryx.link.Language.NAMES)); for (App x : a.appsForTest()) names.add(x.label); List<String> bad = new ArrayList<String>();
        for (String s : left) { // names, dates and sizes should not be translated
            String rest = s.replaceAll("\\[[^\\]]*\\]", "").replaceAll("beta-[0-9]+|[0-9]+ [A-Z][a-z]+ 20[0-9]{2}|[0-9.,]+ GB|robolectric|VISTRYX TV|Dutch \\(Belgium\\)|[✓·:•,?0-9. ]+$|^[: ]+", "").trim();
            if (rest.replaceAll("[^a-zA-Z]", "").length() > 1 && !names.contains(rest)) bad.add(s);
        }
        assertTrue(bad.toString(), bad.isEmpty()); dimattie123.vistryx.link.Language.set(ctx, "nl");
    }

    @Test public void builtInBackgroundsLoad() throws Exception {
        for (int n = 1; n <= Background.IMAGES.length; n++) {
            Bitmap b = Background.load(ctx, n, false);
            assertEquals(1920, b.getWidth()); assertEquals(1080, b.getHeight());
        }
        start();
        for (int n = 1; n <= Background.IMAGES.length; n++) {
            key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Achtergrond"); choose(dimattie123.vistryx.link.Language.t(Background.NAMES[n - 1]));
            if (n == 10) shot("list");
            for (int i = 0; i < 3; i++) key(KeyEvent.KEYCODE_BUTTON_B);
            Thread.sleep(300); shot("bg" + n);
        }
    }


    @Test @Config(shadows = ShDex.class) public void closeFromSettings() {
        String D = "com.sec.android.app.desktoplauncher.Main"; dex = 2; ShDex.on = true; Store st = new Store(ctx); st.intro(0);
        ActivityController<TvActivity> c = Robolectric.buildActivity(TvActivity.class).setup(); a = c.get(); settle();
        c.windowFocusChanged(true); settle(); assertFalse(a.isFinishing());
        DexHomeService s = service(); while (started() != null) { }
        key(KeyEvent.KEYCODE_BUTTON_START); key(KeyEvent.KEYCODE_BUTTON_B);
        for (int n = 0; n < 6; n++) key(KeyEvent.KEYCODE_DPAD_UP);
        for (int n = 0; n < 8 && !"VISTRYX TV afsluiten".equals(focus()); n++) key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals("VISTRYX TV afsluiten", focus()); shot("43-icon");
        key(KeyEvent.KEYCODE_BUTTON_A); assertEquals("Annuleren", focus()); shot("42-close");
        key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.isFinishing()); assertFalse(a.overlayForTest()); assertEquals("VISTRYX TV afsluiten", focus());
        key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Afsluiten", focus()); shot("44-close-red");
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertTrue(focus(), focus().contains("Toestel uitschakelen")); shot("45-turn-off"); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.isFinishing());
        assertEquals("[6]", shadowOf(s).getGlobalActionsPerformed().toString());
        run(1500); assertEquals("Oké", focus()); shot("47-look-at-device"); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.overlayForTest());
        // if Android's menu is on the TV, then no explanation
        assertTrue(DexHomeService.powerOff()); assertEquals("[6, 6]", shadowOf(s).getGlobalActionsPerformed().toString()); assertEquals("VISTRYX TV afsluiten", focus());
        AccessibilityEvent menu = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED); menu.setPackageName("com.android.systemui"); menu.setClassName("android.app.Dialog");
        on(menu, 2); s.onAccessibilityEvent(menu); run(1500); assertEquals(Can.sdk < 33, a.overlayForTest()); if (a.overlayForTest()) { assertEquals("Oké", focus()); key(KeyEvent.KEYCODE_BUTTON_A); }
        key(KeyEvent.KEYCODE_BUTTON_A); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Afsluiten", focus()); key(KeyEvent.KEYCODE_BUTTON_A);
        assertTrue(a.isFinishing()); assertTrue(st.auto());                             // the setting stays as it was
        TvActivity.focused = false; c.pause().stop().destroy();
        desktop(s, D, 2); assertNull(started());                                       // stays closed
        SystemClockAdvance(); desktop(s, D, 2); assertNull(started());
        tap(s, KeyEvent.KEYCODE_BUTTON_MODE); assertNotNull(started());                // open yourself
        st.paused(true); dex = -1; service(); assertFalse(st.paused());                // DeX stopped: no longer counts
        dex = 2; SystemClockAdvance(); DexHomeService again = service(); while (started() != null) { }
        SystemClockAdvance(); desktop(again, D, 2); assertNotNull(started());          // a new DeX start opens again
        dex = -1; ShDex.on = false;
    }

    static void texts(View v, List<String> out) {
        if (v instanceof android.widget.TextView) out.add(((android.widget.TextView) v).getText().toString());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) texts(((ViewGroup) v).getChildAt(i), out);
    }

    @Test public void footer() throws Exception {
        String one = "VISTRYX TV voor Samsung DeX, gemaakt door DiMattie123",
            two = "Versie " + About.version(ctx) + " · © " + Calendar.getInstance().get(Calendar.YEAR) + " DiMattie123 · Geen product van Samsung";
        start(); key(KeyEvent.KEYCODE_BUTTON_START); shot("50-footer");
        List<String> t = new ArrayList<>(); texts(a.getWindow().getDecorView(), t);
        assertTrue(t.toString(), t.contains(one) && t.contains(two));
        for (int n = 0; n < 12; n++) key(KeyEvent.KEYCODE_DPAD_DOWN);
        assertEquals("Systeem", focus()); shot("51-footer-bottom");
        a.dispatchGenericMotionEvent(stick(0, 0, 1, 0, 0)); run(50); a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        new Store(ctx).theme(Theme.LIGHT); key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_START); shot("52-footer-light");
        t.clear(); texts(Robolectric.buildActivity(SetupActivity.class).setup().get().getWindow().getDecorView(), t);
        assertTrue(t.contains(one) && t.contains(two));
    }

    @Test @Config(shadows = ShDex.class) public void alwaysOpenCanBeTurnedOff() {
        start(); Store st = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Samsung DeX"); choose("Altijd openen bij Samsung DeX: aan");
        assertEquals("Altijd openen bij Samsung DeX: uit", focus()); assertFalse(st.auto()); shot("20-always-off");
        TvActivity.focused = false; st.joystickMouse(true); dex = 2;
        DexHomeService s = service();
        desktop(s, "com.sec.android.app.desktoplauncher.Main", 2); assertNull(started());   // stays away
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main");
        assertEquals(Can.stick(), s.wantsStickForTest());                                   // joystick mouse keeps working
        tap(s, KeyEvent.KEYCODE_BUTTON_MODE); assertNotNull(started());                     // opening yourself is always possible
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
        shot("18-sound");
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
            assertTrue(a.overlayForTest());                                          // the menu stays for when you come back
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
        assertTrue(c.get().isFinishing());                  // not in DeX: closes itself
        Robolectric.buildActivity(MainActivity.class).create();
        assertEquals(SetupActivity.class.getName(), started().getComponent().getClassName());
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setPackage("dimattie123.vistryx.launcher");
        assertTrue(ctx.getPackageManager().queryIntentActivities(home, 0).isEmpty());
    }

    @Test @Config(qualifiers = "nl-rBE-w800dp-h1280dp-port-hdpi") public void setupScreen() {
        SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().visible().get();
        settle();
        View d = s.getWindow().getDecorView();
        Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888);
        d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("test/out/shots/10-setup.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    // ---- service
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
        on(e, display);
        s.onAccessibilityEvent(e); run(700);
    }

    @Test @Config(shadows = ShDex.class) public void serviceOpensOnlyOnDexDesktop() {
        String D = "com.sec.android.app.desktoplauncher.Main";
        dex = -1; DexHomeService s = service();
        desktop(s, D, 0); assertNull(started());            // no DeX
        dex = 2;
        if (Can.sdk >= 33) { desktop(s, D, 0); assertNull(started()); } // tablet screen; older Android doesn't say which display, but there the DeX desktop only runs on the DeX display
        desktop(s, "android.widget.FrameLayout", 2); assertNull(started()); // taskbar
        desktop(s, D, 2); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName());
        desktop(s, D, 2); assertNull(started());            // no loop
        seen(2); hidden();
        SystemClockAdvance(); new Store(ctx).paused(true);
        desktop(s, D, 2); assertNull(started());            // desktop chosen
        KeyEvent g = new KeyEvent(0, KeyEvent.KEYCODE_BUTTON_MODE);
        assertTrue(s.onKeyEvent(g)); assertTrue(s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_MODE))); assertNotNull(started()); assertFalse(new Store(ctx).paused());
        assertFalse(s.onKeyEvent(new KeyEvent(0, KeyEvent.KEYCODE_A)));
        dex = -1; assertFalse(s.onKeyEvent(g)); assertNull(started()); // Home on the tablet simply keeps working
    }

    /** DeX from One UI 8 on without Samsung's category: we learn the display from the desktop that appears on it. */
    void front(DexHomeService s, String pkg, String cls, int display) {
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED); e.setPackageName(pkg); e.setClassName(cls);
        on(e, display);
        s.onAccessibilityEvent(e); run(700);
    }
    @Test public void learnsNewDex() {
        String H = "com.sec.android.app.launcher"; DexHomeService s = service(); app("Start", H, -1, 0); app("Ander", "t.home", -1, 0);
        ResolveInfo r = new ResolveInfo(); r.activityInfo = new ActivityInfo(); r.activityInfo.packageName = "t.home"; r.activityInfo.name = "t.home.Main"; r.activityInfo.applicationInfo = new ApplicationInfo(); r.activityInfo.applicationInfo.packageName = "t.home";
        shadowOf(ctx.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_SECONDARY_HOME).setPackage("t.home"), r);
        int ext = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); run(5000);
        assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started());              // just an extra display can also be mirroring
        front(s, H, H + ".Main", 0); assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started()); // home screen of the device
        front(s, "t.kodi", "t.kodi.Main", ext); assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started()); // an ordinary app
        org.robolectric.shadows.ShadowDisplay sd = shadowOf(ctx.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(ext)); // cable unplugged: the display is off
        sd.setState(android.view.Display.STATE_OFF); front(s, H, H + ".Main", ext); assertEquals("no DeX on a screen that is off", -1, Dex.externalDisplay(ctx)); assertNull(started()); sd.setState(android.view.Display.STATE_ON);
        front(s, H, H + ".Main", ext); assertEquals(ext, Dex.externalDisplay(ctx)); assertTrue(Dex.learned());
        assertEquals(TvActivity.class.getName(), started().getComponent().getClassName());
        KeyEvent g = new KeyEvent(0, KeyEvent.KEYCODE_BUTTON_MODE); assertTrue(s.onKeyEvent(g)); assertTrue(s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_MODE))); assertNotNull(started());
        String t = Report.text(ctx); assertTrue(t, t.contains("DeX display used: " + ext + " (learned)")); assertTrue(t, t.contains("an app")); assertFalse(t, t.contains("t.kodi"));
        ShadowDisplayManager.removeDisplay(ext); run(100); assertEquals(-1, Dex.externalDisplay(ctx)); assertFalse(s.onKeyEvent(g)); // unplugged
        SystemClockAdvance(); ext = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); front(s, "t.home", "t.home.Main", ext); assertEquals(ext, Dex.externalDisplay(ctx)); // another home screen
        ShadowDisplayManager.removeDisplay(ext); run(100); s.onDestroy();
    }
    /** The service goes silent and comes back while DeX keeps running: the desktop then doesn't report itself again. Android's own desktop background also gives DeX away. */
    @Test public void remembersNewDex() {
        String W = "com.android.wm.shell.desktopmode.DesktopWallpaperActivity"; DexHomeService s = service(); new Store(ctx).serviceSeen(true);
        android.content.pm.ActivityInfo x = new android.content.pm.ActivityInfo(); x.name = W; x.packageName = "com.android.systemui"; x.applicationInfo = new ApplicationInfo(); x.applicationInfo.packageName = x.packageName;
        shadowOf(ctx.getPackageManager()).addOrUpdateActivity(x);
        int ext = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); run(30000); assertEquals(-1, Dex.externalDisplay(ctx)); assertNull(started());
        front(s, x.packageName, W, 0); assertEquals(-1, Dex.externalDisplay(ctx));
        front(s, x.packageName, W, ext); assertEquals(ext, Dex.externalDisplay(ctx)); run(3000); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName()); run(30000); while (started() != null) { }
        s.onDestroy(); org.robolectric.util.ReflectionHelpers.setStaticField(Dex.class, "learned", -1); new Store(ctx).dexSession("");
        s = Robolectric.buildService(DexHomeService.class).create().get(); s.onServiceConnected(); assertEquals(ext, Dex.externalDisplay(ctx)); run(3000); assertNotNull(started());
        ShadowDisplayManager.removeDisplay(ext); run(100); assertEquals(-1, Dex.externalDisplay(ctx)); s.onDestroy();
        s = Robolectric.buildService(DexHomeService.class).create().get(); s.onServiceConnected(); assertEquals(-1, Dex.externalDisplay(ctx)); s.onDestroy();
    }
    @Test public void setupHintsPerAndroid() {
        String t = setup(); assertEquals(Can.newDex(), t.contains("De eerste keer met je tv")); assertEquals(Can.sdk >= 37, t.contains("Geavanceerde beveiliging"));
    }
    @Test @Config(qualifiers = "w384dp-h832dp-port-xhdpi") public void reportOnPhone() throws Exception {
        assertTrue(setup().contains("Rapport bekijken"));
        Activity r = Robolectric.buildActivity(Report.class).setup().get(); press(starts(r.getWindow().getDecorView(), "Rapport bekijken")); run(50); List<String> l = new ArrayList<>(); texts(r.getWindow().getDecorView(), l);
        assertTrue(l.toString(), l.toString().contains("VISTRYX TV report")); View d = r.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("test/out/shots/report.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        starts(d, "Kopiëren").performClick(); assertTrue(ctx.getSystemService(ClipboardManager.class).getPrimaryClip().getItemAt(0).getText().toString().startsWith("### What went wrong\n(nothing written)\n\n### Report\n```\nVISTRYX TV report"));
    }

    @Implements(value = Dex.class, isInAndroidSdk = false) public static class ShTablet {
        static boolean on;
        @Implementation protected static int externalDisplay(Context c) { return -1; }
        @Implementation protected static boolean onTablet(Context c) { return on; }
    }
    @Test @Config(shadows = ShDex.class) public void neverOverAnOpenWindow() {
        String P = "com.sec.android.app.desktoplauncher", D = P + ".Main";
        dex = 2; DexHomeService s = service(); app("Instellingen", "t.set", -1, 0);
        String page = P + ".TaskbarSettingsActivity";                                // belongs to the package of the desktop
        android.content.pm.ActivityInfo x = new android.content.pm.ActivityInfo(); x.name = page; x.packageName = P;
        x.applicationInfo = new android.content.pm.ApplicationInfo(); x.applicationInfo.packageName = P;
        shadowOf(ctx.getPackageManager()).addOrUpdateActivity(x);
        desktop(s, page, 2); run(3000); assertNull(started());
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.set", "t.set.Main"); run(300);
        desktop(s, D, 2); run(3000); assertNull(started());                          // desktop flashes by briefly
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        e.setPackageName(P); e.setClassName(D);
        on(e, 2);
        s.onAccessibilityEvent(e); run(200);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.set", "t.set.Main"); run(3000); assertNull(started()); // app comes after it
        seen(2); desktop(s, D, 2); assertNull(started()); hidden(); run(1000);
        desktop(s, D, 2); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName()); // really back to the desktop
        assertFalse(Dex.isDesktop(ctx, "com.sec.android.app.launcher", "com.android.quickstep.RecentsActivity"));
        dex = -1;
    }
    String setup() { List<String> l = new ArrayList<>(); texts(Robolectric.buildActivity(SetupActivity.class).setup().get().getWindow().getDecorView(), l); return l.toString(); }
    @Test public void serviceOffAfterUpdate() {
        // Robolectric 15 and 16 looks up the buffers at the first use; if that happens on another thread, the whole test stops.
        Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(java.nio.ByteBuffer.allocateDirect(64)); Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).copyPixelsToBuffer(java.nio.IntBuffer.allocate(16));
        start(); run(1500); assertFalse(a.overlayForTest());                    // never turned on: don't nag
        new Store(ctx).serviceSeen(true); start(); run(1500);
        assertTrue(a.overlayForTest()); assertTrue(focus(), focus().startsWith(Can.restricts() ? "3. Accessibility" : "Accessibility: Zoek"));       // simulator: nothing restricted
        android.app.AppOpsManager m = ctx.getSystemService(android.app.AppOpsManager.class);
        String[] step = {"1. Accessibility:", "2. Apps:", "3. Accessibility:"};
        String apps = android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, acc = android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS;
        for (int n = 0; n < 3 && Can.restricts(); n++) {                        // after every visit the next step is ready
            shadowOf(m).setMode("android:access_restricted_settings", android.os.Process.myUid(), ctx.getPackageName(), n == 0 ? 2 : n == 1 ? 1 : 0);
            ac.windowFocusChanged(false); ac.windowFocusChanged(true); settle();
            assertTrue(focus(), focus().startsWith(step[n])); shot("63-service-" + (n + 1));
            key(KeyEvent.KEYCODE_BUTTON_A); Intent to = started(); assertEquals(n == 1 ? apps : acc, to.getAction());
            String s = setup(); assertEquals(s, n > 0, s.contains("aan te zetten  ✓")); assertEquals(s, n > 1, s.contains("toestemming  ✓"));
        }
        go("Later"); key(KeyEvent.KEYCODE_BUTTON_A); assertFalse(a.overlayForTest());
        ac.windowFocusChanged(false); ac.windowFocusChanged(true); run(1500); assertFalse(a.overlayForTest()); // once
        android.provider.Settings.Secure.putString(ctx.getContentResolver(), "enabled_accessibility_services",
            new android.content.ComponentName(ctx, DexHomeService.class).flattenToString());
        assertTrue(setup().contains("staat aan")); start(); run(1500); assertFalse(a.overlayForTest());
    }
    /** A hub with HDMI: the whole way from the display to our TV screen. */
    int opened() { int n = 0; for (Intent i = started(); i != null; i = started()) if (i.getComponent() != null && i.getComponent().getClassName().equals(TvActivity.class.getName())) n++; return n; }
    void seen(int display) { TvActivity.shownOn = display; TvActivity.lastResumed = android.os.SystemClock.uptimeMillis(); TvActivity.resumed = true; }
    void hidden() { TvActivity.resumed = false; }
    @Test @Config(shadows = ShDex.class) public void hubPluggedIn() {
        Store st = new Store(ctx); st.serviceSeen(true); dex = -1; hidden(); DexHomeService s = service(); opened(); String D = "com.sec.android.app.desktoplauncher.Main";
        dex = 2; s.onDisplayAdded(2); run(2000); assertEquals(0, opened()); run(1000); assertEquals(1, opened());          // DeX starts right away
        run(3500); assertEquals("tried once more", 1, opened()); seen(2); run(30000); assertEquals("was there", 0, opened());
        // unplug right away and plug in again: a new number
        dex = -1; hidden(); s.onDisplayRemoved(2); dex = 3; s.onDisplayAdded(3); run(3000); assertEquals("plugged in again", 1, opened()); seen(3); run(30000); assertEquals(0, opened());
        // you closed VISTRYX TV: gone until the next time
        hidden(); st.paused(true); desktop(s, D, 3); run(30000); assertEquals(0, opened()); dex = -1; s.onDisplayRemoved(3); assertFalse(st.paused()); dex = 4; s.onDisplayAdded(4); run(3000); assertEquals(1, opened());
        // opened an app yourself before our screen was there: don't jump over it
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main"); opened(); app("Chrome", "t.chrome", -1, 0); event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main"); opened(); run(30000); assertEquals("in an app", 0, opened());
        dex = -1; s.onDisplayRemoved(4); s.onDestroy();
    }
    /** First mirrored, and you only choose DeX later: sometimes with a message, sometimes the display simply stays the same. */
    @Test @Config(shadows = ShDex.class) public void dexChosenLater() {
        new Store(ctx).serviceSeen(true); dex = -1; hidden(); DexHomeService s = service(); opened();
        s.onDisplayAdded(2); run(60000); assertEquals("mirrored", 0, opened());
        dex = 2; s.onDisplayChanged(2); run(3000); assertEquals("screen changed", 1, opened()); seen(2); run(30000);
        dex = -1; hidden(); s.onDisplayRemoved(2); s.onDisplayAdded(3); run(60000); assertEquals(0, opened());
        dex = 3; ctx.sendBroadcast(new Intent(Dex.ENTER)); run(3000); assertEquals("message", 1, opened()); ctx.sendBroadcast(new Intent(Dex.ENTER)); seen(3); run(30000); assertEquals(0, opened());
        ctx.sendBroadcast(new Intent(Dex.EXIT)); dex = -1; hidden(); s.onDisplayRemoved(3); s.onDisplayAdded(4); run(60000); assertEquals(0, opened());
        dex = 4; event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "com.android.systemui", "x"); run(3000); assertEquals("only a sign of life", 1, opened());
        dex = -1; s.onDisplayRemoved(4); s.onDestroy();
    }
    /** Restarted with the display already on, a locked device, and a service that was silenced by the device. */
    @Test @Config(shadows = ShDex.class) public void restartLockAndBattery() {
        Store st = new Store(ctx); android.content.ContentResolver r = ctx.getContentResolver(); android.provider.Settings.Global.putInt(r, "boot_count", 7); hidden();
        dex = 1; DexHomeService s = service(); assertEquals("service just turned on for the first time, you are in the settings", 0, opened()); run(30000); assertEquals(0, opened()); s.onDestroy();
        android.provider.Settings.Global.putInt(r, "boot_count", 8); s = service(); run(1000); assertTrue("restarted with the screen attached", opened() > 0); hidden();
        // locked: no attempt succeeds; after unlocking it does
        run(60000); opened(); ctx.sendBroadcast(new Intent(Intent.ACTION_USER_PRESENT)); run(3000); assertEquals("unlocked", 1, opened()); seen(1); run(30000); hidden();
        ctx.sendBroadcast(new Intent(Intent.ACTION_USER_PRESENT)); run(30000); assertEquals("unlocking later does not disturb", 0, opened());
        // silenced and back, same DeX: don't jump over your app
        s.onDestroy(); s = service(); run(30000); assertEquals("same DeX", 0, opened()); s.onDestroy();
        // silenced, and plugged in again in the meantime
        st.paused(true); dex = 5; s = service(); run(1000); assertTrue("missed and caught up", opened() > 0); s.onDestroy(); dex = -1;
        // turned off stays off
        st.auto(false); s = service(); dex = 6; s.onDisplayAdded(6); run(60000); assertEquals(0, opened()); dex = -1; s.onDisplayRemoved(6); s.onDestroy();
    }
    @Test @Config(shadows = ShTablet.class) public void opensOnTabletScreen() {
        String D = "com.sec.android.app.desktoplauncher.Main";
        ShTablet.on = false; DexHomeService s = service();
        desktop(s, D, 0); assertNull(started());                                    // ordinary tablet
        ShTablet.on = true; s.onConfigurationChanged(ctx.getResources().getConfiguration());
        assertNull(started()); run(3000); assertEquals(TvActivity.class.getName(), started().getComponent().getClassName());
        seen(0); hidden(); s.onConfigurationChanged(ctx.getResources().getConfiguration()); run(3000); assertNull(started()); // not again
        desktop(s, D, 0); assertNotNull(started());                                 // Home in DeX
        SystemClockAdvance(); new Store(ctx).autoInternal(false);
        desktop(s, D, 0); assertNull(started());                                    // turned off
        new Store(ctx).autoInternal(true); new Store(ctx).paused(true);
        ShTablet.on = false; s.onConfigurationChanged(ctx.getResources().getConfiguration());
        assertFalse(new Store(ctx).paused()); run(3000); assertNull(started());     // DeX stopped
        ShTablet.on = true; ctx.sendBroadcast(new Intent(Dex.ENTER));
        run(3000); assertNotNull(started());
        ShTablet.on = false;
    }
    @Test public void taskbarPage() {
        start(); key(KeyEvent.KEYCODE_BUTTON_START);
        choose("Samsung DeX"); go("Dienst van VISTRYX TV: Staat uit"); shot("60-main-menu");
        choose("Taakbalk van DeX"); shot("61-taskbar");
        assertEquals(Can.newDex(), starts(a.getWindow().getDecorView(), "Kies Verbonden apparaten") != null); assertEquals(!Can.newDex(), starts(a.getWindow().getDecorView(), "Kies links bovenaan") != null);
        key(KeyEvent.KEYCODE_BUTTON_A); Intent to = started();
        assertEquals(android.provider.Settings.ACTION_SETTINGS, to.getAction()); assertTrue((to.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TASK) != 0);
    }

    // ---- controller as a mouse and on-screen keyboard
    static KeyEvent up(int k) { return new KeyEvent(1, k); }
    static MotionEvent stick(float lx, float ly, float ry, float hatX, float hatY) {
        MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties();
        MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
        c.setAxisValue(MotionEvent.AXIS_X, lx); c.setAxisValue(MotionEvent.AXIS_Y, ly); c.setAxisValue(MotionEvent.AXIS_RZ, ry);
        c.setAxisValue(MotionEvent.AXIS_HAT_X, hatX); c.setAxisValue(MotionEvent.AXIS_HAT_Y, hatY);
        return MotionEvent.obtain(0, 0, MotionEvent.ACTION_MOVE, 1, new MotionEvent.PointerProperties[] {pp},
            new MotionEvent.PointerCoords[] {c}, 0, 0, 1, 1, 5, 0, InputDevice.SOURCE_JOYSTICK, 0);
    }
    void run(int ms) {
        for (; smooth && ms > 50; ms -= 50) shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50));
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms));
    }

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
        String under = focus(); shot("11-mouse");
        assertNotEquals("Disney+", under);
        key(KeyEvent.KEYCODE_BUTTON_A); assertNotNull(started()); back();
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 1, 0)); run(50);      // D-pad keeps working
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(100);
        assertNotEquals(under, focus());
    }

    // ---- button layout, dead zone and vibration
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
        a.dispatchGenericMotionEvent(stick(.07f, 0, 0, 0, 0)); run(50); shot("31-dead-zone");
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0));
        key(B); assertTrue(focus(), focus().startsWith("Dode zone: Links 20%, rechts 16%"));
        choose("Joystick en muis"); shot("32-joystick"); key(B);
        buzz.clear(); choose("Trillen"); go("Sterkte"); key(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertEquals(3, st.rumbleStrength()); assertTrue(buzz.toString(), buzz.contains("3x120@150")); shot("33-vibration");
        choose("Bij typen: aan"); assertFalse(st.rumble(Rumble.TYPE)); key(B);
        choose("Alles van de controller herstellen");
        assertEquals(18, st.deadZone(false)); assertEquals(2, st.rumbleStrength()); assertTrue(st.rumble(Rumble.TYPE));
    }

    @Test public void buttonPresetsAndCustom() {
        start(); Store st = new Store(ctx);
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Controller"); choose("Knoppen: Standaard"); shot("34-buttons");
        choose("A en B omgewisseld"); assertEquals(1, st.buttons()); assertTrue(focus(), focus().contains("✓"));
        key(A); key(A); key(A); assertFalse(a.overlayForTest());                       // A is back now
        shot("35-swapped"); key(B); assertNotNull(started()); back();             // and B opens
        assertEquals("X", Buttons.of(st).keyFor(Buttons.OPTIONS));
        // own layout, starting from the default
        st.buttons(0); key(KeyEvent.KEYCODE_BUTTON_START); choose("Controller"); choose("Knoppen"); choose("Eigen indeling");
        choose("X: Zoeken"); shot("36-task"); choose("Dempen"); assertTrue(focus(), focus().equals("X: Dempen")); shot("37-own");
        choose("LB: Vorig"); choose("Openen"); assertEquals("LB: Openen of klikken", focus());
        choose("A: Openen"); choose("Zoeken"); assertEquals("A: Zoeken", focus());     // allowed: LB still opens
        for (int i = 0; !focus().startsWith("LB"); i++) { assertTrue(i < 20); key(KeyEvent.KEYCODE_DPAD_DOWN); }
        int L = KeyEvent.KEYCODE_BUTTON_L1; key(L);
        for (int i = 0; !focus().startsWith("Niets"); i++) { assertTrue(i < 20); key(KeyEvent.KEYCODE_DPAD_UP); }
        String before = st.customButtons(); key(L);
        Buttons b = Buttons.of(st); assertNotNull(b.keyFor(Buttons.OPEN)); assertNotNull(b.keyFor(Buttons.BACK));  // never get stuck
        // View and Menu together: always back to default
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
        st.customButtons("junk"); assertEquals("A", Buttons.of(st).keyFor(Buttons.OPEN));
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
        p.feed(stick(.25f, 0, .2f, 0, 0)); run(100); assertEquals(0, got[0], 0); assertTrue(got[1] > 0);  // only right of the dead zone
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
        buzz.clear(); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertTrue(buzz.toString(), buzz.isEmpty());   // moving is off by default
        st.rumble(Rumble.MOVE, true); key(KeyEvent.KEYCODE_BUTTON_Y); assertEquals("1x45@128", buzz.get(0)); key(B);
        key(X); buzz.clear(); a.dispatchGenericMotionEvent(stick(0, 0, 0, 1, 0)); run(50); a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(50); key(A); assertTrue(buzz.toString(), buzz.contains("1x30@83") && buzz.contains("1x22@60"));  // typing and moving
        st.rumbleStrength(0); buzz.clear(); key(B); assertTrue(buzz.isEmpty());
        ev(0, KeyEvent.KEYCODE_ENTER, 0); ev(1, KeyEvent.KEYCODE_ENTER, 0); assertTrue(buzz.isEmpty()); // keyboard never vibrates
        st.rumbleStrength(3);
        buzz.clear(); Rumble.intro(st, Logo.BASS); assertEquals(1, buzz.size()); assertTrue(Logo.BASS.length() * 60 <= 3600);
    }

    void back() { a.onWindowFocusChanged(false); a.onWindowFocusChanged(true); settle(); }

    @Test public void appOpensFromItsTile() {
        start();
        ev(0, A, 0); ev(1, A, 0);
        assertNotNull(a.zoomForTest()); assertNull(started()); run(140); shotNow("38-opening");
        run(400); Intent i = started(); assertNotNull(i);
        a.dispatchKeyEvent(new KeyEvent(0, A)); a.dispatchKeyEvent(new KeyEvent(1, A)); run(300); assertNull(started()); // no second time
        shotNow("39-open"); ac.windowFocusChanged(false); ac.pause().stop(); run(5000); assertNotNull(a.zoomForTest());   // stays ready for the way back
        ac.start().resume(); ac.windowFocusChanged(true); run(20); run(100); shotNow("40-back"); run(600);
        assertNull(a.zoomForTest()); assertEquals("Disney+", focus()); shot("41-back");
        // app in a window: the TV screen behind it restores itself
        key(A); assertNotNull(started()); ac.windowFocusChanged(false); run(2000); assertNull(a.zoomForTest());
        ac.windowFocusChanged(true); settle();
        // app never comes to the front
        key(A); run(3500); assertNull(a.zoomForTest());
        android.os.Bundle b = Dex.fullscreen(ctx, 2);
        assertEquals(1, b.getInt("android.activity.windowingMode")); assertEquals(2, b.getInt("android.activity.launchDisplayId"));
        assertTrue(((Rect) b.getParcelable("android:activity.launchBounds")).isEmpty());
    }
    void shotNow(String name) {
        View d = a.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(d.getWidth(), d.getHeight(), Bitmap.Config.ARGB_8888); d.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("test/out/shots/" + name + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    @Test @Config(shadows = ShDex.class) public void buttonsInOtherApps() {
        motor(); dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false;
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(5000);
        ShadowAccessibilityService sh = shadowOf(s); Store st = new Store(ctx); int W = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        event(s, W, "t.chrome", "t.chrome.Main");
        for (int k : new int[] {A, B, X}) assertFalse(s.onKeyEvent(down(k)));          // default: the app gets everything
        st.buttons(1); DexHomeService.refresh();
        tap(s, A); assertEquals(Integer.valueOf(1), sh.getGlobalActionsPerformed().get(0));    // back
        tap(s, B); assertEquals(Integer.valueOf(20), sh.getGlobalActionsPerformed().get(1));   // open
        event(s, W, "t.mc", "t.mc.Main"); assertFalse(s.onKeyEvent(down(A)));          // game: hands off
        event(s, W, "t.chrome", "t.chrome.Main"); s.field = true;
        tap(s, KeyEvent.KEYCODE_BUTTON_SELECT); KeyboardView kb = s.keyboardForTest(); assertNotNull(kb);
        kb.measure(0, 0); kb.layout(0, 0, kb.getMeasuredWidth(), kb.getMeasuredHeight());
        buzz.clear(); tap(s, B); assertEquals("a", s.typed.toString()); assertEquals("[1x30@83]", buzz.toString());
        tap(s, X); assertEquals("a ", s.typed.toString());                             // X and Y swapped too
        tap(s, A); assertNull(s.keyboardForTest());
        assertEquals("B typen  •  Y wissen  •  X spatie  •  Menu enter  •  A sluiten", Buttons.of(st).keyboardHint());
        st.buttons(2); DexHomeService.refresh(); tap(s, KeyEvent.KEYCODE_BUTTON_Y);    // media: mute
        s.onDestroy();
    }

    @Test public void stickAsArrowsInLauncher() {
        start();
        a.dispatchGenericMotionEvent(stick(.9f, 0, 0, 0, 0)); run(50); assertEquals("Kodi", focus());
        run(500); assertNotEquals("Kodi", focus());                      // holding repeats
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); run(100);
    }

    public static class Fake extends DexHomeService {
        StringBuilder typed = new StringBuilder(); boolean field, usb;
        @Override boolean mouseConnected() { return usb; }
        @Override android.view.inputmethod.EditorInfo textField() {
            if (!field) return null;
            android.view.inputmethod.EditorInfo e = new android.view.inputmethod.EditorInfo(); e.inputType = 1; return e;
        }
        @Override void commit(String s) { typed.append(s); }
        @Override void send(int k) { typed.append('{').append(k).append('}'); }
    }
    void event(DexHomeService s, int type, String pkg, String cls) {
        AccessibilityEvent e = AccessibilityEvent.obtain(type); e.setPackageName(pkg); e.setClassName(cls);
        on(e, dex);
        s.onAccessibilityEvent(e); run(300);
    }
    /** Android 8 to 12 doesn't tell on which display something happened. */
    static void on(AccessibilityEvent e, int display) {
        if (android.os.Build.VERSION.SDK_INT >= 33) org.robolectric.util.ReflectionHelpers.callInstanceMethod(e, "setDisplayId", org.robolectric.util.ReflectionHelpers.ClassParameter.from(int.class, display));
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
        assertFalse(s.wantsStickForTest());                              // arrow mode: joystick to the app
        new Store(ctx).joystickMouse(true); DexHomeService.refresh(); assertTrue(s.wantsStickForTest());
        event(s, W, "t.mc", "t.mc.Main"); assertFalse(s.wantsStickForTest());   // game
        assertTrue(s.onKeyEvent(down(KeyEvent.KEYCODE_BUTTON_MODE))); run(700);
        assertTrue(s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_MODE)));
        assertTrue(s.wantsStickForTest()); assertNull(started());        // holding switches, opens nothing
        event(s, W, "t.chrome", "t.chrome.Main");

        s.onMotionEvent(stick(1, 0, 0, 0, 0)); run(300); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        float[] c = s.cursorForTest(); assertTrue(c[0] > 1000 && c[0] < 1920); assertEquals(540, c[1], 1);
        tap(s, KeyEvent.KEYCODE_BUTTON_A);
        assertEquals(1, sh.getGesturesDispatched().size());
        s.onMotionEvent(stick(0, 0, 1, 0, 0)); run(20); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        assertEquals(2, sh.getGesturesDispatched().size());              // right stick scrolls
        s.onMotionEvent(stick(0, 0, 0, 0, 1)); run(20); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        assertEquals(Integer.valueOf(17), sh.getGlobalActionsPerformed().get(0)); // arrow down

        event(s, C, "t.chrome", "android.widget.EditText"); assertNull(s.keyboardForTest());
        s.field = true;
        run(3000); event(s, C, "t.chrome", "android.widget.EditText"); assertNull(s.keyboardForTest()); // not with a controller
        assertFalse(s.onKeyEvent(down(KeyEvent.KEYCODE_BUTTON_A)));      // no pointer: A goes to the app
        event(s, C, "t.chrome", "android.widget.EditText"); KeyboardView kb = s.keyboardForTest(); assertNotNull(kb);
        kb.measure(0, 0); kb.layout(0, 0, kb.getMeasuredWidth(), kb.getMeasuredHeight());
        assertEquals("a", kb.selectedForTest());
        tap(s, KeyEvent.KEYCODE_BUTTON_A);
        s.onMotionEvent(stick(0, 0, 0, 1, 0)); run(20); s.onMotionEvent(stick(0, 0, 0, 0, 0)); run(50);
        tap(s, KeyEvent.KEYCODE_BUTTON_A); tap(s, KeyEvent.KEYCODE_BUTTON_Y); tap(s, KeyEvent.KEYCODE_BUTTON_X);
        assertEquals("az {67}", s.typed.toString());
        assertEquals(2, sh.getGesturesDispatched().size());              // keys don't click in the app
        Bitmap b = Bitmap.createBitmap(kb.getWidth(), kb.getHeight(), Bitmap.Config.ARGB_8888); kb.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("test/out/shots/12-keyboard.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        catch (Exception e) { throw new RuntimeException(e); }
        KeyEvent real = new KeyEvent(0, 0, 0, KeyEvent.KEYCODE_Q, 0, 0, 7, 0, 0, InputDevice.SOURCE_KEYBOARD);
        assertFalse(s.onKeyEvent(real)); assertNull(s.keyboardForTest()); // real keyboard takes over
        assertTrue(s.onKeyEvent(down(KeyEvent.KEYCODE_BUTTON_SELECT))); assertNotNull(s.keyboardForTest());
        s.onKeyEvent(up(KeyEvent.KEYCODE_BUTTON_SELECT));
        tap(s, KeyEvent.KEYCODE_BUTTON_B); assertNull(s.keyboardForTest());
        s.onDestroy();
    }

    // ---- phone as a remote
    interface Ok { boolean yes(); }
    static void wait(String what, Ok ok) throws Exception {
        long end = System.nanoTime() + 12000000000L;
        while (!ok.yes()) {
            if (System.nanoTime() > end) fail("Did not come: " + what);
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(10)); Thread.sleep(10);
        }
    }
    static class Phone implements dimattie123.vistryx.remote.PhoneAccess.Events {
        final List<String> got = Collections.synchronizedList(new ArrayList<String>()); Bitmap image;
        public void on(String s) { got.add(s); }
        public void image(Bitmap b) { image = b; got.add("beeld"); }
        boolean has(String s) { return got.contains(s); }
    }
    public static class RemoteFake extends Fake {
        int erased;
        @Override void erase(int n) { erased += n; typed.setLength(Math.max(0, typed.length() - n)); }
    }


    /**
     * Choosing a language on the TV and on the phone: the other follows, open settings stay open, and the language of
     * the tablet stays.
     */
    @Test @Config(shadows = ShDex.class) public void languages() throws Exception { PortLock.take();
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); Remote.resetPauseForTest(); String device = Locale.getDefault().toString() + ctx.getResources().getConfiguration().getLocales();
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); start(); run(5000); TvActivity.current = a; TvActivity.focused = true;
        st().remote(true); DexHomeService.refresh(); final Phone p = new Phone(); dimattie123.vistryx.remote.PhoneAccess ph = new dimattie123.vistryx.remote.PhoneAccess(ctx, p); ph.open("127.0.0.1", DexHomeService.remote().port());
        wait("PIN", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        ph.send("pin " + ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString().replace(" ", ""));
        wait("language while connecting", new Ok() { public boolean yes() { return p.has("lang nl"); } });
        // on the TV, through the screen
        final View root = a.getWindow().getDecorView(); menu().main(8); settle(); View v = starts(root, "Taal van de app"); assertNotNull(v); press(v); settle(); v = starts(root, "English"); assertNotNull(v); press(v); settle();
        assertEquals("en", dimattie123.vistryx.link.Language.code()); wait("phone follows", new Ok() { public boolean yes() { return p.has("lang en"); } }); assertNotNull("row", starts(root, "English  ✓")); assertTrue(focus(), String.valueOf(root.findFocus().getContentDescription()).startsWith("English")); assertNotNull("window", starts(root, "Appearance")); assertNotNull("tab", starts(root, "For you")); assertTrue("open", a.overlayForTest());
        // on the phone
        ph.send("set lang fr"); wait("TV follows", new Ok() { public boolean yes() { return dimattie123.vistryx.link.Language.code().equals("fr") && p.has("lang fr"); } }); settle(); assertNotNull(starts(root, "Pour vous")); assertTrue(a.overlayForTest());
        for (String x : new String[] {"set lang ", "set lang xx", "set lang ../nl", "set lang FR"}) ph.send(x); ph.send("b nix"); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); } assertEquals("fr", dimattie123.vistryx.link.Language.code());
        assertEquals("fr", ctx.getSharedPreferences("language", 0).getString("language", "")); assertEquals(device, Locale.getDefault().toString() + ctx.getResources().getConfiguration().getLocales());
        // a fresh start reads the saved choice
        java.lang.reflect.Field n = dimattie123.vistryx.link.Language.class.getDeclaredField("started"); n.setAccessible(true); n.set(null, false); dimattie123.vistryx.link.Language.start(ctx); assertEquals("Pour vous", dimattie123.vistryx.link.Language.t("home.forYou"));
        dimattie123.vistryx.link.Language.set(ctx, "nl"); ph.close(); s.onDestroy(); TvActivity.current = null; TvActivity.focused = false; dex = -1;
    }

    /** The PIN is in our own screen if that is open, moves along to above an app and back, and survives a rebuild and a restart of DeX. */
    @Test @Config(shadows = ShDex.class) public void pinWhereYouSeeIt() throws Exception { PortLock.take();
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); Remote.resetPauseForTest(); ShDex.on = true; Dex.introDue = false; new Store(ctx).intro(0);
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); run(5000); st().remote(true); DexHomeService.refresh();
        start(); run(1000); TvActivity.current = a; TvActivity.resumed = true; TvActivity.shownOn = dex; View d = a.getWindow().getDecorView();
        final Phone p = new Phone(); dimattie123.vistryx.remote.PhoneAccess ph = new dimattie123.vistryx.remote.PhoneAccess(ctx, p); ph.open("127.0.0.1", DexHomeService.remote().port());
        wait("PIN", new Ok() { public boolean yes() { return p.has("pin 0"); } }); View pin = s.pinForTest(); assertNotNull(pin); assertSame("in our own screen", d, pin.getRootView()); settle(); shot("91-pin-home"); menu().main(3); settle(); assertNotNull(s.pinForTest()); shot("92-pin-phone-page"); assertNotNull("also on the Phone page", starts(d, dimattie123.vistryx.link.Link.deviceName(ctx) + " wil verbinden\n"));
        String code = ((android.widget.TextView) ((android.widget.LinearLayout) pin).getChildAt(1)).getText().toString(); run(1500); assertSame(pin, s.pinForTest());
        a.build(); run(300); assertNotNull(s.pinForTest()); assertSame("after building again", d, s.pinForTest().getRootView()); assertTrue(s.pinForTest().isAttachedToWindow());
        TvActivity.started = a; TvActivity.resumed = false; DexHomeService.screenChanged(); run(100); assertNotNull("also in our screen if it is still visible", starts(d, "Geef deze pincode in")); TvActivity.started = null; ctx.sendBroadcast(new Intent(Dex.ENTER)); run(300); assertNotNull(s.pinForTest()); assertNotSame("above another app", d, s.pinForTest().getRootView()); assertNull(starts(d, "Geef deze pincode in"));
        ctx.sendBroadcast(new Intent(Dex.ENTER)); run(300); assertNotNull("DeX reports once more", s.pinForTest());
        TvActivity.resumed = true; DexHomeService.screenChanged(); run(100); assertSame(d, s.pinForTest().getRootView()); assertEquals(code, ((android.widget.TextView) ((android.widget.LinearLayout) s.pinForTest()).getChildAt(1)).getText().toString());
        String r = Report.text(ctx); assertTrue(r, r.contains("pin: in our own screen")); assertFalse("never the PIN itself in the report", r.contains(code) || r.contains(code.replace(" ", "")));
        ActivityController<SetupActivity> sc = Robolectric.buildActivity(SetupActivity.class).setup(); run(300); assertNotNull("also on the device itself", starts(sc.get().getWindow().getDecorView(), code)); assertSame(sc.get(), SetupActivity.open);
        ph.send("pin " + code.replace(" ", "")); wait("connected", new Ok() { public boolean yes() { return p.has("connected " + DexHomeService.remote().name()); } }); assertNull(s.pinForTest()); assertNull(starts(d, "Geef deze pincode in"));
        assertNull("gone afterwards", starts(sc.get().getWindow().getDecorView(), "Geef deze pincode in")); sc.pause(); assertNull(SetupActivity.open); sc.stop().destroy();
        Remote.listener = null; ph.close(); s.onDestroy(); TvActivity.current = null; TvActivity.resumed = ShDex.on = false; dex = -1;
    }

    /** After five PINs the TV asks to open the settings, but not for PINs it couldn't show itself, and not with the screen on the device itself open either. */
    @Test @Config(shadows = ShDex.class) public void unseenPinsDoNotCount() throws Exception { PortLock.take();
        Remote.resetPauseForTest(); Remote.listener = null; final boolean[] failed = {true}; final String[] now = {null};
        Remote r = new Remote(ctx, st(), new android.os.Handler(Looper.getMainLooper()), new Remote.Host() {
            @Override public void command(String l) {} @Override public void clients(String j) {} @Override public void language(String c) {}
            @Override public void pin(String n, String p) { now[0] = p; } @Override public boolean pinFailed() { return failed[0]; }
        });
        for (int round = 0; round < 3; round++) { // 0 not visible, 1 visible, 2 screen on the device open
            failed[0] = round == 0; ActivityController<SetupActivity> sc = round == 2 ? Robolectric.buildActivity(SetupActivity.class).setup() : null; int got = 0;
            for (int i = 0; i < 7; i++) {
                now[0] = null; final Phone p = new Phone(); dimattie123.vistryx.remote.PhoneAccess ph = new dimattie123.vistryx.remote.PhoneAccess(ctx, p); ph.open("127.0.0.1", r.port());
                for (int k = 0; k < 150 && now[0] == null && !p.has("menu"); k++) { run(20); Thread.sleep(10); if (k > 60 && round == 1) break; }
                if (now[0] != null) got++; ph.close(); for (int k = 0; k < 100 && now[0] != null; k++) { run(20); Thread.sleep(10); }
            }
            assertEquals("round " + round, round == 1 ? 5 : 7, got); if (sc != null) sc.pause().stop().destroy();
        }
        r.stop(); Remote.resetPauseForTest();
    }

    @Test @Config(shadows = ShDex.class) public void phoneAsRemote() throws Exception { PortLock.take();
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest();
        android.provider.Settings.Global.putString(ctx.getContentResolver(), "device_name", "Mijn tablet");
        final RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); run(5000);
        assertNull(DexHomeService.remote());                                          // off by default
        Store st = new Store(ctx); st.remote(true); DexHomeService.refresh(); assertNotNull(DexHomeService.remote());
        final int port = DexHomeService.remote().port();
        android.provider.Settings.Global.putString(ctx.getContentResolver(), "device_name", "Mijn gsm");
        final Phone p = new Phone(); dimattie123.vistryx.remote.PhoneAccess ph = new dimattie123.vistryx.remote.PhoneAccess(ctx, p);
        ph.open("127.0.0.1", port);
        wait("PIN", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        View pin = s.pinForTest(); assertNotNull(pin);
        android.widget.LinearLayout l = (android.widget.LinearLayout) pin;
        assertEquals("Mijn gsm wil verbinden", ((android.widget.TextView) l.getChildAt(0)).getText().toString());
        String code = ((android.widget.TextView) l.getChildAt(1)).getText().toString().replace(" ", "");
        pin.measure(View.MeasureSpec.makeMeasureSpec(800, 1 << 30), View.MeasureSpec.makeMeasureSpec(380, 1 << 30)); pin.layout(0, 0, 800, 380);
        Bitmap b = Bitmap.createBitmap(800, 380, Bitmap.Config.ARGB_8888); pin.draw(new Canvas(b));
        try (FileOutputStream o = new FileOutputStream("test/out/shots/90-pin.png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        final ShadowAccessibilityService sh = shadowOf(s);
        ph.send("pin 12345x");
        wait("wrong PIN", new Ok() { public boolean yes() { return p.has("pin 2"); } });
        assertEquals(0, sh.getGlobalActionsPerformed().size());                        // no commands without pairing
        ph.send("pin " + code);
        wait("connected", new Ok() { public boolean yes() { return p.has("connected Mijn tablet"); } });
        assertNull(s.pinForTest()); assertEquals("Mijn gsm", st.phones().get(0)[2]);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main");
        ph.send("b back"); ph.send("b down"); ph.send("b ok");
        wait("buttons", new Ok() { public boolean yes() { return sh.getGlobalActionsPerformed().size() == (Can.keys() ? 3 : 1); } });
        assertEquals(Can.keys() ? "[1, 17, 20]" : "[1]", sh.getGlobalActionsPerformed().toString());
        final boolean touch = Can.gestures(); ph.send("m 0.1 0"); ph.send("c"); ph.send("p 0.5 0.25"); ph.send("w 0.5 0.8 0.5 0.2 200"); ph.send("m NaN 0"); ph.send("x"); ph.send("p"); ph.send("b fake");
        wait("clicking", new Ok() { public boolean yes() { return sh.getGesturesDispatched().size() == (touch ? 1 : 0); } }); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); } assertEquals(touch ? 1 : 0, sh.getGesturesDispatched().size()); // tapping on an image (p and w) doesn't exist here
        RectF r = new RectF(); if (touch) sh.getGesturesDispatched().get(0).description().getStroke(0).getPath().computeBounds(r, true);
        if (touch) assertTrue("" + r, r.centerX() > 1000 && r.centerX() < 1920); if (touch) assertEquals(540, r.centerY(), 1);
        if (Can.keys()) { s.field = true; DexHomeService.refresh();
        wait("text field", new Ok() { public boolean yes() { return p.has("field 1"); } });
        ph.send("t 0 Hallo  wereld é€"); ph.send("t 2 !"); ph.send("e enter");
        wait("typing", new Ok() { public boolean yes() { return s.typed.toString().contains("{"); } });
        assertEquals("Hallo  wereld !{66}", s.typed.toString()); s.field = false; } // older: TvAndroid12Test.othersThroughNodes
        // an older phone app is offered the new one, and only gets the file when it asks
        ph.send("version 99"); ph.send("version 21 fixed"); run(300); assertFalse("may not install anything", p.has("newer beta-22")); ph.send("version x"); ph.send("version 99999999999"); ph.send("version 20"); wait("newer", new Ok() { public boolean yes() { return p.has("newer beta-22"); } });
        assertEquals(1, Collections.frequency(p.got, "newer beta-22")); java.io.ByteArrayOutputStream apk = new java.io.ByteArrayOutputStream();
        try (java.io.InputStream in = ctx.getAssets().open("phone-app.apk")) { byte[] buf = new byte[8192]; for (int k; (k = in.read(buf)) > 0; ) apk.write(buf, 0, k); }
        assertArrayEquals(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("phone/out/remote.apk")), apk.toByteArray());
        final int size = apk.size(); ph.send("update"); wait("file", new Ok() { public boolean yes() { return dimattie123.vistryx.remote.PhoneAccess.ignored() == size; } }); // the current phone app does nothing with it
        // shortcuts: only what is in Your apps
        st.save(Store.FAV, Arrays.asList("t.kodi/.Main", "t.gone/.Main", "t.netflix/.Main")); ph.send("q");
        wait("tiles", new Ok() { public boolean yes() { return p.has("app t.netflix/.Main Netflix 360"); } });
        assertTrue(p.has("apps 2")); assertTrue(p.has("app t.kodi/.Main Kodi 360"));
        while (started() != null) { }
        ph.send("g t.chrome/.Main"); ph.send("g t.netflix/.Main"); final Intent[] got = {null};
        wait("app open", new Ok() { public boolean yes() { got[0] = started(); return got[0] != null; } });
        assertEquals("t.netflix", got[0].getComponent().getPackageName()); assertNull(started());
        // choose yourself for the phone: the row on the TV stays, and only real apps count
        assertTrue(p.has("can open")); assertTrue(p.has("can choose")); assertTrue(p.has("can full")); ph.send("b full"); wait("own screen", new Ok() { public boolean yes() { return p.has("nofull") || p.has("nofull home"); } }); p.got.clear(); ph.send("list"); wait("list to choose from", new Ok() { public boolean yes() { return p.has("app ?t.chrome/.Main Chrome 160"); } });
        String list = null; for (String g : new ArrayList<String>(p.got)) if (g.startsWith("choice ")) list = g; System.out.println(list);
        assertTrue(list, list.startsWith("choice 0\n1 t.kodi/.Main Kodi\n1 t.netflix/.Main Netflix\n0 ")); assertTrue(list, list.contains("\n0 t.chrome/.Main Chrome")); assertFalse(list, list.contains("dimattie123.vistryx.launcher"));
        List<String> fav = st.list(Store.FAV); p.got.clear(); ph.send("choose t.chrome/.Main t.gone/.Main t.netflix/.Main t.chrome/.Main"); ph.send("q");
        wait("own tiles", new Ok() { public boolean yes() { return p.has("app t.netflix/.Main Netflix 360"); } }); assertTrue(p.has("apps 2")); assertTrue(p.has("app t.chrome/.Main Chrome 360"));
        assertEquals(Arrays.asList("t.chrome/.Main", "t.netflix/.Main"), new Store(ctx).phoneApps()); assertEquals(fav, st.list(Store.FAV));
        ph.send("g t.kodi/.Main"); ph.send("g t.chrome/.Main"); got[0] = null; wait("chosen app open", new Ok() { public boolean yes() { got[0] = started(); return got[0] != null; } }); assertEquals("t.chrome", got[0].getComponent().getPackageName());
        p.got.clear(); ph.send("choose"); ph.send("q"); wait("empty", new Ok() { public boolean yes() { return p.has("apps 0"); } }); assertTrue(st.ownPhoneApps());
        p.got.clear(); ph.send("follow"); ph.send("q"); wait("the row again", new Ok() { public boolean yes() { return p.has("app t.kodi/.Main Kodi 360"); } }); assertFalse(st.ownPhoneApps());
        p.got.clear(); st.tiles(App.ICON); DexHomeService.tilesChanged(); wait("tiles in the new style", new Ok() { public boolean yes() { return p.has("app t.kodi/.Main Kodi 360"); } }); st.tiles(App.FLOW);
        // what belongs to the ordinary remote does nothing here
        p.got.clear(); for (String x : new String[] {"v 1", "v 2", "adb 482913", "set picture 1 1"}) ph.send(x); for (int i = 0; i < 20; i++) { run(20); Thread.sleep(10); }
        for (String g : new ArrayList<String>(p.got)) assertFalse(g, g.startsWith("mirror") || g.startsWith("fast") || g.startsWith("adb"));
        // a shared YouTube link opens on the TV; something else doesn't
        while (shadowOf((android.app.Application) ctx).getNextStartedActivity() != null) { } p.got.clear();
        ph.send("open https://bad.example/x"); ph.send("open intent://youtube.com/x"); ph.send("open youtu.be/without"); ph.send("open https://youtu.be/abc?si=1"); wait("video", new Ok() { public boolean yes() { return p.has("opened"); } });
        Intent vi = shadowOf((android.app.Application) ctx).getNextStartedActivity(); assertEquals("https://youtu.be/abc?si=1", vi.getDataString()); assertEquals("com.google.android.youtube", vi.getPackage()); assertNull(shadowOf((android.app.Application) ctx).getNextStartedActivity());
        // app closed and open again: back right away, without a PIN; ten times in a row
        for (int i = 0; i < 10; i++) {
            ph.close(); p.got.clear(); long t = System.nanoTime(); ph.again();
            wait("again " + i, new Ok() { public boolean yes() { return p.has("connected Mijn tablet"); } });
            assertFalse(p.has("pin 0")); assertTrue((System.nanoTime() - t) / 1000000 < 1500);
        }
        // DeX drops out and comes back (possibly on another port): connected again by itself
        p.got.clear(); st.remote(false); DexHomeService.refresh(); assertNull(DexHomeService.remote());
        wait("gone", new Ok() { public boolean yes() { return p.has("connecting"); } });
        st.remote(true); DexHomeService.refresh();
        wait("back", new Ok() { public boolean yes() { return p.has("connected Mijn tablet"); } });
        // forgotten on the tablet: a PIN again
        p.got.clear(); DexHomeService.remote().forget(st.phones().get(0)[0]);
        wait("forgotten", new Ok() { public boolean yes() { return p.has("unknown"); } }); assertFalse(p.has("pin 0")); assertNull(s.pinForTest()); ph.anew();
        wait("new PIN", new Ok() { public boolean yes() { return p.has("pin 0"); } });
        for (int i = 0; i < 3; i++) { ph.send("pin abc"); final int left = 2 - i; if (left > 0) wait("wrong " + i, new Ok() { public boolean yes() { return p.has("pin " + left); } }); }
        wait("wrong too often", new Ok() { public boolean yes() { return p.has("failed"); } });
        assertNull(s.pinForTest()); p.got.clear(); ph.open("127.0.0.1", port);
        wait("pause", new Ok() { public boolean yes() { return p.has("failed"); } }); assertNull(s.pinForTest());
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
        shot("91-phone-service-off"); assertNull(starts(a.getWindow().getDecorView(), "Schermbeeld"));
        choose("Gsm als afstandsbediening: aan"); assertFalse(new Store(ctx).remote());
        a.closeOverlay(); settle();
        a.typeFromPhone(0, "net"); settle(); assertEquals("net", a.queryForTest()); assertEquals("Netflix", focus());
        a.typeFromPhone(1, "f"); assertEquals("nef", a.queryForTest());
    }

    @Test public void homeStaysWhenSettingsScroll() throws Exception {
        start(); View d = a.getWindow().getDecorView();
        android.widget.ScrollView home = org.robolectric.util.ReflectionHelpers.getField(a, "scroll");
        wheel(-3, d); assertTrue(home.getScrollY() > 0); home.scrollTo(0, 0);            // without a window it does scroll
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Gsm");                              // short page, nothing to scroll
        for (int i = 0; i < 5; i++) wheel(-3, d);
        assertEquals(0, home.getScrollY());
        key(KeyEvent.KEYCODE_BUTTON_B); choose("Uiterlijk"); for (int i = 0; i < 15; i++) wheel(-3, d); assertEquals(0, home.getScrollY());  // past the end
        // without the brake on the window, the mistake of 1.17 comes back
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
        assertNotNull(find(d, "Batterij 64%")); shot("92-battery");
        power(64, 1); run(50); assertNotNull(find(d, "Batterij 64%, lader aangesloten")); shot("93-charger");
        power(9, 0); run(50); assertNotNull(find(d, "Batterij 9%")); shot("94-almost-empty");
    }
    @Test public void noticesChargerAndFull() {
        final List<String> got = new ArrayList<String>();
        Charging c = new Charging(new Charging.Listener() { public void show(int l, boolean f) { got.add(l + (f ? " vol" : "")); } });
        c.first(bat(40, 1, 2)); c.onReceive(ctx, bat(41, 1, 2)); assertEquals("[]", got.toString());      // was already plugged in
        c.onReceive(ctx, bat(41, 0, 3)); run(9000); c.onReceive(ctx, bat(41, 1, 2)); assertEquals("[41]", got.toString());
        c.onReceive(ctx, bat(41, 0, 3)); c.onReceive(ctx, bat(41, 1, 2)); assertEquals("[41]", got.toString()); // wobbling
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
            try (FileOutputStream o = new FileOutputStream("test/out/shots/c" + i + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        }
        run(3000); assertNull(s.chargeForTest());
        ctx.sendStickyBroadcast(bat(100, 1, 5)); run(50); v = s.chargeForTest(); assertNotNull(v); v.layout(0, 0, w, h);
        for (int i = 0; i < 5; i++) {
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF33506B); v.draw(new Canvas(b)); run(v.duration() / 6);
            try (FileOutputStream o = new FileOutputStream("test/out/shots/v" + i + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        }
        run(6000); assertNull(s.chargeForTest());
        s.onDestroy();
    }
    static void volumeSays(Context ctx, int stream) { ctx.sendBroadcast(new Intent("android.media.VOLUME_CHANGED_ACTION").putExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", stream)); }
    static Bitmap paint(VolumeView v) { Bitmap b = Bitmap.createBitmap(v.wantWidth(), v.wantHeight(), Bitmap.Config.ARGB_8888); v.layout(0, 0, b.getWidth(), b.getHeight()); v.draw(new Canvas(b)); return b; }
    static int inked(Bitmap b, boolean edges) { int w = b.getWidth(), h = b.getHeight(), n = 0; for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if (b.getPixel(x, y) != 0 && (!edges || x == 0 || y == 0 || x == w - 1 || y == h - 1)) n++; return n; }
    @Test @Config(shadows = ShDex.class) public void volumeShowsOverApps() throws Exception { realClock(37);
        android.media.AudioManager m = ctx.getSystemService(android.media.AudioManager.class); int max = m.getStreamMaxVolume(3); m.setStreamVolume(3, 5, 0);
        Fake off = Robolectric.buildService(Fake.class).create().get(); dex = -1; off.onServiceConnected();
        assertFalse(DexHomeService.showsVolume()); Buttons.media(ctx, Buttons.VOLUME_UP); assertNull(off.volumeForTest()); off.onDestroy(); m.setStreamVolume(3, 5, 0);
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; ctx.sendStickyBroadcast(bat(64, 0, 3));
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(20000);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.vrt", "t.vrt.Main"); assertNull(s.volumeForTest());
        volumeSays(ctx, 3); run(50); assertNull(s.volumeForTest());                                   // nothing changed
        {
            m.setStreamVolume(3, 5, 0); volumeSays(ctx, 3); run(50);
            { VolumeView q = s.volumeForTest(); for (int i = 0; q != null && i < 80 && s.volumeForTest() != null; i++) { paint(q); run(100); } } assertNull(s.volumeForTest());
            Buttons.media(ctx, Buttons.VOLUME_UP); assertEquals(6, m.getStreamVolume(3)); VolumeView v = s.volumeForTest(); assertNotNull(v);
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) v.getLayoutParams();
            assertEquals(0, p.x); assertEquals(0, p.y);
            volumeSays(ctx, 3); run(50); assertSame(v, s.volumeForTest());
            VolumeView w = new VolumeView(ctx, 1, 33, new Runnable() { public void run() {} });
            String[] name = {"open", "vol", "mute"}; int[] to = {40, 100, 100};
            for (int i = 0; i < 3; i++) {
                w.set(to[i], i == 2, i == 1 ? 1 : 0); for (int k = 0; k < (i == 0 ? 14 : 50); k++) w.step(.016f);
                Bitmap b = Bitmap.createBitmap(w.wantWidth(), w.wantHeight(), Bitmap.Config.ARGB_8888); w.frame(new Canvas(b)); assertTrue(inked(b, false) > 1000); assertEquals("edge", 0, inked(b, true));
                Bitmap t = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888); t.eraseColor(0xFF33506B); new Canvas(t).drawBitmap(b, 0, 0, null);
                try (FileOutputStream o = new FileOutputStream("test/out/shots/vol" + name[i] + ".png")) { t.compress(Bitmap.CompressFormat.PNG, 100, o); }
            }
            // every press extends it, after that it disappears by itself
            for (int i = 0; i < 4; i++) { paint(v); run(40); } Buttons.media(ctx, Buttons.VOLUME_DOWN); assertSame(v, s.volumeForTest()); assertTrue(inked(paint(v), false) > 0);
            for (int i = 0; i < 80 && s.volumeForTest() != null; i++) { paint(v); run(100); } assertNull(s.volumeForTest());
            m.setStreamVolume(3, max, 0); volumeSays(ctx, 3); run(50); assertNotNull(s.volumeForTest()); // keyboard or another app
            Buttons.media(ctx, Buttons.VOLUME_UP); assertEquals(max, m.getStreamVolume(3)); assertNotNull(s.volumeForTest());
            Buttons.media(ctx, Buttons.MUTE); assertNotNull(s.volumeForTest());                      // Robolectric itself doesn't know toggling mute
            m.adjustStreamVolume(3, android.media.AudioManager.ADJUST_MUTE, 0); if (m.isStreamMute(3)) { volumeSays(ctx, 3); run(50); assertNotNull(s.volumeForTest()); m.adjustStreamVolume(3, android.media.AudioManager.ADJUST_UNMUTE, 0); } else System.out.println("muting not tested");
            v = s.volumeForTest(); for (int i = 0; i < 80 && s.volumeForTest() != null; i++) { paint(v); run(100); } assertNull(s.volumeForTest());
        }
        volumeSays(ctx, 2); run(50); assertNull(s.volumeForTest());                                   // ring volume doesn't count
        // together with the charging message: below it
        ctx.sendStickyBroadcast(bat(64, 1, 2)); run(50); assertNotNull(s.chargeForTest());
        Buttons.media(ctx, Buttons.VOLUME_DOWN); assertEquals(132, ((WindowManager.LayoutParams) s.volumeForTest().getLayoutParams()).y);
        s.onDestroy(); assertNull(s.volumeForTest());
    }
    @SuppressWarnings("deprecation") void power(int level, int plugged) {
        ctx.sendStickyBroadcast(new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", level).putExtra("scale", 100).putExtra("plugged", plugged));
    }

    /** The one icon that the tablet shows of our app. */
    String launcherIcon() {
        List<ResolveInfo> l = ctx.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER).setPackage(ctx.getPackageName()), 0);
        assertEquals(1, l.size());
        return l.get(0).activityInfo.name;
    }

    @Test public void introPlaysAndSkips() {
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true);
        assertEquals("dimattie123.vistryx.launcher.MainActivity", launcherIcon());
        assertNotNull(a.splashForTest());
        ev(0, KeyEvent.KEYCODE_BUTTON_A, 0); assertNull(a.splashForTest()); ev(1, KeyEvent.KEYCODE_BUTTON_A, 0);
        settle(); assertNull(started()); assertEquals("Disney+", focus());     // skipping opens no app
    }

    @Test public void introNeverBlocks() {
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true);
        run(1500 + 2600); assertNull(a.splashForTest());                       // waits at most 1.5 s for the apps, and the animation doesn't load: go on anyway
        ActivityController<PreviewActivity> again = Robolectric.buildActivity(PreviewActivity.class).setup(new android.os.Bundle());
        assertNull(again.get().splashForTest());                               // restore: no animation
    }

    @Test @Config(shadows = ShDex.class) public void introWaitsForSamsung() {
        ShDex.on = true; dex = 2; new Store(ctx).intro(1);
        DexHomeService s = service(); started();
        s.onDisplayAdded(2);                                                   // DeX starts
        ActivityController<TvActivity> c = Robolectric.buildActivity(TvActivity.class).setup(); a = c.get();
        c.windowFocusChanged(true);
        if (Can.newDex()) {                                                    // there is no animation from Samsung to wait for there, and the focus may not come
            c.windowFocusChanged(false); assertNotNull(a.splashForTest()); run(100); assertFalse(a.splashForTest().begunForTest()); run(1700); assertTrue(a.splashForTest() == null || a.splashForTest().begunForTest());
            run(3000); c.pause(); c.stop(); c.destroy(); ShDex.on = false; dex = -1; a = null; return;
        }
        assertNotNull(a.splashForTest()); run(1000); assertFalse(a.splashForTest().begunForTest());
        TvActivity.shownOn = 2; run(2000); assertNull(started());              // already open: don't open once more
        desktop(s, "com.sec.android.app.desktoplauncher.Main", 2); assertNull(started());
        c.pause(); assertNull(a.splashForTest()); c.newIntent(new Intent()); c.resume(); c.windowFocusChanged(true);
        assertNotNull(a.splashForTest());                                      // interrupted: again
        run(1500); assertTrue(a.splashForTest().begunForTest());
        run(2600); assertNull(a.splashForTest());
        c.pause(); c.resume(); c.windowFocusChanged(true); assertNull(a.splashForTest()); // simply back from an app
        run(10000); c.pause();
        s.onDisplayAdded(2); c.newIntent(new Intent()); c.resume();            // same display, new start of DeX
        c.windowFocusChanged(true); assertNotNull(a.splashForTest());
        c.windowFocusChanged(false); run(5000); assertFalse(a.splashForTest().begunForTest()); // Samsung is still on top
        c.windowFocusChanged(true); run(100); assertTrue(a.splashForTest().begunForTest());
        run(3000); c.pause(); c.stop(); c.destroy(); ShDex.on = false; dex = -1; a = null;
    }

    /** On the S26 the window changed size during the animation: the sound carried on, the image was gone. */
    @Test public void introSurvivesNewSize() {
        ac = Robolectric.buildActivity(PreviewActivity.class).setup(); a = ac.get(); ac.windowFocusChanged(true);
        Splash s = a.splashForTest(); assertNotNull(s); assertTrue(s.isAttachedToWindow());
        a.build(); assertSame(s, a.splashForTest()); assertTrue("the animation is still on the screen", s.isAttachedToWindow());
        ViewGroup p = (ViewGroup) s.getParent(); assertSame("at the top", s, p.getChildAt(p.getChildCount() - 1));
        org.robolectric.shadows.ShadowMediaPlayer.setMediaInfoProvider(new org.robolectric.shadows.ShadowMediaPlayer.MediaInfoProvider() {
            @Override public org.robolectric.shadows.ShadowMediaPlayer.MediaInfo get(org.robolectric.shadows.util.DataSource d) { return new org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(5000, 0); }
        });
        s.onSurfaceTextureAvailable(new android.graphics.SurfaceTexture(1), 100, 50); android.view.Surface one = s.surfaceForTest(); assertNotNull(one);
        s.onSurfaceTextureAvailable(new android.graphics.SurfaceTexture(2), 200, 100); assertNotSame("the picture follows the new surface", one, s.surfaceForTest());
        s.stop(); assertNull(a.splashForTest()); a.build(); assertNull(s.getParent());
    }

    /** A TV screen that opens in a window, as on an S26. deny: this often Android refuses first. */
    public static class Windowed extends TvActivity {
        static int asks, deny, taps, works, afresh, bar = 40; static boolean in, silent, covers, canTap, cut; static OutcomeKeeper late;
        interface OutcomeKeeper { void now(); }
        @Override boolean coversScreen() { return covers; }
        @Override public void recreate() { afresh++; }
        @Override boolean cut() { return cut && !Can.newDex(); }
        @Override String sizeForReport() { return "window 1038x702"; }
        @Override int titleBar() { return bar; }
        @Override boolean tapFullScreen() { if (!canTap) return false; taps++; if (taps == works) in = false; return true; }
        @Override public boolean isInMultiWindowMode() { return in; }
        @Override public void requestFullscreenMode(int r, final android.os.OutcomeReceiver<Void, Throwable> c) {
            asks++;
            if (silent) { late = new OutcomeKeeper() { @Override public void now() { c.onResult(null); } }; return; }
            if (deny-- > 0) c.onError(new IllegalStateException("not top")); else { in = false; c.onResult(null); }
        }
    }

    @Test @Config(shadows = ShDex.class) public void asksForTheWholeScreen() {
        ShDex.on = true; dex = 2; new Store(ctx).intro(1); Dex.stopped(); Dex.windowed = Dex.grown = false; Windowed.silent = Windowed.covers = Windowed.canTap = false; Windowed.taps = 0; Windowed.asks = 0; Windowed.deny = 1; Windowed.in = true; Dex.introDue = true;
        ActivityController<Windowed> c = Robolectric.buildActivity(Windowed.class).setup(); a = c.get();
        c.windowFocusChanged(true);
        if (!Can.newDex()) { // usually it already opens us properly; not here
            run(300); assertEquals(0, Windowed.asks); assertFalse("first full screen, then the animation", a.splashForTest().begunForTest());
            run(2500); assertEquals(Can.sdk >= 34 ? 2 : 0, Windowed.asks); assertEquals(Can.sdk < 34, Windowed.in); assertNull("do not open again", started());
        }
        else {
            assertEquals(1, Windowed.asks); assertTrue(Windowed.in); assertFalse(a.splashForTest().begunForTest());
            run(400); assertEquals("once more after a refusal", 2, Windowed.asks); assertFalse(Windowed.in);
            assertFalse("first full screen, then the animation", a.splashForTest().begunForTest());
            run(2000); if (a.splashForTest() != null) assertTrue(a.splashForTest().begunForTest());
            assertTrue(Report.text(ctx).contains("full screen: yes"));
            Windowed.in = true; c.windowFocusChanged(false); c.windowFocusChanged(true); run(500); assertEquals("made into a window by the user: not again", 2, Windowed.asks);
            c.pause(); c.resume(); Windowed.deny = 99; c.windowFocusChanged(true); run(8000); assertEquals("stops after four times", 6, Windowed.asks); // and blocks nothing
            Intent i = org.robolectric.Shadows.shadowOf((android.app.Application) ctx.getApplicationContext()).getNextStartedActivity(); assertNotNull("then as large as the screen", i);
            assertEquals(TvActivity.class.getName(), i.getComponent().getClassName()); assertTrue(Dex.windowed && Dex.grown);
            c.pause(); c.resume(); Windowed.deny = 99; c.windowFocusChanged(true); run(6000); assertNull("only once", org.robolectric.Shadows.shadowOf((android.app.Application) ctx.getApplicationContext()).getNextStartedActivity());
            // we ask an app in a small window again once, as big as the screen; if it covers us, we don't
            org.robolectric.util.ReflectionHelpers.setStaticField(DexHomeService.class, "instance", null); // without the service
            Dex.windowed = false; Intent app = App.intent(new android.content.ComponentName("x.y", "x.y.Main"), false);
            assertTrue(a.start(new Intent(app), false)); assertNotNull(started()); c.windowFocusChanged(false); run(1000); assertNull(started()); run(700);
            i = started(); assertNotNull(i); assertEquals("x.y", i.getComponent().getPackageName()); assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, i.getFlags()); assertTrue(Dex.windowed);
            run(3000); assertNull(started());
            Dex.windowed = false; c.windowFocusChanged(true); a.start(new Intent(app), false); assertNotNull(started()); c.windowFocusChanged(false); c.pause(); c.stop(); run(3000); assertNull(started()); assertFalse(Dex.windowed);
            c.restart(); c.resume();
        }
        c.pause(); c.stop(); c.destroy(); Windowed.in = Dex.windowed = Dex.grown = false; ShDex.on = false; dex = -1; a = null;
    }

    /** As on a Tab S7 FE with Android 14: full screen, but a black strip of 36 at the top. */
    @Test @Config(shadows = ShDex.class) public void blackStripOnOldDex() {
        if (Can.newDex() || Can.sdk < 34) return;
        for (int w = 0; w < 4; w++) { // 0 never, 1 gone after hiding, 2 only comes later, 3 stays
            ShDex.on = true; dex = 2; new Store(ctx).intro(1); Dex.stopped(); Dex.started(); Windowed.asks = Windowed.taps = Windowed.afresh = 0; Windowed.in = Windowed.silent = Windowed.covers = Windowed.canTap = false; Windowed.cut = w == 1 || w == 3; while (started() != null) { }
            ActivityController<Windowed> c = Robolectric.buildActivity(Windowed.class).setup(); a = c.get(); c.windowFocusChanged(true); run(500);
            if (w == 1) { assertFalse(a.splashForTest().begunForTest()); Windowed.cut = false; run(400); assertNull(started()); }
            if (w == 2) { Windowed.cut = true; run(800); Windowed.cut = false; run(400); assertNull(started()); }
            if (w == 3) {
                run(1800); assertEquals("build again once", 1, Windowed.afresh); assertNull(started()); assertTrue(Dex.introDue); assertTrue(Report.text(ctx).contains("building the screen again"));
                c.recreate(); a = c.get(); c.windowFocusChanged(true); run(9000); assertEquals("only once", 1, Windowed.afresh); assertNull(started()); assertFalse(Dex.introDue);
                assertTrue(Report.text(ctx).contains("own full screen: still a window")); assertTrue("the animation still comes", a.splashForTest() == null || a.splashForTest().begunForTest());
            } else { run(7000); assertNull(started()); assertEquals(0, Windowed.afresh); assertTrue(w + Report.text(ctx), Report.text(ctx).contains("own full screen: yes")); }
            assertEquals(0, Windowed.asks + Windowed.taps);
            c.pause(); c.stop(); c.destroy();
        }
        Windowed.cut = Dex.windowed = Dex.grown = ShDex.on = false; dex = -1; a = null;
    }

    /** We fill the room for a title bar that should not be there in full screen ourselves. */
    @Test @Config(shadows = ShDex.class) public void captionLeavesNoStrip() {
        if (Can.newDex() || Can.sdk < 30) return;
        ShDex.on = true; dex = 2; new Store(ctx).intro(0); ActivityController<TvActivity> c = Robolectric.buildActivity(TvActivity.class).setup(); a = c.get(); View d = a.getWindow().getDecorView();
        for (int visible = 0; visible < 2; visible++) {
            android.graphics.Insets top = android.graphics.Insets.of(0, 36, 0, 0); int bar = android.view.WindowInsets.Type.captionBar();
            final android.view.WindowInsets[] got = {null}; ((ViewGroup) d).getChildAt(0).setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { @Override public android.view.WindowInsets onApplyWindowInsets(View v, android.view.WindowInsets i) { got[0] = i; return i; } });
            d.dispatchApplyWindowInsets(new android.view.WindowInsets.Builder().setInsets(bar, top).setVisible(bar, visible == 1).build()); d.measure(View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY)); d.layout(0, 0, 1920, 1080);
            assertEquals(0, got[0].getSystemWindowInsetTop()); assertEquals(1080, a.findViewById(android.R.id.content).getHeight());
        }
        a.dropCaption(); run(300); assertTrue((a.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN) != 0); View q = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        q.layout(0, 0, 1920, 1080); q.layout(0, 36, 1920, 1080); run(300); assertTrue(Report.text(ctx).contains("picture became lower")); c.pause().stop().destroy(); ShDex.on = false; dex = -1; a = null;
    }

    /** Preparing the Remote on the device itself, before DeX starts. */
    @Test public void remoteBeforeDex() {
        new Store(ctx).remote(false); SetupActivity s = Robolectric.buildActivity(SetupActivity.class).setup().visible().get(); View d = s.getWindow().getDecorView();
        android.widget.Switch w = (android.widget.Switch) starts(d, "Mijn gsm gebruiken zodra DeX start"); assertNotNull(w); assertFalse(w.isChecked()); assertNull(starts(d, "Nog één stap"));
        w.performClick(); run(300); assertTrue(new Store(ctx).remote()); assertNotNull("the service is off", starts(d, "Nog één stap")); assertNull(starts(d, "✓  Klaar. Start DeX")); starts(d, "Naar de dienst").performClick(); run(500);
        android.provider.Settings.Secure.putString(ctx.getContentResolver(), "enabled_accessibility_services", new android.content.ComponentName(ctx, DexHomeService.class).flattenToString());
        s = Robolectric.buildActivity(SetupActivity.class).setup().visible().get(); d = s.getWindow().getDecorView(); w = (android.widget.Switch) starts(d, "Mijn gsm gebruiken zodra DeX start"); assertTrue(w.isChecked());
        assertNotNull(starts(d, "✓  Klaar. Start DeX")); assertNull(starts(d, "Nog één stap"));
        w.performClick(); run(300); assertFalse(new Store(ctx).remote()); assertNull(starts(d, "✓  Klaar. Start DeX"));
        android.provider.Settings.Secure.putString(ctx.getContentResolver(), "enabled_accessibility_services", "");
    }

    /** As in the reports of an S26 with Android 17: our request never gets an answer, the button in the title bar does work. */
    @Test @Config(shadows = ShDex.class) public void wholeScreenWithoutAnswer() { realClock(36);
        if (!Can.newDex()) return;
        org.robolectric.shadows.ShadowApplication sh = org.robolectric.Shadows.shadowOf((android.app.Application) ctx.getApplicationContext()); ctx.getSharedPreferences("dex", 0).edit().clear().commit();
        String[] ways = {"button", "button right away", "second tap", "no service", "nothing works", "window comes later", "from the start", "answer"};
        for (int w = 0; w < ways.length; w++) {
            String way = ways[w]; ShDex.on = true; dex = 2; new Store(ctx).intro(1); Dex.stopped(); Windowed.asks = Windowed.deny = Windowed.taps = 0; Windowed.works = w == 2 ? 2 : w == 4 ? 99 : 1; Windowed.in = w < 5 || w == 7; Windowed.silent = true; Windowed.canTap = w != 3; Windowed.covers = false; Dex.started();
            if (w == 7) ctx.getSharedPreferences("dex", 0).edit().clear().commit();
            ActivityController<Windowed> c = Robolectric.buildActivity(Windowed.class).setup(); a = c.get(); // never focus: that stayed on the phone
            if (w == 0) { run(400); assertEquals(way, 1, Windowed.asks); assertEquals(0, Windowed.taps); run(700); assertEquals(1, Windowed.taps); assertFalse(Windowed.in); assertTrue(Dex.noted(ctx, Dex.SILENT)); }
            if (w == 1) { run(200); assertFalse(a.splashForTest().begunForTest()); run(200); assertEquals("right away the next time", 1, Windowed.taps); assertEquals(0, Windowed.asks); loaded(); run(900); assertTrue("quickly on to the animation", a.splashForTest() == null || a.splashForTest().begunForTest()); }
            if (w == 2) { run(3000); assertEquals(2, Windowed.taps); assertEquals(0, Windowed.asks); }
            if (w == 3 || w == 4) {
                run(4000); assertEquals(way, w == 3 ? 0 : 2, Windowed.taps); assertEquals(1, Windowed.asks); Intent i = sh.getNextStartedActivity(); assertNotNull("then as large as the screen", i); assertEquals(TvActivity.class.getName(), i.getComponent().getClassName()); assertTrue(Dex.windowed);
                c.pause(); if (w == 3) Windowed.covers = true; c.resume(); run(1500); String t = Report.text(ctx); // Android pauses us for a moment when opening again
                assertTrue(t, t.contains(w == 3 ? "own full screen: window as large as the screen" : "own full screen: still a window, window 1038x702")); assertNull("only once", sh.getNextStartedActivity());
            }
            if (w == 5) { run(900); assertEquals(0, Windowed.taps); Windowed.in = true; run(700); assertEquals(1, Windowed.taps); assertFalse(Windowed.in); }
            if (w == 6) { run(7000); assertEquals(0, Windowed.asks + Windowed.taps); assertTrue(Report.text(ctx).contains("own full screen: yes, from the start")); }
            if (w == 7) { run(400); Windowed.in = false; Windowed.late.now(); run(300); assertEquals(0, Windowed.taps); assertFalse(Dex.noted(ctx, Dex.SILENT)); }
            run(300); if (w < 3 || w == 5 || w == 7) { assertTrue(way + Report.text(ctx), Report.text(ctx).contains("own full screen: yes")); assertFalse(Dex.windowed); assertNull(sh.getNextStartedActivity()); }
            run(3000); assertTrue(way + ": the animation does not wait forever", a.splashForTest() == null || a.splashForTest().begunForTest());
            c.pause(); c.stop(); c.destroy(); while (sh.getNextStartedActivity() != null) { } assertFalse(Dex.noted(ctx, Dex.NO_BUTTON));
        }
        // if the tap closes our window, there was another button there: never do it again
        Dex.stopped(); Windowed.in = true; Windowed.works = 99; Windowed.taps = Windowed.asks = 0; Dex.note(ctx, Dex.SILENT); ActivityController<Windowed> c = Robolectric.buildActivity(Windowed.class).setup(); run(500); assertEquals(1, Windowed.taps);
        c.pause(); c.stop(); c.destroy(); assertTrue(Dex.noted(ctx, Dex.NO_BUTTON)); c = Robolectric.buildActivity(Windowed.class).setup(); run(3000); assertEquals(1, Windowed.taps); assertEquals(1, Windowed.asks); c.pause(); c.stop(); c.destroy();
        ctx.getSharedPreferences("dex", 0).edit().clear().commit(); while (sh.getNextStartedActivity() != null) { }
        Windowed.in = Windowed.silent = Windowed.canTap = Windowed.covers = false; Dex.stopped(); ShDex.on = false; dex = -1; a = null;
    }

    @Test @Config(shadows = ShDex.class) public void tapsAnywhereOnAScreen() {
        if (Can.sdk < 30) return;
        assertFalse(DexHomeService.tapOn(2, 5, 5)); Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected();
        assertTrue(DexHomeService.tapOn(2, 1404, 140)); android.accessibilityservice.GestureDescription g = shadowOf(s).getGesturesDispatched().get(0).description();
        android.graphics.RectF at = new android.graphics.RectF(); g.getStroke(0).getPath().computeBounds(at, true); assertEquals(1404, at.left, .1f); assertEquals(140, at.top, .1f); assertEquals(2, g.getDisplayId()); assertEquals(1, g.getStrokeCount()); s.onDestroy();
    }

    /** The screen of an imitation S26: apps open in a window, and the button in the title bar makes them big. */
    static class Shown implements AppWindow.Screen {
        Map<Integer, Rect> at = new HashMap<Integer, Rect>(); java.util.Set<String> notes = new java.util.HashSet<String>(); List<String> taps = new ArrayList<String>(); int works = 1; boolean closes; float density = 1;
        void small(int id) { at.put(id, new Rect(441, 200, 1479, 902)); }
        public Rect place(int w) { Rect r = at.get(w); return r == null ? null : new Rect(r); }
        Rect behind; public Rect behind(String a) { return behind == null ? null : new Rect(behind); } public String describe() { return "type 1"; }
        public Rect size() { return new Rect(0, 0, 1920, 1080); }
        public float density() { return density; }
        public boolean tap(float x, float y) { taps.add((int) x + "," + (int) y); if (closes) at.clear(); else if (taps.size() == works) for (Rect r : at.values()) r.set(0, 0, 1920, 1080); return true; }
        public boolean noted(String w) { return notes.contains(w); }
        public void note(String w) { notes.add(w); }
        int appeared, finished; public void appeared() { appeared++; } public void finished(boolean l) { finished++; large = l; } boolean large;
    }

    @Test public void smallAppsGoFullScreen() {
        Shown s = new Shown(); AppWindow w = new AppWindow(s, new android.os.Handler(Looper.getMainLooper()));
        s.small(5); w.opened("x.y", 5, true); run(3000); assertEquals("not opened by us: leave it alone", 0, s.taps.size());
        w.expect("x.y"); w.opened("andere", 4, true); run(3000); assertEquals(0, s.taps.size());
        w.opened("x.y", 5, true); run(1000); assertEquals(Arrays.asList("1404,220"), s.taps); run(3000); assertEquals(1, s.taps.size()); assertTrue(Report.text(ctx).contains("last app: small window, now covers the whole screen")); assertFalse(Report.text(ctx).contains("x.y"));
        s.small(5); w.opened("x.y", 5, true); run(3000); assertEquals("made small again by the user: leave it", 1, s.taps.size());
        s.taps.clear(); w.expect("x.y"); w.opened("x.y", 5, true); s.at.get(5).set(0, 0, 1920, 1080); run(3000); assertEquals("already large", 0, s.taps.size());
        s.small(5); s.works = 2; w.expect(null); w.opened("android", 5, false); run(1000); assertEquals(0, s.taps.size()); w.opened("x.y", 5, true); run(1000); assertEquals(1, s.taps.size()); run(1500); assertEquals("a second tap", 2, s.taps.size()); run(9000); assertEquals(2, s.taps.size());
        s.taps.clear(); s.works = 9; s.small(5); w.expect("x.y"); w.opened("x.y", 5, true); run(9000); assertEquals("never more than two", 2, s.taps.size()); assertTrue(Report.text(ctx).contains("still a small window after 2 taps"));
        // first another screen of the app, and first something in front of it or still moving
        s.taps.clear(); s.works = 1; s.at.clear(); w.expect("x.y"); w.opened("x.y", 6, true); run(1000); s.small(7); w.opened("x.y", 7, true); s.at.get(7).setEmpty(); run(1000); assertEquals(0, s.taps.size()); s.small(7); run(1000); assertEquals(1, s.taps.size());
        s.taps.clear(); s.at.clear(); s.at.put(8, new Rect(400, 100, 1438, 802)); w.expect("x.y"); w.opened("x.y", 8, true); run(100); s.at.get(8).offset(20, 0); run(150); assertEquals("still sliding", 0, s.taps.size()); run(700); assertEquals(Arrays.asList("1383,120"), s.taps);
        s.taps.clear(); s.density = 2; s.small(8); w.expect("x.y"); w.opened("x.y", 8, true); run(1000); assertEquals(Arrays.asList("1329,240"), s.taps); s.density = 1;
        // gone after the tap: never again with this app, but with others yes
        s.taps.clear(); s.at.clear(); s.small(9); s.closes = true; w.expect("x.y"); w.opened("x.y", 9, true); run(600); assertEquals(1, s.taps.size()); w.left(); s.closes = false; s.small(9); w.expect("x.y"); w.opened("x.y", 9, true); run(3000); assertEquals(1, s.taps.size());
        s.taps.clear(); w.expect("a.b"); w.opened("a.b", 9, true); run(3000); assertEquals(1, s.taps.size());
        s.taps.clear(); s.small(9); w.expect("a.b"); w.opened("a.b", 9, true); w.left(); run(3000); assertEquals("back to us before the tap", 0, s.taps.size());
        s.notes.add(Dex.NO_BUTTON); w.expect("a.b"); w.opened("a.b", 9, true); run(3000); assertEquals(0, s.taps.size());
    }

    /** SoundCloud on the S26: a privacy message is in front of the window, and Android may then no longer show that window. */
    @Test public void smallAppsBehindAMessage() {
        Shown s = new Shown(); AppWindow w = new AppWindow(s, new android.os.Handler(Looper.getMainLooper()));
        s.small(5); w.expect("x.y"); w.opened("x.y", 5, true); s.at.clear(); s.behind = new Rect(); run(3000); assertEquals("where we last saw it", Arrays.asList("1404,220"), s.taps);
        run(20000); assertEquals("never guess a second time", 1, s.taps.size()); assertTrue(Report.text(ctx).contains("could not see the result"));
        s.taps.clear(); w.expect("x.y"); w.opened("x.y", 5, true); run(5000); assertEquals("never seen: do not guess", 0, s.taps.size()); assertTrue(Report.text(ctx).contains("not listed: type 1"));
        s.behind = new Rect(441, 141, 1479, 700); run(500); assertEquals("title bar found", Arrays.asList("1404,161"), s.taps);
        s.small(5); s.works = 2; run(3000); assertEquals("notice gone and still small: once more", 2, s.taps.size()); assertTrue(Report.text(ctx).contains("now covers the whole screen"));
        s.taps.clear(); s.at.clear(); s.small(5); s.behind = null; w.expect("x.y"); w.opened("x.y", 5, true); s.at.clear(); run(5000); assertEquals("another app in front: do not tap", 0, s.taps.size()); w.stop();
    }

    /** Through the service itself: opening from our screen, the message from Android, and the tap in the right place. */
    public static class Placed extends Fake { Rect at = new Rect(441, 200, 1479, 902); int asked; boolean may; android.view.accessibility.AccessibilityNodeInfo top; @Override Nodes nodes() { return top == null ? super.nodes() : new2; } android.view.accessibility.AccessibilityNodeInfo picked; final Nodes new2 = new Nodes(this) { @Override android.view.accessibility.AccessibilityNodeInfo focus(android.view.accessibility.AccessibilityNodeInfo r) { return r == null ? null : picked; } @Override android.view.accessibility.AccessibilityNodeInfo root() { return top; } }; @Override boolean reads() { return may; } @Override Rect placeOf(int w) { asked = w; return at == null ? null : new Rect(at); } }
    @Test @Config(shadows = ShDex.class) public void serviceEnlargesApps() {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; ctx.getSharedPreferences("dex", 0).edit().clear().commit(); app("Klein", "t.klein", -1, 0);
        Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000);
        event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.klein", "t.klein.Main"); run(3000); int before = shadowOf(s).getGesturesDispatched().size(); assertEquals("opened from the taskbar: leave it alone", 0, before);
        assertEquals(Can.newDex(), DexHomeService.expectApp("t.klein")); event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.klein", "t.klein.Main"); run(700);
        assertEquals(Can.newDex() ? 1 : 0, shadowOf(s).getGesturesDispatched().size());
        if (Can.newDex()) { android.graphics.RectF at = new android.graphics.RectF(); shadowOf(s).getGesturesDispatched().get(0).description().getStroke(0).getPath().computeBounds(at, true); assertEquals(1404, at.left, .1f); assertEquals(220, at.top, .1f); assertEquals(dex, shadowOf(s).getGesturesDispatched().get(0).description().getDisplayId()); }
        s.onDestroy(); assertFalse(DexHomeService.expectApp("t.klein")); dex = -1;
    }

    /** The small window is behind our opening animation, which lets taps through and goes away as soon as the app is big. */
    @Test @Config(shadows = ShDex.class) public void openingAnimation() {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; ctx.getSharedPreferences("dex", 0).edit().clear().commit(); app("Klein", "t.klein", -1, 0); int W = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        OpeningView.moving = false;
        Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000); App a = tile("Klein", 0xFF1DB954, 320, 180); android.graphics.RectF from = new android.graphics.RectF(80, 518, 406, 704);
        try {
            if (!Can.newDex()) { assertFalse("older DeX already opens large", DexHomeService.cover(a, from)); assertNull(s.openingForTest()); return; }
            assertTrue(DexHomeService.cover(a, from)); OpeningView v = s.openingForTest(); assertNotNull(v); assertEquals("Klein wordt geopend", v.getContentDescription()); int fl = ((android.view.WindowManager.LayoutParams) v.getLayoutParams()).flags; assertTrue("taps go through", (fl & android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0 && (fl & android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0);
            run(300); DexHomeService.expectApp("t.klein"); assertSame("opening the app leaves the card up", v, s.openingForTest());
            run(1500); assertSame("waits for a slow app", v, s.openingForTest()); event(s, W, "t.klein", "t.klein.Main"); run(400); assertEquals("tapped", 1, shadowOf(s).getGesturesDispatched().size()); assertSame(v, s.openingForTest());
            s.at.set(0, 0, 1920, 1080); run(1200); assertNull("gone as soon as the app is large", s.openingForTest());
            // if it fails, at most two seconds over the window
            s.at.set(441, 200, 1479, 902); DexHomeService.cover(a, null); DexHomeService.expectApp("t.klein"); event(s, W, "t.klein", "t.klein.Main"); run(1500); assertNotNull(s.openingForTest()); run(1000); assertNull(s.openingForTest());
            // no app, back to our screen, and a new opening during the previous one
            DexHomeService.cover(a, from); DexHomeService.expectApp("t.klein"); run(4800); assertNotNull(s.openingForTest()); run(600); assertNull(s.openingForTest());
            DexHomeService.cover(a, from); DexHomeService.uncover(); run(400); assertNull(s.openingForTest());
            DexHomeService.cover(tile("Een", 0, 320, 180), from); run(100); DexHomeService.cover(tile("Twee", 0, 320, 180), from); run(1000); assertEquals("Twee wordt geopend", s.openingForTest().getContentDescription());
        } finally { s.onDestroy(); assertNull(s.openingForTest()); DexHomeService.uncover(); OpeningView.moving = true; dex = -1; }
    }
    /**
     * From the press on the tile to the app: the card lies over our screen, the app only opens when everything is
     * covered, and on the way back the image is right again.
     */
    @Test @Config(shadows = ShDex.class) public void openingFromTheTile() throws Exception {
        if (!Can.newDex()) return;
        start(); dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = true; Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(3000); OpeningView.moving = false;
        try {
            assertEquals("Disney+", focus()); started(); PreviewActivity.asTv = true; ev(0, A, 0); ev(1, A, 0); OpeningView v = s.openingForTest(); assertNotNull(v); assertNotNull(a.zoomForTest()); assertEquals(View.INVISIBLE, a.zoomForTest().getVisibility()); assertNull(started()); run(300); assertNull("not covered yet", started());
            run(200); assertNotNull("app opened", started()); assertEquals(View.VISIBLE, a.zoomForTest().getVisibility()); Thread.sleep(400); run(200); draw(v, 5, 0); assertNotNull("sharp tile", v.detailForTest()); assertEquals(v.cardWidth(), v.detailForTest().getWidth());
            run(3000); assertNull("app did not come: back", a.zoomForTest()); assertNull(s.openingForTest()); assertEquals("Disney+", focus());
        } finally { PreviewActivity.asTv = false; OpeningView.moving = true; s.onDestroy(); dex = -1; }
    }
    /** If the home screen comes back without you going there, the app is closed: after Back, or after a cross that we didn't hear. */
    @Test @Config(shadows = ShDex.class) public void appsThatLeaveAreClosed() {
        dex = 5; TvActivity.focused = false; Store st = new Store(ctx); st.auto(false); DexHomeService s = service(); app("Kodi", "t.kodi", -1, 0); app("Disney+", "t.disney", -1, 0);
        run(5000); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); assertEquals(Arrays.asList("t.kodi"), Running.list(ctx, st)); run(5000); toOurs(s); run(400); assertEquals("wait a little longer", 1, Running.list(ctx, st).size()); run(1000); assertTrue("closed by itself", Running.list(ctx, st).isEmpty());
        for (int k : new int[] {KeyEvent.KEYCODE_BUTTON_MODE, KeyEvent.KEYCODE_HOME}) { run(5000); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); run(5000); s.onKeyEvent(new KeyEvent(0, k)); s.onKeyEvent(new KeyEvent(1, k)); toOurs(s); run(2000); assertEquals("you went away", Arrays.asList("t.kodi"), Running.list(ctx, st)); }
        run(5000); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); run(5000); clicked(s, AccessibilityEvent.TYPE_VIEW_CLICKED, "com.android.systemui", "Minimize"); toOurs(s); run(2000); assertEquals("minimised", 1, Running.list(ctx, st).size());
        run(5000); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); run(5000); toFront(s, "t.disney"); Running.opened(ctx, st, "t.disney"); run(2000); assertEquals("another app in front of it", Arrays.asList("t.disney", "t.kodi"), Running.list(ctx, st));
        run(5000); s.onKeyEvent(new KeyEvent(0, KeyEvent.KEYCODE_BACK)); s.onKeyEvent(new KeyEvent(1, KeyEvent.KEYCODE_BACK)); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); run(2000); assertEquals("Back to the previous app", Arrays.asList("t.kodi"), Running.list(ctx, st));
        run(5000); toOurs(s); run(300); toFront(s, "t.kodi"); Running.opened(ctx, st, "t.kodi"); run(2000); assertEquals("back again right away", Arrays.asList("t.kodi"), Running.list(ctx, st));
        run(5000); TvActivity.lastLaunch = android.os.SystemClock.uptimeMillis(); toOurs(s); run(2000); assertEquals("just opened", 1, Running.list(ctx, st).size()); TvActivity.lastLaunch = -10000;
        for (String x : new String[] {"fermer", "cerrar", App.plain("Schließen"), "kodi schließen", "beenden"}) assertTrue(x, Closing.close(x));
        s.onDestroy(); dex = -1;
    }
    void toOurs(DexHomeService s) { AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED); e.setPackageName(ctx.getPackageName()); e.setClassName(TvActivity.class.getName()); on(e, 5); s.onAccessibilityEvent(e); run(100); }

    static class Closes implements CloseApp.Screen {
        Rect at; boolean works = true, stops, stopped; int button = CloseApp.NONE; Boolean end; List<String> did = new ArrayList<String>();
        public boolean start(boolean p) { did.add(p ? "page" : "app"); return true; } public Rect place(int w) { return at == null ? null : new Rect(at); } public Rect size() { return new Rect(0, 0, 1920, 1080); } public float density() { return 1; }
        public boolean tap(float x, float y) { did.add((int) x + "," + (int) y); if (works) at = null; return true; } public boolean stopped() { return stopped; }
        public int press(boolean c) { if (button == CloseApp.PRESSED) { did.add(c ? "confirmed" : "stop"); if (c) stopped = true; } return button; } public void finished(boolean c) { end = c; }
    }
    /** Closing the app: with the cross of its window, or on Android's page. Never tap if we are not certain where. */
    @Test public void closesApps() {
        android.os.Handler h = new android.os.Handler(Looper.getMainLooper()); Closes s = new Closes(); CloseApp c = new CloseApp(s, h);
        s.at = new Rect(441, 200, 1479, 902); assertTrue(c.start("x.y", false)); assertTrue(c.busy()); run(1000); assertEquals("waits for the window", Arrays.asList("app"), s.did); c.opened("andere", 4); run(1000); assertEquals(1, s.did.size()); c.opened("x.y", 5); run(1500); assertEquals(Arrays.asList("app", "1449,220"), s.did); assertEquals(true, s.end); assertFalse(c.busy());
        s = new Closes(); c = new CloseApp(s, h); s.at = new Rect(0, 0, 1920, 1080); c.start("x.y", false); c.opened("x.y", 5); run(4000); assertEquals("no title bar: do not tap", Arrays.asList("app"), s.did); assertEquals(false, s.end);
        s = new Closes(); c = new CloseApp(s, h); s.at = new Rect(441, 200, 1479, 902); s.works = false; c.start("x.y", false); c.opened("x.y", 5); run(6000); assertEquals("a single tap", 2, s.did.size()); assertEquals(false, s.end);
        s = new Closes(); c = new CloseApp(s, h); s.at = new Rect(); c.start("x.y", false); c.opened("x.y", 5); run(9000); assertEquals("covered", 1, s.did.size()); assertEquals(false, s.end);
        s = new Closes(); c = new CloseApp(s, h); c.start("x.y", true); run(1000); assertEquals(Arrays.asList("page"), s.did); s.button = CloseApp.PRESSED; run(1000); assertEquals(Arrays.asList("page", "stop", "confirmed"), s.did); assertEquals(true, s.end);
        s = new Closes(); c = new CloseApp(s, h); s.button = CloseApp.OFF; c.start("x.y", true); run(700); assertNull("the button can still turn on", s.end); run(1500); assertEquals(true, s.end);
        s = new Closes(); c = new CloseApp(s, h); c.start("x.y", true); run(9000); assertEquals(false, s.end);
    }
    /** Through the service: only where it may read windows; otherwise Android's page opens. */
    @Test @Config(shadows = ShDex.class) public void serviceClosesApps() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; app("Klein", "t.klein", -1, 0); Store st = new Store(ctx);
        Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000); App a = tile("Klein", 0xFF1DB954, 320, 180); a.component = new ComponentName("t.klein", "t.klein.Main");
        assertFalse("may not read", DexHomeService.close(a, null)); assertNull(s.openingForTest());
        if (Can.newDex()) {
            s.may = true; OpeningView.moving = false; Running.opened(ctx, st, "t.klein"); started();
            try {
                assertTrue(DexHomeService.close(a, null)); assertEquals("Klein wordt gesloten", s.openingForTest().getContentDescription()); assertTrue("already busy, nothing extra", DexHomeService.close(a, null)); run(600); assertNotNull("the card stays up", s.openingForTest()); assertEquals("t.klein", shadowOf((android.app.Application) ctx).getNextStartedActivity().getComponent().getPackageName());
                event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.klein", "t.klein.Main"); run(500); assertEquals(1, shadowOf(s).getGesturesDispatched().size()); android.graphics.RectF at = new android.graphics.RectF(); shadowOf(s).getGesturesDispatched().get(0).description().getStroke(0).getPath().computeBounds(at, true); assertEquals(1449, at.left, .1f); assertEquals(220, at.top, .1f);
                s.at = null; run(1500); assertFalse(Running.list(ctx, st).contains("t.klein")); assertEquals("back to our screen", TvActivity.class.getName(), shadowOf((android.app.Application) ctx).getNextStartedActivity().getComponent().getClassName()); run(4500); assertNull(s.openingForTest());
            } finally { OpeningView.moving = true; }
        }
        else {
            // S9 and tablet: Settings opens behind the card and the service taps Force stop.
            s.may = true; OpeningView.moving = false; Running.opened(ctx, st, "t.klein"); started(); final List<String> did = new ArrayList<String>(); s.top = page("com.android.settings", 1, did, "Klein", "Force stop");
            try {
                org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class, "setDurationScale", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, 0f)); // with animations off the card has to be there too
                assertTrue(DexHomeService.close(a, null)); if (s.openingForTest() != null) assertEquals("Klein wordt gesloten", s.openingForTest().getContentDescription()); else assertTrue(android.os.Build.VERSION.SDK_INT < 30);
                OpeningView held = s.openingForTest(); run(1000); assertTrue("the card keeps covering Settings", held == s.openingForTest()); DexHomeService.uncover(); run(400); assertTrue("also when our screen reports itself", held == s.openingForTest()); assertEquals(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, shadowOf((android.app.Application) ctx).getNextStartedActivity().getAction()); assertEquals(Arrays.asList("Force stop"), did); s.top = page("com.android.settings", 2, did, "Force stop?", "Cancel", "OK"); run(500); assertEquals(Arrays.asList("Force stop", "OK"), did);
                assertTrue("only closed once Android says so", Running.list(ctx, st).contains("t.klein")); stop("t.klein", true); run(500); stop("t.klein", false); assertFalse(Running.list(ctx, st).contains("t.klein")); assertEquals(TvActivity.class.getName(), shadowOf((android.app.Application) ctx).getNextStartedActivity().getComponent().getClassName()); run(4500); assertNull(s.openingForTest());
            } finally { OpeningView.moving = true; org.robolectric.util.ReflectionHelpers.callStaticMethod(android.animation.ValueAnimator.class, "setDurationScale", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, 1f)); }
        }
        s.onDestroy(); dex = -1;
    }
    /** The App info page: only in Settings, only for the right app, and after that only the confirmation. */
    @Test @Config(shadows = ShDex.class) public void pressesForceStop() {
        dex = android.os.Build.VERSION.SDK_INT >= 30 ? ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi") : 0; final android.view.accessibility.AccessibilityNodeInfo[] top = new android.view.accessibility.AccessibilityNodeInfo[1];
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); Nodes n = new Nodes(s) { @Override android.view.accessibility.AccessibilityNodeInfo root() { return top[0]; } };
        final List<String> did = new ArrayList<String>(); String set = "com.android.settings";
        assertEquals(CloseApp.NONE, n.forceStop("Kodi", false)); top[0] = page("t.kodi", 1, did, "Kodi", "Force stop"); assertEquals("not in Settings", CloseApp.NONE, n.forceStop("Kodi", false));
        top[0] = page(set, 1, did, "Spotify", "Force stop"); assertEquals("another app", CloseApp.NONE, n.forceStop("Kodi", false)); top[0] = page(set, 1, did, "Kodi", "Verwijderen"); assertEquals(CloseApp.NONE, n.forceStop("Kodi", false)); assertTrue(did.isEmpty());
        for (String x : new String[] {"Force stop", "Gedwongen stoppen", "Forcer l'arrêt", "Beenden erzwingen"}) { did.clear(); top[0] = page(set, 1, did, "Kodi", x); assertEquals(CloseApp.PRESSED, n.forceStop("Kodi", false)); assertEquals(Arrays.asList(x), did); assertEquals("question not visible yet", CloseApp.NONE, n.forceStop("Kodi", true)); }
        did.clear(); top[0] = page(set, 2, did, "Force stop?", "Annuleren", "OK"); assertEquals(CloseApp.PRESSED, n.forceStop("Kodi", true)); assertEquals(Arrays.asList("OK"), did); s.onDestroy(); dex = -1;
    }
    static android.view.accessibility.AccessibilityNodeInfo part(android.view.accessibility.AccessibilityNodeInfo in, final List<String> did, String id, final String desc, Rect at, boolean click) {
        android.view.accessibility.AccessibilityNodeInfo n = node("t.film"); org.robolectric.util.ReflectionHelpers.setField(n, "mSealed", false); n.setViewIdResourceName("t.film:id/" + id); n.setContentDescription(desc); n.setBoundsInScreen(at); n.setVisibleToUser(true); n.setClickable(click);
        shadowOf(n).setOnPerformActionListener(new org.robolectric.shadows.ShadowAccessibilityNodeInfo.OnPerformActionListener() { public boolean onPerformAccessibilityAction(int a, android.os.Bundle b) { did.add(desc); return true; } }); org.robolectric.util.ReflectionHelpers.setField(in, "mSealed", false); shadowOf(in).addChild(n); return n; }
    /** The full screen button of a video player, and what isn't one. */
    @Test public void fullScreenOfAVideo() {
        final android.view.accessibility.AccessibilityNodeInfo[] top = {null}; Nodes n = new Nodes(null) { @Override android.view.accessibility.AccessibilityNodeInfo root() { return top[0]; } }; n.screen(2, 1920, 1080);
        Rect all = new Rect(0, 0, 1920, 1080), small = new Rect(1200, 600, 1260, 660); List<String> did = new ArrayList<String>(); assertEquals(Nodes.NO_BUTTON, n.fullScreen());
        for (String x : new String[] {"Enter fullscreen", "Exit full screen", "Volledig scherm openen", "Plein écran", "Pantalla completa", "Vollbildmodus beenden"}) { did.clear(); top[0] = film(all); part(top[0], did, "x", x, small, true); assertEquals(x, Nodes.PRESSED, n.fullScreen()); assertTrue(did.isEmpty()); assertTrue(n.pressFull()); assertEquals(Arrays.asList(x), did); }
        did.clear(); top[0] = film(all); part(top[0], did, "fullscreen_button", "", small, true); assertEquals(Nodes.PRESSED, n.fullScreen());
        // like YouTube: first something else with that word in the id, then the real button; and see whether a press did something
        Rect half = new Rect(0, 60, 1300, 790), there = new Rect(1230, 720, 1290, 780); top[0] = film(all); part(top[0], did, "watch_player", "", half, false); part(top[0], did, "fullscreen_hint", "More", small, true); part(top[0], did, "fullscreen_button", "Enter fullscreen", there, true);
        assertEquals(Nodes.PRESSED, n.fullScreen()); assertEquals("the real button", there, n.button); n.rememberFull(); assertEquals(Nodes.PRESSED, n.fullScreen()); assertFalse("nothing happened", n.fullChanged());
        top[0] = film(all); part(top[0], did, "watch_player", "", half, false); part(top[0], did, "fullscreen_button", "Exit fullscreen", there, true); n.fullScreen(); assertTrue("has another name now", n.fullChanged());
        top[0] = film(all); part(top[0], did, "watch_player", "", half, false); assertEquals(Nodes.HIDDEN, n.fullScreen()); assertFalse("buttons gone, same picture", n.fullChanged()); top[0] = film(all); part(top[0], did, "watch_player", "", all, false); assertEquals(Nodes.HIDDEN, n.fullScreen()); assertTrue("picture is larger", n.fullChanged());
        top[0] = null; n.fullScreen(); assertFalse(n.fullChanged());
        did.clear(); top[0] = film(all); part(top[0], did, "thumb", "Full screen test", new Rect(0, 0, 900, 500), true); for (int i = 0; i < 4; i++) part(top[0], did, "row", "Video " + i, small, true); assertEquals("a video with that word in its title", Nodes.NO_BUTTON, n.fullScreen()); assertTrue(did.isEmpty());
        part(top[0], did, "watch_player", "", new Rect(0, 0, 1300, 730), false); assertEquals(Nodes.HIDDEN, n.fullScreen()); assertEquals(new Rect(0, 0, 1300, 730), n.player);
        part(top[0], did, "player_control_play_pause_replay_button", "Pause video", small, true); assertEquals("buttons are there, but not this one: they are just coming or going", Nodes.HIDDEN, n.fullScreen()); assertTrue(did.isEmpty());
        top[0] = film(all); assertEquals("only the picture", Nodes.HIDDEN, n.fullScreen()); assertEquals(all, n.player);
        top[0] = film(new Rect(400, 200, 1500, 900)); assertEquals("a small window", Nodes.NO_BUTTON, n.fullScreen());
    }
    /** A player like that of YouTube: buttons only after a tap, and a button that reacts to a tap, to a press or to nothing. */
    @Test @Config(shadows = ShDex.class) public void fullScreenByTouch() throws Exception { PortLock.take();
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000); if (!Can.gestures()) { s.onDestroy(); dex = -1; return; } s.may = true; s.new2.screen(dex, 1920, 1080);
        Remote r = new Remote(ctx, new Store(ctx), new android.os.Handler(android.os.Looper.getMainLooper()), (Remote.Host) org.robolectric.util.ReflectionHelpers.getField(s, "remoteHost")); org.robolectric.util.ReflectionHelpers.setField(s, "remote", r);
        shadowOf(ctx.getSystemService(android.media.AudioManager.class)).setIsMusicActive(true); Rect all = new Rect(0, 0, 1920, 1080), half = new Rect(0, 60, 1300, 790), there = new Rect(1230, 720, 1290, 780);
        for (int kind = 0; kind < 3; kind++) { // 0: the tap works, 1: only the press, 2: nothing works
            List<String> did = new ArrayList<String>(); boolean shown = false, big = false; int from = shadowOf(s).getGesturesDispatched().size(), seen = from, taps = 0;
            for (int i = 0; i <= 80; i++) {
                List<org.robolectric.shadows.ShadowAccessibilityService.GestureDispatch> g = shadowOf(s).getGesturesDispatched();
                for (; seen < g.size(); seen++) { android.graphics.RectF at = new android.graphics.RectF(); g.get(seen).description().getStroke(0).getPath().computeBounds(at, true); if (there.contains((int) at.left, (int) at.top)) { taps++; if (kind == 0) big = true; } else { assertEquals("not on the pause button", 279, at.top, 1); shown = true; } }
                if (kind == 1 && did.size() > 0) big = true;
                s.top = film(all); part(s.top, did, "watch_player", "", big ? all : half, false); if (shown) part(s.top, did, "fullscreen_button", big ? "Exit fullscreen" : "Enter fullscreen", there, true);
                if (i == 0) org.robolectric.util.ReflectionHelpers.callInstanceMethod(DexHomeService.class, s, "fullScreenOfVideo"); run(100);
            }
            assertEquals("one tap on the button, kind " + kind, 1, taps); assertEquals("kind " + kind, kind == 0 ? 0 : 1, did.size()); assertEquals(kind < 2, big);
        }
        org.robolectric.util.ReflectionHelpers.setField(s, "remote", null); r.stop(); s.onDestroy(); dex = -1;
    }
    /** OK from the phone: in YouTube a tap on what is selected, elsewhere the key. */
    @Test @Config(shadows = ShDex.class) public void okOpensVideos() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000); s.may = true; s.new2.screen(dex, 1920, 1080); if (!Can.gestures() || !Can.keys()) { s.onDestroy(); dex = -1; return; }
        List<String> did = new ArrayList<String>(); s.top = film(new Rect(0, 0, 1920, 1080)); Rect card = new Rect(640, 300, 1240, 760); s.picked = part(s.top, did, "x", "Video", card, true); String youtube = "com.google.android.youtube";
        for (String app : new String[] {"t.klein", youtube, "com.google.android.youtube.tv"}) for (int kind = 0; kind < 4; kind++) { org.robolectric.util.ReflectionHelpers.setField(s.top, "mSealed", false); s.top.setPackageName(app); // 0: video, 1: the whole player, 2: a text field, 3: nothing selected
            org.robolectric.util.ReflectionHelpers.setField(DexHomeService.class, s, "front", app); s.picked = kind == 3 ? null : part(s.top, did, "x", "Video", kind == 1 ? new Rect(0, 0, 1920, 1080) : card, true); if (kind == 2) s.picked.setEditable(true);
            int taps = shadowOf(s).getGesturesDispatched().size(), keys = shadowOf(s).getGlobalActionsPerformed().size(); boolean touch = app.equals(youtube) && kind == 0;
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(DexHomeService.class, s, "button", org.robolectric.util.ReflectionHelpers.ClassParameter.from(String.class, "ok")); run(500);
            assertEquals(app + kind, touch ? 1 : 0, did.size() + shadowOf(s).getGesturesDispatched().size() - taps); did.clear(); assertEquals(app + kind, touch ? 0 : 1, shadowOf(s).getGlobalActionsPerformed().size() - keys);
            if (touch && shadowOf(s).getGesturesDispatched().size() > taps) { android.graphics.RectF at = new android.graphics.RectF(); shadowOf(s).getGesturesDispatched().get(taps).description().getStroke(0).getPath().computeBounds(at, true); assertEquals(940, at.left, 1); assertEquals(530, at.top, 1); }
        }
        s.onDestroy(); dex = -1;
    }
    /** If DeX runs on the tablet itself, the card is above Settings there too. */
    @Test @Config(shadows = ShDex.class) public void closingOnTheTabletItself() throws Exception {
        dex = 0; TvActivity.focused = false; Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000); s.may = true; App a = tile("Klein", 0xFF1DB954, 320, 180); a.component = new ComponentName("t.klein", "t.klein.Main"); OpeningView.moving = false;
        try { assertTrue(DexHomeService.close(a, null)); OpeningView v = s.openingForTest(); assertNotNull("card on our own screen", v); run(1500); assertTrue("stays up", v == s.openingForTest()); assertTrue(v.getWidth() + "x" + v.getHeight(), v.getWidth() > 0); assertFalse("opening does not need one", DexHomeService.cover(a, null)); } finally { OpeningView.moving = true; s.onDestroy(); dex = -1; }
    }
    /** OK in YouTube: press, tap and another tap, but only as long as nothing changes. */
    @Test @Config(shadows = ShDex.class) public void okTriesAgain() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Placed s = Robolectric.buildService(Placed.class).create().get(); s.onServiceConnected(); run(5000); s.may = true; s.new2.screen(dex, 1920, 1080); if (!Can.gestures() || !Can.keys()) { s.onDestroy(); dex = -1; return; }
        Rect all = new Rect(0, 0, 1920, 1080), row = new Rect(100, 300, 1800, 700), left = new Rect(100, 300, 700, 640), small = new Rect(1500, 300, 1560, 360);
        for (int works = 0; works <= 3; works++) { // 0: nothing helps, 1: the press, 2: the first tap, 3: the second tap
            List<String> did = new ArrayList<String>(); org.robolectric.util.ReflectionHelpers.setField(DexHomeService.class, s, "front", "dimattie123.vistryx"); s.top = film(all); s.top.setPackageName("com.google.android.youtube");
            s.picked = part(s.top, did, "row", "", row, false); part(s.picked, did, "menu", "Meer", small, true); android.view.accessibility.AccessibilityNodeInfo v = part(s.picked, did, "thumb", "Video", left, true); org.robolectric.util.ReflectionHelpers.setField(v, "mSealed", false); v.addAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK);
            int from = shadowOf(s).getGesturesDispatched().size(), keys = shadowOf(s).getGlobalActionsPerformed().size();
            org.robolectric.util.ReflectionHelpers.callInstanceMethod(DexHomeService.class, s, "button", org.robolectric.util.ReflectionHelpers.ClassParameter.from(String.class, "ok"));
            for (int i = 0; i < 60; i++) { run(100); int taps = shadowOf(s).getGesturesDispatched().size() - from; if (works == 1 && did.size() == 1 || works == 2 && taps == 1 || works == 3 && taps == 2) { s.top = film(all); part(s.top, did, "watch_player", "", new Rect(0, 0, 1300, 730), false); } }
            assertEquals("taps " + works, works == 0 ? 3 : works - 1, shadowOf(s).getGesturesDispatched().size() - from); assertEquals("press " + works, Arrays.asList("Video"), did); assertEquals(0, shadowOf(s).getGlobalActionsPerformed().size() - keys);
            if (works < 2) continue; android.graphics.RectF at = new android.graphics.RectF(); shadowOf(s).getGesturesDispatched().get(from).description().getStroke(0).getPath().computeBounds(at, true); assertEquals("on the video, not on the middle of the row", 400, at.left, 1); assertEquals(470, at.top, 1);
        }
        s.onDestroy(); dex = -1;
    }
    static android.view.accessibility.AccessibilityNodeInfo film(Rect at) { android.view.accessibility.AccessibilityNodeInfo r = node("t.film"); org.robolectric.util.ReflectionHelpers.setField(r, "mSealed", false); r.setBoundsInScreen(at); r.setVisibleToUser(true); return r; }
    /** Images of closing: flight, busy, closed with a check mark, and fading. */
    @Test public void closingLooks() throws Exception {
        OpeningView.moving = false; try { App a = tile("Disney+", 0xFF113CCF, 326, 186); OpeningView v = new OpeningView(ctx, dimattie123.vistryx.link.Language.t("appWindow.closing", a.label), a.card, a.color, new android.graphics.RectF(80, 518, 406, 704), 2, 1920, 1080).closes(); v.layout(0, 0, 1920, 1080); int before = 0;
            for (int t : new int[] {280, 700, 1500, 1600, 1750, 1900, 2100, 2500, 2650}) { run(t - before); before = t; if (t == 1500) { draw(v, 7, t); v.done(dimattie123.vistryx.link.Language.t("appWindow.closed", a.label)); assertTrue(v.getContentDescription().toString().contains("Disney+")); continue; } if (t == 2500) { draw(v, 7, t); v.leave(false, new Runnable() { public void run() {} }); continue; } draw(v, 7, t); } } finally { OpeningView.moving = true; }
    }
    /** As on the Tab S7 FE: Android refuses every window of the service on the DeX display. */
    public static class Refused extends Fake { int windows; static List<Glass> layers = new ArrayList<Glass>(); static boolean allow;
        @Override void window(View v, WindowManager.LayoutParams p) { windows++; throw new WindowManager.BadTokenException("Unable to add window -- token null is not valid; is your activity running?"); }
        @Override SurfaceLayer.Pane pane() { if (!allow) throw new IllegalStateException("gone"); Glass g = new Glass(); layers.add(g); return g; } }
    public static class Glass extends SurfaceLayer.Pane { Bitmap b; float x, y; int order, frames, display; boolean shown, open;
        @Override void open(int w, int h) { b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); open = true; } @Override Canvas lock() { assertTrue(open); return new Canvas(b); } @Override void post(Canvas c) { frames++; }
        @Override void put(android.accessibilityservice.AccessibilityService s, int d, float x, float y, int o) { display = d; at(x, y); order = o; shown = true; } @Override void at(float x, float y) { this.x = x; this.y = y; } @Override void show(boolean on) { shown = on; } @Override void close() { open = shown = false; }
        int filled() { int n = 0; for (int y = 0; y < b.getHeight(); y += 4) for (int x = 0; x < b.getWidth(); x += 4) if (b.getPixel(x, y) != 0) n++; return n; } }
    @Test @Config(shadows = ShDex.class) public void refusedLayers() throws Exception {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Refused.layers.clear(); Refused.allow = true;
        Refused s = Robolectric.buildService(Refused.class).create().get(); s.onServiceConnected(); run(5000); OpeningView.moving = false;
        Pad.Listener m = org.robolectric.util.ReflectionHelpers.getField(s, "padListener");
        for (int i = 0; i < 40; i++) m.pointer(.01f, 0);
        assertEquals("not again with every movement", 1, s.windows);
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            assertEquals(1, Refused.layers.size()); final Glass arrow = Refused.layers.get(0); assertEquals(dex, arrow.display); assertTrue(arrow.shown); assertEquals(4, arrow.order); assertTrue(arrow.filled() > 0); assertNotNull(s.cursorForTest()); assertEquals(s.cursorForTest()[0], arrow.x, 6); assertEquals(s.cursorForTest()[1], arrow.y, 6); assertEquals("only move it", 1, arrow.frames); assertNotNull(s.layerForTest());
            run(8000); assertNull("gone after a while", s.cursorForTest()); assertFalse(arrow.shown); m.pointer(.01f, 0); assertNotNull(s.cursorForTest()); assertTrue(arrow.shown); assertEquals("the same layer", 1, Refused.layers.size());
            Remote.Host h = org.robolectric.util.ReflectionHelpers.getField(s, "remoteHost"); h.pin("S26", "123456"); assertNotNull(s.pinForTest()); assertEquals(2, Refused.layers.size()); run(3000); assertEquals("stays in place", 2, Refused.layers.size()); Glass pin = Refused.layers.get(1); assertTrue(pin.open); assertTrue(pin.filled() > 1000); try (java.io.OutputStream o = new java.io.FileOutputStream("test/out/shots/layer-pin.png")) { pin.b.compress(Bitmap.CompressFormat.PNG, 100, o); } h.pin("S26", null); assertNull(s.pinForTest()); assertFalse(pin.open);
            DexHomeService.volumePressed(1); run(200); assertEquals(3, Refused.layers.size()); java.util.Map<View, SurfaceLayer> all = org.robolectric.util.ReflectionHelpers.getField(s, "surfaces"); SurfaceLayer vol = all.get(s.volumeForTest()); for (int i = 0; i < 300 && s.volumeForTest() != null; i++) { vol.doFrame(0); run(33); } assertNull("volume disappears", s.volumeForTest()); assertFalse(Refused.layers.get(2).open); assertTrue(Refused.layers.get(2).frames > 10); vol.doFrame(0);
            assertEquals(1, s.windows);
        } else assertNull(s.cursorForTest());
        // that fails too: stay calm and say so
        Refused.allow = false; Refused z = Robolectric.buildService(Refused.class).create().get(); z.onServiceConnected(); run(5000); Pad.Listener n = org.robolectric.util.ReflectionHelpers.getField(z, "padListener");
        for (int i = 0; i < 40; i++) n.pointer(.01f, 0); assertEquals(1, z.windows); assertNull(z.cursorForTest()); assertTrue(org.robolectric.shadows.ShadowToast.getTextOfLatestToast().contains(dimattie123.vistryx.link.Language.t("overlay.unavailable")));
        z.onDestroy(); s.onDestroy(); dex = -1; OpeningView.moving = true;
    }
    /** A screen with texts; you can tap all but the first. */
    static android.view.accessibility.AccessibilityNodeInfo page(String pkg, int window, final List<String> did, String... texts) {
        android.view.accessibility.AccessibilityNodeInfo r = node(pkg); org.robolectric.util.ReflectionHelpers.setField(r, "mWindowId", window);
        for (int i = 0; i < texts.length; i++) { final String x = texts[i]; android.view.accessibility.AccessibilityNodeInfo n = node(pkg); n.setText(x); n.setEnabled(true); if (i > 0) { n.setClickable(true); n.addAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK); }
            org.robolectric.util.ReflectionHelpers.setField(n, "mSealed", false); shadowOf(n).setOnPerformActionListener(new org.robolectric.shadows.ShadowAccessibilityNodeInfo.OnPerformActionListener() { public boolean onPerformAccessibilityAction(int a, android.os.Bundle b) { did.add(x); return true; } }); shadowOf(r).addChild(n); }
        org.robolectric.util.ReflectionHelpers.setField(r, "mSealed", true);
        return r;
    }
    static App tile(String name, int color, int w, int h) { App a = new App(); a.id = "t.klein/t.klein.Main"; a.label = name; a.color = color; a.card = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(a.card); c.drawColor(color | 0xFF000000); Drawable d = new Letter(name.substring(0, 1), 0xFFFFFFFF, false); d.setBounds(w / 3, h / 5, w * 2 / 3, h * 4 / 5); d.draw(c); return a; }

    /** Images to check: flight, waiting, and opening up above a (here green) app. */
    @Test public void openingLooks() throws Exception {
        OpeningView.moving = false; String[] names = {"Disney+", "Een heel lange naam van een app die nooit op een regel van het scherm past, ook niet als je ze heel klein zou schrijven, dus ze stopt"}; int[] colors = {0xFF113CCF, 0xFFFF5500};
        try { for (int i = 0; i < 2; i++) { App a = tile(names[i], colors[i], 326, 186); OpeningView v = new OpeningView(ctx, dimattie123.vistryx.link.Language.t("appWindow.opening", names[i]), a.card, a.color, i == 0 ? new android.graphics.RectF(80, 518, 406, 704) : null, 2, 1920, 1080); v.layout(0, 0, 1920, 1080); int before = 0;
            for (int t : new int[] {80, 280, 410, 1100, 1300, 1450, 1600}) { run(t - before); before = t; if (t == 410) v.detail(tile(names[i], colors[i], 680, 388).card); if (t == 1100) { draw(v, i, t); v.leave(i == 0, new Runnable() { public void run() {} }); continue; } draw(v, i, t); } } } finally { OpeningView.moving = true; }
    }
    static void draw(View v, int i, int t) throws Exception { Bitmap b = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF2E7D32); v.draw(new Canvas(b)); try (FileOutputStream o = new FileOutputStream("test/out/shots/opening-" + i + "-" + t + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } }

    /** The right to read everywhere, with the explanation that belongs to that device. */
    @Test public void readsWindowsOnlyWhereNeeded() throws Exception {
        android.content.res.XmlResourceParser x = ctx.getResources().getXml(R.xml.service); while (x.next() != org.xmlpull.v1.XmlPullParser.START_TAG) {}
        String ns = "http://schemas.android.com/apk/res/android"; int sdk = android.os.Build.VERSION.SDK_INT;
        assertTrue(x.getAttributeBooleanValue(ns, "canRetrieveWindowContent", false)); assertEquals(sdk >= 36 ? R.string.service_desc_new : sdk >= 33 ? R.string.service_desc : R.string.service_desc_old, x.getAttributeResourceValue(ns, "description", 0));
        assertEquals(sdk >= 36, Arrays.toString(About.rights()).contains("Plaats van vensters"));
    }

    /**
     * Real windows of Android: the right window, including the title bar, and nothing if there is another window in
     * front of it.
     */
    @Test @Config(shadows = ShDex.class) public void findsTheWindow() {
        if (!Can.newDex()) return;
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected();
        android.view.accessibility.AccessibilityWindowInfo a = win(5, 3, new Rect(441, 200, 1479, 902)), b = win(6, 2, new Rect(0, 0, 1920, 1080));
        shadowOf(s).setWindowsOnDisplay(dex, Arrays.asList(a, b)); assertEquals(new Rect(441, 200, 1479, 902), s.placeOf(5)); assertNull(s.placeOf(9)); assertEquals(new Rect(0, 0, 1920, 1080), s.placeOf(6));
        android.view.accessibility.AccessibilityWindowInfo c = win(4, 9, new Rect(460, 150, 1500, 850)); shadowOf(s).setWindowsOnDisplay(dex, Arrays.asList(c, a, b)); shadowOf(c).setFocused(true); assertTrue("covered", s.placeOf(5).isEmpty());
        shadowOf(c).setBoundsInScreen(new Rect(460, 200, 1400, 850)); shadowOf(c).setRoot(node("a.b")); shadowOf(a).setRoot(node("x.y")); assertTrue("another app over the title bar", s.placeOf(5).isEmpty()); shadowOf(c).setBoundsInScreen(new Rect(600, 300, 1300, 800)); assertFalse("permission question underneath", s.placeOf(5).isEmpty());
        android.view.accessibility.AccessibilityWindowInfo m = win(7, 4, new Rect(600, 280, 1320, 860)); shadowOf(m).setFocused(true); shadowOf(s).setWindowsOnDisplay(dex, Arrays.asList(m, a, b)); assertEquals("a notice in the app keeps the title bar free", new Rect(441, 200, 1479, 902), s.placeOf(5));
        assertTrue("but does not cover the app behind it", !s.placeOf(6).isEmpty()); shadowOf(m).setBoundsInScreen(new Rect(300, 100, 1600, 1000)); assertTrue("another window in front of it", s.placeOf(5).isEmpty());
        assertNull(s.behindMessage("x.y")); android.view.accessibility.AccessibilityNodeInfo n = android.view.accessibility.AccessibilityNodeInfo.obtain(); n.setPackageName("x.y"); n.setBoundsInScreen(new Rect(600, 280, 1320, 860)); shadowOf(m).setRoot(n);
        assertTrue(s.behindMessage("x.y").isEmpty()); assertNull(s.behindMessage("a.b")); android.view.accessibility.AccessibilityWindowInfo bar = win(8, 5, new Rect(441, 141, 1479, 181)), task = win(9, 6, new Rect(0, 1040, 1920, 1080)); shadowOf(bar).setType(3); shadowOf(task).setType(3);
        shadowOf(s).setWindowsOnDisplay(dex, Arrays.asList(task, bar, m)); assertEquals(new Rect(441, 141, 1479, 860), s.behindMessage("x.y")); s.onDestroy(); dex = -1;
    }
    static android.view.accessibility.AccessibilityNodeInfo node(String p) { android.view.accessibility.AccessibilityNodeInfo n = android.view.accessibility.AccessibilityNodeInfo.obtain(); n.setPackageName(p); n.setBoundsInScreen(new Rect(441, 200, 1479, 902)); return n; }
    static android.view.accessibility.AccessibilityWindowInfo win(int id, int layer, Rect at) {
        android.view.accessibility.AccessibilityWindowInfo w = android.view.accessibility.AccessibilityWindowInfo.obtain(); org.robolectric.shadows.ShadowAccessibilityWindowInfo h = shadowOf(w); h.setId(id); h.setLayer(layer); h.setType(1); h.setBoundsInScreen(at); return w;
    }

    @Test public void appsAskForTheWholeScreen() {
        int d = org.robolectric.shadows.ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi");
        Rect r = Dex.fullscreen(ctx, d).getParcelable("android:activity.launchBounds");
        assertEquals(Can.newDex() ? new Rect(0, 0, 1920, 1080) : new Rect(), r);
        assertEquals(1, Dex.fullscreen(ctx, d).getInt("android.activity.windowingMode")); Dex.windowed = true;
        assertEquals(Can.newDex() ? 5 : 1, Dex.fullscreen(ctx, d).getInt("android.activity.windowingMode")); Dex.stopped(); assertFalse(Dex.windowed);
        assertTrue(((Rect) Dex.fullscreen(ctx, 0).getParcelable("android:activity.launchBounds")).isEmpty());
    }

    /** The tester types what went wrong; copying puts that above the report. Names of other apps are never in it. */
    @Test public void reportWithOwnWords() throws Exception {
        Report.app("covers the whole screen"); Report.pointer("USB mouse");
        ActivityController<Report> c = Robolectric.buildActivity(Report.class).setup(); View d = c.get().getWindow().getDecorView(); android.widget.EditText e = edit(d); assertNotNull(e);
        assertNotNull(starts(d, "Wat liep er mis?")); assertNull("the technical part is closed", starts(d, "VISTRYX TV report")); press(starts(d, "Rapport bekijken")); View r = starts(d, "VISTRYX TV report"); assertNotNull(r); String text = ((android.widget.TextView) r).getText().toString(); System.out.println(text);
        for (String x : new String[] {"own full screen:", "last app: covers the whole screen", "startup animation:", "pointer: USB mouse", "phone app:", "inputs:", "settings: language nl", "stopped before:", "last crash: none"}) assertTrue(x, text.contains(x));
        for (String x : new String[] {"t.kodi", "Kodi", "Netflix", "192.168"}) assertFalse(x, text.contains(x));
        e.setText("The app stayed small.\nThen black."); c.pause().resume(); e = edit(d); assertEquals("stays in place", "The app stayed small.\nThen black.", e.getText().toString());
        press(starts(d, "Kopi")); android.content.ClipboardManager m = ctx.getSystemService(android.content.ClipboardManager.class); String got = m.getPrimaryClip().getItemAt(0).getText().toString();
        assertTrue(got, got.startsWith("### What went wrong\nThe app stayed small.\nThen black.\n\n### Report\n```\nVISTRYX TV report\n")); assertTrue(got.endsWith("\n```\n"));
        c.get().finish(); c.pause().stop().destroy(); c = Robolectric.buildActivity(Report.class).setup(); assertEquals("empty again after copying", "", edit(c.get().getWindow().getDecorView()).getText().toString()); c.pause().stop().destroy();
        assertTrue(Report.all(" ", "x").contains("(nothing written)"));
        android.content.res.Configuration me = new android.content.res.Configuration(); me.mcc = 206; me.mnc = 1; me.setLocales(new android.os.LocaleList(new java.util.Locale("nl", "BE"), java.util.Locale.FRANCE)); me.screenWidthDp = 1920; String shown = Report.anonymous(me); System.out.println("DBG " + shown);
        assertTrue(me.toString().contains("206mcc") && me.toString().contains("nl_BE")); assertFalse(shown, shown.contains("206") || shown.contains("1mnc") || shown.contains("nl") || shown.contains("BE") || shown.contains("fr_")); assertTrue(shown, shown.contains("w1920dp"));
        // a language mistake: only the language, the own words and the version
        c = Robolectric.buildActivity(Report.class).setup(); d = c.get().getWindow().getDecorView(); press(starts(d, "Een taalfout")); d = c.get().getWindow().getDecorView(); assertNotNull(starts(d, "Welke tekst klopt niet?")); assertNull(starts(d, "Wat liep er mis?")); assertTrue(((android.widget.RadioButton) starts(d, "Een taalfout")).isChecked()); assertFalse(((android.widget.RadioButton) starts(d, "Er werkt iets niet")).isChecked());
        edit(d).setText("It says Aple."); d.measure(View.MeasureSpec.makeMeasureSpec(1200, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(760, View.MeasureSpec.EXACTLY)); d.layout(0, 0, 1200, 760); draw(d, 8, 0); press(starts(d, "Kopi")); got = m.getPrimaryClip().getItemAt(0).getText().toString(); assertTrue(got, got.startsWith("### Language mistake\nLanguage: Nederlands\n\nIt says Aple.\n\n### Report\n```\nVISTRYX TV report\napp ")); assertTrue(got, got.endsWith("\n```\n")); assertFalse(got, got.contains("Displays"));
        press(starts(d, "Er werkt iets niet")); d = c.get().getWindow().getDecorView(); assertNotNull(starts(d, "Wat liep er mis?")); assertEquals("your words stay", "It says Aple.", edit(d).getText().toString()); c.get().finish(); c.pause().stop().destroy();
        String crash = Report.crash(new IllegalStateException("secret t.kodi", new RuntimeException("also secret"))); assertTrue(crash, crash.startsWith("java.lang.IllegalStateException\n    dimattie123.vistryx")); assertTrue(crash.contains("caused by java.lang.RuntimeException")); assertFalse(crash.contains("secret"));
    }
    static android.widget.EditText edit(View v) {
        if (v instanceof android.widget.EditText) return (android.widget.EditText) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { android.widget.EditText f = edit(((ViewGroup) v).getChildAt(i)); if (f != null) return f; }
        return null;
    }

    static MotionEvent usb(int action, float x, float y) {
        MotionEvent.PointerProperties[] p = {new MotionEvent.PointerProperties()}; p[0].id = 0; p[0].toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords[] c = {new MotionEvent.PointerCoords()}; c[0].x = x; c[0].y = y;
        return MotionEvent.obtain(0, 0, action, 1, p, c, 0, 0, 1, 1, 7, 0, InputDevice.SOURCE_MOUSE, 0);
    }
    static boolean passes(DexHomeService s) { return (((android.view.WindowManager.LayoutParams) s.layerForTest().getLayoutParams()).flags & android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0; }

    /** A USB mouse and the mouse of the phone: never two pointers, and our taps always get through our own layer. */
    @Test @Config(shadows = ShDex.class) public void onePointerAtATime() {
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false;
        Fake s = Robolectric.buildService(Fake.class).create().get(); s.onServiceConnected(); run(5000); event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main");
        Pad.Listener m = org.robolectric.util.ReflectionHelpers.getField(s, "padListener"); ShadowAccessibilityService sh = shadowOf(s);
        m.pointer(.1f, 0); run(500); assertNotNull(s.cursorForTest()); assertFalse("without a USB mouse nothing changes", s.guardingForTest()); assertTrue(passes(s)); run(7000); assertNull(s.cursorForTest());
        s.usb = true; m.pointer(0, 0);
        if (Can.sdk < 30) { assertFalse(s.guardingForTest()); s.onDestroy(); dex = -1; return; }
        assertTrue(s.guardingForTest()); assertFalse(passes(s)); assertEquals("Android's pointer is invisible here", android.view.PointerIcon.getSystemIcon(ctx, android.view.PointerIcon.TYPE_NULL), s.layerForTest().onResolvePointerIcon(usb(MotionEvent.ACTION_HOVER_MOVE, 1, 1), 0));
        s.layerForTest().dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_ENTER, 300, 200));             // Android reports the mouse that stands still
        float[] c = s.cursorForTest(); assertNotNull(c); assertEquals("our pointer starts where Samsung's was", 300, c[0], 1); assertEquals(200, c[1], 1);
        m.pointer(.1f, 0); c = s.cursorForTest(); assertEquals(492, c[0], 1); assertTrue(s.guardingForTest());
        // tapping: first open the layer, only then the tap, then close again
        org.robolectric.util.ReflectionHelpers.callInstanceMethod(DexHomeService.class, s, "tap", org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, 492f), org.robolectric.util.ReflectionHelpers.ClassParameter.from(float.class, 200f), org.robolectric.util.ReflectionHelpers.ClassParameter.from(boolean.class, false));
        assertTrue(passes(s)); assertEquals(0, sh.getGesturesDispatched().size()); run(120); assertEquals(1, sh.getGesturesDispatched().size()); m.pointer(.01f, 0); assertTrue("still busy with the tap", passes(s));
        run(700); assertTrue(s.guardingForTest()); assertNotNull(s.cursorForTest());
        // our tap got stuck after all: once more
        s.layerForTest().dispatchTouchEvent(MotionEvent.obtain(0, 0, 0, 5, 5, 0)); s.layerForTest().dispatchTouchEvent(MotionEvent.obtain(0, 9, 1, 5, 5, 0)); assertTrue(passes(s)); run(250); assertEquals(2, sh.getGesturesDispatched().size());
        m.pointer(0, 0); run(1000); s.layerForTest().dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_ENTER, 300, 200)); assertNotNull("no more jump", s.cursorForTest()); assertTrue(s.cursorForTest()[0] > 480);
        s.layerForTest().dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 301, 200)); assertNotNull(s.cursorForTest());
        s.layerForTest().dispatchGenericMotionEvent(usb(MotionEvent.ACTION_HOVER_MOVE, 340, 220)); assertNull("the USB mouse moves: our pointer gone", s.cursorForTest()); assertTrue(passes(s)); assertEquals(View.GONE, s.layerForTest().getVisibility());
        m.pointer(0, 0); c = s.cursorForTest(); assertEquals(340, c[0], 1); assertEquals(220, c[1], 1);
        s.onDestroy(); dex = -1;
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
            key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals(dimattie123.vistryx.link.Language.t(SettingsMenu.SECTIONS[n]), focus());
            assertNotNull(find(a.getWindow().getDecorView(), new String[] {"", "Bluetooth-scherm van Android: Uitzetten, verbinden of vergeten", "Controller koppelen: Via bluetooth", "Gsm als afstandsbediening: uit",
                "Dempen: uit", "Beeldrand: Geen", "Alle apps beheren: Opent Android", "Taakbalk van DeX: Verbergen of tonen in apps", "Datum en tijd"}[n]));
            shot("80-window-" + n);
        }
        key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("Systeem", focus());
        for (int n = 0; n < 3; n++) key(KeyEvent.KEYCODE_DPAD_UP);
        key(KeyEvent.KEYCODE_DPAD_RIGHT); assertTrue(a.paneForTest()); assertTrue(focus(), focus().startsWith("Thema"));
        key(KeyEvent.KEYCODE_DPAD_UP); assertTrue(a.paneForTest());                       // stays on the page
        key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("Uiterlijk", focus());
        key(KeyEvent.KEYCODE_BUTTON_A); choose("Tegels van je apps"); key(KeyEvent.KEYCODE_DPAD_RIGHT); shot("81-tiles");
        key(KeyEvent.KEYCODE_BUTTON_B); assertTrue(focus(), focus().startsWith("Tegels"));
        key(KeyEvent.KEYCODE_BUTTON_B); key(KeyEvent.KEYCODE_BUTTON_B); assertFalse(a.overlayForTest()); assertEquals(home, focus());
        // touch and mouse
        key(KeyEvent.KEYCODE_BUTTON_START); click("Geluid"); assertTrue(a.overlayForTest());
        click("Opstartanimatie: Uit"); assertEquals("Opstartanimatie: Met geluid", focus()); click("Uiterlijk"); click("Achtergrond: " + dimattie123.vistryx.link.Language.t(Background.NAMES[0]));
        assertTrue(focus(), focus().contains("✓")); click("Systeem"); assertNotNull(find(a.getWindow().getDecorView(), "Datum en tijd"));
        assertNull(starts(a.getWindow().getDecorView(), "Rechtstreeks")); shot("48-system");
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

    /** The titles of the rows an app is in. */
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

    /** Puts the selection on this line, wherever it is, and presses. */
    void tapRow(String label) {
        View v = find(a.getWindow().getDecorView(), label); assertNotNull(label, v);
        v.requestFocus(); assertEquals(label, focus()); key(KeyEvent.KEYCODE_BUTTON_A);
    }

    @Test public void updateProgress() throws Exception { realClock(37);
        String D = "com.disney.disneyplus", N = "com.netflix.mediaclient";
        app("Disney+ ", D, ApplicationInfo.CATEGORY_VIDEO, 0xFF0A3AA9); app("Netflix ", N, ApplicationInfo.CATEGORY_VIDEO, 0xFFB20710);
        new Store(ctx).save(Store.FAV, java.util.Arrays.asList(D + "/.Main", N + "/.Main")); start();
        android.content.pm.PackageInstaller pi = a.getPackageManager().getPackageInstaller();
        android.content.pm.PackageInstaller.SessionParams sp = new android.content.pm.PackageInstaller.SessionParams(1);
        sp.setAppPackageName(D); int one = pi.createSession(sp); sp.setAppPackageName(N); int two = pi.createSession(sp);
        CardView d = (CardView) find(a.getWindow().getDecorView(), "Disney+"), n = (CardView) find(a.getWindow().getDecorView(), "Netflix");
        settle(); assertEquals(Updates.NONE, d.updateForTest(), 0);                       // created but not busy yet
        shadowOf(pi).setSessionActiveState(one, true); shadowOf(pi).setSessionProgress(one, .43f); shadowOf(pi).setSessionActiveState(two, true); settle();
        assertEquals(.43f, d.updateForTest(), .001f); shot("90-update");
        ac.pause().stop(); assertEquals(Updates.NONE, d.updateForTest(), 0); ac.start().resume(); settle();
        assertEquals(.43f, ((CardView) a.getWindow().getDecorView().findFocus()).updateForTest(), .001f);   // fetched again after coming back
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
        a.starForTest().showForTest(1200); shot("70-star");
        ac.pause(); seen = a.starForTest().fallenForTest(); run(200000); assertEquals(seen, a.starForTest().fallenForTest()); ac.resume();
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Uiterlijk"); choose("Achtergrond: Sterrennacht");
        assertNotNull(find(a.getWindow().getDecorView(), "Blauwe planeet · beweegt"));
        assertEquals("Sterrennacht · beweegt  ✓", focus());
        key(KeyEvent.KEYCODE_BUTTON_B); choose("Bewegende achtergronden: aan"); assertEquals("Bewegende achtergronden: uit", focus()); assertFalse(st.liveBackground()); shot("71-motion-off");
        seen = a.starForTest().fallenForTest(); run(200000); assertEquals(seen, a.starForTest().fallenForTest());
    }

    @Test public void restScreen() throws Exception {
        new Store(ctx).background(8); start();
        run(50000); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("Kodi", focus());
        run(50000); assertFalse(a.restingForTest());
        run(11000); waitForRest(); shot("72-screensaver");
        // The first key only wakes, also if you hold it.
        ev(0, A, 0); assertFalse(a.restingForTest()); ev(1, A, 0); settle(); assertNull(started()); assertEquals("Kodi", focus());
        shot("73-awake");
        // A stick that deviates within its dead zone doesn't keep the screen awake; a real push does, without moving.
        for (int n = 0; n < 7; n++) { run(10000); a.dispatchGenericMotionEvent(stick(.1f, 0, 0, 0, 0)); }
        waitForRest();
        ev(0, KeyEvent.KEYCODE_VOLUME_UP, 0); ev(1, KeyEvent.KEYCODE_VOLUME_UP, 0); assertTrue(a.restingForTest());
        a.dispatchGenericMotionEvent(stick(1, 0, 0, 0, 0)); run(600); assertFalse(a.restingForTest()); assertEquals("Kodi", focus());
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); a.dispatchGenericMotionEvent(stick(1, 0, 0, 0, 0)); run(100);
        a.dispatchGenericMotionEvent(stick(0, 0, 0, 0, 0)); assertNotEquals("Kodi", focus());
        // Also with the settings open, and they are still there afterwards.
        key(KeyEvent.KEYCODE_BUTTON_START); run(61000); waitForRest(); shot("74-screensaver-settings");
        MotionEvent t = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 5, 5, 0); a.dispatchTouchEvent(t);
        t.setAction(MotionEvent.ACTION_UP); a.dispatchTouchEvent(t); settle();
        assertFalse(a.restingForTest()); assertTrue(a.overlayForTest()); shot("75-settings-awake");
        choose("Uiterlijk"); choose("Rustscherm: aan"); assertEquals("Rustscherm: uit", focus());
        run(200000); assertFalse(a.restingForTest());
        choose("Rustscherm: uit"); ac.pause(); run(200000); assertFalse(a.restingForTest());
    }

    void waitForRest() throws Exception {
        assertTrue(a.restingForTest());
        Thread.sleep(1200); run(1500); // the photo loads on its own thread
    }

    @Test public void controlSounds() {
        final List<String> heard = new ArrayList<String>(); Sounds.Speaker was = Sounds.speaker;
        Sounds.speaker = new Sounds.Speaker() { public void load(Context c, String s) {} public void play(Context c, String s, int k, float v) { heard.add(s + k); } };
        try {
            start(); List<Ambient.Kind> all = Sounds.styles(ctx); assertEquals(1, all.size()); assertEquals("soft", all.get(0).file);
            for (Ambient.Kind k : all) for (String f : new String[] {"move", "end", "type", "open", "back", "home"}) try (java.io.InputStream in = ctx.getAssets().open("controls/" + k.file + "-" + f + ".wav")) { assertTrue(in.available() > 1000); } catch (java.io.IOException e) { fail(k.file + f); }
            key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("[]", heard.toString());                    // off by default
            key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Geluidseffecten: Uit"); shot("m3-effects"); heard.clear();
            key(A); assertEquals("soft", new Store(ctx).sounds()); assertEquals("[soft3]", heard.toString()); shot("m4-effect"); assertNull("no styles left", starts(a.getWindow().getDecorView(), "Zacht")); heard.clear(); key(B); assertEquals("[soft4]", heard.toString()); assertEquals("Geluidseffecten: Aan", focus()); key(A); heard.clear();
            go("Sterkte"); heard.clear(); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("[soft3]", heard.toString()); assertEquals(8, new Store(ctx).soundsStrength());
            while (a.overlayForTest()) key(B); key(KeyEvent.KEYCODE_ESCAPE); heard.clear();
            key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals("[soft0]", heard.toString()); heard.clear(); key(KeyEvent.KEYCODE_DPAD_LEFT); key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("[soft0, soft1]", heard.toString()); heard.clear();
            key(KeyEvent.KEYCODE_MENU); assertEquals("[soft3]", heard.toString()); heard.clear(); key(KeyEvent.KEYCODE_BACK); assertEquals("[soft4]", heard.toString()); heard.clear();
            key(KeyEvent.KEYCODE_V); assertEquals("[soft2]", heard.toString()); heard.clear(); key(KeyEvent.KEYCODE_BACK); assertEquals("[soft4]", heard.toString()); heard.clear();
            for (int i = 0; i < 5; i++) { Sounds.play(Sounds.MOVE); shadowOf(Looper.getMainLooper()).idle(); } assertEquals("[soft0]", heard.toString()); heard.clear(); run(200); // holding doesn't rattle
            ac.newIntent(new Intent()); settle(); assertEquals("[soft5]", heard.toString());
            key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Geluidseffecten: Aan"); key(A); assertEquals("", new Store(ctx).sounds()); heard.clear(); key(KeyEvent.KEYCODE_DPAD_DOWN); assertEquals("[]", heard.toString());
        } finally { Sounds.speaker = was; }
    }

    @Test public void ambientSound() {
        start();
        android.media.AudioManager m = a.getSystemService(android.media.AudioManager.class);
        List<Ambient.Kind> kinds = Ambient.kinds(ctx); assertTrue(kinds.size() > 1);
        assertNull(a.ambientForTest().playingForTest());
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Geluid"); choose("Achtergrondgeluid: Uit"); assertTrue(focus().startsWith("Uit"));
        key(KeyEvent.KEYCODE_DPAD_DOWN); key(A);
        assertEquals(kinds.get(0).file, a.ambientForTest().playingForTest()); assertTrue(focus(), focus().contains("✓")); shot("76-background-sound");
        go("Sterkte"); key(KeyEvent.KEYCODE_DPAD_RIGHT); assertEquals(8, new Store(ctx).ambientStrength());
        key(B); assertEquals("Achtergrondgeluid: " + dimattie123.vistryx.link.Language.t(kinds.get(0).name), focus()); a.closeOverlay(); settle();
        // Another app takes over the sound.
        a.ambientForTest().onAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS); shadowOf(m).setIsMusicActive(true);
        run(30000); assertNull(a.ambientForTest().playingForTest());
        shadowOf(m).setIsMusicActive(false); run(2000); assertNotNull(a.ambientForTest().playingForTest());
        key(A); assertNotNull(started()); assertNull(a.ambientForTest().playingForTest());
        ac.pause(); ac.windowFocusChanged(false); run(3000); ac.resume(); ac.windowFocusChanged(true); run(3000);
        assertNotNull(a.ambientForTest().playingForTest());
        ac.pause(); assertNull(a.ambientForTest().playingForTest());
    }

    /** Lets time pass and gives the thread that loads photos the chance to finish. */
    void minutes(int m) throws Exception { run(m * 60000); Thread.sleep(1500); run(6000); }

    @Test public void rotatingBackgrounds() throws Exception {
        Store st = new Store(ctx); start();
        minutes(70); assertEquals(1, st.background());
        key(KeyEvent.KEYCODE_BUTTON_START); if (!a.overlayForTest()) key(KeyEvent.KEYCODE_BUTTON_START);
        choose("Uiterlijk"); choose("Achtergronden afwisselen: uit"); assertEquals("Achtergronden afwisselen: aan", focus());
        assertEquals(1, st.background());
        go("Wisselen om de"); assertEquals("Wisselen om de: 10 minuten", focus()); shot("77-rotate");
        for (int n = 0; n < 12; n++) key(KeyEvent.KEYCODE_DPAD_LEFT); assertEquals("Wisselen om de: 1 minuut", focus());
        key(A); assertEquals(6, st.rotateMinutes());
        for (int n = 0; n < 70; n++) { ev(0, KeyEvent.KEYCODE_DPAD_RIGHT, 0); ev(1, KeyEvent.KEYCODE_DPAD_RIGHT, 0); }
        settle(); assertEquals("Wisselen om de: 60 minuten", focus());
        SlideBar bar = bar(a.getWindow().getDecorView());
        bar.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, bar.getWidth() / 2f, 5, 0)); settle();
        assertTrue(focus(), Math.abs(st.rotateMinutes() - 30) < 2);
        for (int n = 0; n < 40; n++) { ev(0, KeyEvent.KEYCODE_DPAD_LEFT, 0); ev(1, KeyEvent.KEYCODE_DPAD_LEFT, 0); }
        settle(); assertEquals(1, st.rotateMinutes());
        go("Tegels"); key(A); key(B); assertTrue(focus(), focus().startsWith("Tegels"));
        a.closeOverlay(); settle();
        for (int n = 0; n < 12 && st.background() < 3; n++) minutes(1);
        assertEquals(3, st.background()); shot("78-rotated");
        assertTrue(a.restingForTest());
        ac.pause(); int was = st.background(); minutes(30); assertEquals(was, st.background());
        ac.resume(); minutes(0); minutes(0); assertEquals(was + 1, st.background());
        assertEquals(1, Background.after(10));
    }

    SlideBar bar(View v) {
        if (v instanceof SlideBar) return (SlideBar) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            SlideBar b = bar(((ViewGroup) v).getChildAt(i)); if (b != null) return b;
        }
        return null;
    }



    /** The first time: what kind of version this is, and never again after that. */
    @Test public void firstTimeNotice() throws Exception {
        new Store(ctx).noticeSeen(false); start(); run(3000); View d = a.getWindow().getDecorView(); assertTrue(a.overlayForTest());
        List<String> t = new ArrayList<>(); texts(d, t); assertTrue(t.toString(), t.contains("Welkom bij de bètaversie van VISTRYX TV") && t.contains(About.test()) && t.contains(About.disclaimer())); shot("n1-welcome");
        choose("Wat VISTRYX TV mag"); t.clear(); texts(d, t); for (String r : About.rights()) assertTrue(r, t.contains(r)); shot("n2-permissions"); choose("Terug"); assertTrue(focus(), focus().startsWith("Verder"));
        key(A); if (a.overlayForTest()) a.closeOverlay(); settle(); assertTrue(new Store(ctx).noticeSeen()); away(); run(3000); assertFalse(a.overlayForTest());
    }

    /** The service is a choice: explanation with the warning for banking apps, only then the steps, and you can always go back. */
    @Test public void serviceIsAChoice() {
        Store st = new Store(ctx); st.noticeSeen(false); start(); run(3000); View d = a.getWindow().getDecorView(); assertTrue(focus(), focus().startsWith("Verder"));
        choose("Extra functies bekijken"); List<String> t = new ArrayList<>(); texts(d, t); assertTrue(t.toString(), t.contains(About.choice()) && t.contains(About.bank())); shot("n3-choice"); assertEquals("Zonder de dienst verdergaan", focus());
        key(A); assertFalse(a.overlayForTest()); assertFalse(st.serviceWanted()); assertNull(started()); away(); run(3000); assertFalse(a.overlayForTest());
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Samsung DeX"); choose("Dienst van VISTRYX TV: Staat uit"); choose("De dienst aanzetten"); assertTrue(st.serviceWanted()); assertFalse("not done yet", st.serviceSeen()); shot("n4-steps");
        go("Zonder de dienst verdergaan"); key(A); assertFalse(st.serviceWanted()); a.closeOverlay(); start(); run(3000); assertFalse("do not ask again", a.overlayForTest());
        android.provider.Settings.Secure.putString(ctx.getContentResolver(), "enabled_accessibility_services", new android.content.ComponentName(ctx, DexHomeService.class).flattenToString());
        st.serviceWanted(true); String s = setup(); assertTrue(s, s.contains("bank-app") && s.contains("Dienst uitzetten"));
        key(KeyEvent.KEYCODE_BUTTON_START); choose("Samsung DeX"); choose("Dienst van VISTRYX TV: Staat aan"); shot("n5-on"); choose("Dienst uitzetten"); assertTrue("not running: Android's screen", started().getAction().contains("ACCESSIBILITY"));
        DexHomeService x = service(); choose("Dienst uitzetten"); assertFalse(st.serviceWanted()); x.onDestroy();
    }

    /** The predecessor DeX TV and old test versions have another package name; their service must not be on at the same time. */
    @Test public void olderAppsServiceIsNoticed() {
        for (String[] c : new String[][] {{"be.dextv.launcher/be.dextv.launcher.DexHomeService", "ja"}, {"x.y/.Z:be.dextv.experiment/be.dextv.launcher.DexHomeService", "ja"},
                {"dimattie123.tvlauncher/dimattie123.tvlauncher.launcher.DexHomeService", "ja"}, {"dimattie123.vistryx/dimattie123.vistryx.launcher.DexHomeService", "nee"}, {"x.y/.Z", "nee"}}) {
            android.provider.Settings.Secure.putString(ctx.getContentResolver(), android.provider.Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, c[0]);
            assertEquals(c[0], c[1].equals("ja"), SetupActivity.otherOn(ctx));
        }
    }

    @Test public void aboutPages() {
        start(); View d = a.getWindow().getDecorView(); key(KeyEvent.KEYCODE_BUTTON_START); choose("Systeem"); choose("Over VISTRYX TV"); shot("n3-about");
        List<String> t = new ArrayList<>(); texts(d, t); assertTrue(t.contains(About.disclaimer())); choose("Licenties"); t.clear(); texts(d, t); shot("n4-licences");
        assertTrue(t.contains("END OF TERMS AND CONDITIONS")); assertFalse("no empty template", t.toString().contains("[yyyy]")); assertTrue(focus(), focus().startsWith("Deze app")); assertTrue("full GPL", t.toString().contains("How to Apply These Terms")); assertTrue(t.toString().contains(dimattie123.vistryx.link.AppLicense.NAME)); for (String[] c : About.credits()) assertTrue(c[1], t.contains(c[1])); for (String c : new String[] {"Material Icons, Google", "Reto Stöckli", "Copernicus Sentinel data 2021, 2022, 2023", "© Kartverket", "EU-DEM", "U.S. Geological Survey", "VSCO 2", "Outfit"}) assertTrue(c, t.toString().contains(c)); for (int z = 0; z < 14; z++) key(KeyEvent.KEYCODE_DPAD_DOWN); shot("n5-licences-further"); key(B); assertTrue(focus(), focus().startsWith("Licenties"));
        while (started() != null) { } choose("Rapport"); assertEquals(Report.class.getName(), started().getComponent().getClassName());
        for (int i = 0; i < 4; i++) key(B); assertFalse(a.overlayForTest());
    }

    /** In the photos and the texts of this version there is no real name anywhere. */
    @Test public void noRealName() throws Exception {
        for (String l : dimattie123.vistryx.link.Language.CODES) { dimattie123.vistryx.link.Language.set(ctx, l); assertTrue(About.maker(), About.maker().contains("DiMattie123")); assertTrue(About.details(ctx), About.details(ctx).contains("DiMattie123")); assertTrue(About.disclaimer().contains("Samsung Electronics")); }
        dimattie123.vistryx.link.Language.set(ctx, "nl");
    }

    /** The ordinary and the test version don't find each other, and don't pair with each other. */
    @Test @Config(shadows = ShDex.class) public void normalRemoteStaysAway() throws Exception { PortLock.take();
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); TvActivity.focused = false; Remote.resetPauseForTest();
        RemoteFake s = Robolectric.buildService(RemoteFake.class).create().get(); s.onServiceConnected(); run(5000); new Store(ctx).remote(true); DexHomeService.refresh();
        int port = DexHomeService.remote().port(); assertTrue("" + port, port >= 8775 && port < 8780); assertEquals(8774, dimattie123.vistryx.link.Link.FIND_PORT);
        for (String ask : new String[] {"DEXTV?1", dimattie123.vistryx.link.Link.ASK}) try (java.net.DatagramSocket u = new java.net.DatagramSocket()) {
            byte[] q = ask.getBytes("UTF-8"); u.setSoTimeout(1500); u.send(new java.net.DatagramPacket(q, q.length, java.net.InetAddress.getByName("127.0.0.1"), dimattie123.vistryx.link.Link.FIND_PORT)); java.net.DatagramPacket r = new java.net.DatagramPacket(new byte[500], 500);
            boolean got; try { u.receive(r); got = true; } catch (java.net.SocketTimeoutException e) { got = false; } assertEquals(ask, ask.equals(dimattie123.vistryx.link.Link.ASK), got);
        }
        // the ordinary remote starts with another mark
        java.net.Socket x = new java.net.Socket("127.0.0.1", port); x.setSoTimeout(12000); java.io.DataOutputStream o = new java.io.DataOutputStream(x.getOutputStream()); int b; try { o.writeInt(0x44585431); o.writeByte(2); o.write(new byte[32]); o.writeShort(91); o.write(new byte[91]); o.flush(); // sometimes the TV already hangs up while we are still writing
            b = x.getInputStream().read(); } catch (java.net.SocketException e) { b = -1; } assertEquals(-1, b); x.close(); assertNull(s.pinForTest()); s.onDestroy(); dex = -1;
    }

    /** After updating from beta-22 or older: what was saved under a Dutch name is still there, and only under the new name. */
    @Test public void keepsOldSettings() {
        for (String f : new String[] {"tv", "private", "language", "report"}) ctx.getSharedPreferences(f, 0).edit().clear().commit();
        ctx.getSharedPreferences("geheim", 0).edit().putString("tabletId", "aabb").putString("phones", "0011 " + "22 Mijn gsm").commit(); ctx.getSharedPreferences("taal", 0).edit().putString("taal", "fr").commit(); ctx.getSharedPreferences("rapport", 0).edit().putString("crash", "old crash").commit();
        ctx.getSharedPreferences("tv", 0).edit().putString("sounds", "zacht").putInt("soundsStrength", 9).putBoolean("tvtip:t.disney", true).putBoolean("tvwissel:t.netflix", true).putString("fav", "t.netflix/.Main").commit();
        for (int i = 0; i < 2; i++) {
            Store st = new Store(ctx); assertEquals("aabb", st.tabletId()); assertEquals(1, st.phones().size()); assertEquals("Mijn gsm", st.phones().get(0)[2]); assertEquals("22", dimattie123.vistryx.link.Link.hex(st.phoneSecret("0011")));
            assertEquals("soft", st.sounds()); assertEquals(9, st.soundsStrength()); assertEquals("[t.netflix/.Main]", st.list("fav").toString()); assertEquals("[fav, sounds, soundsStrength, tvSwitched:t.netflix, tvTipShown:t.disney]", new java.util.TreeSet<String>(ctx.getSharedPreferences("tv", 0).getAll().keySet()).toString());
            assertTrue(dimattie123.vistryx.link.Language.chosen(ctx)); assertEquals("{language=fr}", ctx.getSharedPreferences("language", 0).getAll().toString()); assertTrue(Report.text(ctx).contains("old crash"));
            for (String f : new String[] {"geheim", "taal", "rapport"}) { assertTrue(f, ctx.getSharedPreferences(f, 0).getAll().isEmpty()); assertFalse(f, new java.io.File(ctx.getDataDir(), "shared_prefs/" + f + ".xml").exists()); }
        }
        ctx.getSharedPreferences("geheim", 0).edit().putString("tabletId", "oud").commit(); assertEquals("a newer value wins", "aabb", new Store(ctx).tabletId());
        boolean there = false; for (Ambient.Kind k : Sounds.styles(ctx)) there |= k.file.equals("soft"); assertTrue(there);
    }
}
