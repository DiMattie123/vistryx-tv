// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.InputMethod;
import android.view.inputmethod.EditorInfo;

/** Laat ons typen in het gekozen veld zonder het gewone toetsenbord te vervangen (Android 13+). */
final class Typing extends InputMethod {
    interface Listener { void started(boolean restarting); void finished(); }

    private final Listener out;

    Typing(AccessibilityService s, Listener out) { super(s); this.out = out; }

    @Override public void onStartInput(EditorInfo e, boolean restarting) {
        super.onStartInput(e, restarting);
        out.started(restarting);
    }

    @Override public void onFinishInput() {
        super.onFinishInput();
        out.finished();
    }
}
