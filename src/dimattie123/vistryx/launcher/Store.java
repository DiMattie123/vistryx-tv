// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import dimattie123.vistryx.link.Saved;
import java.util.ArrayList;
import java.util.List;

/** Saved preferences. Lists contain component names, separated by a new line. */
final class Store {
    static final String FAV = "fav", HIDDEN = "hidden", PHONE = "phoneApps";
    private final SharedPreferences p;
    /** What has to stay on this tablet: paired phones and everything around debugging. Is not included in a backup. */
    private final SharedPreferences own;

    Store(Context c) {
        p = c.getSharedPreferences("tv", Context.MODE_PRIVATE);
        own = Saved.open(c, "private", "geheim");
        Saved.rename(p, "tvwissel:", "tvSwitched:");
        Saved.rename(p, "tvtip:", "tvTipShown:");
        if (p.getString("sounds", "").equals("zacht")) sounds("soft");
    }

    boolean has(String key) { return p.contains(key); }

    List<String> list(String key) {
        List<String> out = new ArrayList<String>();
        for (String s : p.getString(key, "").split("\n")) if (!s.isEmpty()) out.add(s);
        return out;
    }

    void save(String key, List<String> v) { p.edit().putString(key, TextUtils.join("\n", v)).apply(); }

    /** The apps in the Apps tab on the phone: your own choice, or otherwise the Your apps row. */
    List<String> phoneApps() { return list(ownPhoneApps() ? PHONE : FAV); }
    boolean ownPhoneApps() { return has(PHONE); }
    /** null = follow the Your apps row again. */
    void phoneApps(List<String> v) { if (v == null) p.edit().remove(PHONE).apply(); else save(PHONE, v); }

    int number(String key) { return p.getInt(key, -1); }
    void number(String key, int v) { p.edit().putInt(key, v).apply(); }

    /** Margin around the image in percent, for TVs that cut off the edges. */
    int overscan() { return p.getInt("overscan", 0); }
    void overscan(int v) { p.edit().putInt("overscan", v).apply(); }

    boolean auto() { return p.getBoolean("auto", true); }
    void auto(boolean v) { p.edit().putBoolean("auto", v).apply(); }

    /** Also open automatically if DeX runs on the tablet screen itself. */
    boolean autoInternal() { return p.getBoolean("autoInternal", true); }
    void autoInternal(boolean v) { p.edit().putBoolean("autoInternal", v).apply(); }

    /** Left stick as a mouse; otherwise it works as arrows. */
    boolean joystickMouse() { return p.getBoolean("joystickMouse", false); }
    void joystickMouse(boolean v) { p.edit().putBoolean("joystickMouse", v).apply(); }

    /** Mouse sensitivity from 1 to 10. Up to 1.3 there were three speeds, we take those over. */
    int pointerSpeed() {
        int old = p.getInt("mouseSpeed", 1);
        return p.getInt("pointerSpeed", old == 0 ? 3 : old == 2 ? 8 : 5);
    }
    void pointerSpeed(int v) { p.edit().putInt("pointerSpeed", v).apply(); }

    /** How the mouse accelerates: 0 = even, 1 = normal, 2 = very precise with small movements. */
    int pointerCurve() { return p.getInt("pointerCurve", 1); }
    void pointerCurve(int v) { p.edit().putInt("pointerCurve", v).apply(); }

    int scrollSpeed() { return p.getInt("scrollSpeed", 5); }
    void scrollSpeed(int v) { p.edit().putInt("scrollSpeed", v).apply(); }

    boolean scrollInverted() { return p.getBoolean("scrollInverted", false); }
    void scrollInverted(boolean v) { p.edit().putBoolean("scrollInverted", v).apply(); }

    /** Right stick moves, left stick scrolls. */
    boolean sticksSwapped() { return p.getBoolean("sticksSwapped", false); }
    void sticksSwapped(boolean v) { p.edit().putBoolean("sticksSwapped", v).apply(); }

    /** Dead zone in percent, per stick as they are on the controller. */
    int deadZone(boolean right) { return p.getInt(right ? "deadRight" : "deadLeft", 18); }
    void deadZone(boolean right, int v) { p.edit().putInt(right ? "deadRight" : "deadLeft", v).apply(); }

    /** See Buttons. */
    int buttons() { return p.getInt("buttons", 0); }
    void buttons(int v) { p.edit().putInt("buttons", v).apply(); }
    String customButtons() { return p.getString("customButtons", ""); }
    void customButtons(String v) { p.edit().putString("customButtons", v).apply(); }

    /** 0 = off, 1 = soft, 2 = normal, 3 = strong. */
    int rumbleStrength() { return p.getInt("rumble", 2); }
    void rumbleStrength(int v) { p.edit().putInt("rumble", v).apply(); }
    boolean rumble(int kind) { return p.getBoolean("rumble" + kind, kind != Rumble.MOVE); }
    void rumble(int kind, boolean v) { p.edit().putBoolean("rumble" + kind, v).apply(); }

    /** Everything of the controller as after installation again; the choices per app stay. */
    void resetController() {
        SharedPreferences.Editor e = p.edit();
        for (String k : new String[] {"joystickMouse", "mouseSpeed", "pointerSpeed", "pointerCurve", "scrollSpeed",
            "scrollInverted", "sticksSwapped", "deadLeft", "deadRight", "buttons", "customButtons", "padKeyboard",
            "rumble", "rumble0", "rumble1", "rumble2", "rumble3"}) e.remove(k);
        e.apply();
    }

    /** Open the on-screen keyboard if you choose a text field with the controller. */
    boolean padKeyboard() { return p.getBoolean("padKeyboard", true); }
    void padKeyboard(boolean v) { p.edit().putBoolean("padKeyboard", v).apply(); }

    /** Own choice per app: 1 = joystick is mouse, 0 = ordinary controller, -1 = no choice. */
    int padChoice(String pkg) { return p.getInt("pad:" + pkg, -1); }
    void padChoice(String pkg, int v) { p.edit().putInt("pad:" + pkg, v).apply(); }

    /** If the app has its own TV screen, we open that, unless you turned it off. */
    boolean tvScreen(String pkg) { return p.getBoolean("tv:" + pkg, true); }
    void tvScreen(String pkg, boolean on) { p.edit().putBoolean("tv:" + pkg, on).putBoolean("tvSwitched:" + pkg, true).apply(); }
    /** True once after you switched to another screen. */
    boolean tvSwitched(String pkg) {
        if (!has("tvSwitched:" + pkg)) return false;
        p.edit().remove("tvSwitched:" + pkg).apply();
        return true;
    }
    /** True once per app, for the explanation if a TV screen closes again right away. */
    boolean tvHint(String pkg) {
        if (has("tvTipShown:" + pkg)) return false;
        p.edit().putBoolean("tvTipShown:" + pkg, true).apply();
        return true;
    }

    /** Kind of an app: what we recognised ourselves, unless you chose whether it belongs to streaming and music. */
    int kind(App a) {
        int v = p.getInt("media:" + a.id, -1);
        return v == 1 ? App.MEDIA : v == 0 && a.kind == App.MEDIA ? App.OTHER : a.kind;
    }
    void media(App a, boolean on) {
        SharedPreferences.Editor e = p.edit();
        // If it equals what we recognise ourselves, there is nothing to remember.
        if (on == (a.kind == App.MEDIA)) e.remove("media:" + a.id); else e.putInt("media:" + a.id, on ? 1 : 0);
        e.apply();
    }

    /** Forgets all choices about streaming and music. */
    void resetMedia() {
        SharedPreferences.Editor e = p.edit();
        for (String k : p.getAll().keySet()) if (k.startsWith("media:")) e.remove(k);
        e.apply();
    }

    /** Has the explanation about this test version already been read? */
    boolean noticeSeen() { return p.getBoolean("noticeSeen", false); }
    void noticeSeen(boolean v) { p.edit().putBoolean("noticeSeen", v).apply(); }

    /** Has the service ever run? Then an update turned it off, and not the user who still has to get to know it. */
    /** Did you choose the service? Until you choose something, what you did earlier applies. */
    boolean serviceWanted() { return p.getBoolean("serviceWanted", serviceSeen()); }
    void serviceWanted(boolean v) { p.edit().putBoolean("serviceWanted", v).apply(); }

    boolean serviceSeen() { return p.getBoolean("serviceSeen", false); }
    void serviceSeen(boolean v) { p.edit().putBoolean("serviceSeen", v).apply(); }

    /** See Theme: 0 = dark, 1 = light, 2 = like the tablet. */
    /** Which tiles: App.FLOW or App.ICON. */
    int tiles() { return p.getInt("tiles", App.FLOW); }
    void tiles(int v) { p.edit().putInt("tiles", v).apply(); }
    int theme() { return p.getInt("theme", Theme.DARK); }
    void theme(int v) { p.edit().putInt("theme", v).apply(); }

    int background() { return Background.valid(p.getInt("background", 1)); }
    void background(int v) { p.edit().putInt("background", v).apply(); }

    /** May backgrounds move? */
    boolean liveBackground() { return p.getBoolean("live", true); }
    void liveBackground(boolean v) { p.edit().putBoolean("live", v).apply(); }

    /** The "Still open" row on the home screen; the green dot on the tiles always stays. */
    boolean openRow() { return p.getBoolean("openRow", true); }
    void openRow(boolean v) { p.edit().putBoolean("openRow", v).apply(); }

    /** Another background every so many minutes? */
    boolean rotate() { return p.getBoolean("rotate", false); }
    void rotate(boolean v) { p.edit().putBoolean("rotate", v).apply(); }
    int rotateMinutes() { return p.getInt("rotateMinutes", 10); }
    void rotateMinutes(int v) { p.edit().putInt("rotateMinutes", v).apply(); }

    /** After a minute without input, only show the background and the time? */
    boolean rest() { return p.getBoolean("rest", true); }
    void rest(boolean v) { p.edit().putBoolean("rest", v).apply(); }

    /** File of the background sound, or empty for none; see Ambient. */
    String ambient() { return p.getString("ambient", ""); }
    void ambient(String v) { p.edit().putString("ambient", v).apply(); }
    /** Style of the sounds when operating, or empty = off. */
    String sounds() { return p.getString("sounds", ""); }
    void sounds(String v) { p.edit().putString("sounds", v).apply(); }
    int soundsStrength() { return p.getInt("soundsStrength", 7); }
    void soundsStrength(int v) { p.edit().putInt("soundsStrength", v).apply(); }

    int ambientStrength() { return p.getInt("ambientStrength", 7); }
    void ambientStrength(int v) { p.edit().putInt("ambientStrength", v).apply(); }

    /** Phone as a remote, and whether it may also show the screen. */
    boolean remote() { return p.getBoolean("remote", false); }
    void remote(boolean v) { p.edit().putBoolean("remote", v).apply(); }
    /** How a phone recognises this tablet, also if its address changes. */
    synchronized String tabletId() {
        String k = own.getString("tabletId", "");
        if (k.isEmpty()) { k = dimattie123.vistryx.link.Link.hex(dimattie123.vistryx.link.Link.random(8)); own.edit().putString("tabletId", k).apply(); }
        return k;
    }

    /** Paired phones: per line id, secret and name. */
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
    /** Without a secret (null), only the name of a phone that is already paired changes. */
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

    /** Startup animation: 0 = off, 1 = without sound, 2 = with sound. */
    int intro() { return p.getInt("intro", 2); }
    void intro(int v) { p.edit().putInt("intro", v).apply(); }

    /** The user closed VISTRYX TV; applies until DeX starts again. */
    /** The start of DeX for which our screen was already visible, see DexHomeService.session. */
    String dexSession() { return p.getString("dexSession", ""); }
    void dexSession(String v) { if (!v.equals(dexSession())) p.edit().putString("dexSession", v).apply(); }

    boolean paused() { return p.getBoolean("paused", false); }
    void paused(boolean v) { if (v != paused()) p.edit().putBoolean("paused", v).apply(); }
}
