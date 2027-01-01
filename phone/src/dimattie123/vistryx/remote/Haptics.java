// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/** Light vibration on touch: the same one Android uses for a key of the keyboard. Can be chosen in Settings. */
final class Haptics {
    static boolean on = true;

    private Haptics() {}

    static void tap(View v) { if (on) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); }

    static void hold(View v) { if (on) v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }

    /** For an ordinary button: you feel it as soon as you touch it, as when typing, and not only when you let go. */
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
