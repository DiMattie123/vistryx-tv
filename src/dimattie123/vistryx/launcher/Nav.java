// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import android.view.View;
import java.util.ArrayList;
import java.util.List;

/**
 * Focusverplaatsing met pijltjes of controller. Het scherm bestaat uit banen onder elkaar;
 * elke baan onthoudt waar je was. Voorspelbaarder dan de ingebouwde zoektocht naar "dichtstbij".
 */
final class Nav {
    static final class Lane {
        final List<View> views = new ArrayList<View>();
        /** Vaste kolommen: bij omhoog of omlaag dezelfde kolom houden. */
        final boolean columns;
        int last;
        /** Een extraatje boven de rijen: je komt er enkel als je er zelf heen gaat. */
        boolean extra;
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

    /** Geeft de view waar de focus heen moet, of null als er in die richting niets is. */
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

    /** Eerste view onder de bovenbalk, anders de bovenbalk zelf. */
    View first() {
        for (int i = 1; i < lanes.size(); i++) {
            if (!lanes.get(i).views.isEmpty() && !lanes.get(i).extra) return lanes.get(i).views.get(0);
        }
        return lanes.isEmpty() || lanes.get(0).views.isEmpty() ? null : lanes.get(0).views.get(0);
    }
}
