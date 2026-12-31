// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.junit.runner.*;
import org.junit.runner.manipulation.Filter;

/** One <klasse> <deel>/<aantal> of <naam,naam>: draait een deel van de tests, zodat ze naast elkaar kunnen lopen. */
public class One {
    public static void main(String[] a) throws Exception {
        final String w = a[1];
        Filter f = new Filter() {
            int n;
            public boolean shouldRun(Description d) {
                if (d.isSuite()) return true;
                String m = d.getMethodName();
                if (w.contains("/")) { String[] p = w.split("/"); return Math.floorMod(m.hashCode(), Integer.parseInt(p[1])) == Integer.parseInt(p[0]); }
                return ("," + w + ",").contains("," + m.replaceAll("\\[.*", "") + ",");
            }
            public String describe() { return w; }
        };
        Result r = new JUnitCore() {{ addListener(new org.junit.internal.TextListener(System.out)); }}.run(Request.aClass(Class.forName(a[0])).filterWith(f));
        System.exit(r.wasSuccessful() ? 0 : 1);
    }
}
