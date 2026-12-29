// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;

/**
 * Android toont titel, artiest en hoes van spelende muziek enkel aan een app met toegang tot meldingen. Meer dan die
 * toegang hebben we niet nodig: deze dienst doet niets met meldingen en laat zich meteen weer loskoppelen, zodat Android
 * ze niet eens doorstuurt. De toegang zelf blijft dan bestaan.
 */
public final class MusicAccess extends NotificationListenerService {
    @Override public void onListenerConnected() { requestUnbind(); }

    static ComponentName name(Context c) { return new ComponentName(c, MusicAccess.class); }

    static boolean granted(Context c) {
        if (Can.sim) return true;
        if (Build.VERSION.SDK_INT >= 27) return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(name(c));
        String all = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        if (all != null) for (String s : all.split(":")) if (name(c).equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }

    /** Het scherm waar je de toegang aan- of uitzet; vanaf Android 11 meteen dat van VISTRYX TV. */
    static Intent page(Context c, boolean own) {
        if (own && Build.VERSION.SDK_INT >= 30) return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, name(c).flattenToString());
        return new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
    }
}
