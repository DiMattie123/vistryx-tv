// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import static dimattie123.vistryx.link.Language.t;

/** The licence of the apps themselves. The full text is in assets/licenses/app-license.txt of both apps, and in LICENSE. */
public final class AppLicense {
    public static final String NAME = "GNU General Public License v3.0 or later";

    public static String about() { return "© 2026 DiMattie123. " + t("licenses.releasedUnder", NAME); }

    /** The terms of the Apache licence end here; an empty template follows. We show our own licence in full, it asks for that itself. */
    public static boolean ends(String line) { return line.contains("APPENDIX: "); }

    private AppLicense() { }
}
