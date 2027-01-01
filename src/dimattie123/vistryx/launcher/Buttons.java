// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.view.KeyEvent;

/** Welke controllerknop wat doet: een kant-en-klare of een eigen indeling. De Xbox-knop ligt vast. */
final class Buttons {
    static final int NONE = 0, OPEN = 1, BACK = 2, SEARCH = 3, OPTIONS = 4, SETTINGS = 5, PREV_TAB = 6, NEXT_TAB = 7,
            KEYBOARD = 8, VOLUME_DOWN = 9, VOLUME_UP = 10, MUTE = 11, PLAY = 12, TRACK_BACK = 13, TRACK_NEXT = 14, MOUSE = 15;
    static final String[] ACTIONS = {"controller.action.nothing", "controller.action.openOrClick", "common.back", "common.search", "controller.action.appOptions", "common.settings",
        "controller.action.previousTab", "controller.action.nextTab", "common.onScreenKeyboard", "controller.action.volumeDown", "controller.action.volumeUp", "common.mute",
        "common.playPause", "controller.action.previousTrack", "controller.action.nextTrack", "controller.action.toggleJoystickMouse"};

    static final int[] CODES = {KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_X,
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L2,
        KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START,
        KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR};
    static final String[] LABELS = {"A", "B", "X", "Y", "controller.button.lb", "controller.button.rb", "controller.button.lt", "controller.button.rt", "controller.button.view", "controller.button.menu",
        "controller.button.leftStick", "controller.button.rightStick"};
    private static final String[] SHORT = {"A", "B", "X", "Y", "LB", "RB", "LT", "RT", "View", "Menu", "L3", "R3"};

    /** Zelfde volgorde als CODES. */
    private static final int[][] PRESETS = {
        {OPEN, BACK, SEARCH, OPTIONS, PREV_TAB, NEXT_TAB, VOLUME_DOWN, VOLUME_UP, KEYBOARD, SETTINGS, NONE, NONE},
        {BACK, OPEN, OPTIONS, SEARCH, PREV_TAB, NEXT_TAB, VOLUME_DOWN, VOLUME_UP, KEYBOARD, SETTINGS, NONE, NONE},
        {OPEN, BACK, PLAY, MUTE, TRACK_BACK, TRACK_NEXT, VOLUME_DOWN, VOLUME_UP, SEARCH, SETTINGS, MOUSE, OPTIONS},
        {OPEN, BACK, SEARCH, OPTIONS, OPEN, NEXT_TAB, BACK, VOLUME_UP, SETTINGS, SETTINGS, OPTIONS, NONE},
    };
    static final String[] NAMES = {"controller.layout.xbox", "controller.layout.swapped", "controller.layout.media", "controller.layout.oneHanded", "controller.layout.custom"};
    static final String[] ABOUT = {"controller.layout.xboxAbout", "controller.layout.swappedAbout",
        "controller.layout.mediaAbout", "controller.layout.oneHandedAbout",
        "controller.layout.customAbout"};
    static final int CUSTOM = PRESETS.length;

    private final int[] map;

    private Buttons(int[] map) { this.map = map; }

    static Buttons of(Store s) {
        int n = s.buttons();
        return new Buttons(n >= 0 && n < CUSTOM ? PRESETS[n] : custom(s));
    }

    private static int[] custom(Store s) {
        String[] t = s.customButtons().split(",");
        int[] m = PRESETS[0].clone();
        if (t.length != m.length) return m;
        try {
            for (int i = 0; i < m.length; i++) {
                int a = Integer.parseInt(t[i]);
                m[i] = a >= 0 && a < ACTIONS.length ? a : NONE;
            }
        } catch (NumberFormatException e) {
            return PRESETS[0].clone();
        }
        // Zonder openen of terug zou je vastzitten.
        return has(m, OPEN) && has(m, BACK) ? m : PRESETS[0].clone();
    }

    private static boolean has(int[] m, int action) {
        for (int a : m) if (a == action) return true;
        return false;
    }

    /** Neemt de huidige indeling over als vertrekpunt voor een eigen indeling. */
    static void startCustom(Store s) {
        if (s.buttons() == CUSTOM) return;
        if (s.customButtons().isEmpty()) save(s, of(s).map);
        s.buttons(CUSTOM);
    }

    private static void save(Store s, int[] m) {
        StringBuilder b = new StringBuilder();
        for (int a : m) b.append(b.length() == 0 ? "" : ",").append(a);
        s.customButtons(b.toString());
    }

    /**
     * Geeft een knop van de eigen indeling een taak. Was dit de laatste knop voor openen of terug,
     * dan wisselt hij met de knop die de nieuwe taak had. Kan dat niet, dan verandert er niets.
     */
    static boolean assign(Store s, int button, int action) {
        int[] m = custom(s);
        int old = m[button];
        m[button] = action;
        if ((old == OPEN || old == BACK) && !has(m, old)) {
            int other = -1;
            for (int i = 0; i < m.length; i++) if (i != button && m[i] == action) other = i;
            if (other < 0) return false;
            m[other] = old;
            if (!has(m, OPEN) || !has(m, BACK)) return false;
        }
        save(s, m);
        return true;
    }

    int at(int button) { return map[button]; }

    private static int index(int code) {
        for (int i = 0; i < CODES.length; i++) if (CODES[i] == code) return i;
        return -1;
    }

    int action(int code) {
        int i = index(code);
        return i < 0 ? NONE : map[i];
    }

    /** De knop die deze taak in de standaardindeling heeft, of 0. */
    static int role(int action) {
        if (action == NONE) return 0;
        for (int i = 0; i < CODES.length; i++) if (PRESETS[0][i] == action) return CODES[i];
        return 0;
    }

    /** Op het schermtoetsenbord houden knoppen zonder rol daar hun gewone taak, behalve A en B. */
    int keyboardRole(int code) {
        if (index(code) < 0) return code;
        int a = action(code), r = a == VOLUME_DOWN || a == VOLUME_UP ? 0 : role(a);
        if (r != 0) return r;
        return code == KeyEvent.KEYCODE_BUTTON_A || code == KeyEvent.KEYCODE_BUTTON_B ? 0 : code;
    }

    /** Naam van de eerste knop met deze taak, of null. */
    String keyFor(int action) {
        for (int i = 0; i < map.length; i++) if (map[i] == action) return SHORT[i];
        return null;
    }

    private String keyboardKey(int role) {
        for (int i = 0; i < CODES.length; i++) if (keyboardRole(CODES[i]) == role) return SHORT[i];
        return null;
    }

    /** Hulpregel onder het schermtoetsenbord. */
    String keyboardHint() {
        int[] roles = {KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BUTTON_B};
        String[] what = {"typen", "wissen", "spatie", "enter", "sluiten"};
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < roles.length; i++) {
            String k = keyboardKey(roles[i]);
            if (k != null) b.append(b.length() == 0 ? "" : "  •  ").append(k).append(' ').append(what[i]);
        }
        return b.toString();
    }

    /** Volume en media werken overal. Geeft false als de taak daar niet bij hoort. */
    static boolean media(Context c, int action) {
        AudioManager m = c.getSystemService(AudioManager.class);
        int key;
        switch (action) {
            case VOLUME_DOWN: volume(m, AudioManager.ADJUST_LOWER); return true;
            case VOLUME_UP: volume(m, AudioManager.ADJUST_RAISE); return true;
            case MUTE: volume(m, AudioManager.ADJUST_TOGGLE_MUTE); return true;
            case PLAY: key = KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE; break;
            case TRACK_BACK: key = KeyEvent.KEYCODE_MEDIA_PREVIOUS; break;
            case TRACK_NEXT: key = KeyEvent.KEYCODE_MEDIA_NEXT; break;
            default: return false;
        }
        m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
        m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
        return true;
    }

    private static void volume(AudioManager m, int how) {
        // Tonen we het volume zelf op de tv, dan is het paneel van Android niet nodig.
        boolean ours = DexHomeService.showsVolume();
        m.adjustStreamVolume(AudioManager.STREAM_MUSIC, how, ours ? 0 : AudioManager.FLAG_SHOW_UI);
        if (ours) DexHomeService.volumePressed(how == AudioManager.ADJUST_RAISE ? 1 : how == AudioManager.ADJUST_LOWER ? -1 : 0);
    }
}
