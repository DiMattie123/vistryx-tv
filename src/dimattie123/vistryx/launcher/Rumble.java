// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.os.Build;
import android.os.CombinedVibration;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.VibrationEffect;
import android.util.Log;
import android.view.InputDevice;
import android.view.InputEvent;

/** Laat de controller trillen. De tablet zelf trilt nooit mee. */
final class Rumble {
    static final int CLICK = 0, TYPE = 1, MOVE = 2, INTRO = 3;
    private static final int[] LENGTH = {45, 30, 22}, FORCE = {170, 110, 80};
    private static final float[] STRENGTH = {0, .5f, .75f, 1};

    /** De tests vervangen dit. */
    interface Motor {
        void play(long[] ms, int[] force);
        void stop();
    }

    static Motor motor = new Controller();
    private static int device = -1;

    private Rumble() {}

    /** Onthoudt welke controller je gebruikt, zodat enkel die trilt. */
    static void from(InputEvent e) { if (e.getDeviceId() > 0) device = e.getDeviceId(); }

    static void play(Store s, int kind) {
        if (!s.rumble(kind)) return;
        int f = force(s, FORCE[kind]);
        if (f > 0) motor.play(new long[] {LENGTH[kind]}, new int[] {f});
    }

    /** De sterkte van de bas in stappen van 60 ms, van 0 tot 9. */
    static void intro(Store s, String bass) {
        if (!s.rumble(INTRO) || s.rumbleStrength() == 0) return;
        long[] ms = new long[bass.length()];
        int[] force = new int[bass.length()];
        for (int i = 0; i < ms.length; i++) {
            ms[i] = 60;
            force[i] = force(s, (bass.charAt(i) - '0') * 28);
        }
        motor.play(ms, force);
    }

    static void test(Store s) {
        motor.play(new long[] {120, 90, 350}, new int[] {force(s, 150), 0, force(s, 255)});
    }

    static void stop() { motor.stop(); }

    private static int force(Store s, int f) {
        return Math.min(255, Math.round(f * STRENGTH[Math.max(0, Math.min(3, s.rumbleStrength()))]));
    }

    /** Is er een controller verbonden die zijn trilmotor aan Android doorgeeft? */
    static boolean available() { return find() != null; }

    private static InputDevice find() {
        InputDevice d = device > 0 ? InputDevice.getDevice(device) : null;
        if (d != null && vibrates(d)) return d;
        for (int id : InputDevice.getDeviceIds()) {
            d = InputDevice.getDevice(id);
            if (d != null && d.supportsSource(InputDevice.SOURCE_GAMEPAD) && vibrates(d)) return d;
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    private static boolean vibrates(InputDevice d) {
        return Build.VERSION.SDK_INT >= 31 ? d.getVibratorManager().getVibratorIds().length > 0 : d.getVibrator().hasVibrator();
    }

    private static final class Controller implements Motor {
        private Handler worker;

        /** Bluetooth mag het scherm nooit ophouden. */
        private void post(Runnable r) {
            if (worker == null) {
                HandlerThread t = new HandlerThread("trillen");
                t.start();
                worker = new Handler(t.getLooper());
            }
            worker.post(r);
        }

        @Override public void play(final long[] ms, final int[] force) {
            post(new Runnable() {
                @Override public void run() {
                    try {
                        InputDevice d = find();
                        if (d != null) vibrate(d, VibrationEffect.createWaveform(ms, force, -1));
                    } catch (RuntimeException e) {
                        Log.w("Vistryx", "Trillen mislukt", e);
                    }
                }
            });
        }

        @SuppressWarnings("deprecation")
        private static void vibrate(InputDevice d, VibrationEffect e) {
            if (Build.VERSION.SDK_INT < 31) { d.getVibrator().vibrate(e); return; }
            // Beide motoren in één keer: aparte opdrachten zouden elkaar afbreken.
            d.getVibratorManager().vibrate(CombinedVibration.createParallel(e));
        }

        @Override public void stop() {
            if (worker == null) return;
            post(new Runnable() {
                @SuppressWarnings("deprecation")
                @Override public void run() {
                    try {
                        InputDevice d = find();
                        if (d == null) return;
                        if (Build.VERSION.SDK_INT >= 31) d.getVibratorManager().cancel(); else d.getVibrator().cancel();
                    } catch (RuntimeException e) {
                        Log.w("Vistryx", "Trillen stoppen mislukt", e);
                    }
                }
            });
        }
    }
}
