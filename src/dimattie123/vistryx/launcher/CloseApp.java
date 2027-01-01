// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.graphics.Rect;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Closes another app from the home screen. Android doesn't let an ordinary app do that directly, so the service does
 * what you would otherwise do yourself. In the new DeX it brings the app to the front and taps the cross of its window:
 * the same as swiping it out of the recent apps. In the old DeX an app opens without a title bar; there it taps Force
 * stop in App info.
 */
final class CloseApp {
    /** What the service does for us; separate so that a test can imitate it. */
    interface Screen {
        /** Opens the app itself, or with page its App info page. */
        boolean start(boolean page);
        /** See AppWindow.Screen. */
        Rect place(int window);
        Rect size();
        float density();
        boolean tap(float x, float y);
        /** Does Android say that the app has stopped? */
        boolean stopped();
        /** Taps Force stop, or the confirmation after that. */
        int press(boolean confirm);
        void finished(boolean closed);
    }

    static final int NONE = 0, OFF = 1, PRESSED = 2;
    /** The cross, measured on an S26: this far from the right edge of the title bar. */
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

    /** A screen of this app came to the front. */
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
            // Only certain if the window is gone twice in a row.
            missing = r == null ? missing + 1 : 0;
            if (missing > 1) done(true, "the window is gone"); else if (now - acted > CLOSED) done(false, "still there after the tap");
            return;
        }
        boolean steady = r != null && !r.isEmpty() && r.equals(last);
        last = r;
        if (!steady) { since = 0; return; }
        if (since == 0) since = now;
        // In full screen there is no title bar: then the tap would land in the app itself.
        if (r.contains(screen.size())) { if (now - since > FULL) done(false, "covers the whole screen, no title bar"); return; }
        float d = screen.density(), x = r.right - BUTTON * d, y = r.top + TvActivity.BAR * d / 2;
        if (x < r.left || !screen.size().contains((int) x, (int) y)) { done(false, "its button is off the screen"); return; }
        if (!screen.tap(x, y)) { done(false, "could not tap"); return; }
        acted = now;
    }

    private void byPage(long now) {
        if (screen.stopped()) { done(true, "force stopped"); return; }
        // Every button only once, so we never answer a next question.
        if (agreed) return;
        int did = screen.press(acted > 0);
        if (did == PRESSED) { if (acted == 0) acted = now; else agreed = true; since = 0; return; }
        if (acted > 0 || did == NONE) { since = 0; return; }
        // The button is grey: the app isn't running. The page sometimes starts like this too, so wait a moment.
        if (since == 0) since = now;
        if (now - since > IDLE) done(true, "was not running");
    }
}
