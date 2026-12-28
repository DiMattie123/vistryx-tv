// Gemaakt door DiMattie123 · © 2026
package dimattie123.tvlauncher.launcher;

import org.robolectric.annotation.Config;

/** Alles van TvTest op Android 17, zoals een Galaxy S26. Vraagt Robolectric 4.18 (LIB in runtest.sh). */
@Config(sdk = 37, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class A17Test extends TvTest {
    /** Zonder dit schuift de nabootsing van Android 17 de klok bij elk beeld zelf vooruit, en is een animatie voorbij (of eindeloos bezig) voor de test kan kijken. */
    @org.junit.Before public void frames() {
        org.robolectric.shadows.ShadowChoreographer.setPaused(true); org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(15));
    }
}
