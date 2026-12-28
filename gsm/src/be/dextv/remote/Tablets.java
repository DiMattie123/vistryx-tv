// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import be.dextv.link.Link;
import java.util.ArrayList;
import java.util.List;

/** Wat de gsm onthoudt: wie hij zelf is en met welke tablets hij gekoppeld is. */
final class Tablets {
    static final class Tablet {
        final String id, name, host;
        final int port;
        /** Gedeeld geheim, of null als we nog niet gekoppeld zijn. */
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

    Tablets(Context c) { p = c.getSharedPreferences("remote", Context.MODE_PRIVATE); }

    synchronized String me() {
        String s = p.getString("me", "");
        if (s.isEmpty()) { s = Link.hex(Link.random(Link.ID)); p.edit().putString("me", s).apply(); }
        return s;
    }

    /** De laatst gebruikte eerst. */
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

    boolean tik() { return p.getBoolean("tik", true); }
    void tik(boolean v) { p.edit().putBoolean("tik", v).apply(); }
    // Schermmodus: dezelfde keuze als op de tablet. wish = hier veranderd, en de tablet weet het nog niet.
    boolean mirror() { return p.getBoolean("mirror", false); }
    boolean fast() { return p.getBoolean("fast", false); }
    boolean wish() { return p.getBoolean("wish", false); }
    void picture(boolean mirror, boolean fast, boolean wish) {
        p.edit().putBoolean("mirror", mirror).putBoolean("fast", fast).putBoolean("wish", wish).apply();
    }
    /** Hier een andere taal gekozen, en de tablet weet het nog niet. */
    boolean langWish() { return p.getBoolean("taalwens", false); }
    void langWish(boolean v) { p.edit().putBoolean("taalwens", v).apply(); }
    boolean volume() { return p.getBoolean("volume", true); }
    void volume(boolean v) { p.edit().putBoolean("volume", v).apply(); }
    int look() { return p.getInt("look", Look.DARK); }
    void look(int v) { p.edit().putInt("look", v).apply(); }

    /** Vanzelf verbinden bij het openen, tenzij je zelf naar de lijst ging. */
    boolean auto() { return p.getBoolean("auto", true); }
    void auto(boolean v) { p.edit().putBoolean("auto", v).apply(); }
}
