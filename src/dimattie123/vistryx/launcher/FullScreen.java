// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.os.Handler;
import android.os.OutcomeReceiver;
import android.os.SystemClock;

/**
 * Het nieuwe DeX opent ons in een venster, ook als we bij het openen om het volledige scherm vragen. Sinds Android 14
 * mag een app dat ook vragen zodra ze vooraan staat; dat doen we hier. Apart, want oudere toestellen kennen deze klassen niet.
 */
@TargetApi(34)
final class FullScreen implements OutcomeReceiver<Void, Throwable> {
    private static final int[] AGAIN = {300, 800, 1500};
    /** Zo lang wacht de opstartanimatie hooguit op het antwoord. */
    private static final int PATIENCE = 3500;

    private final TvActivity a;
    private final Handler handler;
    private int tries;
    private long since;
    private boolean busy;

    FullScreen(TvActivity a, Handler h) { this.a = a; handler = h; }

    /** Eén keer per keer dat we vooraan komen: maak je er daarna zelf een venster van, dan blijft het dat. */
    void ask() {
        if (busy || !a.isInMultiWindowMode()) return;
        busy = true;
        tries = 0;
        since = SystemClock.uptimeMillis();
        request.run();
    }

    boolean busy() { return busy && SystemClock.uptimeMillis() - since < PATIENCE; }

    void stop() { busy = false; handler.removeCallbacks(request); handler.removeCallbacks(settled); }

    private final Runnable request = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            if (!a.isInMultiWindowMode()) { settled.run(); return; }
            try { a.requestFullscreenMode(Activity.FULLSCREEN_MODE_REQUEST_ENTER, FullScreen.this); }
            catch (RuntimeException e) { onError(e); }
        }
    };

    /** Na het antwoord verandert het venster nog van grootte. */
    private final Runnable settled = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            busy = false;
            Report.log("full screen: " + (a.isInMultiWindowMode() ? "still a window" : "yes"));
            Report.window(a);
            if (!a.isInMultiWindowMode() || Dex.grown) return;
            // Dan maar een venster zo groot als het scherm.
            Dex.grown = Dex.windowed = true;
            Dex.openTv(a, Dex.display(a).getDisplayId());
        }
    };

    @Override public void onResult(Void v) {
        Report.log("full screen: allowed");
        handler.removeCallbacks(settled);
        handler.postDelayed(settled, 700);
    }

    @Override public void onError(Throwable e) {
        Report.log("full screen: refused, " + e.getMessage());
        if (!busy) return;
        if (tries < AGAIN.length) handler.postDelayed(request, AGAIN[tries++]); else settled.run();
    }
}
