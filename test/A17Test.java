// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.junit.Test;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;

/** Everything of TvTest on Android 17, like a Galaxy S26. Needs Robolectric 4.18 (LIB in runtest.sh). */
@Config(sdk = 37, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class A17Test extends TvTest {
    /** The imitation of Android 17 moves the clock forward itself with every frame. These animations are then over, or busy forever, before the test can look. */
    private static void realClock() { ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(15)); }
    @Override @Test public void updateProgress() throws Exception { realClock(); super.updateProgress(); }
    @Override @Test @Config(shadows = ShDex.class) public void volumeShowsOverApps() throws Exception { realClock(); super.volumeShowsOverApps(); }
    @Override @Test @Config(shadows = ShDex.class) public void wholeScreenWithoutAnswer() { realClock(); super.wholeScreenWithoutAnswer(); }
}
