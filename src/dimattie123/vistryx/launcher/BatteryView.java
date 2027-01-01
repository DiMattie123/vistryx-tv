// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/** Battery of the tablet next to the clock: how full it is, and a lightning bolt while the charger is plugged in. */
final class BatteryView extends View {
    private static final int LOW = 15;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path bolt = new Path();
    private final float u;
    private int level = -1;
    private boolean plugged;

    BatteryView(Context c, float u) {
        super(c);
        this.u = u;
        setVisibility(GONE);
    }

    /** level in percent, or -1 if the tablet doesn't say. */
    void set(int level, boolean plugged) {
        this.level = level;
        this.plugged = plugged;
        setVisibility(level < 0 ? GONE : VISIBLE);
        setContentDescription(t("battery.levelPrefix") + level + "%" + (plugged ? t("battery.chargerConnectedSuffix") : ""));
        requestLayout();
        invalidate();
    }

    private void text() {
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(14 * u);
    }

    @Override protected void onMeasure(int w, int h) {
        text();
        setMeasuredDimension((int) Math.ceil((14 + (plugged ? 12 : 0) + 27 + 6) * u + p.measureText(level + "%")), Math.round(24 * u));
    }

    @Override protected void onDraw(Canvas c) {
        float x = 14 * u, cy = getHeight() / 2f, w = 23 * u, h = 12 * u, top = cy - h / 2;
        int color = plugged ? 0xFF81C995 : level <= LOW ? 0xFFF28B82 : 0xFFF1F3F4;
        p.setColor(color);
        p.setStyle(Paint.Style.FILL);
        if (plugged) {
            float s = u * .62f;
            bolt.rewind();
            bolt.moveTo(x + 7 * s, cy - 10 * s);
            bolt.lineTo(x, cy + 2 * s);
            bolt.lineTo(x + 5 * s, cy + 2 * s);
            bolt.lineTo(x + 4 * s, cy + 10 * s);
            bolt.lineTo(x + 12 * s, cy - 3 * s);
            bolt.lineTo(x + 6.5f * s, cy - 3 * s);
            bolt.close();
            c.drawPath(bolt, p);
            x += 12 * u;
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f * u);
        c.drawRoundRect(x, top, x + w, top + h, 3 * u, 3 * u, p);
        p.setStyle(Paint.Style.FILL);
        c.drawRoundRect(x + w + 1.4f * u, cy - 2.5f * u, x + w + 3.2f * u, cy + 2.5f * u, u, u, p);
        float in = 2.4f * u, full = w - 2 * in;
        c.drawRoundRect(x + in, top + in, x + in + Math.max(1.5f * u, full * level / 100), top + h - in, 1.2f * u, 1.2f * u, p);
        text();
        p.setColor(0xFFF1F3F4);
        c.drawText(level + "%", x + 33 * u, cy - (p.ascent() + p.descent()) / 2, p);
    }
}
