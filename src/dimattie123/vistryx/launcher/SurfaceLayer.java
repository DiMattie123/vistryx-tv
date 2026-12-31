// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.accessibilityservice.AccessibilityService;
import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.View;

/**
 * Een laag boven de apps zonder venster, langs attachAccessibilityOverlayToDisplay van Android 14. Nodig als Android ons venster
 * weigert: het geeft een dienst enkel een sleutel voor schermen die het zag bijkomen of die er waren toen de dienst startte. Het
 * scherm van DeX blijft op een Tab S7 FE verborgen bestaan als DeX uit is, dus wie de dienst dan aanzet, krijgt die sleutel nooit.
 * De laag vangt niets op: tikken en de muis gaan er altijd doorheen.
 */
@TargetApi(34)
final class SurfaceLayer implements Choreographer.FrameCallback {
    /** Het stuk van Android zelf, apart omdat de tests op de computer geen echte beeldlagen hebben. */
    static class Pane {
        private SurfaceControl control;
        private Surface surface;

        void open(int w, int h) {
            control = new SurfaceControl.Builder().setName("VISTRYX TV").setBufferSize(w, h).setFormat(PixelFormat.TRANSLUCENT).build();
            surface = new Surface(control);
        }
        Canvas lock() { return surface.lockHardwareCanvas(); }
        void post(Canvas c) { surface.unlockCanvasAndPost(c); }
        void put(AccessibilityService s, int display, float x, float y, int order) {
            try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) { t.setLayer(control, order).setPosition(control, x, y).setVisibility(control, true).apply(); }
            s.attachAccessibilityOverlayToDisplay(display, control);
        }
        void at(float x, float y) { try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) { t.setPosition(control, x, y).apply(); } }
        void show(boolean on) { try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) { t.setVisibility(control, on).apply(); } }
        void close() {
            if (control == null) return;
            try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) { t.reparent(control, null).apply(); }
            if (surface != null) surface.release();
            control.release();
            control = null;
        }
    }

    private final View view;
    private Pane pane;
    private boolean shown = true;

    /** moves: opnieuw tekenen met elk beeld. De muispijl hoeft dat niet, die verschuift enkel. */
    SurfaceLayer(Pane p, AccessibilityService s, int display, View v, float x, float y, int w, int h, int order, boolean moves) {
        view = v;
        pane = p;
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        try {
            p.open(w, h);
            draw();
            p.put(s, display, x, y, order);
        } catch (RuntimeException e) {
            remove();
            throw e;
        }
        if (moves && OpeningView.moving) Choreographer.getInstance().postFrameCallback(this);
    }

    private void draw() {
        Canvas c = pane.lock();
        try {
            c.drawColor(0, PorterDuff.Mode.CLEAR);
            view.draw(c);
        } finally { pane.post(c); }
    }

    @Override public void doFrame(long now) {
        if (pane == null) return;
        try { draw(); }
        catch (RuntimeException e) { Report.log("layer: drawing stopped, " + e.getClass().getSimpleName()); return; }
        if (OpeningView.moving) Choreographer.getInstance().postFrameCallback(this);
    }

    void at(float x, float y) { if (pane != null) pane.at(x, y); }

    void show(boolean on) {
        if (pane == null || on == shown) return;
        shown = on;
        pane.show(on);
    }

    void remove() {
        if (pane == null) return;
        Choreographer.getInstance().removeFrameCallback(this);
        Pane p = pane;
        pane = null;
        p.close();
    }
}
