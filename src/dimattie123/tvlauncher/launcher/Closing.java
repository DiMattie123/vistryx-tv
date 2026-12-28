// Gemaakt door DiMattie123 · © 2026
package dimattie123.tvlauncher.launcher;


import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/**
 * Merkt dat je zelf een app sluit, met het kruisje van het DeX-venster, via de taakbalk of met Alt+F4. Android meldt dat niet
 * aan gewone apps, maar de dienst krijgt wel te horen op welke knop je klikt. Een venster dat enkel verdwijnt telt niet, want
 * dat gebeurt ook bij minimaliseren.
 */
final class Closing {
    /** Zo lang na de klik mag het duren voor een ander venster vooraan komt. */
    private static final int GONE = 3000, NAMED = 20000;

    private final Context context;
    private final Store store;
    private String pending, named;
    private long pendingAt, namedAt;

    Closing(Context c, Store s) { context = c; store = s; }

    /** Een klik ergens op het DeX-scherm; front is de app die vooraan staat. */
    void clicked(AccessibilityEvent e, String front) {
        String pkg = String.valueOf(e.getPackageName()), said = said(e);
        boolean system = system(pkg), close = close(said);
        // Wat je in apps zelf aanklikt, houden we nooit bij.
        if (!system && !(close && pkg.equals(front))) return;
        String app = system ? label(said) : null;
        if (!close) {
            if (app != null) { named = app; namedAt = SystemClock.uptimeMillis(); }
            return;
        }
        if (system && said.matches(".*\\b(all|alle|alles)\\b.*")) {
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
    }

    /** Dit pakket staat nu vooraan. */
    void front(String pkg) {
        if (pending == null || pkg.equals(pending)) return;
        String p = pending;
        pending = null;
        if (SystemClock.uptimeMillis() - pendingAt <= GONE) closed(p);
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
        return said.length() < 60 && said.matches("(.*\\W)?(close|sluiten|afsluiten|sluit)(\\W.*)?") && !said.matches(".*\\b(menu|panel|paneel|keyboard|toetsenbord)\\b.*");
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
