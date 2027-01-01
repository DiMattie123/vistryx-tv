// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Moving the focus with arrows or a controller. The screen consists of lanes below each other; every lane remembers
 * where you were. More predictable than the built-in search for "nearest".
 */
final class Nav {
    static final class Lane {
        final List<View> views = new ArrayList<View>();
        /** Fixed columns: keep the same column when going up or down. */
        final boolean columns;
        int last;
        Lane(boolean columns) { this.columns = columns; }
    }

    final List<Lane> lanes = new ArrayList<Lane>();

    Lane lane(boolean columns) {
        Lane l = new Lane(columns);
        lanes.add(l);
        return l;
    }

    int laneOf(View v) {
        for (int i = 0; i < lanes.size(); i++) if (lanes.get(i).views.contains(v)) return i;
        return -1;
    }

    void remember(View v) {
        int l = laneOf(v);
        if (l >= 0) lanes.get(l).last = lanes.get(l).views.indexOf(v);
    }

    /** Returns the view the focus has to go to, or null if there is nothing in that direction. */
    View next(View from, int dx, int dy) {
        int l = laneOf(from);
        if (l < 0) return first();
        Lane cur = lanes.get(l);
        int i = cur.views.indexOf(from);
        if (dx != 0) {
            int n = i + dx;
            return n >= 0 && n < cur.views.size() ? cur.views.get(n) : null;
        }
        for (int n = l + dy; n >= 0 && n < lanes.size(); n += dy) {
            Lane to = lanes.get(n);
            if (to.views.isEmpty()) continue;
            int col = to.columns && cur.columns ? i : to.last;
            return to.views.get(Math.min(col, to.views.size() - 1));
        }
        return null;
    }

    /** First view below the top bar, otherwise the top bar itself. */
    View first() {
        for (int i = 1; i < lanes.size(); i++) {
            if (!lanes.get(i).views.isEmpty()) return lanes.get(i).views.get(0);
        }
        return lanes.isEmpty() || lanes.get(0).views.isEmpty() ? null : lanes.get(0).views.get(0);
    }
}
