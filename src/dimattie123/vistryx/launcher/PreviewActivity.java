// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.pm.ActivityInfo;
import android.os.Bundle;

/** View the TV screen on the tablet itself, without DeX. */
public class PreviewActivity extends TvActivity {
    @Override protected void onCreate(Bundle b) {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        super.onCreate(b);
    }
    /** Only for the tests: behave like the real TV screen. */ static boolean asTv;
    @Override boolean isPreview() { return !asTv; }
}
