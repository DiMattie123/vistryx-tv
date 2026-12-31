// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;


import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/**
 * Merkt dat je zelf een app sluit, met het kruisje van het DeX-venster, via de taakbalk of met Alt+F4. Android meldt dat niet
 * aan gewone apps, maar de dienst krijgt wel te horen op welke knop je klikt. Kom je op het startscherm zonder dat jij daarheen
 * ging (Xbox-knop, taakbalk, minimaliseren), dan sloot de app zichzelf, bijvoorbeeld na Terug: ook dan staat ze niet meer open.
 */
class Closing {
    /** Zo lang na de klik mag het duren voor een ander venster vooraan komt. */
    private static final int GONE = 3000, NAMED = 20000, LEFT = 3000, BACK = 2500, CHECK = 800;

    private final Context context;
    private final Store store;
    private String pending, named;
    private long pendingAt, namedAt, leftAt = -LEFT, backAt = -BACK;
    /** De app die nu of net vooraan stond, en haar venster. */
    private String last;
    private int window = -1;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());

    Closing(Context c, Store s) { context = c; store = s; }

    /** Een klik ergens op het DeX-scherm; front is de app die vooraan staat. */
    void clicked(AccessibilityEvent e, String front) {
        String pkg = String.valueOf(e.getPackageName()), said = said(e);
        boolean system = system(pkg), close = close(said) || system && button(e).endsWith("close_window");
        // Wat je in apps zelf aanklikt, houden we nooit bij.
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
            // Een knop in de taakbalk zonder naam erbij: dan gaat het over het pictogram dat je net aanklikte.
            if (named == null || SystemClock.uptimeMillis() - namedAt >= NAMED) return;
            app = named;
        }
        if (app != null) closed(app); else expect(front);
    }

    /** Deze app gaat waarschijnlijk dicht; zeker is het pas als er iets anders vooraan komt. */
    void expect(String pkg) {
        pending = pkg;
        pendingAt = SystemClock.uptimeMillis();
        if (pkg == null) left();
    }

    /** Jij gaat zelf ergens anders heen; wat openstond, blijft open. */
    private void left() { leftAt = SystemClock.uptimeMillis(); }

    void back() { backAt = SystemClock.uptimeMillis(); }

    /** Staat dit venster er nog? De dienst weet dat enkel als hij vensters mag zien. */
    boolean there(int window) { return false; }

    /** Zo heet deze knop bij het systeem zelf, in elke taal gelijk; leeg als we dat niet mogen zien. */
    String button(AccessibilityEvent e) {
        try {
            android.view.accessibility.AccessibilityNodeInfo n = Can.newDex() ? e.getSource() : null;
            String id = n == null ? null : n.getViewIdResourceName();
            return id == null ? "" : id.substring(id.indexOf('/') + 1);
        } catch (RuntimeException x) { return ""; }
    }

    /** Het venster van de app die nu vooraan staat. */
    void window(int id) { window = id; }

    /** Dit pakket staat nu vooraan. */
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

    /** Kwam er iets anders vooraan zonder dat jij wegging, dan is deze app dicht. */
    private void gone(final String app, final int old, boolean home) {
        long now = SystemClock.uptimeMillis();
        if (now - leftAt < LEFT || now - TvActivity.lastLaunch < LEFT) return;
        final boolean back = now - backAt < BACK;
        if (!back && !home || !Running.list(context, store).contains(app)) return;
        // Klikte je enkel naast een klein venster, dan staat dat er straks nog.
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

    /** Vensterranden, taakbalk en recente apps. */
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

    /** "Close", "Disney+ sluiten", maar niet "Close menu" of een zin waarin het toevallig voorkomt. */
    static boolean close(String said) {
        return said.length() < 60 && said.matches("(.*\\W)?(close|sluiten|afsluiten|sluit|fermer|cerrar|schlie(ß|ss)en|beenden)(\\W.*)?") && !said.matches(".*\\b(menu|panel|paneel|keyboard|toetsenbord|clavier|teclado|tastatur)\\b.*");
    }

    /** De open app waarvan de naam in deze tekst staat. */
    private String label(String said) {
        PackageManager pm = context.getPackageManager();
        String best = null;
        int length = 1;
        for (String p : Running.list(context, store)) {
            try {
                String l = App.plain(String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(p, 0))));
                if (l.length() > length && (" " + said.replace(',', ' ') + " ").contains(" " + l + " ")) { best = p; length = l.length(); }
            } catch (PackageManager.NameNotFoundException x) { /* net verwijderd */ }
        }
        return best;
    }
}
