// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

/** Translates the sticks and the D-pad of a controller into mouse movement, scrolling and arrows. */
final class Pad {
    interface Listener {
        /** Movement as a fraction of the screen width. */
        void pointer(float dx, float dy);
        /** Right stick, about -1 to 1 times the scroll speed; every 16 ms as long as it is deflected. */
        void scroll(float x, float y);
        void arrow(int dx, int dy);
        /** LT or RT as a button. */
        void trigger(int code, boolean down);
    }

    private static final int STEP = 16, FIRST = 420, REPEAT = 130;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Listener out;
    /** true: the left stick moves the mouse; false: the left stick works as arrows. */
    boolean stickIsMouse;
    private float speed = .45f, scrolling = 1, deadL = .18f, deadR = .18f; // speed: screen widths per second
    private int curve = 2;
    private boolean swap;
    private boolean lt, rt;
    /** Some controllers also report LT and RT as an ordinary button; then the axes don't count. */
    static boolean triggerKeys;
    private float lx, ly, rx, ry;
    private int hx, hy, ax, ay;
    private long nextArrow;
    private boolean running;

    Pad(Listener out) { this.out = out; }

    void configure(Store s) {
        speed = .45f * (float) Math.pow(1.2, s.pointerSpeed() - 5);
        curve = s.pointerCurve() + 1;
        scrolling = (float) Math.pow(1.2, s.scrollSpeed() - 5) * (s.scrollInverted() ? -1 : 1);
        swap = s.sticksSwapped();
        float l = s.deadZone(false) / 100f, r = s.deadZone(true) / 100f;
        deadL = swap ? r : l;
        deadR = swap ? l : r;
    }

    static boolean isStick(MotionEvent e) {
        return e.isFromSource(InputDevice.SOURCE_JOYSTICK) && e.getActionMasked() == MotionEvent.ACTION_MOVE;
    }

    void feed(MotionEvent e) {
        lt = trigger(lt, KeyEvent.KEYCODE_BUTTON_L2, e, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE);
        rt = trigger(rt, KeyEvent.KEYCODE_BUTTON_R2, e, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS);
        float x = e.getAxisValue(MotionEvent.AXIS_X), y = e.getAxisValue(MotionEvent.AXIS_Y),
            z = e.getAxisValue(MotionEvent.AXIS_Z), rz = e.getAxisValue(MotionEvent.AXIS_RZ);
        set(swap ? z : x, swap ? rz : y, swap ? x : z, swap ? y : rz,
            Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_X)), Math.round(e.getAxisValue(MotionEvent.AXIS_HAT_Y)));
    }

    private boolean trigger(boolean was, int code, MotionEvent e, int axis, int other) {
        if (triggerKeys) return false;
        float v = Math.max(e.getAxisValue(axis), e.getAxisValue(other));
        boolean on = v > (was ? .3f : .5f);
        if (on != was) out.trigger(code, on);
        return on;
    }

    /** Is someone really using the controller, or is a stick only deflected within its dead zone? */
    static boolean moved(MotionEvent e, Store s) {
        return deflection(e, false) > s.deadZone(false) || deflection(e, true) > s.deadZone(true)
                || Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_X)) > .5f || Math.abs(e.getAxisValue(MotionEvent.AXIS_HAT_Y)) > .5f
                || Math.max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE)) > .3f
                || Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)) > .3f;
    }

    /** Deflection of a stick in percent, to set the dead zone by. */
    static int deflection(MotionEvent e, boolean right) {
        return (int) Math.round(100 * Math.min(1, Math.hypot(e.getAxisValue(right ? MotionEvent.AXIS_Z : MotionEvent.AXIS_X),
                e.getAxisValue(right ? MotionEvent.AXIS_RZ : MotionEvent.AXIS_Y))));
    }

    /** Zero within the dead zone, and smoothly from 0 to 1 after that. */
    private static float live(float v, float dead) {
        float m = Math.abs(v);
        return m <= dead ? 0 : Math.signum(v) * Math.min(1, (m - dead) / (1 - dead));
    }

    void set(float lx, float ly, float rx, float ry, int hx, int hy) {
        this.lx = lx; this.ly = ly; this.rx = rx; this.ry = ry; this.hx = hx; this.hy = hy;
        if (!running && busy()) {
            running = true;
            tick.run();
        }
    }

    void stop() {
        lx = ly = rx = ry = 0;
        lt = rt = false;
        hx = hy = ax = ay = 0;
        running = false;
        handler.removeCallbacks(tick);
    }

    private boolean busy() {
        return Math.hypot(lx, ly) > deadL || Math.hypot(rx, ry) > deadR || hx != 0 || hy != 0;
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            int dx = hx, dy = hy;
            double m = Math.min(1, Math.hypot(lx, ly));
            if (stickIsMouse) {
                if (m > deadL) {
                    // With a curve: precise at a small deflection, fast at a full one.
                    double f = (m - deadL) / (1 - deadL);
                    double v = Math.pow(f, curve) * speed * STEP / 1000 / m;
                    out.pointer((float) (lx * v), (float) (ly * v));
                }
            } else if (dx == 0 && dy == 0 && m > Math.max(.55, deadL)) {
                if (Math.abs(lx) > Math.abs(ly)) dx = lx > 0 ? 1 : -1; else dy = ly > 0 ? 1 : -1;
            }
            float sx = live(rx, deadR), sy = live(ry, deadR);
            if (sx != 0 || sy != 0) out.scroll(sx * scrolling, sy * scrolling);
            if (dx != 0) dy = 0;
            long now = SystemClock.uptimeMillis();
            if (dx != ax || dy != ay) {
                ax = dx; ay = dy;
                if (dx != 0 || dy != 0) { nextArrow = now + FIRST; out.arrow(dx, dy); }
            } else if ((dx != 0 || dy != 0) && now >= nextArrow) {
                nextArrow = now + REPEAT;
                out.arrow(dx, dy);
            }
            running = busy();
            if (running) handler.postDelayed(this, STEP); else ax = ay = 0;
        }
    };
}
