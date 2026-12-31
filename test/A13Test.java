// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.junit.Test;
import org.robolectric.annotation.Config;

/** Alles van TvTest op Android 13, zoals een Galaxy S20. */
@Config(sdk = 33, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class A13Test extends TvTest {
    /** De joystick in andere apps volgen kan pas vanaf Android 14. */
    @Override @Test @Config(sdk = 34) public void mouseAndKeyboardInOtherApps() { }
}
