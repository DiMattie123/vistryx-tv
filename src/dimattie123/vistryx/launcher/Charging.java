// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.os.SystemClock;

/** Merkt wanneer de lader ingaat en wanneer de batterij vol is. Een wiebelende stekker telt één keer. */
final class Charging extends BroadcastReceiver {
    interface Listener { void show(int level, boolean full); }

    private static final int QUIET = 8000;
    private final Listener out;
    private boolean known, plugged, full;
    private long last = -QUIET;

    Charging(Listener out) { this.out = out; }

    void first(Intent i) { if (i != null && !known) read(i); }

    @Override public void onReceive(Context c, Intent i) { read(i); }

    private void read(Intent i) {
        int l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), max = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (l < 0 || max <= 0) return;
        int level = Math.min(100, Math.round(100f * l / max));
        boolean in = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        // Met Samsungs batterijbescherming is de tablet al onder 100% "vol"; dat volgen we.
        boolean now = in && (level == 100 || i.getIntExtra(BatteryManager.EXTRA_STATUS, -1) == BatteryManager.BATTERY_STATUS_FULL);
        boolean started = known && in && !plugged, done = known && now && !full;
        known = true;
        plugged = in;
        // Eén keer per keer dat de lader insteekt: batterijbescherming stopt en hervat het laden zelf.
        full = now || full && in;
        long t = SystemClock.elapsedRealtime();
        if (started) {
            if (t - last < QUIET) return;
            last = t;
            out.show(level, now);
        } else if (done) out.show(level, true);
    }
}
