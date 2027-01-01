// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Pointer for the joystick. */
final class CursorView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow = new Path();
    private final int size;
    /** The layer without a window that this pointer is in, or null. */
    SurfaceLayer on;

    int size() { return size; }

    CursorView(Context c, float u) {
        super(c);
        size = Math.round(26 * u);
        float s = size / 26f;
        float[] pts = {2, 2, 2, 20, 7, 15.5f, 10.2f, 23, 13.8f, 21.4f, 10.6f, 14.2f, 17, 13.6f};
        arrow.moveTo(pts[0] * s, pts[1] * s);
        for (int i = 2; i < pts.length; i += 2) arrow.lineTo(pts[i] * s, pts[i + 1] * s);
        arrow.close();
        p.setStrokeWidth(2f * s);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    void at(float x, float y) {
        float o = 2 * size / 26f; // the tip of the pointer
        setTranslationX(x - o);
        setTranslationY(y - o);
        if (on != null) on.at(x - o, y - o);
    }

    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(size, size); }

    @Override protected void onDraw(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF17191E);
        c.drawPath(arrow, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        c.drawPath(arrow, p);
    }
}
