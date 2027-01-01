// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Takes a YouTube link from shared text. Both apps use this: the phone sends nothing else, and the tablet opens nothing else. */
public final class Video {
    private static final Pattern LINK = Pattern.compile("(?<![\\w/.@=&?%#:+-])(?:https?://)?((?:(?:www|m|music)\\.)?youtube\\.com|youtu\\.be)(/[\\w\\-./?=&%+~#:,]{1,500})(?![^\\s\"'<>)])",
            Pattern.CASE_INSENSITIVE);

    private Video() {}

    /** The link, always with https, or null if there is none. */
    public static String find(String text) {
        if (text == null || text.length() > 5000) return null;
        Matcher m = LINK.matcher(text);
        while (m.find()) {
            String host = m.group(1).toLowerCase(java.util.Locale.ROOT), path = m.group(2);
            // Only a video or playlist; other paths, such as /redirect, can lead to another site.
            if (path.matches(host.equals("youtu.be") ? "/[\\w-]+/?([?#].*)?" : "/(watch\\?.*|playlist\\?.*|(shorts|live)/[\\w-]+/?([?#].*)?)")) return "https://" + host + path;
        }
        return null;
    }
}
