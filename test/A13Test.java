// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.junit.Test;
import org.robolectric.annotation.Config;

/** Everything of TvTest on Android 13, like a Galaxy S20. */
@Config(sdk = 33, qualifiers = "nl-rBE-w1920dp-h1080dp-land-mdpi")
public class A13Test extends TvTest {
    /** Following the joystick in other apps is only possible from Android 14 on. */
    @Override @Test @Config(sdk = 34) public void mouseAndKeyboardInOtherApps() { }
}
