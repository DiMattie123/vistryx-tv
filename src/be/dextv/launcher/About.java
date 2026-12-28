// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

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

    static String maker(Context c) { return c.getString(R.string.app_name) + t(" is gemaakt door DiMattie123"); }

    static String details(Context c) {
        return t("Versie ") + version(c) + " · © " + Calendar.getInstance().get(Calendar.YEAR) + t(" · Licentie: zie LICENSE");
    }
}
