// Gemaakt door DiMattie123 · © 2026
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
        Rect size();
        float density();
        boolean tap(float x, float y);
        boolean noted(String what);
        void note(String what);
    }

    private static final int LOOK = 200, CHANGE = 1500, CLOSED = 2500, PATIENCE = 20000, TAPS = 2, NONE = Integer.MIN_VALUE;

    private final Screen screen;
    private final Handler handler;
    private boolean waiting;
    private String want, pkg;
    private int window = NONE, taps;
    private long until, tapped;
    private Rect last;

    AppWindow(Screen s, Handler h) { screen = s; handler = h; }

    /** We openen nu deze app; null als we niet weten welke app het wordt. */
    void expect(String app) {
        stop();
        want = app;
        waiting = true;
        until = SystemClock.uptimeMillis() + PATIENCE;
    }

    void stop() {
        waiting = false;
        window = NONE;
        taps = 0;
        tapped = 0;
        last = null;
        pkg = null;
        handler.removeCallbacks(look);
    }

    /** Er kwam een scherm van een gewone app vooraan. Een app kan met een ander scherm beginnen, dus we volgen het laatste. */
    void opened(String app, int id, boolean real) {
        // Weten we niet welke app het wordt, dan tellen stukken van het systeem niet mee, zoals de vraag waarmee je wil openen.
        if (!waiting || (want == null ? !real : !want.equals(app))) return;
        want = pkg = app;
        if (id == window) return;
        window = id;
        last = null;
        handler.removeCallbacks(look);
        handler.postDelayed(look, LOOK);
    }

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

    private void done(String how) {
        stop();
        Report.app(how);
    }

    private final Runnable look = new Runnable() {
        @Override public void run() {
            if (!waiting) return;
            long now = SystemClock.uptimeMillis();
            if (now > until) { done("small window, gave up"); return; }
            Rect r = screen.place(window), all = screen.size();
            // Weg of bedekt: een volgend scherm van de app meldt zich nog. Schuift het venster nog, dan wachten we tot het stilstaat.
            boolean steady = r != null && !r.isEmpty() && r.equals(last);
            last = r;
            if (!steady) { handler.postDelayed(this, LOOK); return; }
            if (r.contains(all)) { done(taps > 0 ? "small window, now covers the whole screen" : "covers the whole screen"); return; }
            if (tapped > 0 && now - tapped < CHANGE) { handler.postDelayed(this, LOOK); return; }
            String size = "window " + r.width() + "x" + r.height() + " at " + r.left + "," + r.top;
            if (taps == TAPS) { done("still a small window after " + TAPS + " taps, " + size); return; }
            if (screen.noted(Dex.NO_BUTTON) || screen.noted(key())) { done("small window, no button to tap, " + size); return; }
            float d = screen.density(), x = r.right - TvActivity.FULL_BUTTON * d, y = r.top + TvActivity.BAR * d / 2;
            if (!all.contains((int) x, (int) y) || x < r.left) { done("small window, its button is off the screen, " + size); return; }
            if (!screen.tap(x, y)) { done("small window, could not tap, " + size); return; }
            taps++;
            tapped = now;
            Report.app("small window, tapped the full screen button, " + size);
            handler.postDelayed(this, LOOK);
        }
    };
}
