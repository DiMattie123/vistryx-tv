// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import static dimattie123.vistryx.link.Language.t;

/** De licentie van de apps zelf. De volledige tekst staat in assets/licenses/app-license.txt van beide apps, en in LICENSE. */
public final class AppLicense {
    public static final String NAME = "GNU General Public License v3.0 or later";

    public static String about() { return "© 2026 DiMattie123. " + t("Uitgebracht onder {0}. De broncode staat op GitHub.", NAME); }

    /** Hier stoppen de voorwaarden van de Apache-licentie; erna komt een leeg sjabloon. Onze eigen licentie tonen we helemaal, dat vraagt ze zelf. */
    public static boolean ends(String line) { return line.contains("APPENDIX: "); }

    private AppLicense() { }
}
