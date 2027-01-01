// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * Which apps are still open. Android doesn't tell ordinary apps, so we remember ourselves what came to the front in
 * DeX. An app disappears if you close it yourself (see Closing), if Android reports it as stopped, or after a restart
 * of the tablet.
 */
final class Running {
    private static final String KEY = "running", BOOT = "runningBoot";

    private Running() {}

    /** The home screen if it is in front, so it can update the row right away. */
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

    /** Packages that are open, last used first. */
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
