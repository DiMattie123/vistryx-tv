// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;


import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/**
 * Notices that you close an app yourself, with the cross of the DeX window, from the taskbar or with Alt+F4. Android
 * doesn't report that to ordinary apps, but the service does hear which button you click. If you arrive at the home
 * screen without going there yourself (Xbox button, taskbar, minimising), the app closed itself, for example after
 * Back: then it is no longer open either.
 */
class Closing {
    /** This long after the click, another window may take to come to the front. */
    private static final int GONE = 3000, NAMED = 20000, LEFT = 3000, BACK = 2500, CHECK = 800;

    private final Context context;
    private final Store store;
    private String pending, named;
    private long pendingAt, namedAt, leftAt = -LEFT, backAt = -BACK;
    /** The app that is or was just in front, and its window. */
    private String last;
    private int window = -1;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());

    Closing(Context c, Store s) { context = c; store = s; }

    /** A click somewhere on the DeX display; front is the app that is in front. */
    void clicked(AccessibilityEvent e, String front) {
        String pkg = String.valueOf(e.getPackageName()), said = said(e);
        boolean system = system(pkg), close = close(said) || system && button(e).endsWith("close_window");
        // We never keep track of what you click in apps themselves.
        if (!system && !(close && pkg.equals(front))) return;
        if (system) Report.log("click on the system: " + (close ? "close" : "other") + (button(e).isEmpty() ? "" : ", " + button(e)));
        String app = system ? label(said) : null;
        if (system && !close) left();
        if (!close) {
            if (app != null) { named = app; namedAt = SystemClock.uptimeMillis(); }
            return;
        }
        if (system && said.matches(".*\\b(all|alle|alles|tout|todo|todas)\\b.*")) {
            for (String p : Running.list(context, store)) Running.forget(store, p);
            Running.changed();
            return;
        }
        if (app == null && system && !pkg.equals("com.android.systemui") && !pkg.equals("android")) {
            // A button in the taskbar without a name: then it is about the icon you just clicked.
            if (named == null || SystemClock.uptimeMillis() - namedAt >= NAMED) return;
            app = named;
        }
        if (app != null) closed(app); else expect(front);
    }

    /** This app is probably closing; it is only certain when something else comes to the front. */
    void expect(String pkg) {
        pending = pkg;
        pendingAt = SystemClock.uptimeMillis();
        if (pkg == null) left();
    }

    /** You are going somewhere else yourself; what was open stays open. */
    private void left() { leftAt = SystemClock.uptimeMillis(); }

    void back() { backAt = SystemClock.uptimeMillis(); }

    /** Is this window still there? The service only knows that if it is allowed to see windows. */
    boolean there(int window) { return false; }

    /**
     * What the system itself calls this button, the same in every language; empty if we are not allowed to see that.
     */
    String button(AccessibilityEvent e) {
        try {
            android.view.accessibility.AccessibilityNodeInfo n = Can.newDex() ? e.getSource() : null;
            String id = n == null ? null : n.getViewIdResourceName();
            return id == null ? "" : id.substring(id.indexOf('/') + 1);
        } catch (RuntimeException x) { return ""; }
    }

    /** The window of the app that is now in front. */
    void window(int id) { window = id; }

    /** This package is now in front. */
    void front(String pkg, boolean home) {
        String was = last;
        final int old = window;
        last = pkg;
        if (was != null && !was.equals(pkg) && (pending == null || pkg.equals(pending))) gone(was, old, home);
        if (pending == null || pkg.equals(pending)) return;
        String p = pending;
        pending = null;
        if (SystemClock.uptimeMillis() - pendingAt <= GONE) closed(p);
    }

    /** If something else came to the front without you leaving, this app is closed. */
    private void gone(final String app, final int old, boolean home) {
        long now = SystemClock.uptimeMillis();
        if (now - leftAt < LEFT || now - TvActivity.lastLaunch < LEFT) return;
        final boolean back = now - backAt < BACK;
        if (!back && !home || !Running.list(context, store).contains(app)) return;
        // If you only clicked next to a small window, it will still be there in a moment.
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (app.equals(last) || there(old)) return;
                Report.log(back ? "app gone after back" : "app gone by itself");
                closed(app);
            }
        }, CHECK);
    }

    private void closed(String pkg) {
        Running.forget(store, pkg);
        Running.changed();
    }

    /** Window borders, taskbar and recent apps. */
    private static boolean system(String pkg) {
        return pkg.equals("com.android.systemui") || pkg.equals("android") || pkg.contains("desktoplauncher")
                || pkg.contains("desktopmode") || pkg.equals("com.sec.android.app.launcher");
    }

    private static String said(AccessibilityEvent e) {
        StringBuilder b = new StringBuilder();
        if (e.getContentDescription() != null) b.append(e.getContentDescription());
        for (CharSequence t : e.getText()) if (t != null && !t.toString().contentEquals(b)) b.append(b.length() == 0 ? "" : ", ").append(t);
        return App.plain(b.toString());
    }

    /** "Close", "Close Disney+", but not "Close menu" or a sentence in which it happens to appear. */
    static boolean close(String said) {
        return said.length() < 60 && said.matches("(.*\\W)?(close|sluiten|afsluiten|sluit|fermer|cerrar|schlie(ß|ss)en|beenden)(\\W.*)?") && !said.matches(".*\\b(menu|panel|paneel|keyboard|toetsenbord|clavier|teclado|tastatur)\\b.*");
    }

    /** The open app whose name is in this text. */
    private String label(String said) {
        PackageManager pm = context.getPackageManager();
        String best = null;
        int length = 1;
        for (String p : Running.list(context, store)) {
            try {
                String l = App.plain(String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0))));
                if (l.length() > length && (" " + said.replace(',', ' ') + " ").contains(" " + l + " ")) { best = p; length = l.length(); }
            } catch (PackageManager.NameNotFoundException x) { /* just removed */ }
        }
        return best;
    }
}
