// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Haalt een YouTube-link uit gedeelde tekst. Beide apps gebruiken dit: de gsm stuurt niets anders, en de tablet opent niets anders. */
public final class Video {
    private static final Pattern LINK = Pattern.compile("(?<![\\w/.@=&?%#:+-])(?:https?://)?((?:(?:www|m|music)\\.)?youtube\\.com|youtu\\.be)(/[\\w\\-./?=&%+~#:,]{1,500})(?![^\\s\"'<>)])",
            Pattern.CASE_INSENSITIVE);

    private Video() {}

    /** De link, altijd met https, of null als er geen in staat. */
    public static String find(String text) {
        if (text == null || text.length() > 5000) return null;
        Matcher m = LINK.matcher(text);
        while (m.find()) {
            String host = m.group(1).toLowerCase(java.util.Locale.ROOT), path = m.group(2);
            // Enkel een video of afspeellijst; andere paden, zoals /redirect, kunnen naar een andere site leiden.
            if (path.matches(host.equals("youtu.be") ? "/[\\w-]+/?([?#].*)?" : "/(watch\\?.*|playlist\\?.*|(shorts|live)/[\\w-]+/?([?#].*)?)")) return "https://" + host + path;
        }
        return null;
    }
}
