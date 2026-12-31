// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.graphics.Rect;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Het nieuwe DeX opent ook andere apps in een klein venster. Opende je er een vanuit VISTRYX TV, dan tikt de dienst op
 * Samsungs eigen knop voor volledig scherm in de titelbalk van die app, zoals bij ons eigen venster (zie FullScreen).
 * Dat gebeurt één keer per opening: maak je er daarna zelf een venster van, dan blijft het dat.
 */
final class AppWindow {
    /** Wat de dienst voor ons doet; apart zodat een test het kan nadoen. */
    interface Screen {
        /** Waar dit venster staat, met titelbalk; null als het er niet (meer) is, leeg als er iets voor ligt. */
        Rect place(int window);
        /**
         * Ligt er een melding van deze app zelf voor, zoals een privacyvraag, dan toont Android het venster erachter soms niet
         * meer. Geeft dan de plaats van dat venster volgens zijn titelbalk, leeg als die er niet bij staat, of null als deze app
         * niet vooraan is.
         */
        Rect behind(String app);
        /** Welke vensters er staan, zonder namen, voor het rapport. */
        String describe();
        Rect size();
        float density();
        boolean tap(float x, float y);
        boolean noted(String what);
        void note(String what);
        /** Er staat nu een venster van de app. */
        void appeared();
        /** We zijn klaar met deze app. Bedekt ze nu het hele scherm? */
        void finished(boolean large);
    }

    private static final int LOOK = 200, SOON = 100, CHANGE = 1500, CLOSED = 2500, PATIENCE = 20000, TAPS = 2, HIDDEN = 3, SLOW = 3000, NONE = Integer.MIN_VALUE;

    private final Screen screen;
    private final Handler handler;
    private boolean waiting;
    private String want, pkg;
    private int window = NONE, taps;
    private long since, until, tapped;
    /** Zo vaak na elkaar was het venster er niet. */
    private int missing;
    private boolean told;
    /** Waar het venster nu staat, en waar we het deze keer het laatst zagen. */
    private Rect last, seen;

    AppWindow(Screen s, Handler h) { screen = s; handler = h; }

    /** We openen nu deze app; null als we niet weten welke app het wordt. */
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

    /** Er kwam een scherm van een gewone app vooraan. Een app kan met een ander scherm beginnen, dus we volgen het laatste. */
    void opened(String app, int id, boolean real) {
        // Weten we niet welke app het wordt, dan tellen stukken van het systeem niet mee, zoals de vraag waarmee je wil openen.
        if (!waiting || (want == null ? !real : !want.equals(app))) return;
        boolean first = pkg == null;
        want = pkg = app;
        if (id == window) return;
        window = id;
        missing = 0;
        since = SystemClock.uptimeMillis();
        // Staat het bij de volgende blik nog op dezelfde plaats, dan kan de tik meteen: zo mis je zo weinig mogelijk van de app.
        last = screen.place(id);
        remember(last);
        if (first) screen.appeared();
        handler.removeCallbacks(look);
        handler.postDelayed(look, LOOK);
    }

    private void remember(Rect r) { if (r != null && !r.isEmpty()) seen = r; }

    /** Ons scherm of het bureaublad staat weer vooraan. */
    void left() {
        if (!waiting || pkg == null) return;
        // Verdween de app vlak na onze tik, dan stond daar bij die app een andere knop.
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
            // Weg of bedekt: een volgend scherm van de app meldt zich nog. Schuift het venster nog, dan wachten we tot het stilstaat.
            boolean steady = r != null && !r.isEmpty() && (r.equals(last) || r.contains(all));
            last = r;
            remember(r);
            missing = r == null ? missing + 1 : 0;
            if (missing >= HIDDEN && taps == 0) {
                Rect b = screen.behind(pkg);
                if (b != null && b.isEmpty()) b = seen;
                // Maar één keer: zonder het venster te zien weten we niet of een tweede tik het weer klein zou maken.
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
