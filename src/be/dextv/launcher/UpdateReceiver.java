// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Zet na een update het app-icoon juist. Wie een logo koos dat niet meer bestaat, zou anders geen
 * enkel icoon overhouden: het oude is weg en de andere staan uit.
 */
public final class UpdateReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        Store s = new Store(c);
        Logo.choose(c, s, s.logo());
    }
}
