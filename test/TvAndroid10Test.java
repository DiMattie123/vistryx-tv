// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static org.junit.Assert.*;

import android.view.accessibility.AccessibilityEvent;
import org.junit.Test;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;

/** Everything of TvTest on Android 10, and what only works differently on older devices. */
@Config(sdk = 29, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class TvAndroid10Test extends TvAndroid12Test {
    /** Without "Appear on top" nothing breaks, and the phone hears that the pointer is not visible. */
    @Test @Config(shadows = TvTest.ShDex.class) public void withoutOverlay() throws Exception {
        ShadowSettings.setCanDrawOverlays(false); assertFalse(Can.layers(ctx)); assertFalse(Can.does(ctx), Can.does(ctx).contains("pointer"));
        dex = ShadowDisplayManager.addDisplay("w1920dp-h1080dp-land-mdpi"); DexHomeService s = service(); event(s, AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED, "t.chrome", "t.chrome.Main"); s.onDestroy(); dex = -1;
        String t = setup(); assertTrue(t, t.contains("Weergeven over andere apps") && t.contains("Toestemming geven")); ShadowSettings.setCanDrawOverlays(true); assertTrue(setup().contains("Weergeven over andere apps  ✓"));
    }
}
