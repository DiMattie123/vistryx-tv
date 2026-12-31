// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.List;

/** Bewaarde voorkeuren. Lijsten bevatten componentnamen, gescheiden door een nieuwe regel. */
final class Store {
    static final String FAV = "fav", HIDDEN = "hidden", PHONE = "phoneApps";
    private final SharedPreferences p;
    /** Wat op deze tablet moet blijven: gekoppelde gsm's en alles rond foutopsporing. Gaat niet mee in een back-up. */
    private final SharedPreferences own;

    Store(Context c) {
        p = c.getSharedPreferences("tv", Context.MODE_PRIVATE);
        own = c.getSharedPreferences("geheim", Context.MODE_PRIVATE);
    }

    boolean has(String key) { return p.contains(key); }

    List<String> list(String key) {
        List<String> out = new ArrayList<String>();
        for (String s : p.getString(key, "").split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    void save(String key, List<String> v) { p.edit().putString(key, TextUtils.join("\n", v)).apply(); }

    /** De apps in het tabblad Apps op de gsm: je eigen keuze, of anders de rij Jouw apps. */
    List<String> phoneApps() { return list(ownPhoneApps() ? PHONE : FAV); }
    boolean ownPhoneApps() { return has(PHONE); }
    /** null = weer de rij Jouw apps volgen. */
    void phoneApps(List<String> v) { if (v == null) p.edit().remove(PHONE).apply(); else save(PHONE, v); }

    int number(String key) { return p.getInt(key, -1); }
    void number(String key, int v) { p.edit().putInt(key, v).apply(); }

    /** Marge rond het beeld in procent, voor tv's die de randen afsnijden. */
    int overscan() { return p.getInt("overscan", 0); }
    void overscan(int v) { p.edit().putInt("overscan", v).apply(); }

    boolean auto() { return p.getBoolean("auto", true); }
    void auto(boolean v) { p.edit().putBoolean("auto", v).apply(); }

    /** Ook automatisch openen als DeX op het tabletscherm zelf draait. */
    boolean autoInternal() { return p.getBoolean("autoInternal", true); }
    void autoInternal(boolean v) { p.edit().putBoolean("autoInternal", v).apply(); }

    /** Linkerstick als muis; anders werkt ze als pijltjes. */
    boolean joystickMouse() { return p.getBoolean("joystickMouse", false); }
    void joystickMouse(boolean v) { p.edit().putBoolean("joystickMouse", v).apply(); }

    /** Muisgevoeligheid van 1 tot 10. Tot 1.3 waren er drie snelheden, die nemen we over. */
    int pointerSpeed() {
        int old = p.getInt("mouseSpeed", 1);
        return p.getInt("pointerSpeed", old == 0 ? 3 : old == 2 ? 8 : 5);
    }
    void pointerSpeed(int v) { p.edit().putInt("pointerSpeed", v).apply(); }

    /** Hoe de muis versnelt: 0 = gelijkmatig, 1 = normaal, 2 = heel precies bij kleine bewegingen. */
    int pointerCurve() { return p.getInt("pointerCurve", 1); }
    void pointerCurve(int v) { p.edit().putInt("pointerCurve", v).apply(); }

    int scrollSpeed() { return p.getInt("scrollSpeed", 5); }
    void scrollSpeed(int v) { p.edit().putInt("scrollSpeed", v).apply(); }

    boolean scrollInverted() { return p.getBoolean("scrollInverted", false); }
    void scrollInverted(boolean v) { p.edit().putBoolean("scrollInverted", v).apply(); }

    /** Rechterstick beweegt, linkerstick scrolt. */
    boolean sticksSwapped() { return p.getBoolean("sticksSwapped", false); }
    void sticksSwapped(boolean v) { p.edit().putBoolean("sticksSwapped", v).apply(); }

    /** Dode zone in procent, per stick zoals ze op de controller zitten. */
    int deadZone(boolean right) { return p.getInt(right ? "deadRight" : "deadLeft", 18); }
    void deadZone(boolean right, int v) { p.edit().putInt(right ? "deadRight" : "deadLeft", v).apply(); }

    /** Zie Buttons. */
    int buttons() { return p.getInt("buttons", 0); }
    void buttons(int v) { p.edit().putInt("buttons", v).apply(); }
    String customButtons() { return p.getString("customButtons", ""); }
    void customButtons(String v) { p.edit().putString("customButtons", v).apply(); }

    /** 0 = uit, 1 = zacht, 2 = normaal, 3 = sterk. */
    int rumbleStrength() { return p.getInt("rumble", 2); }
    void rumbleStrength(int v) { p.edit().putInt("rumble", v).apply(); }
    boolean rumble(int kind) { return p.getBoolean("rumble" + kind, kind != Rumble.MOVE); }
    void rumble(int kind, boolean v) { p.edit().putBoolean("rumble" + kind, v).apply(); }

    /** Alles van de controller weer zoals bij de installatie; de keuzes per app blijven. */
    void resetController() {
        SharedPreferences.Editor e = p.edit();
        for (String k : new String[] {"joystickMouse", "mouseSpeed", "pointerSpeed", "pointerCurve", "scrollSpeed",
            "scrollInverted", "sticksSwapped", "deadLeft", "deadRight", "buttons", "customButtons", "padKeyboard",
            "rumble", "rumble0", "rumble1", "rumble2", "rumble3"}) e.remove(k);
        e.apply();
    }

    /** Schermtoetsenbord openen als je met de controller een tekstveld kiest. */
    boolean padKeyboard() { return p.getBoolean("padKeyboard", true); }
    void padKeyboard(boolean v) { p.edit().putBoolean("padKeyboard", v).apply(); }

    /** Eigen keuze per app: 1 = joystick is muis, 0 = gewone controller, -1 = geen keuze. */
    int padChoice(String pkg) { return p.getInt("pad:" + pkg, -1); }
    void padChoice(String pkg, int v) { p.edit().putInt("pad:" + pkg, v).apply(); }

    /** Heeft de app een eigen tv-scherm, dan openen we dat, tenzij je het uitzette. */
    boolean tvScreen(String pkg) { return p.getBoolean("tv:" + pkg, true); }
    void tvScreen(String pkg, boolean on) { p.edit().putBoolean("tv:" + pkg, on).putBoolean("tvwissel:" + pkg, true).apply(); }
    /** Eén keer waar nadat je van scherm wisselde. */
    boolean tvSwitched(String pkg) {
        if (!has("tvwissel:" + pkg)) return false;
        p.edit().remove("tvwissel:" + pkg).apply();
        return true;
    }
    /** Eén keer per app waar, voor de uitleg als een tv-scherm meteen weer dichtgaat. */
    boolean tvHint(String pkg) {
        if (has("tvtip:" + pkg)) return false;
        p.edit().putBoolean("tvtip:" + pkg, true).apply();
        return true;
    }

    /** Soort van een app: wat we zelf herkenden, tenzij je koos of ze bij streaming en muziek hoort. */
    int kind(App a) {
        int v = p.getInt("media:" + a.id, -1);
        return v == 1 ? App.MEDIA : v == 0 && a.kind == App.MEDIA ? App.OTHER : a.kind;
    }
    void media(App a, boolean on) {
        SharedPreferences.Editor e = p.edit();
        // Gelijk aan wat we zelf herkennen, dan is er niets te onthouden.
        if (on == (a.kind == App.MEDIA)) e.remove("media:" + a.id); else e.putInt("media:" + a.id, on ? 1 : 0);
        e.apply();
    }

    /** Vergeet alle keuzes over streaming en muziek. */
    void resetMedia() {
        SharedPreferences.Editor e = p.edit();
        for (String k : p.getAll().keySet()) if (k.startsWith("media:")) e.remove(k);
        e.apply();
    }

    /** Is de uitleg over deze testversie al gelezen? */
    boolean noticeSeen() { return p.getBoolean("noticeSeen", false); }
    void noticeSeen(boolean v) { p.edit().putBoolean("noticeSeen", v).apply(); }

    /** Heeft de dienst ooit gedraaid? Dan zette een update ze uit, en niet de gebruiker die ze nog moet leren kennen. */
    /** Koos je voor de dienst? Tot je iets kiest, geldt wat je vroeger deed. */
    boolean serviceWanted() { return p.getBoolean("serviceWanted", serviceSeen()); }
    void serviceWanted(boolean v) { p.edit().putBoolean("serviceWanted", v).apply(); }

    boolean serviceSeen() { return p.getBoolean("serviceSeen", false); }
    void serviceSeen(boolean v) { p.edit().putBoolean("serviceSeen", v).apply(); }

    /** Zie Theme: 0 = donker, 1 = licht, 2 = zoals de tablet. */
    /** Welke tegels: App.FLOW of App.ICON. */
    int tiles() { return p.getInt("tiles", App.FLOW); }
    void tiles(int v) { p.edit().putInt("tiles", v).apply(); }
    int theme() { return p.getInt("theme", Theme.DARK); }
    void theme(int v) { p.edit().putInt("theme", v).apply(); }

    int background() { return Background.valid(p.getInt("background", 1)); }
    void background(int v) { p.edit().putInt("background", v).apply(); }

    /** Mogen achtergronden bewegen? */
    boolean liveBackground() { return p.getBoolean("live", true); }
    void liveBackground(boolean v) { p.edit().putBoolean("live", v).apply(); }

    /** De rij "Nog open" op het startscherm; het groene bolletje op de tegels blijft altijd. */
    boolean openRow() { return p.getBoolean("openRow", true); }
    void openRow(boolean v) { p.edit().putBoolean("openRow", v).apply(); }

    /** Om de zoveel minuten een andere achtergrond? */
    boolean rotate() { return p.getBoolean("rotate", false); }
    void rotate(boolean v) { p.edit().putBoolean("rotate", v).apply(); }
    int rotateMinutes() { return p.getInt("rotateMinutes", 10); }
    void rotateMinutes(int v) { p.edit().putInt("rotateMinutes", v).apply(); }

    /** Na een minuut zonder invoer enkel de achtergrond en de tijd tonen? */
    boolean rest() { return p.getBoolean("rest", true); }
    void rest(boolean v) { p.edit().putBoolean("rest", v).apply(); }

    /** Bestand van het achtergrondgeluid, of leeg voor geen; zie Ambient. */
    String ambient() { return p.getString("ambient", ""); }
    void ambient(String v) { p.edit().putString("ambient", v).apply(); }
    /** Stijl van de geluiden bij het bedienen, of leeg = uit. */
    String sounds() { return p.getString("sounds", ""); }
    void sounds(String v) { p.edit().putString("sounds", v).apply(); }
    int soundsStrength() { return p.getInt("soundsStrength", 7); }
    void soundsStrength(int v) { p.edit().putInt("soundsStrength", v).apply(); }

    int ambientStrength() { return p.getInt("ambientStrength", 7); }
    void ambientStrength(int v) { p.edit().putInt("ambientStrength", v).apply(); }

    /** Gsm als afstandsbediening, en of die ook het scherm mag tonen. */
    boolean remote() { return p.getBoolean("remote", false); }
    void remote(boolean v) { p.edit().putBoolean("remote", v).apply(); }
    /** Waaraan een gsm deze tablet herkent, ook als zijn adres verandert. */
    synchronized String tabletId() {
        String k = own.getString("tabletId", "");
        if (k.isEmpty()) { k = dimattie123.vistryx.link.Link.hex(dimattie123.vistryx.link.Link.random(8)); own.edit().putString("tabletId", k).apply(); }
        return k;
    }

    /** Gekoppelde gsm's: per regel id, geheim en naam. */
    List<String[]> phones() {
        List<String[]> out = new ArrayList<String[]>();
        for (String s : own.getString("phones", "").split("\n")) {
            String[] f = s.split(" ", 3);
            if (f.length == 3) out.add(f);
        }
        return out;
    }
    byte[] phoneSecret(String id) {
        for (String[] f : phones()) if (f[0].equals(id)) return dimattie123.vistryx.link.Link.bytes(f[1]);
        return null;
    }
    /** Zonder geheim (null) verandert enkel de naam van een gsm die al gekoppeld is. */
    void savePhone(String id, String secret, String name) {
        List<String> l = new ArrayList<String>();
        for (String[] f : phones()) {
            if (!f[0].equals(id)) l.add(f[0] + " " + f[1] + " " + f[2]); else if (secret == null) secret = f[1];
        }
        if (secret != null) l.add(id + " " + secret + " " + name);
        own.edit().putString("phones", TextUtils.join("\n", l)).apply();
    }
    void removePhone(String id) {
        List<String> l = new ArrayList<String>();
        for (String[] f : phones()) if (!f[0].equals(id)) l.add(f[0] + " " + f[1] + " " + f[2]);
        own.edit().putString("phones", TextUtils.join("\n", l)).apply();
    }

    /** Opstartanimatie: 0 = uit, 1 = zonder geluid, 2 = met geluid. */
    int intro() { return p.getInt("intro", 2); }
    void intro(int v) { p.edit().putInt("intro", v).apply(); }

    /** Gebruiker sloot VISTRYX TV af; geldt tot DeX opnieuw start. */
    /** De start van DeX waarvoor ons scherm al te zien was, zie DexHomeService.session. */
    String dexSession() { return p.getString("dexSession", ""); }
    void dexSession(String v) { if (!v.equals(dexSession())) p.edit().putString("dexSession", v).apply(); }

    boolean paused() { return p.getBoolean("paused", false); }
    void paused(boolean v) { if (v != paused()) p.edit().putBoolean("paused", v).apply(); }
}
