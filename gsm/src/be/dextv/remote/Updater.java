// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.remote;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Build;
import android.util.Log;
import android.widget.Toast;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Werkt deze app bij met het bestand dat DeX TV bij zich heeft. Android vraagt zelf nog om bevestiging en weigert een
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
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Updater.class), flags).getIntentSender());
        } catch (IOException e) {
            s.abandon();
            throw e;
        } finally {
            s.close();
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
            Log.w("DexTVRemote", "Bijwerken mislukt: " + status + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            Toast.makeText(c, status == PackageInstaller.STATUS_FAILURE_BLOCKED ? "Je gsm hield de update tegen. Staat Auto Blocker nog aan?"
                    : "Bijwerken lukte niet. Je kan de app gewoon blijven gebruiken.", Toast.LENGTH_LONG).show();
        }
    }
}
