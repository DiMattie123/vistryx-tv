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
 *
 * Op een S26 (Android 17) kwam daar nooit antwoord op, of het venster werd pas klein nadat wij gekeken hadden. Daarom kijken
 * we een tijdje mee, wachten we niet eindeloos op een antwoord, en proberen we daarna iets anders: vragen, een venster zo
 * groot als het scherm, en als laatste dubbel tikken op de titelbalk, zoals je zelf een venster vergroot.
 */
@TargetApi(34)
final class FullScreen {
    private static final int[] AGAIN = {300, 800, 1500};
    /** Zo lang wacht de opstartanimatie hooguit. */
    private static final int PATIENCE = 6000;
    /** Zo lang na het openen kan het venster nog klein worden. */
    private static final int WATCH = 6000, LOOK = 250;
    /** Zo lang wachten we op een antwoord, en tot een ander venster zijn maat heeft. */
    private static final int ANSWER = 1200, SETTLE = 700, CHANGE = 1200;

    private final TvActivity a;
    private final Handler handler;
    private int tries, silent;
    private long since, asked;
    private boolean busy, small;

    FullScreen(TvActivity a, Handler h) { this.a = a; handler = h; }

    /** Eén keer per keer dat we vooraan komen: maak je er daarna zelf een venster van, dan blijft het dat. */
    void ask() {
        if (busy) return;
        busy = true;
        small = false;
        tries = silent = 0;
        since = SystemClock.uptimeMillis();
        look.run();
    }

    /** Zijn we echt bezig? Enkel meekijken houdt niets op. */
    boolean busy() { return busy && small && SystemClock.uptimeMillis() - asked < PATIENCE; }

    void stop() {
        if (busy && small) Report.full("stopped, no longer in front");
        end();
    }

    private void end() {
        busy = false;
        handler.removeCallbacks(look);
        handler.removeCallbacks(request);
        handler.removeCallbacks(check);
        handler.removeCallbacks(noAnswer);
    }

    private void done(String how) {
        end();
        Report.full(how);
        Report.window(a);
    }

    private final Runnable look = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            if (a.isInMultiWindowMode()) {
                small = true;
                asked = SystemClock.uptimeMillis();
                request.run();
            } else if (SystemClock.uptimeMillis() - since < WATCH) handler.postDelayed(this, LOOK);
            else done("yes, from the start");
        }
    };

    private final Runnable request = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            if (!a.isInMultiWindowMode()) { check.run(); return; }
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

    /** Het verzoek waarop we nu wachten; een laat antwoord op een vorig telt niet meer. */
    private Object answer;

    private void answered(Object to, Throwable e) {
        if (!busy || to != answer) return;
        answer = null;
        handler.removeCallbacks(noAnswer);
        Report.full(e == null ? "allowed" : "refused, " + e.getMessage());
        // Na het antwoord verandert het venster nog van grootte.
        if (e == null) handler.postDelayed(check, SETTLE);
        else if (tries < AGAIN.length) handler.postDelayed(request, AGAIN[tries++]);
        else check.run();
    }

    private final Runnable noAnswer = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            answer = null;
            Report.full("no answer");
            if (a.isInMultiWindowMode() && silent++ == 0) request.run(); else check.run();
        }
    };

    /** Gelukt? Anders de volgende manier; elke manier hooguit een keer per start van DeX. */
    private final Runnable check = new Runnable() {
        @Override public void run() {
            if (!busy) return;
            if (!a.isInMultiWindowMode()) { Dex.windowed = false; done("yes"); return; }
            if (a.coversScreen()) { done("window as large as the screen"); return; }
            if (!Dex.grown) {
                Dex.grown = Dex.windowed = true;
                Report.log("full screen: asking for a window as large as the screen, " + a.sizeForReport());
                Dex.openTv(a, Dex.display(a).getDisplayId());
                handler.postDelayed(this, CHANGE);
                return;
            }
            if (!Dex.tapped && a.tapTitle()) {
                Dex.tapped = true;
                Report.log("full screen: double tap on the title bar, " + a.sizeForReport());
                handler.postDelayed(this, CHANGE);
                return;
            }
            done("still a window, " + a.sizeForReport());
        }
    };
}
