// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.remote;

import static dimattie123.vistryx.link.Taal.t;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Werkt deze app bij met het bestand dat VISTRYX TV bij zich heeft. Android vraagt zelf nog om bevestiging en weigert een
 * bestand dat niet met dezelfde sleutel ondertekend is. Niet exported: enkel Android antwoordt hier.
 */
public final class Updater extends BroadcastReceiver {
    static void install(Context c, byte[] apk) throws IOException {
        PackageInstaller in = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName()); // iets anders dan deze app kan er niet mee
        p.setSize(apk.length);
        int id = in.createSession(p);
        PackageInstaller.Session s = in.openSession(id);
        try {
            OutputStream o = s.openWrite("app", 0, apk.length);
            try { o.write(apk); s.fsync(o); } finally { o.close(); }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            prefs(c).edit().clear().putLong("van", code(c)).commit(); // meteen op schijf: na de update stopt Android deze app
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Updater.class), flags).getIntentSender());
        } catch (IOException e) {
            s.abandon();
            throw e;
        } finally {
            s.close();
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        dimattie123.vistryx.link.Taal.start(c);
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            // Android sloot de oude versie en mag ze niet zelf weer openen; bij het openen volgt nog een venster.
            Toast.makeText(c, t("VISTRYX TV Remote is bijgewerkt. Je kan de app weer openen."), Toast.LENGTH_LONG).show();
        } else {
            String why = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Log.w("VistryxRemote", "Bijwerken mislukt: " + status + " " + why);
            prefs(c).edit().putString("fout", reason(status, why)).commit();
            if (screen != null) screen.updateResult();
        }
    }

    // ---------------------------------------------------------------- hoe het afliep

    /** Het scherm dat nu open staat, of null: dan volgt de uitleg wanneer je de app weer opent. */
    static RemoteActivity screen;

    static String blocked() { return t("Je gsm heeft de update niet geïnstalleerd. Meestal komt dat door Auto Blocker.\n\n"
            + "Zet Auto Blocker uit bij Instellingen > Beveiliging en privacy, en probeer opnieuw. Zet hem daarna weer aan.\n\n"
            + "Koos je zelf Annuleren, dan is er niets mis. De app blijft gewoon werken."); }

    private static String reason(int status, String why) {
        // Android geeft hetzelfde antwoord voor Annuleren en voor tegengehouden, dus de uitleg noemt allebei.
        if (status == PackageInstaller.STATUS_FAILURE_ABORTED || status == PackageInstaller.STATUS_FAILURE_BLOCKED) return blocked();
        if (status == PackageInstaller.STATUS_FAILURE_STORAGE) return t("Er is te weinig opslagruimte vrij op je gsm. Maak wat ruimte en probeer opnieuw.");
        return t("Android kon de update niet installeren. De app blijft gewoon werken.") + (why == null ? "" : t("\n\nMelding van Android: ") + why);
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("bijwerken", Context.MODE_PRIVATE); }

    static long code(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { return 0; }
    }

    /** Is er een update gestart waarvan je de afloop nog niet zag? */
    static boolean open(Context c) { return prefs(c).getLong("van", 0) > 0; }
    static boolean done(Context c) { return open(c) && code(c) > prefs(c).getLong("van", 0); }
    /** Waarom het niet lukte, of null als Android nog niets liet weten. */
    static String failure(Context c) { return open(c) ? prefs(c).getString("fout", null) : null; }
    static void seen(Context c) { prefs(c).edit().clear().commit(); }
}
