// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * Welke apps nog openstaan. Android vertelt dat niet aan gewone apps, dus onthouden we zelf wat in DeX vooraan kwam.
 * Een app verdwijnt als je ze zelf sluit (zie Closing), als Android ze als gestopt meldt, of na een herstart van de tablet.
 */
final class Running {
    private static final String KEY = "running", BOOT = "runningBoot";

    private Running() {}

    /** Het startscherm als het vooraan staat, zodat het de rij meteen kan bijwerken. */
    static Runnable listener;

    static void changed() { if (listener != null) listener.run(); }

    static void opened(Context c, Store s, String pkg) {
        if (pkg.equals(c.getPackageName()) || pkg.equals("com.android.settings")) return;
        List<String> l = list(c, s);
        if (!l.isEmpty() && l.get(0).equals(pkg)) return;
        l.remove(pkg);
        l.add(0, pkg);
        s.save(KEY, l);
        s.number(BOOT, boot(c));
    }

    static void clear(Store s) { s.save(KEY, new ArrayList<String>()); }

    static void forget(Store s, String pkg) {
        List<String> l = s.list(KEY);
        l.remove(pkg);
        s.save(KEY, l);
    }

    /** Pakketten die openstaan, laatst gebruikte eerst. */
    static List<String> list(Context c, Store s) {
        List<String> out = new ArrayList<String>();
        if (s.number(BOOT) != boot(c)) return out;
        for (String p : s.list(KEY)) if (!stopped(c, p)) out.add(p);
        return out;
    }

    static boolean stopped(Context c, String pkg) {
        try {
            return (c.getPackageManager().getApplicationInfo(pkg, 0).flags & ApplicationInfo.FLAG_STOPPED) != 0;
        } catch (PackageManager.NameNotFoundException e) {
            return true;
        }
    }

    private static int boot(Context c) { return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0); }
}
