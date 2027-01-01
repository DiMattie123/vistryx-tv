// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;
import java.util.Set;

/**
 * Opens the files with saved settings. Up to beta-22 some files and settings had a Dutch name. Whoever updates from such
 * a version keeps everything, also the paired phones: the first time, the old values move to the new name. Keep this as
 * long as someone can still update from beta-22 or older, or put back a backup of it.
 */
public final class Saved {
    private Saved() {}

    /** The file with this name, with everything that was still in the file with the old name. */
    public static synchronized SharedPreferences open(Context c, String name, String old) {
        SharedPreferences now = c.getSharedPreferences(name, Context.MODE_PRIVATE), was = c.getSharedPreferences(old, Context.MODE_PRIVATE);
        Map<String, ?> all = was.getAll();
        if (all.isEmpty()) return now;
        SharedPreferences.Editor e = now.edit();
        for (Map.Entry<String, ?> x : all.entrySet()) if (!now.contains(x.getKey())) put(e, x.getKey(), x.getValue());
        // Only throw the old file away when the new one is really on the disk.
        if (e.commit()) c.deleteSharedPreferences(old);
        return now;
    }

    /** Gives a setting its new name, and every setting that starts with the old name if that ends in a colon. */
    public static synchronized void rename(SharedPreferences p, String old, String now) {
        if (!old.endsWith(":")) { if (p.contains(old)) move(p, old, now); return; }
        for (String k : p.getAll().keySet()) if (k.startsWith(old)) move(p, k, now + k.substring(old.length()));
    }

    private static void move(SharedPreferences p, String old, String now) {
        SharedPreferences.Editor e = p.edit();
        if (!p.contains(now)) put(e, now, p.getAll().get(old));
        e.remove(old).apply();
    }

    @SuppressWarnings("unchecked")
    private static void put(SharedPreferences.Editor e, String k, Object v) {
        if (v instanceof String) e.putString(k, (String) v);
        else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v);
        else if (v instanceof Integer) e.putInt(k, (Integer) v);
        else if (v instanceof Long) e.putLong(k, (Long) v);
        else if (v instanceof Float) e.putFloat(k, (Float) v);
        else if (v instanceof Set) e.putStringSet(k, (Set<String>) v);
    }
}
