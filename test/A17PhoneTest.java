// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import org.robolectric.annotation.Config;

/** De afstandsbediening op Android 17, zoals een Galaxy S26. Vraagt Robolectric 4.18 (LIB in runtest.sh). */
@Config(sdk = 37, qualifiers = "nl-rBE-w411dp-h891dp-port-xxhdpi")
public class A17PhoneTest extends PhoneTest { }
