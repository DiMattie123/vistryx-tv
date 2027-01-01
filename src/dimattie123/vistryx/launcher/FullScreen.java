// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.os.Handler;
import android.os.OutcomeReceiver;
import android.os.SystemClock;

/**
 * The new DeX opens us in a window, also if we ask for the full screen on opening. Since Android 14 an app may also ask
 * for that as soon as it is in front; we do that here. Separate, because older devices don't know these classes.
 *
 * An S26 (Android 17) never answers that. Then our service taps Samsung's own full screen button in our title bar, just
 * as you would do yourself. If that fails too, we open ourselves again, as big as the screen.
 */
@TargetApi(34)
final class FullScreen {
    private static final int REQUEST = 0, BUTTON = 1, GROW = 2, BARS = 3, AFRESH = 4;
    private static final int[][] WAYS = {{REQUEST, BUTTON, BUTTON, GROW}, {BUTTON, BUTTON, REQUEST, GROW}};
    /**
     * The old DeX: there the buttons of the title bar are elsewhere, so we never tap them. On a Tab S7 FE (Android 14),
     * a strip of 36 stayed black at the top with the first opening: the window was already full screen and as big as
     * the screen, but kept room for the title bar. The next opening was fine.
     */
    private static final int[] OLD = {BARS, REQUEST, GROW, AFRESH};
    private static final int[] AGAIN = {300, 800, 1500};
    /** The startup animation waits at most this long. */
    private static final int PATIENCE = 5000;
    /** For this long after opening, the window can still become small. */
    private static final int WATCH = 6000, LOOK = 250;
    /** This long we wait for an answer, and until another window has its size. */
    private static final int ANSWER = 600, CHANGE = 1200, OPENING = 200;
    /** This long we wait until the title bar reports itself; after that we tap where it should be. */
    private static final int BAR = 800;
    /** If our window closes this soon after the tap, there was another button there. */
    private static final int CLOSED = 2500;

    private final TvActivity a;
    private final Handler handler;
    private int[] ways;
    private int step, tries;
    private long since, asked, until, tapped = -CLOSED;
    private boolean busy, small, growing;
    /** The request we are waiting for now; a late answer to a previous one no longer counts. */
    private Object answer;

    FullScreen(TvActivity a, Handler h) { this.a = a; handler = h; }

    /** Once every time we come to the front: if you make it a window yourself afterwards, it stays one. */
    void ask() {
        if (busy) return;
        busy = true;
        small = growing = false;
        step = tries = 0;
        ways = !Can.newDex() ? OLD : WAYS[Dex.noted(a, Dex.SILENT) ? 1 : 0];
        since = SystemClock.uptimeMillis();
        look.run();
    }

    /** Are we really busy? Just watching holds nothing up. */
    boolean busy() { return busy && small && SystemClock.uptimeMillis() - asked < PATIENCE; }

    /** No longer in front. If we open ourselves again, that is part of it. */
    void stop() {
        if (busy && growing) return;
        if (busy && small) Report.full("stopped, no longer in front");
        end();
    }

    /** The window closed. */
    void closed() {
        if (SystemClock.uptimeMillis() - tapped < CLOSED) {
            Dex.note(a, Dex.NO_BUTTON);
            Report.full("the tap closed the window, never tapping again");
        }
        end();
    }

    private void end() {
        busy = growing = false;
        answer = null;
        handler.removeCallbacks(look);
        handler.removeCallbacks(next);
        handler.removeCallbacks(request);
        handler.removeCallbacks(settle);
        handler.removeCallbacks(noAnswer);
    }

    private void done(String how) {
        end();
        a.hideBars(); // a title bar that still appeared after opening
        Report.full(how);
        Report.window(a);
    }

    private final Runnable look = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            if (a.isInMultiWindowMode() || a.cut()) {
                if (!Can.newDex()) Report.log("full screen: not yet, multi-window " + a.isInMultiWindowMode() + ", " + a.sizeForReport());
                small = true;
                asked = SystemClock.uptimeMillis();
                // Android is still sliding the window open.
                handler.postDelayed(next, OPENING);
            } else if (SystemClock.uptimeMillis() - since < WATCH) handler.postDelayed(this, LOOK);
            else done("yes, from the start");
        }
    };

    private final Runnable next = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            if (whole()) return;
            if (step == ways.length) { done("still a window, " + a.sizeForReport()); return; }
            int way = ways[step++];
            if (way == BARS) {
                a.dropCaption();
                settle(CHANGE);
            } else if (way == REQUEST) {
                // Without a window there is nothing to ask.
                if (!Can.newDex() && !a.isInMultiWindowMode()) run(); else request.run();
            }
            else if (way == BUTTON) {
                if (a.titleBar() == 0 && SystemClock.uptimeMillis() - asked < BAR) { step--; handler.postDelayed(this, 100); return; }
                if (Dex.noted(a, Dex.NO_BUTTON) || !a.tapFullScreen()) { run(); return; }
                tapped = SystemClock.uptimeMillis();
                Report.log("full screen: tapped the button in the title bar, " + a.sizeForReport());
                settle(CHANGE);
            } else if (way == AFRESH) {
                // The title bar belongs to the window as it opened. If we build our screen again, it starts without one right away.
                if (Dex.grown || a.isInMultiWindowMode()) { run(); return; }
                Dex.grown = true;
                Report.log("full screen: building the screen again, " + a.sizeForReport());
                end();
                a.afresh();
            } else {
                if (Dex.grown || !Can.newDex() && !a.isInMultiWindowMode()) { run(); return; }
                Dex.grown = Dex.windowed = growing = true;
                Report.log("full screen: asking for a window as large as the screen, " + a.sizeForReport());
                Dex.openTv(a, Dex.display(a).getDisplayId());
                settle(CHANGE);
            }
        }
    };

    private boolean whole() {
        if (a.cut()) return false;
        if (!a.isInMultiWindowMode()) { Dex.windowed = false; done("yes"); return true; }
        if (a.coversScreen()) { done("window as large as the screen"); return true; }
        return false;
    }

    private void settle(int ms) {
        until = SystemClock.uptimeMillis() + ms;
        handler.postDelayed(settle, 100);
    }

    /** Checks whether the window became big in the meantime, and otherwise tries the next way. */
    private final Runnable settle = new Runnable() {
        @Override public void run() {
            if (!busy || whole()) return;
            if (SystemClock.uptimeMillis() < until) handler.postDelayed(this, 100);
            else { growing = false; next.run(); }
        }
    };

    private final Runnable request = new Runnable() {
        @Override public void run() {
            if (!busy || whole()) return;
            Report.log("full screen: asking, " + a.sizeForReport());
            final Object me = answer = new Object();
            handler.postDelayed(noAnswer, ANSWER);
            try {
                a.requestFullscreenMode(Activity.FULLSCREEN_MODE_REQUEST_ENTER, new OutcomeReceiver<Void, Throwable>() {
                    @Override public void onResult(Void v) { answered(me, null); }
                    @Override public void onError(Throwable e) { answered(me, e); }
                });
            } catch (RuntimeException e) { answered(me, e); }
        }
    };

    private void answered(Object to, Throwable e) {
        if (!busy || to != answer) return;
        answer = null;
        handler.removeCallbacks(noAnswer);
        Report.full(e == null ? "allowed" : "refused, " + e.getMessage());
        if (e == null) settle(CHANGE); // after the answer the window still changes size
        else if (tries < AGAIN.length) handler.postDelayed(request, AGAIN[tries++]);
        else next.run();
    }

    private final Runnable noAnswer = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            answer = null;
            Report.full("no answer");
            if (Can.newDex() && a.isInMultiWindowMode()) Dex.note(a, Dex.SILENT); // the button right away next time
            next.run();
        }
    };
}
