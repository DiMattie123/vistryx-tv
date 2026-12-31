// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.junit.Test;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowChoreographer;

/** Alles van TvTest op Android 17, zoals een Galaxy S26. Vraagt Robolectric 4.18 (LIB in runtest.sh). */
@Config(sdk = 37, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class A17Test extends TvTest {
    /** De nabootsing van Android 17 schuift de klok bij elk beeld zelf vooruit. Deze animaties zijn dan voorbij, of eindeloos bezig, voor de test kan kijken. */
    private static void realClock() { ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(15)); }
    @Override @Test public void updateProgress() throws Exception { realClock(); super.updateProgress(); }
    @Override @Test @Config(shadows = ShDex.class) public void volumeShowsOverApps() throws Exception { realClock(); super.volumeShowsOverApps(); }
}
