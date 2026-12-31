// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.robolectric.annotation.Config;

/** De afstandsbediening op Android 16, zoals een Galaxy S26. Vraagt Robolectric 4.16 (LIB in runtest.sh). */
@Config(sdk = 36, qualifiers = "nl-rBE-w411dp-h891dp-port-xxhdpi")
public class S26PhoneTest extends PhoneTest { }
