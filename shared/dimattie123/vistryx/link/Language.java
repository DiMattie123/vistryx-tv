// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import android.content.Context;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The language of this app, separate from the language of the device. The code only holds keys, such as "battery.full".
 * assets/translations.txt has one line per key: the key, then the text in every language of CODES, separated by tabs.
 */
public final class Language {
    public static final String[] CODES = {"nl", "en", "fr", "es", "de"};
    /** Every language in its own name: that way you can always find it again. */
    public static final String[] NAMES = {"Nederlands", "English", "Français", "Español", "Deutsch"};
    private static final Locale[] LOCALES = {new Locale("nl", "BE"), Locale.UK, Locale.FRANCE, new Locale("es", "ES"), Locale.GERMANY};

    private static volatile int now;
    private static volatile Map<String, String> words = new HashMap<String, String>();
    private static boolean started;

    private Language() {}

    /** The order of the question the first time: English first. */
    public static final int[] ORDER = {1, 0, 2, 3, 4};

    /** Once per start of the app; after that, what set chose applies. Until you choose, it is English, even if your device is set to another language. */
    public static synchronized void start(Context c) {
        if (started) return;
        started = true;
        use(c, saved(c).getString("language", CODES[1]));
    }

    private static android.content.SharedPreferences saved(Context c) {
        android.content.SharedPreferences p = Saved.open(c, "language", "taal");
        Saved.rename(p, "taal", "language");
        return p;
    }

    /** Did you already choose a language, here or on your other device? */
    public static boolean chosen(Context c) { return saved(c).contains("language"); }

    public static synchronized void set(Context c, String code) {
        started = true;
        saved(c).edit().putString("language", code).apply();
        use(c, code);
    }

    private static void use(Context c, String code) {
        int n = Math.max(0, Arrays.asList(CODES).indexOf(code)), english = 2;
        Map<String, String> m = new HashMap<String, String>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("translations.txt"), "UTF-8"))) {
            for (String l = r.readLine(); l != null; l = r.readLine()) {
                String[] p = l.split("\t", -1);
                if (p.length == CODES.length + 1 && !l.startsWith("#")) m.put(p[0], (p[n + 1].isEmpty() ? p[english] : p[n + 1]).replace("\\n", "\n"));
            }
        } catch (IOException e) {
            Log.w("Vistryx", "No translations", e);
        }
        words = m;
        now = n;
    }

    public static int index() { return now; }
    public static String code() { return CODES[now]; }
    /** For dates, numbers and alphabetical order. */
    public static Locale locale() { return LOCALES[now]; }

    /** The text for this key in the chosen language. Something that is not a key, such as the button name "A", stays as it is. */
    public static String t(String key) {
        String s = key == null ? null : words.get(key);
        return s == null ? key : s;
    }

    /** Like t, with values in the place of {0} and {1}. */
    public static String t(String key, Object a) { return t(key).replace("{0}", String.valueOf(a)); }
    public static String t(String key, Object a, Object b) {
        String[] p = t(key).split("\\{0\\}", -1);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < p.length; i++) s.append(i == 0 ? "" : String.valueOf(a)).append(p[i].replace("{1}", String.valueOf(b)));
        return s.toString();
    }
}
