// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import java.util.Calendar;

/** De voettekst onder de instellingen. */
final class About {
    private About() {}

    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    static String maker(Context c) { return c.getString(R.string.app_name) + " is gemaakt door DiMattie123"; }

    static String details(Context c) {
        return "Versie " + version(c) + " · © " + Calendar.getInstance().get(Calendar.YEAR) + " · Licentie: zie LICENSE";
    }
}
