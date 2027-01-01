// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.graphics.Rect;
import android.os.Handler;
import android.os.SystemClock;

/**
 * The new DeX also opens other apps in a small window. If you opened one from VISTRYX TV, the service taps Samsung's
 * own full screen button in the title bar of that app, as with our own window (see FullScreen). That happens once per
 * opening: if you make it a window yourself afterwards, it stays one.
 */
final class AppWindow {
    /** What the service does for us; separate so that a test can imitate it. */
    interface Screen {
        /** Where this window is, with title bar; null if it isn't there (any more), empty if something is in front of it. */
        Rect place(int window);
        /**
         * If a message of this app itself is in front, such as a privacy question, Android sometimes no longer shows
         * the window behind it. Then returns the place of that window according to its title bar, empty if that is not
         * listed, or null if this app is not in front.
         */
        Rect behind(String app);
        /** Which windows there are, without names, for the report. */
        String describe();
        Rect size();
        float density();
        boolean tap(float x, float y);
        boolean noted(String what);
        void note(String what);
        /** There is now a window of the app. */
        void appeared();
        /** We are done with this app. Does it cover the whole screen now? */
        void finished(boolean large);
    }

    private static final int LOOK = 200, SOON = 100, CHANGE = 1500, CLOSED = 2500, PATIENCE = 20000, TAPS = 2, HIDDEN = 3, SLOW = 3000, NONE = Integer.MIN_VALUE;

    private final Screen screen;
    private final Handler handler;
    private boolean waiting;
    private String want, pkg;
    private int window = NONE, taps;
    private long since, until, tapped;
    /** How many times in a row the window was not there. */
    private int missing;
    private boolean told;
    /** Where the window is now, and where we last saw it this time. */
    private Rect last, seen;

    AppWindow(Screen s, Handler h) { screen = s; handler = h; }

    /** We are opening this app now; null if we don't know which app it will be. */
    void expect(String app) {
        reset();
        want = app;
        waiting = true;
        since = SystemClock.uptimeMillis();
        until = since + PATIENCE;
    }

    boolean waiting() { return waiting; }

    void stop() {
        reset();
        screen.finished(false);
    }

    private void reset() {
        waiting = false;
        window = NONE;
        taps = 0;
        tapped = 0;
        last = seen = null;
        missing = 0;
        told = false;
        pkg = null;
        handler.removeCallbacks(look);
    }

    /** A screen of an ordinary app came to the front. An app can start with another screen, so we follow the last one. */
    void opened(String app, int id, boolean real) {
        // If we don't know which app it will be, parts of the system don't count, such as the question what to open it with.
        if (!waiting || (want == null ? !real : !want.equals(app))) return;
        boolean first = pkg == null;
        want = pkg = app;
        if (id == window) return;
        window = id;
        missing = 0;
        since = SystemClock.uptimeMillis();
        // If it is still in the same place at the next look, the tap can happen right away: that way you miss as little of the app as possible.
        last = screen.place(id);
        remember(last);
        if (first) screen.appeared();
        handler.removeCallbacks(look);
        handler.postDelayed(look, LOOK);
    }

    private void remember(Rect r) { if (r != null && !r.isEmpty()) seen = r; }

    /** Our screen or the desktop is in front again. */
    void left() {
        if (!waiting || pkg == null) return;
        // If the app disappeared right after our tap, that app had another button there.
        if (tapped > 0 && SystemClock.uptimeMillis() - tapped < CLOSED && screen.place(window) == null) {
            screen.note(key());
            Report.app("the tap closed the window, never tapping that app again");
        }
        stop();
    }

    private String key() { return Dex.NO_BUTTON + ":" + pkg; }

    private void done(String how) { done(how, false); }

    private void done(String how, boolean large) {
        reset();
        screen.finished(large);
        Report.app(how);
    }

    private final Runnable look = new Runnable() {
        @Override public void run() {
            if (!waiting) return;
            long now = SystemClock.uptimeMillis();
            if (now > until) { done(taps > 0 ? "small window, tapped but could not see the result" : "small window, gave up"); return; }
            Rect r = screen.place(window), all = screen.size();
            // Gone or covered: a next screen of the app will still report itself. If the window is still moving, we wait until it stands still.
            boolean steady = r != null && !r.isEmpty() && (r.equals(last) || r.contains(all));
            last = r;
            remember(r);
            missing = r == null ? missing + 1 : 0;
            if (missing >= HIDDEN && taps == 0) {
                Rect b = screen.behind(pkg);
                if (b != null && b.isEmpty()) b = seen;
                // Only once: without seeing the window, we don't know whether a second tap would make it small again.
                if (b != null) { r = b; steady = true; }
            }
            if (!steady && !told && now - since > SLOW) {
                told = true;
                Report.log("waiting for the window, " + (r == null ? "not listed" : r.isEmpty() ? "covered" : "moving") + ": " + screen.describe());
            }
            if (!steady) { handler.postDelayed(this, LOOK); return; }
            if (r.contains(all)) { done(taps > 0 ? "small window, now covers the whole screen" : "covers the whole screen", true); return; }
            if (tapped > 0 && now - tapped < CHANGE) { handler.postDelayed(this, SOON); return; }
            String size = "window " + r.width() + "x" + r.height() + " at " + r.left + "," + r.top;
            if (taps == TAPS) { done("still a small window after " + TAPS + " taps, " + size); return; }
            if (screen.noted(Dex.NO_BUTTON) || screen.noted(key())) { done("small window, no button to tap, " + size); return; }
            float d = screen.density(), x = r.right - TvActivity.FULL_BUTTON * d, y = r.top + TvActivity.BAR * d / 2;
            if (!all.contains((int) x, (int) y) || x < r.left) { done("small window, its button is off the screen, " + size); return; }
            if (!screen.tap(x, y)) { done("small window, could not tap, " + size); return; }
            taps++;
            tapped = now;
            Report.app("small window, tapped the full screen button" + (missing > 0 ? " behind a message, " : ", ") + size);
            handler.postDelayed(this, SOON);
        }
    };
}
