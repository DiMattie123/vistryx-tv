// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.pm.ActivityInfo;
import android.os.Bundle;

/** Het tv-scherm bekijken op de tablet zelf, zonder DeX. */
public class PreviewActivity extends TvActivity {
    @Override protected void onCreate(Bundle b) {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        super.onCreate(b);
    }
    /** Enkel voor de tests: zich gedragen als het echte tv-scherm. */ static boolean asTv;
    @Override boolean isPreview() { return !asTv; }
}
