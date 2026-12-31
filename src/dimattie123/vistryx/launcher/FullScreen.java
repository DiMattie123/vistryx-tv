// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.os.Handler;
import android.os.OutcomeReceiver;
import android.os.SystemClock;

/**
 * Het nieuwe DeX opent ons in een venster, ook als we bij het openen om het volledige scherm vragen. Sinds Android 14
 * mag een app dat ook vragen zodra ze vooraan staat; dat doen we hier. Apart, want oudere toestellen kennen deze klassen niet.
 *
 * Een S26 (Android 17) antwoordt daar nooit op. Dan tikt onze dienst op Samsungs eigen knop voor volledig scherm in onze
 * titelbalk, net zoals je dat zelf zou doen. Lukt ook dat niet, dan openen we ons opnieuw, zo groot als het scherm.
 */
@TargetApi(34)
final class FullScreen {
    private static final int REQUEST = 0, BUTTON = 1, GROW = 2, BARS = 3, AFRESH = 4;
    private static final int[][] WAYS = {{REQUEST, BUTTON, BUTTON, GROW}, {BUTTON, BUTTON, REQUEST, GROW}};
    /**
     * Het oude DeX: daar staan de knoppen van de titelbalk elders, dus tikken we er nooit op. Op een Tab S7 FE (Android 14)
     * bleef bij de eerste opening bovenaan een strook van 36 zwart: het venster was al volledig scherm en even groot als het
     * scherm, maar hield plaats vrij voor de titelbalk. Een volgende opening was wel goed.
     */
    private static final int[] OLD = {BARS, REQUEST, GROW, AFRESH};
    private static final int[] AGAIN = {300, 800, 1500};
    /** Zo lang wacht de opstartanimatie hooguit. */
    private static final int PATIENCE = 5000;
    /** Zo lang na het openen kan het venster nog klein worden. */
    private static final int WATCH = 6000, LOOK = 250;
    /** Zo lang wachten we op een antwoord, en tot een ander venster zijn maat heeft. */
    private static final int ANSWER = 600, CHANGE = 1200, OPENING = 200;
    /** Zo lang wachten we tot de titelbalk zich meldt; daarna tikken we waar ze hoort te staan. */
    private static final int BAR = 800;
    /** Sluit ons venster zo kort na de tik, dan stond daar een andere knop. */
    private static final int CLOSED = 2500;

    private final TvActivity a;
    private final Handler handler;
    private int[] ways;
    private int step, tries;
    private long since, asked, until, tapped = -CLOSED;
    private boolean busy, small, growing;
    /** Het verzoek waarop we nu wachten; een laat antwoord op een vorig telt niet meer. */
    private Object answer;

    FullScreen(TvActivity a, Handler h) { this.a = a; handler = h; }

    /** Eén keer per keer dat we vooraan komen: maak je er daarna zelf een venster van, dan blijft het dat. */
    void ask() {
        if (busy) return;
        busy = true;
        small = growing = false;
        step = tries = 0;
        ways = !Can.newDex() ? OLD : WAYS[Dex.noted(a, Dex.SILENT) ? 1 : 0];
        since = SystemClock.uptimeMillis();
        look.run();
    }

    /** Zijn we echt bezig? Enkel meekijken houdt niets op. */
    boolean busy() { return busy && small && SystemClock.uptimeMillis() - asked < PATIENCE; }

    /** Niet meer vooraan. Openen we onszelf opnieuw, dan hoort dat erbij. */
    void stop() {
        if (busy && growing) return;
        if (busy && small) Report.full("stopped, no longer in front");
        end();
    }

    /** Het venster ging dicht. */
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
        a.hideBars(); // een titelbalk die na het openen nog verscheen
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
                // Android laat het venster nog openschuiven.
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
                // Zonder venster valt er niets te vragen.
                if (!Can.newDex() && !a.isInMultiWindowMode()) run(); else request.run();
            }
            else if (way == BUTTON) {
                if (a.titleBar() == 0 && SystemClock.uptimeMillis() - asked < BAR) { step--; handler.postDelayed(this, 100); return; }
                if (Dex.noted(a, Dex.NO_BUTTON) || !a.tapFullScreen()) { run(); return; }
                tapped = SystemClock.uptimeMillis();
                Report.log("full screen: tapped the button in the title bar, " + a.sizeForReport());
                settle(CHANGE);
            } else if (way == AFRESH) {
                // De titelbalk hoort bij het venster zoals het openging. Bouwen we ons scherm opnieuw op, dan begint het meteen zonder.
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

    /** Kijkt of het venster intussen groot werd, en probeert anders de volgende manier. */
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
        if (e == null) settle(CHANGE); // na het antwoord verandert het venster nog van grootte
        else if (tries < AGAIN.length) handler.postDelayed(request, AGAIN[tries++]);
        else next.run();
    }

    private final Runnable noAnswer = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            answer = null;
            Report.full("no answer");
            if (Can.newDex() && a.isInMultiWindowMode()) Dex.note(a, Dex.SILENT); // de volgende keer meteen de knop
            next.run();
        }
    };
}
