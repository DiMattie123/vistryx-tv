// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.link;

import android.content.Context;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Het updatelog uit assets/updatelog.txt; beide apps hebben er een, met de nieuwste versie eerst. */
public final class History {
    public final String version, date;
    public final List<String> added = new ArrayList<String>(), changed = new ArrayList<String>();

    private History(String version, String date) {
        this.version = version;
        this.date = date;
    }

    public static List<History> read(Context c) {
        List<History> all = new ArrayList<History>();
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("updatelog.txt"), StandardCharsets.UTF_8));
            try {
                History h = null;
                for (String s; (s = r.readLine()) != null; ) {
                    if (s.startsWith("#") || s.isEmpty()) continue;
                    if (h != null && s.startsWith("+ ")) h.added.add(s.substring(2));
                    else if (h != null && s.startsWith("* ")) h.changed.add(s.substring(2));
                    else { String[] f = s.split(" \\| ", 2); all.add(h = new History(f[0], f[1])); }
                }
            } finally {
                r.close();
            }
        } catch (IOException e) {
            android.util.Log.w("DexTV", "Geen updatelog", e);
        }
        return all;
    }

    /** De datum in de taal van de app. */
    public String date() {
        if (Taal.index() == 0) return date;
        try {
            java.util.Date d = new java.text.SimpleDateFormat("d MMMM yyyy", new java.util.Locale("nl", "BE")).parse(date);
            return java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG, Taal.locale()).format(d);
        } catch (java.text.ParseException e) {
            return date;
        }
    }

    /** Alles onder elkaar, met kopjes. */
    public String text() {
        StringBuilder b = new StringBuilder();
        part(b, Taal.t("Nieuw"), added);
        part(b, Taal.t("Veranderd"), changed);
        return b.toString();
    }

    private static void part(StringBuilder b, String title, List<String> l) {
        if (l.isEmpty()) return;
        if (b.length() > 0) b.append("\n\n");
        b.append(title);
        for (String s : l) b.append("\n• ").append(Taal.t(s));
    }
}
