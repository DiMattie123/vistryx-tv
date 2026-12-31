// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.pm.PackageInstaller;
import android.os.Handler;
import android.util.Log;
import java.util.HashMap;
import java.util.Map;

/**
 * Volgt welke geïnstalleerde apps bijgewerkt worden, door de Play Store of een andere winkel. Android geeft de
 * voortgang door voor elke app die wij mogen zien; daar is geen toestemming voor nodig.
 */
final class Updates {
    interface Listener { void changed(String pkg, float progress); }

    /** Geen update bezig, of net klaar; anders de voortgang van 0 tot 1. */
    static final float NONE = -1, DONE = 2;
    private static final int SHOW_DONE = 1200, DAY = 24 * 3600 * 1000;

    private final PackageInstaller installer;
    private final Handler handler;
    private final Listener out;
    private final Map<Integer, String> sessions = new HashMap<Integer, String>();
    private final Map<String, Float> progress = new HashMap<String, Float>();
    private boolean on;

    Updates(Context c, Handler handler, Listener out) {
        installer = c.getPackageManager().getPackageInstaller();
        this.handler = handler;
        this.out = out;
    }

    float of(String pkg) {
        Float p = progress.get(pkg);
        return p == null ? NONE : p;
    }

    /** Enkel zolang ons scherm te zien is. */
    void start() {
        if (on) return;
        try {
            installer.registerSessionCallback(callback, handler);
            on = true;
            for (PackageInstaller.SessionInfo s : installer.getAllSessions()) {
                // Een oude, blijven hangen sessie telt niet als update.
                boolean recent = android.os.Build.VERSION.SDK_INT < 30 || System.currentTimeMillis() - s.getCreatedMillis() < DAY;
                if (s.isActive() || s.getProgress() > 0 && recent) follow(s);
            }
        } catch (RuntimeException e) {
            Log.w("Vistryx", "Kan updates niet volgen", e);
        }
    }

    void stop() {
        if (!on) return;
        on = false;
        installer.unregisterSessionCallback(callback);
        sessions.clear();
        for (String pkg : progress.keySet().toArray(new String[0])) set(pkg, NONE);
    }

    private void follow(PackageInstaller.SessionInfo s) {
        if (s == null || s.getAppPackageName() == null) return;
        sessions.put(s.getSessionId(), s.getAppPackageName());
        set(s.getAppPackageName(), clamp(s.getProgress()));
    }

    private static float clamp(float p) { return Math.max(0, Math.min(1, p)); }

    private void set(String pkg, float p) {
        if (p == NONE) progress.remove(pkg); else progress.put(pkg, p);
        out.changed(pkg, p);
    }

    private final PackageInstaller.SessionCallback callback = new PackageInstaller.SessionCallback() {
        @Override public void onCreated(int id) {}
        @Override public void onBadgingChanged(int id) {}

        @Override public void onActiveChanged(int id, boolean active) {
            if (on && active && !sessions.containsKey(id)) follow(installer.getSessionInfo(id));
        }

        @Override public void onProgressChanged(int id, float p) {
            if (!on) return;
            String pkg = sessions.get(id);
            if (pkg == null) follow(installer.getSessionInfo(id)); else set(pkg, clamp(p));
        }

        @Override public void onFinished(int id, boolean ok) {
            final String pkg = sessions.remove(id);
            if (!on || pkg == null) return;
            if (!ok) { set(pkg, NONE); return; }
            set(pkg, DONE);
            handler.postDelayed(new Runnable() {
                @Override public void run() { if (of(pkg) == DONE) set(pkg, NONE); }
            }, SHOW_DONE);
        }
    };
}
