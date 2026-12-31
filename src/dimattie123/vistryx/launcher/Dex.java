// Gemaakt door DiMattie123 · © 2026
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

/** Alles wat specifiek is voor Samsung DeX. */
final class Dex {
    /** Categorie waaronder Samsung het DeX-scherm aanbiedt (Samsung DeX-documentatie). */
    static final String CATEGORY_DESKTOP = "com.samsung.android.hardware.display.category.DESKTOP";
    static final String ENTER = "android.app.action.ENTER_KNOX_DESKTOP_MODE";
    static final String EXIT = "android.app.action.EXIT_KNOX_DESKTOP_MODE";

    // Samsung toont bij het starten van DeX eerst zijn eigen animatie. Hoe lang die duurt, laat het niet weten.
    private static final int STARTING = 12000, SAMSUNG = 4000, SETTLE = 1500, QUICK = 300;
    private static long firstSignal = -STARTING, lastSignal = -STARTING;
    /** Onze opstartanimatie moet nog spelen voor deze start van DeX. */
    static boolean introDue;
    /** Deze start van DeX: "volledig scherm" gaf een klein venster. */
    static boolean windowed;
    /** We openden onszelf al eens opnieuw op de maat van het scherm; nooit vaker, anders blijven we bezig. */
    static boolean grown;
    /** Dit toestel antwoordt niet als we om het volledige scherm vragen. */
    static final String SILENT = "silent";
    /** Waar we de knop voor volledig scherm verwachten, staat op dit toestel de knop om te sluiten. */
    static final String NO_BUTTON = "nobutton";
    static boolean noted(Context c, String what) { return prefs(c).getBoolean(what, false); }
    static void note(Context c, String what) { prefs(c).edit().putBoolean(what, true).apply(); }

    /** CATEGORY_SECONDARY_HOME bestaat vanaf Android 10. */
    static final String[] HOMES = {Intent.CATEGORY_HOME, "android.intent.category.SECONDARY_HOME"};

    private Dex() {}

    /** DeX meldt een start; dat gebeurt vaak meermaals kort na elkaar. */
    static void started() {
        if (!starting()) { firstSignal = SystemClock.uptimeMillis(); introDue = true; }
        lastSignal = SystemClock.uptimeMillis();
    }

    /** Zo telt snel uittrekken en opnieuw insteken als een nieuwe start. */
    static void stopped() {
        firstSignal = lastSignal = SystemClock.uptimeMillis() - STARTING;
        introDue = windowed = grown = false;
        learned = -1;
    }

    /** Viel de dienst even stil terwijl DeX bleef draaien, dan komt het bureaublad zich niet opnieuw melden. */
    static void restore(Context c) {
        String s = prefs(c).getString("learned", "");
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays())
            if (learned < 0 && d.getDisplayId() != Display.DEFAULT_DISPLAY && s.equals(key(c, d.getDisplayId()))) learned = d.getDisplayId();
    }

    private static android.content.SharedPreferences prefs(Context c) { return c.getSharedPreferences("dex", Context.MODE_PRIVATE); }

    /** Schermen krijgen bij elke aansluiting een nieuw nummer, dat na een herstart van het toestel opnieuw begint. */
    static String key(Context c, int display) {
        return android.provider.Settings.Global.getInt(c.getContentResolver(), android.provider.Settings.Global.BOOT_COUNT, 0) + ":" + display;
    }

    static boolean starting() {
        long d = SystemClock.uptimeMillis() - firstSignal;
        return d >= 0 && d < STARTING;
    }

    /** Hoeveel milliseconden we nog wachten tot Samsungs eigen animatie weg is. */
    static long introDelay() {
        if (!starting()) return 0;
        // Het nieuwe DeX heeft zo'n animatie niet: het bureaublad staat er meteen.
        long ready = Can.newDex() ? firstSignal + QUICK : Math.max(firstSignal + SAMSUNG, lastSignal + SETTLE);
        return Math.max(0, ready - SystemClock.uptimeMillis());
    }

    /** Draait deze activity in DeX, of op een extern scherm? */
    static boolean isDex(Activity a) {
        Display d = display(a);
        if (d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY) return true;
        return isDexConfig(a.getResources().getConfiguration());
    }

    /** Het scherm waarop dit venster staat, ook voor Android 11. */
    @SuppressWarnings("deprecation")
    static Display display(Activity a) { return a.getWindowManager().getDefaultDisplay(); }

    /**
     * Android 8: DeX is geen tweede scherm, het toestel zelf wordt het bureaublad en de tv toont dat. Stond DeX op het scherm
     * van een tablet, dan zegt Samsungs dienst dat (type 101).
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
            return false; // DeX zonder die dienst kent enkel het ene scherm
        }
    }

    static boolean isDexConfig(Configuration c) {
        try {
            Class<?> k = c.getClass();
            return k.getField("SEM_DESKTOP_MODE_ENABLED").getInt(k)
                    == k.getField("semDesktopModeEnabled").getInt(c);
        } catch (Exception e) {
            return false; // geen Samsung
        }
    }

    /** Draait DeX op het tabletscherm zelf? Vraagt het zo nodig aan Samsungs DeX-dienst (zie hun documentatie). */
    static boolean onTablet(Context c) {
        if (isDexConfig(c.getResources().getConfiguration())) return true;
        try {
            Object m = c.getSystemService("desktopmode");
            Object s = m.getClass().getMethod("getDesktopModeState").invoke(m);
            Class<?> k = s.getClass();
            return k.getMethod("getEnabled").invoke(s).equals(k.getField("ENABLED").get(s))
                    && k.getMethod("getDisplayType").invoke(s).equals(k.getField("DISPLAY_TYPE_STANDALONE").get(s));
        } catch (Exception e) {
            return false; // geen Samsung, of een versie zonder deze dienst
        }
    }

    /**
     * Het begin van de instellingen; in DeX staat Samsung DeX daar links bovenaan. Voor de pagina zelf bestaat geen
     * gedocumenteerde weg, en raden naar haar naam bracht je op de tablet op een verkeerde pagina. We beginnen opnieuw,
     * anders toont Android de pagina die nog openstond.
     */
    static Intent settings() {
        return new Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    /** Id van het externe DeX-scherm, of -1. Gewoon spiegelen telt niet mee. */
    static int externalDisplay(Context c) {
        DisplayManager dm = c.getSystemService(DisplayManager.class);
        for (Display d : dm.getDisplays(CATEGORY_DESKTOP)) {
            if (d.getDisplayId() != Display.DEFAULT_DISPLAY) return d.getDisplayId();
        }
        // Verdwijnt het scherm, dan is het ook geen DeX meer.
        if (learned >= 0 && dm.getDisplay(learned) == null) learned = -1;
        return learned >= 0 ? learned : dualDisplay(dm, c);
    }

    /**
     * Vanaf One UI 8 is DeX het bureaublad van Android zelf, en of het nog Samsungs categorie draagt, is niet gedocumenteerd.
     * Daarom leren we het ook uit wat er gebeurt: op een gespiegeld scherm staat nooit een eigen startscherm of een eigen app.
     */
    private static int learned = -1;

    static boolean learned() { return learned >= 0; }

    /** Hier staat een bureaublad of ons tv-scherm. Geeft true als dat scherm nieuw voor ons is. */
    static boolean learn(Context c, int display) {
        if (display <= Display.DEFAULT_DISPLAY || externalDisplay(c) >= 0) return false;
        // Na het uittrekken van de kabel houdt een Tab S7 FE het bureaublad nog aan op een scherm dat uit staat.
        Display d = c.getSystemService(DisplayManager.class).getDisplay(display);
        if (d != null && d.getState() == Display.STATE_OFF) return false;
        learned = display;
        prefs(c).edit().putString("learned", key(c, display)).apply();
        return true;
    }

    /** Samsungs DeX-dienst zegt dat DeX op een tweede scherm draait, en er is er maar een dat het kan zijn. */
    private static int dualDisplay(DisplayManager dm, Context c) {
        int only = -1;
        for (Display d : dm.getDisplays()) {
            if (d.getDisplayId() == Display.DEFAULT_DISPLAY || (d.getFlags() & Display.FLAG_PRIVATE) != 0) continue;
            if (only >= 0) return -1;
            only = d.getDisplayId();
        }
        if (only < 0) return -1; // meestal: dan vragen we niets aan Samsung
        try {
            Object m = c.getSystemService("desktopmode"), s = m.getClass().getMethod("getDesktopModeState").invoke(m);
            Class<?> k = s.getClass();
            return k.getMethod("getEnabled").invoke(s).equals(k.getField("ENABLED").get(s))
                    && k.getMethod("getDisplayType").invoke(s).equals(k.getField("DISPLAY_TYPE_DUAL").get(s)) ? only : -1;
        } catch (Exception e) {
            return -1; // geen Samsung, of een versie zonder deze dienst
        }
    }

    /** Android legt dit scherm onder de vensters van zijn eigen bureaublad. Op een gespiegeld scherm staat het nooit. */
    static boolean isWallpaper(String cls) { return cls.endsWith(".DesktopWallpaperActivity"); }

    /** Is dit een startscherm, van welke maker ook? */
    static boolean isHome(Context c, String pkg, String cls) {
        for (String cat : HOMES) {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(cat).setPackage(pkg);
            for (ResolveInfo r : c.getPackageManager().queryIntentActivities(q, PackageManager.MATCH_DISABLED_COMPONENTS))
                if (cls.equals(r.activityInfo.name) || cls.equals(r.activityInfo.targetActivity)) return true;
        }
        return false;
    }

    /**
     * Volledig scherm, met een zachte overgang. Lege bounds zijn Samsungs oude manier om dat te vragen; de
     * vensterstand is die van Android zelf (WINDOWING_MODE_FULLSCREEN), zonder publieke methode.
     * Het nieuwe DeX (gezien op een S26 met Android 17) maakt daar soms toch een klein venster van, en kiest dan zelf de maat.
     * Vragen we meteen een venster (WINDOWING_MODE_FREEFORM), dan houdt het zich wel aan onze maat: het hele scherm.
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
     * Is dit het DeX-bureaublad zelf? Het pakket van het bureaublad heeft ook andere schermen, zoals de
     * taakbalkpagina die in Instellingen verschijnt, en recente apps. Daar mogen we niet overheen springen.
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
            Log.w("Vistryx", "Kon het tv-scherm niet openen op scherm " + displayId, e);
            return false;
        }
    }
}
