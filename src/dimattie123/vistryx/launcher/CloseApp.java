// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.graphics.Rect;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Sluit een andere app vanaf het startscherm. Android laat dat een gewone app niet rechtstreeks doen, dus de dienst doet wat jij
 * anders zelf doet. In het nieuwe DeX haalt hij de app naar voren en tikt hij op het kruisje van haar venster: dezelfde weg als
 * uit de recente apps vegen. In het oude DeX opent een app zonder titelbalk; daar tikt hij op Gedwongen stoppen bij App-info.
 */
final class CloseApp {
    /** Wat de dienst voor ons doet; apart zodat een test het kan nadoen. */
    interface Screen {
        /** Opent de app zelf, of met page haar pagina App-info. */
        boolean start(boolean page);
        /** Zie AppWindow.Screen. */
        Rect place(int window);
        Rect size();
        float density();
        boolean tap(float x, float y);
        /** Zegt Android dat de app gestopt is? */
        boolean stopped();
        /** Tikt op Gedwongen stoppen, of daarna op de bevestiging. */
        int press(boolean confirm);
        void finished(boolean closed);
    }

    static final int NONE = 0, OFF = 1, PRESSED = 2;
    /** Het kruisje, gemeten op een S26: zo ver van de rechterrand van de titelbalk. */
    static final float BUTTON = 30;
    private static final int LOOK = 200, PATIENCE = 8000, FULL = 1200, CLOSED = 2500, IDLE = 1000;

    private final Screen screen;
    private final Handler handler;
    private String pkg;
    private boolean page, agreed;
    private int window, missing;
    private long until, acted, since;
    private Rect last;

    CloseApp(Screen s, Handler h) { screen = s; handler = h; }

    boolean busy() { return pkg != null; }
    String app() { return pkg; }

    boolean start(String app, boolean byPage) {
        stop();
        pkg = app;
        page = byPage;
        agreed = false;
        window = Integer.MIN_VALUE;
        missing = 0;
        acted = since = 0;
        last = null;
        until = SystemClock.uptimeMillis() + PATIENCE;
        if (!screen.start(page)) { stop(); return false; }
        handler.postDelayed(look, LOOK);
        return true;
    }

    void stop() {
        pkg = null;
        handler.removeCallbacks(look);
    }

    /** Er kwam een scherm van deze app vooraan. */
    void opened(String app, int id) {
        if (pkg == null || page || acted > 0 || !app.equals(pkg) || id == window) return;
        window = id;
        last = null;
        since = 0;
    }

    private void done(boolean closed, String how) {
        stop();
        Report.log("closing an app: " + how);
        screen.finished(closed);
    }

    private final Runnable look = new Runnable() {
        @Override public void run() {
            if (pkg == null) return;
            long now = SystemClock.uptimeMillis();
            if (page) byPage(now); else byWindow(now);
            if (pkg == null) return;
            if (now > until) done(false, page ? "no force stop button" : "no window"); else handler.postDelayed(this, LOOK);
        }
    };

    private void byWindow(long now) {
        if (window == Integer.MIN_VALUE) return;
        Rect r = screen.place(window);
        if (acted > 0) {
            // Pas zeker als het venster twee keer na elkaar weg is.
            missing = r == null ? missing + 1 : 0;
            if (missing > 1) done(true, "the window is gone"); else if (now - acted > CLOSED) done(false, "still there after the tap");
            return;
        }
        boolean steady = r != null && !r.isEmpty() && r.equals(last);
        last = r;
        if (!steady) { since = 0; return; }
        if (since == 0) since = now;
        // Op volledig scherm is er geen titelbalk: dan zou de tik in de app zelf terechtkomen.
        if (r.contains(screen.size())) { if (now - since > FULL) done(false, "covers the whole screen, no title bar"); return; }
        float d = screen.density(), x = r.right - BUTTON * d, y = r.top + TvActivity.BAR * d / 2;
        if (x < r.left || !screen.size().contains((int) x, (int) y)) { done(false, "its button is off the screen"); return; }
        if (!screen.tap(x, y)) { done(false, "could not tap"); return; }
        acted = now;
    }

    private void byPage(long now) {
        if (screen.stopped()) { done(true, "force stopped"); return; }
        // Elke knop maar één keer, zodat we nooit een volgende vraag beantwoorden.
        if (agreed) return;
        int did = screen.press(acted > 0);
        if (did == PRESSED) { if (acted == 0) acted = now; else agreed = true; since = 0; return; }
        if (acted > 0 || did == NONE) { since = 0; return; }
        // De knop is grijs: de app draait niet. De pagina begint soms ook zo, dus even wachten.
        if (since == 0) since = now;
        if (now - since > IDLE) done(true, "was not running");
    }
}
