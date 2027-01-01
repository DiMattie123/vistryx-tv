// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Lichte trilling bij het aanraken: dezelfde die Android voor een toets van het toetsenbord gebruikt. Te kiezen bij Instellingen. */
final class Haptics {
    static boolean on = true;

    private Haptics() {}

    static void tap(View v) { if (on) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }

    static void hold(View v) { if (on) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }

    /** Voor een gewone knop: voelbaar zodra je hem aanraakt, zoals bij typen, en niet pas bij het loslaten. */
    static void onDown(View b) {
        b.setHapticFeedbackEnabled(true);
        b.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) tap(v);
                return false;
            }
        });
    }
}
