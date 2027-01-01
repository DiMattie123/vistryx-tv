// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import dimattie123.vistryx.link.Link;
import dimattie123.vistryx.link.Saved;
import java.util.ArrayList;
import java.util.List;

/** What the phone remembers: who it is itself and which tablets it is paired with. */
final class Tablets {
    static final class Tablet {
        final String id, name, host;
        final int port;
        /** Shared secret, or null if we are not paired yet. */
        final byte[] secret;

        Tablet(String id, String name, String host, int port, byte[] secret) {
            this.id = id;
            this.name = name;
            this.host = host;
            this.port = port;
            this.secret = secret;
        }
        Tablet at(String host, int port) { return new Tablet(id, name, host, port, secret); }
        Tablet with(byte[] secret) { return new Tablet(id, name, host, port, secret); }
    }

    private final SharedPreferences p;

    Tablets(Context c) {
        p = c.getSharedPreferences("remote", Context.MODE_PRIVATE);
        Saved.rename(p, "tik", "vibrate");
        Saved.rename(p, "taalwens", "langWish");
    }

    synchronized String me() {
        String s = p.getString("me", "");
        if (s.isEmpty()) { s = Link.hex(Link.random(Link.ID)); p.edit().putString("me", s).apply(); }
        return s;
    }

    /** The last one used comes first. */
    synchronized List<Tablet> all() {
        List<Tablet> out = new ArrayList<Tablet>();
        for (String s : p.getString("tablets", "").split("\n")) {
            String[] f = s.split(" ", 5);
            if (f.length == 5) out.add(new Tablet(f[0], f[4], f[1], Integer.parseInt(f[2]), Link.bytes(f[3])));
        }
        return out;
    }

    Tablet find(String id) {
        for (Tablet t : all()) if (t.id.equals(id)) return t;
        return null;
    }

    synchronized void save(Tablet t) { put(t, t.id); }
    synchronized void forget(String id) { put(null, id); }

    private void put(Tablet t, String id) {
        List<String> l = new ArrayList<String>();
        if (t != null) l.add(t.id + " " + t.host + " " + t.port + " " + Link.hex(t.secret) + " " + t.name);
        for (Tablet o : all()) if (!o.id.equals(id)) l.add(o.id + " " + o.host + " " + o.port + " " + Link.hex(o.secret) + " " + o.name);
        p.edit().putString("tablets", TextUtils.join("\n", l)).apply();
    }

    boolean vibrate() { return p.getBoolean("vibrate", true); }
    void vibrate(boolean v) { p.edit().putBoolean("vibrate", v).apply(); }
    /** Another language was chosen here, and the tablet doesn't know yet. */
    boolean langWish() { return p.getBoolean("langWish", false); }
    void langWish(boolean v) { p.edit().putBoolean("langWish", v).apply(); }
    boolean volume() { return p.getBoolean("volume", true); }
    void volume(boolean v) { p.edit().putBoolean("volume", v).apply(); }
    int look() { return p.getInt("look", Look.DARK); }
    void look(int v) { p.edit().putInt("look", v).apply(); }

    /** Connect automatically on opening, unless you went to the list yourself. */
    boolean auto() { return p.getBoolean("auto", true); }
    void auto(boolean v) { p.edit().putBoolean("auto", v).apply(); }
}
