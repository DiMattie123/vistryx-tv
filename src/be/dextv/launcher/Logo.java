// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** De vier logo's, elk met een eigen opstartanimatie, voorbeeld en app-icoon. */
final class Logo {
    static final int DEFAULT = 9;
    static final int[] NUMBERS = {9, 5, 7, 8};

    private Logo() {}

    /** Het logo zelf, of het standaardlogo als het niet meer bestaat (logo 6 zat enkel in 1.2). */
    static int valid(int n) {
        for (int i : NUMBERS) if (i == n) return n;
        return DEFAULT;
    }

    static String name(int n) {
        switch (n) {
            case 5: return t("Horizon");
            case 7: return t("Echo");
            case 8: return t("Stand-by");
            default: return t("Origineel");
        }
    }

    static int video(int n) {
        switch (n) {
            case 5: return R.raw.start5;
            case 7: return R.raw.start7;
            case 8: return R.raw.start8;
            default: return R.raw.start9;
        }
    }

    static int still(int n) {
        switch (n) {
            case 5: return R.drawable.still5;
            case 7: return R.drawable.still7;
            case 8: return R.drawable.still8;
            default: return R.drawable.still9;
        }
    }

    /** Bas van de opstartklank per 60 ms (0 tot 9), berekend met tools/bas.py. */
    static String bass(int n) {
        switch (n) {
            case 5: return "08879986665544433333222222111122221111";
            case 7: return "000047988987543332333443344432222222221211111";
            case 8: return "00002456543222023344432396667665555444333333223211";
            default: return "0000000000699664334433333334444433222222222222111";
        }
    }

    /** Bewaart de keuze en wisselt ook het app-icoon. */
    static void choose(Context c, Store s, int n) {
        s.logo(n);
        PackageManager pm = c.getPackageManager();
        // Eerst het nieuwe icoon aanzetten, zodat de app nooit zonder icoon valt.
        set(c, pm, n, true);
        for (int o : NUMBERS) if (o != n) set(c, pm, o, false);
    }

    private static void set(Context c, PackageManager pm, int n, boolean on) {
        ComponentName a = new ComponentName(c.getPackageName(), "be.dextv.launcher.Logo" + n);
        int want = on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        if (pm.getComponentEnabledSetting(a) != want) {
            pm.setComponentEnabledSetting(a, want, PackageManager.DONT_KILL_APP);
        }
    }
}
