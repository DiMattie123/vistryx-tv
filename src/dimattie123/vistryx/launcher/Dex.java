// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.app.Activity;
import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;

/** Everything that is specific to Samsung DeX. */
final class Dex {
    /** Category under which Samsung offers the DeX display (Samsung DeX documentation). */
    static final String CATEGORY_DESKTOP = "com.samsung.android.hardware.display.category.DESKTOP";
    static final String ENTER = "android.app.action.ENTER_KNOX_DESKTOP_MODE";
    static final String EXIT = "android.app.action.EXIT_KNOX_DESKTOP_MODE";

    // When DeX starts, Samsung first shows its own animation. It doesn't tell how long that takes.
    private static final int STARTING = 12000, SAMSUNG = 4000, SETTLE = 1500, QUICK = 300;
    private static long firstSignal = -STARTING, lastSignal = -STARTING;
    /** Our startup animation still has to play for this start of DeX. */
    static boolean introDue;
    /** This start of DeX: "full screen" gave a small window. */
    static boolean windowed;
    /** We already opened ourselves again once at the size of the screen; never more often, or we would keep going. */
    static boolean grown;
    /** This device doesn't answer when we ask for the full screen. */
    static final String SILENT = "silent";
    /** Where we expect the full screen button, this device has the button to close. */
    static final String NO_BUTTON = "nobutton";
    static boolean noted(Context c, String what) { return prefs(c).getBoolean(what, false); }
    static void note(Context c, String what) { prefs(c).edit().putBoolean(what, true).apply(); }

    /** CATEGORY_SECONDARY_HOME exists from Android 10 on. */
    static final String[] HOMES = {Intent.CATEGORY_HOME, "android.intent.category.SECONDARY_HOME"};

    private Dex() {}

    /** DeX reports a start; that often happens several times shortly after each other. */
    static void started() {
        if (!starting()) { firstSignal = SystemClock.uptimeMillis(); introDue = true; }
        lastSignal = SystemClock.uptimeMillis();
    }

    /** This way, unplugging quickly and plugging in again counts as a new start. */
    static void stopped() {
        firstSignal = lastSignal = SystemClock.uptimeMillis() - STARTING;
        introDue = windowed = grown = false;
        learned = -1;
    }

    /** If the service was silent for a moment while DeX kept running, the desktop doesn't report itself again. */
    static void restore(Context c) {
        String s = prefs(c).getString("learned", "");
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays())
            if (learned < 0 && d.getDisplayId() != Display.DEFAULT_DISPLAY && s.equals(key(c, d.getDisplayId()))) learned = d.getDisplayId();
    }

    private static android.content.SharedPreferences prefs(Context c) { return c.getSharedPreferences("dex", Context.MODE_PRIVATE); }

    /** Displays get a new number with every connection, which starts again after a restart of the device. */
    static String key(Context c, int display) {
        return android.provider.Settings.Global.getInt(c.getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, 0) + ":" + display;
    }

    static boolean starting() {
        long d = SystemClock.uptimeMillis() - firstSignal;
        return d >= 0 && d < STARTING;
    }

    /** How many milliseconds we still wait until Samsung's own animation is gone. */
    static long introDelay() {
        if (!starting()) return 0;
        // The new DeX has no such animation: the desktop is there right away.
        long ready = Can.newDex() ? firstSignal + QUICK : Math.max(firstSignal + SAMSUNG, lastSignal + SETTLE);
        return Math.max(0, ready - SystemClock.uptimeMillis());
    }

    /** Is this activity running in DeX, or on an external display? */
    static boolean isDex(Activity a) {
        Display d = display(a);
        if (d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY) return true;
        return isDexConfig(a.getResources().getConfiguration());
    }

    /** The display this window is on, also before Android 11. */
    @SuppressWarnings("deprecation")
    static Display display(Activity a) { return a.getWindowManager().getDefaultDisplay(); }

    /**
     * Android 8: DeX is not a second display, the device itself becomes the desktop and the TV shows that. If DeX was
     * on the screen of a tablet, Samsung's service says so (type 101).
     */
    static boolean oneScreen(Context c) {
        return Can.sdk < 28 && isDexConfig(c.getResources().getConfiguration()) && !standalone(c);
    }

    private static boolean standalone(Context c) {
        try {
            Object m = c.getSystemService("desktopmode"), s = m.getClass().getMethod("getDesktopModeState").invoke(m);
            Class<?> k = s.getClass();
            return k.getMethod("getDisplayType").invoke(s).equals(k.getField("DISPLAY_TYPE_STANDALONE").get(s));
        } catch (Exception e) {
            return false; // DeX without that service only knows the one display
        }
    }

    static boolean isDexConfig(Configuration c) {
        try {
            Class<?> k = c.getClass();
            return k.getField("SEM_DESKTOP_MODE_ENABLED").getInt(k)
                    == k.getField("semDesktopModeEnabled").getInt(c);
        } catch (Exception e) {
            return false; // not Samsung
        }
    }

    /** Is DeX running on the tablet screen itself? Asks Samsung's DeX service if needed (see their documentation). */
    static boolean onTablet(Context c) {
        if (isDexConfig(c.getResources().getConfiguration())) return true;
        try {
            Object m = c.getSystemService("desktopmode");
            Object s = m.getClass().getMethod("getDesktopModeState").invoke(m);
            Class<?> k = s.getClass();
            return k.getMethod("getEnabled").invoke(s).equals(k.getField("ENABLED").get(s))
                    && k.getMethod("getDisplayType").invoke(s).equals(k.getField("DISPLAY_TYPE_STANDALONE").get(s));
        } catch (Exception e) {
            return false; // not Samsung, or a version without this service
        }
    }

    /**
     * The start of the settings; in DeX, Samsung DeX is at the top left there. There is no documented way to the page
     * itself, and guessing its name took you to a wrong page on the tablet. We start again, otherwise Android shows the
     * page that was still open.
     */
    static Intent settings() {
        return new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    /** Id of the external DeX display, or -1. Ordinary mirroring doesn't count. */
    static int externalDisplay(Context c) {
        DisplayManager dm = c.getSystemService(DisplayManager.class);
        for (Display d : dm.getDisplays(CATEGORY_DESKTOP)) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY) return d.getDisplayId();
        }
        // If the display disappears, it is no longer DeX either.
        if (learned >= 0 && dm.getDisplay(learned) == null) learned = -1;
        return learned >= 0 ? learned : dualDisplay(dm, c);
    }

    /**
     * From One UI 8 on, DeX is the desktop of Android itself, and it is not documented whether it still carries
     * Samsung's category. So we also learn it from what happens: a mirrored display never has its own home screen or
     * its own app.
     */
    private static int learned = -1;

    static boolean learned() { return learned >= 0; }

    /** There is a desktop or our TV screen here. Returns true if that display is new to us. */
    static boolean learn(Context c, int display) {
        if (display <= Display.DEFAULT_DISPLAY || externalDisplay(c) >= 0) return false;
        // After unplugging the cable, a Tab S7 FE keeps the desktop on a display that is off.
        Display d = c.getSystemService(DisplayManager.class).getDisplay(display);
        if (d != null && d.getState() == Display.STATE_OFF) return false;
        learned = display;
        prefs(c).edit().putString("learned", key(c, display)).apply();
        return true;
    }

    /** Samsung's DeX service says that DeX is running on a second display, and there is only one that it can be. */
    private static int dualDisplay(DisplayManager dm, Context c) {
        int only = -1;
        for (Display d : dm.getDisplays()) {
            if (d.getDisplayId() == Display.DEFAULT_DISPLAY || (d.getFlags() & Display.FLAG_PRIVATE) != 0) continue;
            if (only >= 0) return -1;
            only = d.getDisplayId();
        }
        if (only < 0) return -1; // usually: then we ask Samsung nothing
        try {
            Object m = c.getSystemService("desktopmode"), s = m.getClass().getMethod("getDesktopModeState").invoke(m);
            Class<?> k = s.getClass();
            return k.getMethod("getEnabled").invoke(s).equals(k.getField("ENABLED").get(s))
                    && k.getMethod("getDisplayType").invoke(s).equals(k.getField("DISPLAY_TYPE_DUAL").get(s)) ? only : -1;
        } catch (Exception e) {
            return -1; // not Samsung, or a version without this service
        }
    }

    /** Android puts this screen below the windows of its own desktop. It is never on a mirrored display. */
    static boolean isWallpaper(String cls) { return cls.endsWith(".DesktopWallpaperActivity"); }

    /** Is this a home screen, from any maker? */
    static boolean isHome(Context c, String pkg, String cls) {
        for (String cat : HOMES) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat).setPackage(pkg);
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(q, PackageManager.MATCH_DISABLED_COMPONENTS))
                if (cls.equals(r.activityInfo.name) || cls.equals(r.activityInfo.targetActivity)) return true;
        }
        return false;
    }

    /**
     * Full screen, with a soft transition. Empty bounds are Samsung's old way to ask for that; the window mode is that
     * of Android itself (WINDOWING_MODE_FULLSCREEN), without a public method. The new DeX (seen on an S26 with Android
     * 17) sometimes makes it a small window anyway, and then chooses the size itself. If we ask for a window right away
     * (WINDOWING_MODE_FREEFORM), it does keep to our size: the whole screen.
     */
    static Bundle fullscreen(Context c, int displayId) {
        ActivityOptions o = ActivityOptions.makeCustomAnimation(c, R.anim.app_in, R.anim.stay);
        if (displayId >= 0) o.setLaunchDisplayId(displayId);
        Rect r = new Rect();
        Display d = Can.newDex() && displayId > Display.DEFAULT_DISPLAY ? c.getSystemService(DisplayManager.class).getDisplay(displayId) : null;
        if (d != null) {
            android.graphics.Point p = new android.graphics.Point();
            d.getRealSize(p);
            r.set(0, 0, p.x, p.y);
        }
        o.setLaunchBounds(r);
        Bundle b = o.toBundle();
        b.putInt("android.activity.windowingMode", d != null && windowed ? 5 : 1);
        return b;
    }

    /**
     * Is this the DeX desktop itself? The package of the desktop also has other screens, such as the taskbar page that
     * appears in Settings, and recent apps. We must not jump over those.
     */
    static boolean isDesktop(Context c, String pkg, String cls) {
        if (!pkg.equals("com.sec.android.app.desktoplauncher") && !pkg.equals("com.sec.android.app.launcher")) return false;
        boolean known = false;
        for (String cat : HOMES) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat).setPackage(pkg);
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(q, PackageManager.MATCH_DISABLED_COMPONENTS)) {
                known = true;
                if (cls.equals(r.activityInfo.name) || cls.equals(r.activityInfo.targetActivity)) return true;
            }
        }
        String n = cls.substring(cls.lastIndexOf('.') + 1);
        if (n.matches("(?i).*(setting|taskbar|recent|overview|search|finder|dialog|preference|picker).*")) return false;
        return !known || n.matches("(?i).*(launcher|home|desktop).*");
    }

    static boolean openTv(Context c, int displayId) {
        Intent i = new Intent(c, TvActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            c.startActivity(i, fullscreen(c, displayId));
            return true;
        } catch (RuntimeException e) {
            Log.w("Vistryx", "Could not open the TV screen on display " + displayId, e);
            return false;
        }
    }
}
