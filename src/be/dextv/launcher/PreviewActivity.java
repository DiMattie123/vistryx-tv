// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import android.content.pm.ActivityInfo;
import android.os.Bundle;

/** Het tv-scherm bekijken op de tablet zelf, zonder DeX. */
public class PreviewActivity extends TvActivity {
    @Override protected void onCreate(Bundle b) {
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        super.onCreate(b);
    }
    @Override boolean isPreview() { return true; }
}
