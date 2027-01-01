// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.util.HashMap;
import java.util.Map;

/**
 * Werkt enkel op het DeX-scherm en doet vijf dingen:
 * 1. het tv-scherm openen telkens wanneer het DeX-bureaublad vooraan komt (DeX laat niet toe
 *    zijn eigen startscherm te vervangen);
 * 2. de joystick als muis laten werken in andere apps;
 * 3. een schermtoetsenbord tonen wanneer je met de controller een tekstveld kiest;
 * 4. kort tonen dat de lader insteekt of dat de tablet vol is;
 * 5. opdrachten van je gsm uitvoeren en die het scherm tonen, als je dat aanzet (zie Remote).
 */
public class DexHomeService extends AccessibilityService implements DisplayManager.DisplayListener {
    private static final int HIDE_CURSOR = 6000, CLICK_TO_FIELD = 1500, HOLD = 600;
    private static DexHomeService instance;

    /** Je kiest voor VISTRYX TV zonder de dienst. Geeft false als ze niet loopt; dan kan het enkel in Android zelf. */
    static boolean turnOff() {
        if (Can.sim) { Can.simService = false; return true; }
        if (instance == null) return false;
        instance.disableSelf();
        return true;
    }


    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    /** Zo lang moet het bureaublad vooraan blijven, en zo lang laten we een pas geopende app met rust. */
    private static final int STAYS = 600, JUST_OPENED = 1500;
    private long lastOpen = -10000, lastOther = -10000;
    private boolean registered, tabletDex;

    // Joystick-muis
    private Pad pad;
    private Context screen;
    private WindowManager windows;
    private int screenId = -1, width, height;
    private float u;
    private FrameLayout cursorLayer;
    private CursorView cursor;
    private float cx = -1, cy;
    private boolean cursorShown, swiping, clicking, heldLong;
    private float downX, downY;
    private String front = "";
    private int motionSources;
    /** Knoppen die wij afhandelen, met de rol die ze bij het indrukken hadden. */
    private final Map<Integer, Integer> consumed = new HashMap<Integer, Integer>();
    private Buttons buttons;
    private boolean game;
    private Closing closing;

    // Schermtoetsenbord
    private KeyboardView keyboard;
    private WindowManager.LayoutParams keyboardPlace;
    private long lastA = -10000;
    private boolean homeLong;

    // Gsm als afstandsbediening
    private Remote remote;
    private String remoteError;
    private float scrollX, scrollY, dragX, dragY;
    private boolean dragging;
    private View pinView;
    /** De pincode die nu te zien moet zijn, met de naam van de gsm; null als niemand koppelt. */
    private String pinName, pinCode;
    /** Zonder laag boven de apps staat de pincode in ons eigen scherm. */
    private TvActivity pinIn;

    /** Het tv-scherm of de instellingen zijn veranderd. */
    static void refresh() {
        if (instance != null) instance.update();
    }

    /**
     * Na een start van DeX proberen we het enkele keren: DeX heeft soms langer nodig, en Android kan een eerste poging
     * negeren terwijl het scherm nog opbouwt of het toestel vergrendeld is. We stoppen zodra ons scherm er stond of je zelf
     * een app opende.
     */
    private static final int[] TRIES = {2500, 3000, 4000, 6000, 10000};
    private int tries;

    private final Runnable openExternal = new Runnable() {
        @Override public void run() {
            int d = targetDisplay();
            if (d >= 0) {
                session(d);
                if (done(d)) return;
                Report.log("auto-open try " + (tries + 1) + " on display " + d);
                autoOpen(d);
            }
            if (++tries < TRIES.length) handler.postDelayed(this, TRIES[tries]);
        }
    };

    /** Deze start van DeX: na elke herstart van het toestel en bij elk nieuw scherm een andere, of leeg zonder DeX. */
    private String session = "";
    private long begun;

    /** Geeft true als DeX net begon. */
    private boolean session(int d) {
        String now = d < 0 ? "" : Dex.key(this, d);
        if (now.equals(session)) return false;
        session = now;
        if (d < 0) return false;
        begun = SystemClock.uptimeMillis();
        return true;
    }

    /** Wanneer je zelf iets opende; de schermen die Samsung bij het starten van DeX toont, tellen niet mee. */
    private long chosen = -10000;

    /** Hoeven we voor deze start van DeX niets meer te openen? */
    private boolean done(int d) {
        if (!store.auto() || store.paused()) return true;
        boolean shown = TvActivity.shownOn == d && (TvActivity.resumed || TvActivity.lastResumed >= begun);
        if (shown || chosen >= begun) store.dexSession(session);
        return store.dexSession().equals(session);
    }

    /** DeX is weg. Bij de volgende keer beginnen we opnieuw. */
    private void ended() {
        store.paused(false);
        store.dexSession("");
        session = "";
        // Van wat op de tv stond, weten we na het loskoppelen niet meer of het nog open is.
        Running.clear(store);
        closer.stop();
        toClose = null;
        Dex.stopped();
    }

    /** Is DeX er plots zonder dat iemand het meldde, dan is dit de start: je koos het bijvoorbeeld pas later in een melding. */
    private void noticeStart(int d) {
        if (!session(d) || store.dexSession().equals(session)) return;
        Report.log("DeX noticed on display " + d);
        store.paused(false);
        Dex.started();
        scheduleOpen();
    }

    /** Het bureaublad kwam vooraan en bleef daar: er kwam intussen geen ander venster. */
    private final Runnable openOverDesktop = new Runnable() {
        @Override public void run() {
            int d = targetDisplay();
            if (d >= 0 && !(TvActivity.resumed && TvActivity.shownOn == d)) autoOpen(d);
        }
    };

    private final BroadcastReceiver dexReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            askedTablet = -10000;
            boolean on = Dex.ENTER.equals(i.getAction());
            // DeX meldt zijn start vaak meermaals kort na elkaar.
            if (!on || SystemClock.uptimeMillis() - begun >= 12000) ended();
            Report.displays(c, on ? "DeX enter" : "DeX exit");
            // Wat we voor de start al klaarzetten om op dit scherm te tekenen, geldt misschien niet meer.
            if (on) { dropScreen(); placePin(); Dex.started(); scheduleOpen(); }
            else update();
        }
    };

    /** Met een vergrendeld toestel opent DeX pas na het ontgrendelen, en ons scherm dus ook. */
    private final BroadcastReceiver unlocked = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            askedTablet = -10000;
            int d = targetDisplay();
            if (d < 0) return;
            session(d);
            if (!done(d)) { Report.log("unlocked with DeX on"); scheduleOpen(); }
        }
    };

    // ---------------------------------------------------------------- levensloop

    @Override
    protected void onServiceConnected() {
        Report.watch(this);
        dimattie123.vistryx.link.Language.start(this);
        store = new Store(this);
        closing = new Closing(this, store) {
            @Override boolean there(int window) { return seesWindows() && placeOf(window) != null; }
        };
        instance = this;
        boolean before = store.serviceSeen();
        store.serviceSeen(true);
        store.serviceWanted(true); // aangezet is gekozen, ook als je dat rechtstreeks in Android deed
        tabletDex = Dex.onTablet(this);
        if (before) Dex.restore(this);
        int d = targetDisplay();
        Report.log("service on, DeX display " + d);
        // Stopte DeX terwijl de dienst niet draaide, dan telt afsluiten niet meer.
        if (d < 0) ended();
        // Stond het scherm er al bij het opstarten van het toestel, of viel de dienst intussen stil: dan nu nog openen.
        // Zet je de dienst voor het eerst aan, dan sta je in de instellingen en springen we er niet overheen.
        else if (before) noticeStart(d);
        else { session(d); store.dexSession(session); }
        if (!registered) {
            registered = true;
            pad = new Pad(padListener);
            getSystemService(DisplayManager.class).registerDisplayListener(this, handler);
            IntentFilter f = new IntentFilter(Dex.ENTER);
            f.addAction(Dex.EXIT);
            // Het eerste bericht zegt hoe het nu is; pas een verandering daarna is het tonen waard.
            registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_PRESENT));
            charging.first(registerReceiver(charging, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
            if (Can.sdk >= 33) registerReceiver(dexReceiver, f, RECEIVER_EXPORTED);
            else registerReceiver(dexReceiver, f);
            IntentFilter sound = new IntentFilter(VOLUME_CHANGED);
            sound.addAction(MUTE_CHANGED);
            if (Can.sdk >= 33) registerReceiver(volumeReceiver, sound, RECEIVER_EXPORTED);
            else registerReceiver(volumeReceiver, sound);
            readVolume();
        }
        update();
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        if (registered) {
            getSystemService(DisplayManager.class).unregisterDisplayListener(this);
            unregisterReceiver(dexReceiver);
            unregisterReceiver(charging);
            unregisterReceiver(unlocked);
            unregisterReceiver(volumeReceiver);
            closeKeyboard();
            stopRemote();
            dropScreen();
            pad.stop();
        }
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /** DeX heeft even nodig om zijn bureaublad op te bouwen. */
    private void scheduleOpen() {
        tries = 0;
        handler.removeCallbacks(openExternal);
        handler.postDelayed(openExternal, TRIES[0]);
    }

    private void autoOpen(int display) {
        if (!store.auto() || store.paused()) return;
        long now = SystemClock.uptimeMillis();
        if (now - lastOpen < 1000) return; // nooit in een lus raken met het bureaublad
        lastOpen = now;
        Dex.openTv(this, display);
    }

    private long askedTablet = -10000;
    private boolean lastTablet;

    /** Het antwoord blijft een seconde geldig: buiten DeX vragen we dit anders bij elke tik op de tablet. */
    private boolean onTablet() {
        long now = SystemClock.uptimeMillis();
        if (now - askedTablet >= 1000) { askedTablet = now; lastTablet = Dex.onTablet(this); }
        return lastTablet;
    }

    /** Scherm waarop we actief mogen zijn, of -1. */
    private int targetDisplay() {
        int d = Dex.oneScreen(this) ? Display.DEFAULT_DISPLAY : Dex.externalDisplay(this);
        if (d < 0 && store.autoInternal() && onTablet()) d = Display.DEFAULT_DISPLAY;
        if (d >= 0) Can.second = d != Display.DEFAULT_DISPLAY;
        return d;
    }

    /** Moet de joystick in de app vooraan de muis zijn? */
    private boolean mouseHere() {
        if (Can.sdk < 34 || TvActivity.focused || targetDisplay() < 0) return false;
        return mouseIn(this, store, front);
    }

    static boolean mouseIn(Context c, Store s, String pkg) {
        int choice = s.padChoice(pkg);
        if (choice >= 0) return choice == 1;
        return s.joystickMouse() && !isGame(c, pkg);
    }

    @SuppressWarnings("deprecation")
    private static boolean isGame(Context c, String pkg) {
        if (pkg.isEmpty()) return false;
        try {
            ApplicationInfo a = c.getPackageManager().getApplicationInfo(pkg, 0);
            return a.category == ApplicationInfo.CATEGORY_GAME || (a.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /**
     * Zolang wij de joystick volgen, krijgt de app ze niet. Daarom vragen we ze enkel op wanneer
     * de joystick-muis of het toetsenbord ze nodig heeft, en nooit in games.
     */
    private void update() {
        updateRemote();
        if (remote != null) remote.does(Can.does(this));
        if (targetDisplay() < 0) refused = noSurface = toldRefused = false;
        if (targetDisplay() < 0 || screen != null && (inOurs || !Can.layers(this)) && ourScreen() == null) {
            closeKeyboard();
            dropScreen();
        } else if (TvActivity.focused) {
            if (!session.isEmpty() && TvActivity.shownOn == targetDisplay()) store.dexSession(session);
            closing.front(getPackageName(), true);
            closeKeyboard();
        }
        boolean mouse = mouseHere();
        pad.stickIsMouse = mouse;
        pad.configure(store);
        buttons = Buttons.of(store);
        if (!mouse) hideCursor();
        int want = Can.sdk >= 34 && (mouse || keyboard != null) ? InputDevice.SOURCE_JOYSTICK : 0;
        if (want == motionSources) return;
        motionSources = want;
        if (want == 0) pad.stop();
        AccessibilityServiceInfo i = getServiceInfo();
        if (i == null || Can.sdk < 34) return;
        i.setMotionEventSources(want);
        setServiceInfo(i);
    }

    // ---------------------------------------------------------------- gebeurtenissen

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (store == null) return;
        noticeDesktop(e);
        int target = targetDisplay();
        if (target < 0) {
            if (!session.isEmpty()) ended();
            return;
        }
        noticeStart(target);
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (!sameDisplay(e, target)) return;
            if (e.getEventType() != AccessibilityEvent.TYPE_VIEW_FOCUSED) closing.clicked(e, front);
            else if (wantsTouch()) nodes().lastFocus = e.getSource();
            if (e.getEventType() != AccessibilityEvent.TYPE_VIEW_FOCUSED && e.getEventType() != AccessibilityEvent.TYPE_VIEW_CLICKED) return;
            CharSequence cls = e.getClassName();
            if (cls != null && cls.toString().contains("EditText")) fieldChosen();
            if (!Can.keys()) fieldMoved(e.getEventType() == AccessibilityEvent.TYPE_VIEW_FOCUSED);
            return;
        }
        int on = displayOf(e);
        if (on == target && "com.android.systemui".contentEquals(e.getPackageName() == null ? "" : e.getPackageName())) menuOnTv = true;
        if (!isActivity(e.getPackageName(), e.getClassName())) return;
        String p = e.getPackageName().toString();
        boolean desktop = isDesktop(e);
        if (on >= 0) {
            // Alles op het scherm van het toestel zelf met rust laten.
            if (on != target) return;
        } else if (desktop && target != Display.DEFAULT_DISPLAY && !p.equals("com.sec.android.app.desktoplauncher")) {
            return;
        }
        closer.opened(p, e.getWindowId());
        if (Can.newDex()) {
            if (desktop || TvActivity.class.getName().contentEquals(e.getClassName())) appWindow.left();
            else appWindow.opened(p, e.getWindowId(), getPackageManager().getLaunchIntentForPackage(p) != null);
        }
        if (!p.equals(front)) {
            front = p;
            // Eerst van de vorige app afscheid nemen, dan pas haar venster vergeten.
            closing.front(p, desktop || p.equals(getPackageName()));
            // Zonder eigen icoon is het een stuk van het systeem.
            if (!desktop && getPackageManager().getLaunchIntentForPackage(p) != null) Running.opened(this, store, p);
            game = isGame(this, p);
            closeKeyboard();
            update();
        }
        closing.window(e.getWindowId());
        if (!Can.keys()) fieldMoved(true);
        handler.removeCallbacks(openOverDesktop);
        long now = SystemClock.uptimeMillis();
        if (!desktop) {
            if (!p.equals(getPackageName())) {
                lastOther = now;
                if (!p.startsWith("com.sec.android.desktopmode.") && !p.equals("com.android.systemui")) chosen = now;
            }
        } else if (now - Math.max(lastOther, TvActivity.lastLaunch) >= JUST_OPENED) {
            handler.postDelayed(openOverDesktop, STAYS);
        }
    }

    private boolean isDesktop(AccessibilityEvent e) {
        String p = e.getPackageName().toString(), cls = e.getClassName().toString();
        return Dex.isDesktop(this, p, cls)
                || Can.sdk >= 33 && e.getDisplayId() > Display.DEFAULT_DISPLAY && Dex.isHome(this, p, cls);
    }

    /** Een bureaublad op een ander scherm dan dat van het toestel is DeX, ook als Samsung het niet zo noemt. */
    private void noticeDesktop(AccessibilityEvent e) {
        if (Can.sdk < 33 || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || !isActivity(e.getPackageName(), e.getClassName())) return;
        boolean desktop = isDesktop(e);
        Report.front(this, e.getDisplayId(), e.getPackageName().toString(), e.getClassName().toString(), desktop);
        if (!desktop && !Dex.isWallpaper(e.getClassName().toString()) || !Dex.learn(this, e.getDisplayId())) return;
        Report.log("learned display " + e.getDisplayId());
        Dex.started();
        update();
    }

    private boolean sameDisplay(AccessibilityEvent e, int target) {
        int d = displayOf(e);
        return d < 0 || d == target;
    }

    /** Het scherm waar dit gebeurde, of -1: Android 8 tot 10 vertelt dat niet. */
    private int displayOf(AccessibilityEvent e) {
        if (Can.sdk >= 33) return e.getDisplayId();
        if (Can.sdk < 30) return -1;
        android.util.SparseArray<java.util.List<android.view.accessibility.AccessibilityWindowInfo>> all = getWindowsOnAllDisplays();
        for (int i = 0; all != null && i < all.size(); i++)
            for (android.view.accessibility.AccessibilityWindowInfo w : all.valueAt(i)) if (w.getId() == e.getWindowId()) return all.keyAt(i);
        return -1;
    }

    /** Een activity, niet de taakbalk of een pop-up. */
    private boolean isActivity(CharSequence pkg, CharSequence cls) {
        if (pkg == null || cls == null) return false;
        try {
            getPackageManager().getActivityInfo(new ComponentName(pkg.toString(), cls.toString()), 0);
            return true;
        } catch (PackageManager.NameNotFoundException x) {
            return false;
        }
    }

    static boolean fromPad(KeyEvent e) {
        return KeyEvent.isGamepadButton(e.getKeyCode()) || e.isFromSource(InputDevice.SOURCE_GAMEPAD)
                || e.isFromSource(InputDevice.SOURCE_JOYSTICK);
    }

    @Override
    protected boolean onKeyEvent(KeyEvent e) {
        if (store == null) return false;
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (fromPad(e)) {
            Rumble.from(e);
            if (e.getDeviceId() > 0 && (k == KeyEvent.KEYCODE_BUTTON_L2 || k == KeyEvent.KEYCODE_BUTTON_R2)) Pad.triggerKeys = true;
        }
        Integer role = consumed.get(k);
        if (!down && role != null) {
            consumed.remove(k);
            released(role);
            return true;
        }
        if (down && e.getRepeatCount() > 0 && role != null) {
            boolean repeats = role == KeyEvent.KEYCODE_BUTTON_X || role == KeyEvent.KEYCODE_BUTTON_L1
                    || role == KeyEvent.KEYCODE_BUTTON_R1 || (role >= KeyEvent.KEYCODE_DPAD_UP && role <= KeyEvent.KEYCODE_DPAD_RIGHT);
            if (keyboard != null && repeats) keyboardKey(role);
            return true;
        }
        if (!down) return false;
        if (targetDisplay() < 0) return false;
        if (k == KeyEvent.KEYCODE_F4 && e.isAltPressed() && !front.isEmpty()) closing.expect(front);
        if (!TvActivity.focused && (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_ESCAPE)) closing.back();
        int done = pressed(e, k);
        if (done < 0) return false;
        consumed.put(k, done);
        return true;
    }

    /** Geeft de rol van de knop als wij hem afhandelen, of -1 als hij naar de app mag. */
    private int pressed(KeyEvent e, int k) {
        if (k == KeyEvent.KEYCODE_BUTTON_MODE || k == KeyEvent.KEYCODE_HOME
                || (k == KeyEvent.KEYCODE_ESCAPE && e.isCtrlPressed())) {
            homeLong = false;
            closing.expect(null); // je gaat zelf weg, de app blijft open
            if (k == KeyEvent.KEYCODE_BUTTON_MODE) handler.postDelayed(holdHome, HOLD);
            return k;
        }
        if (!fromPad(e)) {
            // Een echt toetsenbord neemt het vanzelf over.
            if (e.getDeviceId() != KeyCharacterMap.VIRTUAL_KEYBOARD && KeyEvent.keyCodeToString(k) != null
                    && !e.isSystem()) {
                closeKeyboard();
                hideCursor();
            }
            return -1;
        }
        if (TvActivity.focused) return -1; // het tv-scherm regelt dit zelf
        if (keyboard != null) {
            int role = buttons.keyboardRole(k);
            if (role == KeyEvent.KEYCODE_BUTTON_A && cursorShown && !overKeyboard()) { startClick(); return role; }
            if (role == 0 || keyboardKey(role)) return role;
            return Buttons.media(this, buttons.action(k)) ? 0 : -1;
        }
        // In games blijven alle knoppen van de game, behalve als je daar de joystick-muis koos.
        if (game && !pad.stickIsMouse) return -1;
        return inApp(k, buttons.action(k));
    }

    /** Een knop in een gewone app. Taken die daar niets betekenen, laten we aan de app over. */
    private int inApp(int k, int action) {
        switch (action) {
            case Buttons.OPEN:
                lastA = SystemClock.uptimeMillis();
                if (cursorShown) { startClick(); return KeyEvent.KEYCODE_BUTTON_A; }
                if (k == KeyEvent.KEYCODE_BUTTON_A && !youtubeHere()) return -1;
                okInApp();
                break;
            case Buttons.BACK:
                if (k == KeyEvent.KEYCODE_BUTTON_B) return -1;
                closing.back();
                performGlobalAction(GLOBAL_ACTION_BACK);
                break;
            case Buttons.KEYBOARD:
                if (!hasField()) return -1;
                openKeyboard();
                break;
            case Buttons.MOUSE:
                toggleMouse();
                break;
            default:
                if (!Buttons.media(this, action)) return -1;
        }
        Rumble.play(store, Rumble.CLICK);
        return 0;
    }

    private void released(int k) {
        if (k == KeyEvent.KEYCODE_BUTTON_MODE || k == KeyEvent.KEYCODE_HOME || k == KeyEvent.KEYCODE_ESCAPE) {
            handler.removeCallbacks(holdHome);
            int target = targetDisplay();
            if (homeLong || target < 0) return;
            store.paused(false);
            Dex.openTv(this, target);
        } else if (k == KeyEvent.KEYCODE_BUTTON_A) {
            endClick();
        }
    }

    /** Xbox-knop ingedrukt houden: joystick-muis aan of uit in deze app. */
    private final Runnable holdHome = new Runnable() {
        @Override public void run() {
            homeLong = true;
            toggleMouse();
        }
    };

    private void toggleMouse() {
        if (Can.sdk < 34 || TvActivity.focused || front.isEmpty()) return;
        boolean on = !mouseIn(this, store, front);
        store.padChoice(front, on ? 1 : 0);
        update();
        if (on) showCursor();
        if (screen()) Toast.makeText(screen, on ? t("Joystick is nu de muis in deze app")
                : t("Joystick werkt weer gewoon in deze app"), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onMotionEvent(MotionEvent e) {
        if (pad != null && motionSources != 0 && Pad.isStick(e)) { Rumble.from(e); pad.feed(e); }
    }

    // ---------------------------------------------------------------- joystick-muis

    private final Pad.Listener padListener = new Pad.Listener() {
        @Override public void pointer(float dx, float dy) {
            if (!showCursor()) return;
            guard(true);
            Report.pointer(guarding ? "ours, USB mouse hidden" : mouseX != mouseX ? "ours" : "ours, after a USB mouse");
            cx = Math.max(0, Math.min(width - 1, cx + dx * width));
            cy = Math.max(0, Math.min(height - 1, cy + dy * width));
            cursor.at(cx, cy);
            if (keyboard != null) keyboard.hover(cx - keyboardPlace.x, cy - keyboardPlace.y);
            else if (ourScreen() != null) ourScreen().hoverAt(cx, cy);
        }

        @Override public void scroll(float x, float y) {
            if (!swiping && keyboard == null && screen()) swipeScroll(x, y);
        }

        @Override public void arrow(int dx, int dy) {
            hideCursor();
            Rumble.play(store, Rumble.MOVE);
            if (keyboard != null) { keyboard.move(dx, dy); return; }
            arrowInApp(dx < 0 ? 2 : dx > 0 ? 3 : dy < 0 ? 0 : 1);
        }

        @Override public void trigger(int code, boolean down) {
            onKeyEvent(new KeyEvent(down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, code));
        }
    };

    /** In de volgorde van PHONE_BUTTONS: omhoog, omlaag, links, rechts. */
    private static final int[] WAYS = {View.FOCUS_UP, View.FOCUS_DOWN, View.FOCUS_LEFT, View.FOCUS_RIGHT};

    private void arrowInApp(int i) {
        if (Can.keys()) performGlobalAction(PHONE_ACTIONS[i]); else nodes().arrow(WAYS[i]);
    }

    /** YouTube opent een video niet met de OK-toets, wel met een tik. Dat geldt niet voor YouTube op een echte tv. */
    private boolean wantsTouch() { return Can.gestures() && reads() && youtube(front); }

    /** Niet elke app meldt zich als ze terugkomt, dus kijken we bij OK ook wie er echt vooraan staat. */
    private boolean youtubeHere() {
        if (!Can.gestures() || !reads()) return false;
        android.view.accessibility.AccessibilityNodeInfo r = nodes().root();
        return youtube(r == null || r.getPackageName() == null ? front : r.getPackageName().toString());
    }

    private static boolean youtube(String p) { return p.equals("com.google.android.youtube") || p.startsWith("com.google.android.apps.youtube."); }

    private int okTry;

    /** OK in een andere app: op wat daar gekozen is. */
    private void okInApp() {
        okTry++;
        if (youtubeHere()) {
            String no = nodes().choose();
            if (no == null) { new OkPress(okTry).run(); return; }
            okKey(", " + no);
        } else okKey("");
    }

    private void okKey(String why) {
        Report.log("ok: sent the key" + why);
        if (Can.keys()) performGlobalAction(GLOBAL_ACTION_DPAD_CENTER); else nodes().press(false);
    }

    /**
     * Een druk langs de weg voor hulpdiensten, dan een tik, tot er iets verandert. Na de pijltjes gebruikt YouTube de eerste tik niet,
     * gezien op een Tab S7 FE; daarom nog eens, en ten slotte op een andere plaats.
     */
    private final class OkPress implements Runnable {
        private static final int WORKS = 1000;
        private final int mine;
        private int step;

        OkPress(int mine) { this.mine = mine; }

        @Override public void run() {
            if (mine != okTry) return;
            Nodes n = nodes();
            if (step > 0 && n.pickChanged()) { Report.log("ok: opened with press " + step + ", " + n.about); return; }
            Rect r = n.pick;
            if (step == 0 && !n.pressPick()) step = 1;
            if (step == 1 || step == 2) tap(r.exactCenterX(), r.exactCenterY(), false);
            else if (step == 3) tap(r.left + r.width() * .3f, r.top + r.height() * .25f, false);
            else if (step > 3) { Report.log("ok: nothing changed, " + n.about); return; }
            step++;
            handler.postDelayed(this, WORKS);
        }
    }

    Nodes nodes = new Nodes(this);

    Nodes nodes() {
        if (screen()) nodes.screen(screenId, width, height);
        return nodes;
    }

    /** Bereidt tekenen op het DeX-scherm voor. */
    private boolean screen() {
        int target = targetDisplay();
        if (target < 0) return false;
        if (screen != null && screenId == target) return true;
        dropScreen();
        Display d = getSystemService(DisplayManager.class).getDisplay(target);
        if (d == null) return false;
        screenId = target;
        // Voor Android 11 mag enkel de dienst zelf op het hoofdscherm tekenen; op een tweede scherm gaat het als gewone laag.
        screen = Can.sdk < 30 && target == Display.DEFAULT_DISPLAY ? this : createDisplayContext(d);
        windows = (WindowManager) screen.getSystemService(WINDOW_SERVICE);
        measure(d);
        return true;
    }

    @SuppressWarnings("deprecation")
    private void measure(Display d) {
        Point p = new Point();
        d.getRealSize(p);
        width = p.x;
        height = p.y;
        u = Math.min(width / 960f, height / 500f);
        if (cx < 0 || cx >= width || cy >= height) { cx = width / 2f; cy = height / 2f; }
    }

    private void dropScreen() {
        removeOpening();
        closeKeyboard();
        remove(cursorLayer);
        cursorLayer = null;
        if (pinIn == null) {
            removePin();
            if (pinCode != null) handler.post(pinAgain);
        }
        remove(chargeView);
        chargeView = null;
        remove(volumeView);
        volumeView = null;
        cursor = null;
        cursorShown = guarding = false;
        screen = null;
        screenId = -1;
        inOurs = false;
    }

    private void remove(View v) {
        if (v == null) return;
        SurfaceLayer l = surfaces.remove(v);
        if (l != null) { l.remove(); return; }
        if (v.getParent() instanceof android.view.ViewGroup) { ((android.view.ViewGroup) v.getParent()).removeView(v); return; }
        try { windows.removeViewImmediate(v); } catch (RuntimeException e) { Log.w("Vistryx", "Venster was al weg", e); }
    }

    /** De reden van Android zelf; daar staat geen naam van een app of toestel in. */
    private static String why(RuntimeException e) {
        String m = String.valueOf(e.getMessage()).replaceAll("@[0-9a-f]+", "");
        return e.getClass().getSimpleName() + ": " + (m.length() > 120 ? m.substring(0, 120) : m);
    }

    /** Weigerde Android ons venster op dit scherm? Dan niet bij elke muisbeweging opnieuw proberen; pas als DeX opnieuw start. */
    private boolean refused, noSurface, inOurs, toldRefused;
    private final java.util.Map<View, SurfaceLayer> surfaces = new java.util.HashMap<View, SurfaceLayer>();

    void window(View v, WindowManager.LayoutParams p) { windows.addView(v, p); }

    SurfaceLayer.Pane pane() { return new SurfaceLayer.Pane(); }

    /** Zie SurfaceLayer: een laag zonder venster, vanaf Android 14. */
    private boolean addSurface(View v, WindowManager.LayoutParams p) {
        if (Can.sdk < 34 || noSurface) return false;
        try {
            SurfaceLayer l;
            if (v instanceof Layer) {
                int n = cursor.size();
                l = new SurfaceLayer(pane(), this, screenId, cursor, cursor.getTranslationX(), cursor.getTranslationY(), n, n, 4, false);
                cursor.on = l;
                ((Layer) v).on = l;
            } else l = new SurfaceLayer(pane(), this, screenId, v, p.x, p.y, p.width, p.height, v instanceof KeyboardView ? 1 : v instanceof OpeningView ? 2 : 3, true);
            v.setLayoutParams(p);
            surfaces.put(v, l);
            return true;
        } catch (RuntimeException e) {
            noSurface = true;
            Report.log("layer: no surface either, " + why(e));
            return false;
        }
    }

    /** Staat dit echt op de tv? */
    private boolean placed(View v) { return v != null && (surfaces.containsKey(v) || v.isAttachedToWindow() && v.isShown()); }

    private String layerState = "";

    /** Aanvaard is nog niet getoond: noteer of de laag echt getekend werd, enkel als dat verandert. */
    private void checkLayer(final View v) {
        final boolean[] drawn = {false};
        v.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() { drawn[0] = true; if (v.getViewTreeObserver().isAlive()) v.getViewTreeObserver().removeOnPreDrawListener(this); return true; }
        });
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                Display d = v.getDisplay();
                String s = "attached " + v.isAttachedToWindow() + ", drawn " + drawn[0] + ", visible " + (v.getWindowVisibility() == View.VISIBLE)
                        + ", display " + (d == null ? "none" : d.getDisplayId() + " state " + d.getState());
                if (!s.equals(layerState)) { layerState = s; Report.log("layer: " + s); }
            }
        }, 350);
    }

    /** Boven alles, of zonder toestemming daarvoor enkel in ons eigen scherm. */
    private void add(View v, WindowManager.LayoutParams p) {
        if (Can.layers(this)) {
            if (!refused) try {
                window(v, p);
                checkLayer(v);
                return;
            } catch (RuntimeException e) {
                refused = true;
                Report.log("layer: refused, " + why(e));
            }
            boolean first = surfaces.isEmpty();
            if (addSurface(v, p)) { if (first) Report.log("layer: drawn without a window"); return; }
            inOurs = true;
        }
        TvActivity tv = ourScreen();
        if (tv == null) {
            if (refused && !toldRefused) {
                toldRefused = true;
                tell(t("De muispijl en meldingen kunnen hier niet boven andere apps. Zet de dienst van VISTRYX TV één keer uit en weer aan terwijl DeX aanstaat."));
            }
            throw new IllegalStateException("Geen laag boven andere apps");
        }
        FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(p.width, p.height, Gravity.TOP | Gravity.LEFT);
        f.leftMargin = p.x;
        f.topMargin = p.y;
        v.setZ(100);
        tv.addContentView(v, f);
    }

    private WindowManager.LayoutParams layer(int w, int h, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                Can.asksLayers() ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        if (Can.sdk >= 30) {
            p.setFitInsetsTypes(0);
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        return p;
    }

    private boolean showCursor() {
        if (!screen()) return false;
        if (cursorLayer == null) {
            if (refused && toldRefused && (Can.sdk < 34 || noSurface) && ourScreen() == null) return false;
            FrameLayout f = new Layer(screen);
            guarding = false;
            cursor = new CursorView(screen, u);
            f.addView(cursor, new FrameLayout.LayoutParams(-2, -2));
            try {
                add(f, layer(width, height, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE));
            } catch (RuntimeException e) {
                Log.w("Vistryx", "Kon de muispijl niet tonen", e);
                if (!refused) Report.log("pointer layer failed: " + e.getClass().getSimpleName());
                dropScreen(); // de volgende keer opnieuw beginnen
                return false;
            }
            cursorLayer = f;
            cursor.at(cx, cy);
        }
        cursorLayer.setVisibility(View.VISIBLE);
        if (!cursorShown) fresh = true;
        cursorShown = true;
        handler.removeCallbacks(hideLater);
        handler.postDelayed(hideLater, HIDE_CURSOR);
        return true;
    }

    private final Runnable hideLater = new Runnable() { @Override public void run() { hideCursor(); } };

    private void hideCursor() {
        guard(false);
        cursorShown = fresh = false;
        handler.removeCallbacks(hideLater);
        // De hele laag, want een onzichtbaar venster over het scherm kost ook rekenkracht, bijvoorbeeld in een game.
        if (cursorLayer != null) cursorLayer.setVisibility(View.GONE);
    }

    private final Runnable longClick = new Runnable() {
        @Override public void run() {
            if (Math.hypot(cx - downX, cy - downY) > 8 * u) return; // slepen
            heldLong = true;
            tap(downX, downY, true);
        }
    };

    private void startClick() {
        Rumble.play(store, Rumble.CLICK);
        showCursor();
        downX = cx;
        downY = cy;
        heldLong = false;
        clicking = true;
        handler.postDelayed(longClick, 500);
    }

    private void endClick() {
        handler.removeCallbacks(longClick);
        if (!clicking) return; // A was een toets op ons toetsenbord
        clicking = false;
        if (heldLong || !screen()) return;
        lastA = SystemClock.uptimeMillis();
        boolean drag = Math.hypot(cx - downX, cy - downY) > 8 * u;
        if (drag) drag(downX, downY, cx, cy); else tap(downX, downY, false);
    }

    private void swipeScroll(float x, float y) {
        if (cx < 0) return;
        float len = height * .22f;
        // Wegblijven van de rand, anders opent Android daar zijn eigen balken.
        float mx = width * .06f, my = height * .08f;
        float dx = Math.abs(x) > Math.abs(y) ? -x * len : 0, dy = dx == 0 ? -y * len : 0;
        float sx = clamp(cx, mx + Math.max(0, -dx), width - mx - Math.max(0, dx));
        float sy = clamp(cy, my + Math.max(0, -dy), height - my - Math.max(0, dy));
        swiping = gesture(sx, sy, sx + dx, sy + dy, 160, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { swiping = false; }
            @Override public void onCancelled(GestureDescription g) { swiping = false; }
        });
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private void tap(float x, float y, boolean hold) {
        if (Can.gestures()) { gesture(x, y, x, y, hold ? 700 : 50, null); return; }
        TvActivity tv = ourScreen();
        if (tv != null) tv.tapAt(x, y, hold); else nodes().click(x, y, hold);
    }

    private void drag(float x1, float y1, float x2, float y2) {
        if (Can.gestures()) gesture(x1, y1, x2, y2, 350, null);
    }

    // ---------------------------------------------------------------- één muis tegelijk

    /**
     * Een usb-muis heeft haar eigen pijl, van Android. Bewegen wij de onze, dan vangt onze laag even alle muisbewegingen op:
     * erboven is de pijl van Android onzichtbaar, en zodra de usb-muis beweegt, weten we waar ze is en verdwijnt de onze.
     * Tikken en vegen moeten door de laag heen, dus daarvoor gaat ze telkens open.
     */
    private boolean guarding, fresh;
    private float mouseX = Float.NaN, mouseY;
    private long guardedAt, busyUntil;
    private Runnable last;
    /** Zo lang duurt het voor Android weet dat onze laag weer open is. */
    private static final int OPEN = 100;

    private final Runnable guardLater = new Runnable() { @Override public void run() { if (cursorShown) guard(true); } };

    boolean mouseConnected() {
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d != null && !d.isVirtual() && d.supportsSource(InputDevice.SOURCE_MOUSE)) return true;
        }
        return false;
    }

    private void guard(boolean on) {
        handler.removeCallbacks(guardLater);
        if (on == guarding || cursorLayer == null || surfaces.containsKey(cursorLayer) || !(cursorLayer.getLayoutParams() instanceof WindowManager.LayoutParams)) return;
        if (on) {
            long wait = busyUntil - SystemClock.uptimeMillis();
            if (wait > 0) { handler.postDelayed(guardLater, wait); return; }
            // Op het scherm van een tablet zelf zou de laag je vingers tegenhouden.
            if (Can.sdk < 30 || !Can.second || keyboard != null || !mouseConnected()) return;
            mouseX = Float.NaN;
            guardedAt = SystemClock.uptimeMillis();
        }
        WindowManager.LayoutParams p = (WindowManager.LayoutParams) cursorLayer.getLayoutParams();
        if (on) p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; else p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        try { windows.updateViewLayout(cursorLayer, p); guarding = on; }
        catch (RuntimeException e) { Log.w("Vistryx", "Kon de laag van de muispijl niet aanpassen", e); }
    }

    /** De usb-muis boven onze laag. */
    private boolean usbMouse(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_MOUSE)) return false;
        float x = e.getRawX(), y = e.getRawY();
        int a = e.getActionMasked();
        // Het eerste bericht komt van Android zelf, omdat er iets onder de stilstaande muis kwam.
        if (Float.isNaN(mouseX) && (a == MotionEvent.ACTION_HOVER_ENTER || a == MotionEvent.ACTION_HOVER_MOVE)) {
            mouseX = x;
            mouseY = y;
            if (fresh && SystemClock.uptimeMillis() - guardedAt < 400) { cx = x; cy = y; if (cursor != null) cursor.at(cx, cy); }
            fresh = false;
            return true;
        }
        if (a != MotionEvent.ACTION_HOVER_EXIT && (Float.isNaN(mouseX) || a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_SCROLL || Math.hypot(x - mouseX, y - mouseY) > 2)) usbMoved(x, y);
        return true;
    }

    /** De usb-muis is aan zet: onze pijl weg, en straks weer vanaf haar plaats. */
    private void usbMoved(float x, float y) {
        Report.pointer("USB mouse");
        if (screenId < 0 || clicking || dragging) return;
        hideCursor();
        cx = Math.max(0, Math.min(width - 1, x));
        cy = Math.max(0, Math.min(height - 1, y));
    }

    /** Ons eigen tv-scherm ziet de usb-muis zelf. */
    static void usbMouseAt(float x, float y) { if (instance != null) instance.usbMoved(x, y); }

    /** Een tik van ons bleef toch in onze eigen laag hangen: openen en één keer opnieuw. */
    private boolean caught(MotionEvent e) {
        if (usbMouse(e)) return true;
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return true;
        Runnable again = last;
        last = null;
        guard(false);
        if (again != null) handler.postDelayed(again, OPEN * 2);
        return true;
    }

    private final class Layer extends FrameLayout {
        SurfaceLayer on;
        Layer(Context c) { super(c); }
        @Override public void setVisibility(int v) { super.setVisibility(v); if (on != null) on.show(v == VISIBLE); }
        @Override public boolean dispatchGenericMotionEvent(MotionEvent e) { return usbMouse(e) || super.dispatchGenericMotionEvent(e); }
        @Override public boolean dispatchTouchEvent(MotionEvent e) { return guarding ? caught(e) : super.dispatchTouchEvent(e); }
        @Override public android.view.PointerIcon onResolvePointerIcon(MotionEvent e, int i) { return android.view.PointerIcon.getSystemIcon(getContext(), android.view.PointerIcon.TYPE_NULL); }
    }

    private boolean gesture(final float x1, final float y1, final float x2, final float y2, final int ms, final GestureResultCallback cb) {
        busyUntil = SystemClock.uptimeMillis() + ms + 400;
        if (!guarding) { last = null; return send(x1, y1, x2, y2, ms, cb); }
        guard(false);
        last = new Runnable() { @Override public void run() { if (screenId >= 0) send(x1, y1, x2, y2, ms, null); } };
        handler.postDelayed(new Runnable() {
            @Override public void run() { if ((screenId < 0 || !send(x1, y1, x2, y2, ms, cb)) && cb != null) cb.onCancelled(null); }
        }, OPEN);
        if (cursorShown) handler.postDelayed(guardLater, OPEN + ms + 400);
        return true;
    }

    private boolean send(float x1, float y1, float x2, float y2, int ms, GestureResultCallback cb) {
        Path p = new Path();
        p.moveTo(x1, y1);
        if (x1 != x2 || y1 != y2) p.lineTo(x2, y2);
        return dispatchGesture(where(new GestureDescription.Builder())
                .addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), cb, handler);
    }

    // ---------------------------------------------------------------- andere apps op volledig scherm

    private final AppWindow appWindow = new AppWindow(new AppWindow.Screen() {
        @Override public Rect place(int window) { return placeOf(window); }
        @Override public Rect behind(String app) { return behindMessage(app); }
        @Override public String describe() { return describeWindows(); }
        @Override public Rect size() { return tvSize(); }
        @Override public float density() { return tvDensity(); }
        @Override public boolean tap(float x, float y) { return tapTv(x, y); }
        @Override public boolean noted(String what) { return Dex.noted(DexHomeService.this, what); }
        @Override public void note(String what) { Dex.note(DexHomeService.this, what); }
        @Override public void appeared() { if (!covering()) uncoverIn(COVER); }
        @Override public void finished(boolean large) { if (covering()) return; openedLarge = large; uncoverIn(large ? SETTLED : 0); }
    }, handler);

    private Rect tvSize() {
        android.graphics.Point p = new android.graphics.Point();
        Display d = getSystemService(DisplayManager.class).getDisplay(targetDisplay());
        if (d != null) d.getRealSize(p);
        return new Rect(0, 0, p.x, p.y);
    }

    private float tvDensity() {
        Display d = getSystemService(DisplayManager.class).getDisplay(targetDisplay());
        return d == null ? 1 : createDisplayContext(d).getResources().getDisplayMetrics().density;
    }

    /** Ligt onze laag met de muispijl er, dan moet die eerst opzij. */
    private boolean tapTv(float x, float y) { return guarding && screenId == targetDisplay() ? gesture(x, y, x, y, 50, null) : tapOn(targetDisplay(), x, y); }

    /** We openen nu een app. Geeft false als de dienst ze niet groot kan maken. */
    static boolean expectApp(String pkg) {
        if (instance == null || !Can.newDex() || instance.targetDisplay() <= Display.DEFAULT_DISPLAY) return false;
        instance.appWindow.expect(pkg);
        return true;
    }

    /** Over het kleine venster hooguit zo lang; komt er geen venster, dan zo lang; en Samsungs eigen overgang naar groot is dan ook klaar. */
    private static final int COVER = 2000, NOTHING = 5000, SETTLED = 120;
    private OpeningView opening;
    private boolean openedLarge;

    /**
     * Verbergt met de zwevende kaart dat een app eerst in een klein venster opent. Tikken gaan er gewoon door, ook die op
     * Samsungs knop. Geeft false als dat hier niet kan of niet nodig is; dan groeit de tegel gewoon uit.
     */
    static boolean cover(App a, android.graphics.RectF from) { return instance != null && instance.showOpening(a, from); }

    private boolean showOpening(App a, android.graphics.RectF from) { return Can.newDex() && android.animation.ValueAnimator.areAnimatorsEnabled() && showCard(a, from, t("{0} wordt geopend", a.label), NOTHING, false); }

    private boolean showCard(final App a, android.graphics.RectF from, String text, int longest, boolean closes) {
        removeOpening();
        // Draait DeX op het toestel zelf, dan bedekt de kaart enkel de pagina waarmee we een app sluiten.
        if (targetDisplay() < (closes ? Display.DEFAULT_DISPLAY : Display.DEFAULT_DISPLAY + 1) || !screen()) return false;
        final OpeningView v = new OpeningView(screen, text, a.card, a.color, from, u, width, height);
        if (closes) v.closes();
        try { add(v, layer(width, height, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE)); }
        catch (RuntimeException e) { Log.w("Vistryx", "Kon de openingsanimatie niet tonen", e); Report.log("card: not shown, " + why(e)); return false; }
        opening = v;
        openedLarge = false;
        handler.postDelayed(uncover, longest);
        final int w = v.cardWidth(), h = Math.round(w * (float) a.card.getHeight() / a.card.getWidth());
        if (a.card.getWidth() < w) new Thread(new Runnable() {
            @Override public void run() {
                final android.graphics.Bitmap b = a.larger(DexHomeService.this, w, h);
                if (b != null) handler.post(new Runnable() { @Override public void run() { if (opening == v) v.detail(b); } });
            }
        }).start();
        return true;
    }

    private void uncoverIn(int ms) {
        handler.removeCallbacks(uncover);
        if (opening != null) handler.postDelayed(uncover, ms);
    }

    private final Runnable uncover = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            final OpeningView v = opening;
            if (v == null) return;
            v.leave(openedLarge, new Runnable() { @Override public void run() { if (opening == v) removeOpening(); } });
        }
    };

    /** De app kwam niet, of we staan zelf weer vooraan. */
    static void uncover() { if (instance != null && !instance.covering()) instance.uncover.run(); }

    /** De kaart van het sluiten bedekt de pagina van Android en beslist zelf wanneer ze weggaat. */
    private boolean covering() { return toClose != null || opening != null && opening.isClosing(); }

    private void removeOpening() {
        handler.removeCallbacks(uncover);
        if (opening == null) return;
        opening.stop();
        remove(opening);
        opening = null;
    }

    // ---------------------------------------------------------------- een app sluiten

    private App toClose;
    private final CloseApp closer = new CloseApp(new CloseApp.Screen() {
        @Override public boolean start(boolean page) {
            TvActivity.lastLaunch = SystemClock.uptimeMillis();
            appWindow.stop();
            Intent i = page ? page(toClose) : App.intent(toClose.component, true);
            try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Dex.fullscreen(DexHomeService.this, targetDisplay())); return true; }
            catch (RuntimeException e) { Log.w("Vistryx", "Kon de app niet sluiten", e); return false; }
        }
        @Override public Rect place(int window) { return placeOf(window); }
        @Override public Rect size() { return tvSize(); }
        @Override public float density() { return tvDensity(); }
        @Override public boolean tap(float x, float y) { return tapTv(x, y); }
        @Override public boolean stopped() { return Running.stopped(DexHomeService.this, toClose.component.getPackageName()); }
        @Override public int press(boolean confirm) { return nodes().forceStop(toClose.label, confirm); }
        @Override public void finished(boolean closed) {
            Report.log("close: card " + (opening == null ? "gone" : "still on top") + ", " + (closed ? "closed" : "not closed"));
            closeDone(closed);
        }
    }, handler);

    /** De pagina van Android over deze app, met de knop Gedwongen stoppen. */
    static Intent page(App a) {
        return new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", a.component.getPackageName(), null)).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    boolean reads() {
        AccessibilityServiceInfo i = getServiceInfo();
        return i != null && (i.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0;
    }

    /** Mogen we weten welke vensters er staan? Op Android 8 tot 10 vragen we dat niet. */
    private boolean seesWindows() {
        AccessibilityServiceInfo i = Can.sdk < 30 ? null : getServiceInfo();
        return i != null && reads() && (i.flags & AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS) != 0;
    }

    /** Sluit deze app achter de zwevende kaart. Geeft false als de dienst dat op dit toestel niet mag of kan. */
    static boolean close(App a, android.graphics.RectF from) { return instance != null && instance.closeNow(a, from); }

    private boolean closeNow(App a, android.graphics.RectF from) {
        if (targetDisplay() < 0 || !reads()) return false;
        if (toClose != null) return true; // al bezig
        toClose = a;
        // Ook als animaties uitstaan, dan zonder vlucht: hier dient de kaart om de pagina van Android te bedekken.
        boolean covered = showCard(a, android.animation.ValueAnimator.areAnimatorsEnabled() ? from : null, t("{0} wordt gesloten", a.label), 9000, true);
        Report.log("close: " + (covered ? "card on top" : "no card") + ", animations " + android.animation.ValueAnimator.areAnimatorsEnabled());
        final String pkg = a.component.getPackageName();
        final App now = a;
        handler.postDelayed(new Runnable() {
            @Override public void run() { if (toClose == now && !closer.start(pkg, !Can.newDex())) closeDone(false); }
        }, opening == null ? 0 : OpeningView.DARK);
        return true;
    }

    private void closeDone(boolean closed) {
        App a = toClose;
        toClose = null;
        openedLarge = false;
        int target = targetDisplay();
        if (a == null || target < 0) { uncoverIn(0); return; }
        if (closed) {
            closing.expect(null);
            Running.forget(store, a.component.getPackageName());
            Running.changed();
            Dex.openTv(this, target);
            if (opening == null) { tell(t("{0} is gesloten", a.label)); return; }
            opening.done(t("{0} is gesloten", a.label));
            uncoverIn(4000);
            backSince = 0;
            doneSince = SystemClock.uptimeMillis();
            handler.post(uncoverHome);
            return;
        }
        // Dan kan je het zelf op de pagina van Android.
        try { startActivity(page(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Dex.fullscreen(this, target)); } catch (RuntimeException e) { Log.w("Vistryx", "Geen App-info", e); }
        uncoverIn(400);
        tell(t("Tik op \"Gedwongen stoppen\" om {0} te sluiten.", a.label));
    }

    private long backSince, doneSince;

    /** De kaart gaat pas weg als ons startscherm eronder klaar is, anders zie je Instellingen nog even. */
    private final Runnable uncoverHome = new Runnable() {
        @Override public void run() {
            if (opening == null || toClose != null) return;
            long now = SystemClock.uptimeMillis();
            if (visibleScreen() == null || !TvActivity.focused) backSince = 0; else if (backSince == 0) backSince = now;
            if (backSince > 0 && now - backSince >= 700 && now - doneSince >= OpeningView.DONE_MS) uncover.run(); else handler.postDelayed(this, 50);
        }
    };

    OpeningView openingForTest() { return opening; }

    @android.annotation.TargetApi(30)
    private java.util.List<android.view.accessibility.AccessibilityWindowInfo> windowsHere() {
        android.util.SparseArray<java.util.List<android.view.accessibility.AccessibilityWindowInfo>> all = getWindowsOnAllDisplays();
        java.util.List<android.view.accessibility.AccessibilityWindowInfo> here = all == null ? null : all.get(targetDisplay());
        return here == null ? java.util.Collections.<android.view.accessibility.AccessibilityWindowInfo>emptyList() : here;
    }

    private static CharSequence owner(android.view.accessibility.AccessibilityWindowInfo w) {
        android.view.accessibility.AccessibilityNodeInfo n = w.getRoot();
        return n == null ? null : n.getPackageName();
    }

    /** Een melding van de app zelf, binnen haar venster: de titelbalk blijft dan vrij. Android rekent bij zo'n melding soms de rand van het venster mee. */
    private boolean partOf(android.view.accessibility.AccessibilityWindowInfo message, android.view.accessibility.AccessibilityWindowInfo app) {
        Rect in = new Rect(), out = new Rect();
        message.getBoundsInScreen(in);
        app.getBoundsInScreen(out);
        int top = out.top;
        out.inset(-48, -48);
        boolean inside = out.contains(in);
        CharSequence a = owner(message), b = owner(app);
        if (a == null || b == null) return inside;
        // Van een andere app, zoals een vraag om toestemming: enkel als ze de titelbalk niet raakt.
        if (!a.toString().contentEquals(b)) return inside && in.top >= top + 40;
        return inside || !a.toString().equals(getPackageName());
    }

    /** Zie AppWindow.Screen. De titelbalk is een smal venster van het systeem boven de melding. */
    @android.annotation.TargetApi(30)
    Rect behindMessage(String app) {
        android.view.accessibility.AccessibilityWindowInfo message = null;
        for (android.view.accessibility.AccessibilityWindowInfo w : windowsHere())
            if (w.getType() == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && (w.isFocused() || w.isActive())) { message = w; break; }
        CharSequence owner = message == null ? null : owner(message);
        if (owner == null || !owner.toString().equals(app)) return null;
        Rect m = new Rect(), r = new Rect();
        message.getRoot().getBoundsInScreen(m);
        Display d = getSystemService(DisplayManager.class).getDisplay(targetDisplay());
        if (d == null) return null;
        android.graphics.Point p = new android.graphics.Point();
        d.getRealSize(p);
        float bar = TvActivity.BAR * createDisplayContext(d).getResources().getDisplayMetrics().density;
        for (android.view.accessibility.AccessibilityWindowInfo w : windowsHere()) {
            if (w.getType() == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) continue;
            w.getBoundsInScreen(r);
            if (Math.abs(r.height() - bar) <= bar / 4 && r.width() < p.x && r.left <= m.left && r.right >= m.right && r.top <= m.top) return new Rect(r.left, r.top, r.right, Math.max(r.bottom, m.bottom));
        }
        return new Rect();
    }

    @android.annotation.TargetApi(30)
    private String describeWindows() {
        StringBuilder b = new StringBuilder();
        Rect r = new Rect();
        for (android.view.accessibility.AccessibilityWindowInfo w : windowsHere()) {
            w.getBoundsInScreen(r);
            b.append(b.length() == 0 ? "" : " | ").append("type ").append(w.getType()).append(" layer ").append(w.getLayer()).append(w.isFocused() ? " focused" : "")
                    .append(' ').append(r.width()).append('x').append(r.height()).append(" at ").append(r.left).append(',').append(r.top);
        }
        return b.length() == 0 ? "no windows" : b.toString();
    }

    /** Enkel de plaats van het venster: van wat erin staat vragen we niets op. */
    @android.annotation.TargetApi(30)
    Rect placeOf(int window) {
        java.util.List<android.view.accessibility.AccessibilityWindowInfo> here = windowsHere();
        for (android.view.accessibility.AccessibilityWindowInfo w : here) {
            if (w.getId() != window) continue;
            Rect r = new Rect();
            for (android.view.accessibility.AccessibilityWindowInfo o : here)
                if (o.getLayer() > w.getLayer() && o.getType() == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION && (o.isFocused() || o.isActive()) && !partOf(o, w)) return r;
            w.getBoundsInScreen(r);
            // Android kan de titelbalk hier weglaten, want die is van het systeem. Het buitenste kader van de app telt hem wel mee.
            android.view.accessibility.AccessibilityNodeInfo frame = w.getRoot();
            if (frame != null) {
                Rect f = new Rect();
                frame.getBoundsInScreen(f);
                if (f.left == r.left && f.right == r.right && f.top < r.top) r.top = f.top;
            }
            return r;
        }
        return null;
    }

    /** Een tik op om het even welke plaats van een scherm, ook buiten onze eigen vensters. */
    @android.annotation.TargetApi(30)
    static boolean tapOn(int display, float x, float y) {
        if (instance == null) return false;
        Path p = new Path();
        p.moveTo(x, y);
        return instance.dispatchGesture(new GestureDescription.Builder().setDisplayId(display)
                .addStroke(new GestureDescription.StrokeDescription(p, 0, 50)).build(), null, null);
    }

    private GestureDescription.Builder where(GestureDescription.Builder b) { return Can.sdk >= 30 ? b.setDisplayId(screenId) : b; }

    // ---------------------------------------------------------------- schermtoetsenbord

    @Override
    public android.accessibilityservice.InputMethod onCreateInputMethod() {
        return new Typing(this, new Typing.Listener() {
            @Override public void started(boolean restarting) {
                handler.removeCallbacks(closeLater);
                if (textField() == null) closeKeyboard(); else fieldChosen();
                if (!restarting && remote != null) remote.newField();
                tellField();
            }
            @Override public void finished() { handler.postDelayed(closeLater, 300); }
        });
    }

    /** Voor Android 13 horen we enkel dat er iets anders gekozen is, niet of je er kan typen. */
    private void fieldMoved(final boolean other) {
        handler.removeCallbacks(lookAtField);
        if (other && remote != null) remote.newField();
        handler.postDelayed(lookAtField, 250);
    }

    private final Runnable lookAtField = new Runnable() {
        @Override public void run() {
            if (keyboard != null && !hasField()) closeKeyboard();
            tellField();
        }
    };

    /** Kan er nu getypt worden in een andere app? */
    boolean hasField() { return Can.keys() ? textField() != null : nodes().field() != null; }

    private final Runnable closeLater = new Runnable() { @Override public void run() { closeKeyboard(); tellField(); } };

    /** Het actieve tekstveld, of null. */
    EditorInfo textField() {
        if (!Can.keys()) return null;
        android.accessibilityservice.InputMethod m = getInputMethod();
        if (m == null || !m.getCurrentInputStarted() || m.getCurrentInputConnection() == null) return null;
        EditorInfo e = m.getCurrentInputEditorInfo();
        return e == null || e.inputType == InputType.TYPE_NULL ? null : e;
    }

    /** Enkel openen als de controller net gebruikt is; met een echt toetsenbord blijft het weg. */
    private void fieldChosen() {
        if (store == null || !store.padKeyboard() || keyboard != null || TvActivity.focused) return;
        if (SystemClock.uptimeMillis() - lastA > CLICK_TO_FIELD) return;
        handler.removeCallbacks(openLater);
        handler.postDelayed(openLater, 150);
    }

    private final Runnable openLater = new Runnable() {
        @Override public void run() { if (hasField()) openKeyboard(); }
    };

    KeyboardView keyboardForTest() { return keyboard; }
    View layerForTest() { return cursorLayer; }
    boolean guardingForTest() { return guarding; }
    float[] cursorForTest() { return cursorShown ? new float[] {cx, cy} : null; }
    boolean wantsStickForTest() { return motionSources != 0; }

    void openKeyboard() {
        if (keyboard != null || !screen()) return;
        KeyboardView v = new KeyboardView(screen, u, Theme.of(this, store), buttons.keyboardHint(), new KeyboardView.Listener() {
            @Override public void text(String s) { type(s); }
            @Override public void action(int what) { keyboardAction(what); }
        });
        keyboardPlace = layer(v.wantWidth(), v.wantHeight(), 0);
        keyboardPlace.x = (width - v.wantWidth()) / 2;
        // Koos je met de muis een veld onderaan, dan komt het toetsenbord bovenaan.
        place(cursorShown && cy > height * .55f);
        try {
            add(v, keyboardPlace);
        } catch (RuntimeException e) {
            Log.w("Vistryx", "Kon het toetsenbord niet tonen", e);
            return;
        }
        keyboard = v;
        // De muispijl moet boven het toetsenbord liggen.
        boolean shown = cursorShown;
        remove(cursorLayer);
        cursorLayer = null;
        guarding = false;
        if (shown) showCursor();
        getSoftKeyboardController().setShowMode(SHOW_MODE_HIDDEN);
        update();
    }

    private void place(boolean top) {
        int m = Math.round(16 * u);
        keyboardPlace.y = top ? m : height - keyboardPlace.height - m;
    }

    private void closeKeyboard() {
        handler.removeCallbacks(openLater);
        handler.removeCallbacks(closeLater);
        if (keyboard == null) return;
        remove(keyboard);
        keyboard = null;
        getSoftKeyboardController().setShowMode(SHOW_MODE_AUTO);
        update();
    }

    private boolean overKeyboard() {
        return cx >= keyboardPlace.x && cx < keyboardPlace.x + keyboardPlace.width
                && cy >= keyboardPlace.y && cy < keyboardPlace.y + keyboardPlace.height;
    }

    /** Controllerknoppen zolang het toetsenbord openstaat. */
    private boolean keyboardKey(int k) {
        if (!keyboardAct(k)) return false;
        Rumble.play(store, k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT ? Rumble.MOVE : Rumble.TYPE);
        return true;
    }

    private boolean keyboardAct(int k) {
        Sounds.play(k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT ? Sounds.MOVE
                : k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_BUTTON_SELECT ? Sounds.BACK : Sounds.TYPE);
        switch (k) {
            case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: keyboard.press(); return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: keyboard.move(-1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: keyboard.move(1, 0); return true;
            case KeyEvent.KEYCODE_DPAD_UP: keyboard.move(0, -1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN: keyboard.move(0, 1); return true;
            case KeyEvent.KEYCODE_BUTTON_X: keyboardAction(KeyboardView.BACKSPACE); return true;
            case KeyEvent.KEYCODE_BUTTON_Y: type(" "); return true;
            case KeyEvent.KEYCODE_BUTTON_L1: keyboardAction(KeyboardView.LEFT); return true;
            case KeyEvent.KEYCODE_BUTTON_R1: keyboardAction(KeyboardView.RIGHT); return true;
            case KeyEvent.KEYCODE_BUTTON_START: keyboardAction(KeyboardView.ENTER); return true;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_BUTTON_SELECT:
                closeKeyboard();
                return true;
            default: return false;
        }
    }

    private void type(String s) {
        if (!hasField()) { closeKeyboard(); return; }
        commit(s);
    }

    void commit(String s) { if (!Can.keys()) nodes().type(0, s); else getInputMethod().getCurrentInputConnection().commitText(s, 1, null); }

    private void keyboardAction(int what) {
        if (what == KeyboardView.CLOSE) { closeKeyboard(); return; }
        if (what == KeyboardView.SWAP) {
            place(keyboardPlace.y > height / 3);
            if (Can.layers(this)) windows.updateViewLayout(keyboard, keyboardPlace);
            return;
        }
        if (!Can.keys()) {
            if (!hasField()) { closeKeyboard(); return; }
            if (what != KeyboardView.ENTER) { if (what == KeyboardView.BACKSPACE) erase(1); else nodes().move(what == KeyboardView.LEFT ? -1 : 1); }
            else if (!nodes().enter()) tell(t("Enter lukt hier niet. Kies in de app zelf de zoekknop."));
            return;
        }
        EditorInfo e = textField();
        if (e == null) { closeKeyboard(); return; }
        if (what == KeyboardView.ENTER) {
            int a = e.imeOptions & EditorInfo.IME_MASK_ACTION;
            if ((e.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) == 0
                    && a != EditorInfo.IME_ACTION_NONE && a != EditorInfo.IME_ACTION_UNSPECIFIED) {
                getInputMethod().getCurrentInputConnection().performEditorAction(a);
            } else {
                send(KeyEvent.KEYCODE_ENTER);
            }
        } else {
            send(what == KeyboardView.BACKSPACE ? KeyEvent.KEYCODE_DEL
                    : what == KeyboardView.LEFT ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
        }
    }

    void send(int key) {
        long t = SystemClock.uptimeMillis();
        for (int a = KeyEvent.ACTION_DOWN; a <= KeyEvent.ACTION_UP; a++) {
            getInputMethod().getCurrentInputConnection().sendKeyEvent(new KeyEvent(t, t, a, key, 0, 0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD | KeyEvent.FLAG_KEEP_TOUCH_MODE));
        }
    }

    // ---------------------------------------------------------------- opladen

    private ChargeView chargeView;
    private final Charging charging = new Charging(new Charging.Listener() {
        @Override public void show(int level, boolean full) { showCharging(level, full, 0); }
    });

    /** Linksboven, boven elke app. Tijdens de start van DeX wachten we tot de opstartanimatie voorbij is. */
    private void showCharging(final int level, final boolean full, final int tries) {
        if (targetDisplay() < 0) return;
        if (Dex.starting() && tries < 8) {
            handler.postDelayed(new Runnable() { @Override public void run() { showCharging(level, full, tries + 1); } }, 2000);
            return;
        }
        if (!screen()) return;
        remove(chargeView);
        final ChargeView v = chargeView = new ChargeView(screen, width / 1920f, level, full);
        try {
            WindowManager.LayoutParams p = layer(v.wantWidth(), v.wantHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            add(v, p);
        } catch (RuntimeException e) {
            Log.w("Vistryx", "Kon de oplaadmelding niet tonen", e);
            chargeView = null;
            return;
        }
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (chargeView != v) return;
                remove(v);
                chargeView = null;
            }
        }, v.duration() + 100);
    }

    ChargeView chargeForTest() { return chargeView; }

    // ---------------------------------------------------------------- volume

    /** Android meldt elke wijziging, ook die van een toetsenbord, een andere app of de knoppen van de tablet. */
    private static final String VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION", MUTE_CHANGED = "android.media.STREAM_MUTE_CHANGED_ACTION",
            VOLUME_STREAM = "android.media.EXTRA_VOLUME_STREAM_TYPE";
    private VolumeView volumeView;
    /** Laatst bekende stand in %, en of het geluid gedempt is. */
    private int volume;
    private boolean muted;

    private final BroadcastReceiver volumeReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (i.getIntExtra(VOLUME_STREAM, -1) != AudioManager.STREAM_MUSIC) return;
            int before = volume;
            // Bij de start van DeX wisselt Android zelf van uitgang; dat heb jij niet gedaan.
            if (readVolume() && !Dex.starting()) showVolume(before, 0);
        }
    };

    /** Leest de stand. Geeft true als er iets veranderd is. */
    private boolean readVolume() {
        AudioManager m = getSystemService(AudioManager.class);
        int max = m.getStreamMaxVolume(AudioManager.STREAM_MUSIC), was = volume;
        boolean wasMuted = muted;
        muted = m.isStreamMute(AudioManager.STREAM_MUSIC);
        int now = max <= 0 ? 0 : Math.round(100f * m.getStreamVolume(AudioManager.STREAM_MUSIC) / max);
        // Gedempt geeft Android 0 terug; de balk blijft dan op de vorige stand staan.
        if (!muted || now > 0) volume = now;
        return volume != was || muted != wasMuted;
    }

    /** Staat DeX aan, en kan de tablet het volume regelen? */
    static boolean showsVolume() {
        DexHomeService s = instance;
        return s != null && s.targetDisplay() >= 0 && !s.getSystemService(AudioManager.class).isVolumeFixed();
    }

    /** Na een druk op een volumeknop, ook als het al op 0% of 100% stond. way: 1 luider, -1 stiller, 0 dempen. */
    static void volumePressed(int way) {
        DexHomeService s = instance;
        if (s == null) return;
        int before = s.volume;
        boolean changed = s.readVolume();
        s.showVolume(before, changed || s.muted ? 0 : way);
    }

    private void showVolume(int before, int end) {
        if (targetDisplay() < 0 || !screen()) return;
        if (volumeView == null) {
            final VolumeView[] own = new VolumeView[1];
            final VolumeView v = own[0] = new VolumeView(screen, width / 1920f, before, new Runnable() {
                @Override public void run() {
                    remove(own[0]);
                    if (volumeView == own[0]) volumeView = null;
                }
            });
            try {
                WindowManager.LayoutParams p = layer(v.wantWidth(), v.wantHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
                if (chargeView != null && ((WindowManager.LayoutParams) chargeView.getLayoutParams()).x == 0) {
                    p.y = Math.round(132 * width / 1920f); // onder de oplaadmelding
                }
                add(v, p);
            } catch (RuntimeException e) {
                Log.w("Vistryx", "Kon het volume niet tonen", e);
                return;
            }
            volumeView = v;
        }
        volumeView.set(volume, muted, end);
    }

    VolumeView volumeForTest() { return volumeView; }

    // ---------------------------------------------------------------- gsm als afstandsbediening

    /** De afstandsbediening terwijl ze loopt, of null. */
    static Remote remote() { return instance == null ? null : instance.remote; }
    static String remoteError() { return instance == null ? null : instance.remoteError; }

    /** Loopt enkel terwijl DeX actief is en jij ze aanzette. */
    private void updateRemote() {
        if (!store.remote() || targetDisplay() < 0) { stopRemote(); return; }
        if (remote == null) {
            try {
                remote = new Remote(this, store, handler, remoteHost);
                remoteError = null;
            } catch (java.io.IOException e) {
                Log.w("Vistryx", "Afstandsbediening start niet", e);
                remoteError = t("De afstandsbediening kon niet starten. Zet ze uit en weer aan.");
                return;
            }
        }
        remote.language(dimattie123.vistryx.link.Language.code());
        remote.does(Can.does(this));
        tellField();
    }

    /** Opent het aan/uit-menu van Android. False: de dienst staat uit. */
    static boolean powerOff() {
        if (instance == null) return false;
        instance.powerMenu();
        return true;
    }

    /**
     * Het menu van Android zelf. Een app kan niet kiezen op welk scherm het komt: gewone Android neemt het hoofdscherm, dus de tablet.
     * Merken we het niet op de tv, dan zeggen we daar waar je moet kijken.
     */
    private void powerMenu() {
        menuOnTv = false;
        if (!performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)) { tell(t("Het aan/uit-menu opent niet. Hou de aan/uit-knop van je toestel ingedrukt.")); return; }
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (menuOnTv) return;
                TvActivity a = ourScreen();
                if (a != null) a.lookAtTablet(); else tell(t("Kies Power off in het aan/uit-menu op je toestel."));
            }
        }, 1200);
    }

    private boolean menuOnTv;

    private void tell(String s) { Toast.makeText(screen() ? screen : this, s, Toast.LENGTH_LONG).show(); }

    private void stopRemote() {
        remoteError = null;
        dragging = false;
        scrollX = scrollY = 0;
        if (remote == null) return;
        remote.stop();
        remote = null;
    }

    private final Remote.Host remoteHost = new Remote.Host() {
        @Override public void command(String line) {
            try { obey(line); } catch (IllegalArgumentException e) { Log.w("Vistryx", "Onbekende opdracht van de gsm"); }
        }

        @Override public void pin(String name, String pin) {
            pinName = name;
            pinCode = pin;
            pinTries = 0;
            if (pin != null) pinFailed = false;
            removePin();
            placePin();
            SetupActivity.pinChanged();
            if (Remote.listener != null) Remote.listener.run();
        }

        @Override public boolean pinFailed() { return pinFailed && SetupActivity.open == null; }

        @Override public void language(String code) {
            if (code.equals(dimattie123.vistryx.link.Language.code())) return;
            dimattie123.vistryx.link.Language.set(DexHomeService.this, code);
            updateRemote();
            TvActivity.languageChanged();
        }

        @Override public void clients(String joined) {
            if (joined != null && screen()) Toast.makeText(screen, joined + t(" is verbonden als afstandsbediening"), Toast.LENGTH_SHORT).show();
        }
    };

    private int pinTries;
    private View pinUnder;
    private boolean pinFailed;

    /** Naam van de gsm en pincode, voor het scherm op het toestel zelf; null als niemand koppelt. */
    static String[] pin() { return instance == null || instance.pinCode == null ? null : new String[] {instance.pinName, instance.pinCode}; }

    private final Runnable pinAgain = new Runnable() { @Override public void run() { placePin(); } };

    private void removePin() {
        handler.removeCallbacks(checkPin);
        // In ons eigen scherm kan ze al weg zijn, als dat opnieuw opgebouwd werd.
        if (pinIn == null || pinView != null && pinView.getParent() != null) remove(pinView);
        pinView = null;
        pinIn = null;
        if (pinUnder != null && pinUnder.getParent() != null) remove(pinUnder);
        pinUnder = null;
    }

    /** Ons tv-scherm als het nu echt te zien is op het DeX-scherm. */
    private TvActivity visibleScreen() {
        TvActivity a = TvActivity.current;
        return a != null && TvActivity.resumed && TvActivity.shownOn == targetDisplay() && !a.isFinishing() ? a : null;
    }

    /** Ons scherm kwam in beeld, ging weg of werd opnieuw opgebouwd. */
    static void screenChanged() { if (instance != null && instance.pinCode != null) instance.placePin(); }

    /**
     * Zet de pincode waar je ze zeker ziet: in ons eigen scherm als dat open is, en anders in een laag boven de andere app.
     * Op een Tab S7 FE (Android 14) kwam er met enkel die laag soms niets op de tv.
     */
    private void placePin() {
        if (pinCode == null) return;
        TvActivity in = visibleScreen();
        if (pinView != null && pinIn == in && (in == null || pinView.getParent() != null && pinView.isAttachedToWindow())) return;
        removePin();
        pinIn = in;
        if (in != null) pinView = box(in, 190, PIN_SIZES, pinLines());
        else {
            if (screen()) pinView = box(null, 190, PIN_SIZES, pinLines());
            if (pinView == null) { dropScreen(); if (screen()) pinView = box(null, 190, PIN_SIZES, pinLines()); }
        }
        // Is ons scherm wel te zien maar niet aan zet, dan staat ze ook daar: van de laag weten we niet zeker of je ze ziet.
        TvActivity under = in == null && TvActivity.shownOn == targetDisplay() ? TvActivity.started : null;
        if (under != null && !under.isFinishing()) pinUnder = box(under, 190, PIN_SIZES, pinLines());
        Report.log("pin: " + (in != null ? "in our own screen" : (pinView == null ? "not shown" : "above the app") + (pinUnder != null ? ", also in our own screen" : "")) + ", display " + targetDisplay());
        handler.postDelayed(checkPin, 700);
    }

    private static final float[] PIN_SIZES = {17, 44, 12.5f};

    private String[] pinLines() {
        return new String[] {pinName + t(" wil verbinden"), pinCode.substring(0, 3) + " " + pinCode.substring(3),
                t("Geef deze pincode in op je gsm. Herken je dit toestel niet? Doe dan niets.")};
    }

    /** Staat ze er echt? Zo niet, dan nog eens, en daarna openen we ons eigen scherm om ze daar te tonen. */
    private final Runnable checkPin = new Runnable() {
        @Override public void run() {
            if (pinCode == null) return;
            if (placed(pinView)) { pinFailed = false; return; }
            pinFailed = pinTries > 0;
            Report.log("pin: not visible, try " + (pinTries + 1));
            if (pinTries++ == 0) { dropScreen(); placePin(); }
            else if (pinTries == 2 && targetDisplay() >= 0) { removePin(); Dex.openTv(DexHomeService.this, targetDisplay()); handler.postDelayed(this, 3000); }
        }
    };

    /** Een venster met drie regels in het midden van de tv, in ons eigen scherm of boven alles; null als dat niet lukt. */
    private View box(TvActivity in, int high, float[] sizes, String... lines) {
        Theme th = Theme.of(this, store);
        Context c = in != null ? in : screen;
        float u = in != null ? in.unit() : this.u;
        android.widget.LinearLayout l = new android.widget.LinearLayout(c);
        l.setOrientation(android.widget.LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        int pad = Math.round(26 * u);
        l.setPadding(pad, pad, pad, pad);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(th.panel);
        g.setCornerRadius(18 * u);
        g.setStroke(Math.max(1, Math.round(1.5f * u)), th.sub);
        l.setBackground(g);
        for (int i = 0; i < 3; i++) {
            android.widget.TextView t = new android.widget.TextView(c);
            t.setText(lines[i]);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sizes[i] * u);
            t.setTextColor(i == 2 ? th.sub : th.text);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Math.round(4 * u), 0, Math.round(4 * u));
            l.addView(t);
        }
        int w = Math.round(400 * u), h = Math.round(high * u);
        if (in != null) {
            l.setZ(100);
            in.addContentView(l, new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
            return l;
        }
        WindowManager.LayoutParams p = layer(w, h, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        p.x = (width - w) / 2;
        p.y = (height - h) / 2;
        try {
            add(l, p);
            return l;
        } catch (RuntimeException e) {
            Log.w("Vistryx", "Kon het venster niet tonen", e);
            Report.log("layer above apps failed: " + e.getClass().getSimpleName());
            return null;
        }
    }

    View pinForTest() { return pinView; }

    /** Ons eigen scherm als het vooraan staat. Dat krijgt opdrachten rechtstreeks, ook als je net de tablet aanraakte. */
    private TvActivity ourScreen() {
        return TvActivity.current != null && (TvActivity.focused || front.equals(getPackageName())) ? TvActivity.current : null;
    }

    private void tellField() {
        if (remote == null) return;
        EditorInfo e = textField();
        int state = ourScreen() != null ? 2 : e == null ? 0 : 1;
        if (state == 0 && !Can.keys()) {
            android.view.accessibility.AccessibilityNodeInfo f = nodes().field();
            state = f == null ? 0 : f.isPassword() ? 3 : 1;
        } else if (state == 1) {
            int cls = e.inputType & InputType.TYPE_MASK_CLASS, v = e.inputType & InputType.TYPE_MASK_VARIATION;
            if (cls == InputType.TYPE_CLASS_TEXT && (v == InputType.TYPE_TEXT_VARIATION_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
                    || cls == InputType.TYPE_CLASS_NUMBER && v == InputType.TYPE_NUMBER_VARIATION_PASSWORD) state = 3;
        }
        remote.field(state);
    }

    private static float number(String[] p, int i, float lo, float hi) {
        float v = i < p.length ? Float.parseFloat(p[i]) : Float.NaN;
        if (Float.isNaN(v)) throw new IllegalArgumentException();
        return clamp(v, lo, hi);
    }

    /** Eén regel van de gsm; de letters staan ook in de gsm-app (Conn.java). Plaatsen zijn een deel van het scherm, 0 tot 1. */
    private void obey(String line) {
        if (line.startsWith("t ")) { // t <aantal wissen> <tekst>
            int i = line.indexOf(' ', 2);
            if (i < 0) throw new IllegalArgumentException();
            typeFromPhone(Math.max(0, Math.min(500, Integer.parseInt(line.substring(2, i)))), line.substring(i + 1));
            return;
        }
        String[] p = line.split(" ");
        if (p.length == 0) throw new IllegalArgumentException();
        char what = p[0].length() == 1 ? p[0].charAt(0) : 0;
        if (what == 'b' && p.length == 2) { button(p[1]); return; }
        if (what == 'e' && p.length == 2) { edit(p[1]); return; }
        if (what == 'q') { sendApps(); return; }
        if (line.equals("list")) { sendChoice(); return; }
        if (line.equals("follow")) { store.phoneApps(null); sendChoice(); return; }
        if (p[0].equals("choose")) { choose(p); return; }
        if (what == 'g' && p.length == 2) { openApp(p[1]); return; }
        if (p[0].equals("open") && p.length == 2) { openVideo(p[1]); return; }
        if (!screen()) return;
        switch (what) {
            case 'm': padListener.pointer(number(p, 1, -1, 1), number(p, 2, -1, 1)); break;
            case 'c': showCursor(); tap(cx, cy, false); break;
            case 'l': showCursor(); tap(cx, cy, true); break;
            case 'd': showCursor(); dragging = true; dragX = cx; dragY = cy; break;
            case 'u':
                if (dragging) drag(dragX, dragY, cx, cy);
                dragging = false;
                break;
            case 's':
                scrollX += number(p, 1, -1, 1) * height;
                scrollY += number(p, 2, -1, 1) * height;
                scrollFromPhone();
                break;
            default: throw new IllegalArgumentException();
        }
    }

    /** Android voert één veeg tegelijk uit; wat intussen bijkomt, zit in de volgende. */
    private void scrollFromPhone() {
        if (swiping || remote == null || !screen()) return;
        float dx = Math.abs(scrollX) > Math.abs(scrollY) ? scrollX : 0, dy = dx == 0 ? scrollY : 0;
        if (Math.abs(dx + dy) < 12 * u) return;
        if (!Can.gestures()) {
            TvActivity tv = ourScreen();
            if (tv != null) { tv.scrollAt(cx, cy, dy); scrollX = scrollY = 0; return; }
            if (Math.abs(dx + dy) < height * .12f) return; // een app schuift hier telkens een heel stuk
            scrollX = scrollY = 0;
            nodes().scroll(cx, cy, dx + dy < 0);
            return;
        }
        scrollX = scrollY = 0;
        float mx = width * .06f, my = height * .08f;
        dx = clamp(dx, -width * .8f, width * .8f);
        dy = clamp(dy, -height * .75f, height * .75f);
        float sx = clamp(cx, mx + Math.max(0, -dx), width - mx - Math.max(0, dx));
        float sy = clamp(cy, my + Math.max(0, -dy), height - my - Math.max(0, dy));
        swiping = gesture(sx, sy, sx + dx, sy + dy, 100, new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription g) { swiping = false; scrollFromPhone(); }
            @Override public void onCancelled(GestureDescription g) { swiping = false; scrollX = scrollY = 0; }
        });
    }

    /** Er is een andere soort tegels gekozen: een verbonden gsm krijgt ze meteen. */
    static void tilesChanged() { if (instance != null && instance.remote != null) instance.sendApps(); }

    /** De gekozen apps als tegels naar de gsm. */
    private void sendApps() {
        final Remote to = remote;
        final java.util.List<String> ids = store.phoneApps();
        new Thread("tegels") {
            @Override public void run() {
                final java.util.List<byte[]> out = new java.util.ArrayList<byte[]>();
                for (App a : App.some(getApplicationContext(), ids, 360, 202)) {
                    byte[] b = Remote.tile(a.id, a);
                    if (b != null) out.add(b);
                }
                handler.post(new Runnable() { @Override public void run() { if (to != null && remote == to) to.apps(out); } });
            }
        }.start();
    }

    /** Telt de vragen om de keuzelijst: een nieuwe vraag stopt de beelden van de vorige. */
    private volatile int listing;

    /** Alle apps om uit te kiezen op de gsm: eerst de gekozen apps in hun volgorde, dan de rest op naam. De beelden volgen een voor een. */
    private void sendChoice() {
        final Remote to = remote;
        final int mine = ++listing;
        final java.util.List<String> chosen = store.phoneApps();
        final boolean own = store.ownPhoneApps();
        new Thread("keuzelijst") {
            @Override public void run() {
                final java.util.List<String> ids = new java.util.ArrayList<String>();
                final StringBuilder s = new StringBuilder("choice ").append(own ? 1 : 0);
                for (String[] a : App.names(getApplicationContext(), chosen)) {
                    ids.add(a[0]);
                    s.append('\n').append(chosen.contains(a[0]) ? 1 : 0).append(' ').append(a[0]).append(' ').append(a[1].replaceAll("\\s+", " "));
                }
                handler.post(new Runnable() { @Override public void run() { if (to != null && remote == to) to.tellAll(s.toString()); } });
                for (String id : ids) {
                    if (listing != mine || to == null || remote != to) return;
                    for (final App a : App.some(getApplicationContext(), java.util.Collections.singletonList(id), 160, 90)) {
                        handler.post(new Runnable() { @Override public void run() { if (listing == mine && remote == to) to.small(a); } });
                    }
                }
            }
        }.start();
    }

    /** "choose" met de ids in volgorde. Enkel echte apps van deze tablet tellen. */
    private void choose(String[] p) {
        java.util.Set<String> known = new java.util.HashSet<String>();
        for (String[] a : App.names(this, java.util.Collections.<String>emptyList())) known.add(a[0]);
        java.util.List<String> out = new java.util.ArrayList<String>();
        for (int i = 1; i < p.length; i++) if (known.contains(p[i]) && !out.contains(p[i])) out.add(p[i]);
        store.phoneApps(out);
    }

    /** Enkel apps die in het tabblad Apps staan. */
    private void openApp(String id) {
        ComponentName n = ComponentName.unflattenFromString(id);
        if (n == null || !store.phoneApps().contains(id)) throw new IllegalArgumentException();
        closing.expect(null);
        store.paused(false);
        hideCursor();
        TvActivity.lastLaunch = SystemClock.uptimeMillis();
        expectApp(n.getPackageName());
        try {
            startActivity(App.start(this, store, n, Running.list(this, store).contains(n.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    Dex.fullscreen(this, targetDisplay()));
            coverFor(id);
        } catch (RuntimeException e) {
            Log.w("Vistryx", "Kon de app niet openen", e);
            if (remote != null) remote.tellAll("noapp");
        }
    }

    /** Vanaf de gsm is er geen tegel om vanaf te vertrekken: dan komt de kaart zacht op. Een tegel maken kost tijd, dus niet hier. */
    private void coverFor(final String id) {
        if (!Can.newDex() || !appWindow.waiting()) return;
        final Object now = covering = new Object();
        new Thread(new Runnable() {
            @Override public void run() {
                final java.util.List<App> found = App.some(DexHomeService.this, java.util.Collections.singletonList(id), 300, 168);
                handler.post(new Runnable() { @Override public void run() { if (covering == now && appWindow.waiting() && !found.isEmpty()) cover(found.get(0), null); } });
            }
        }).start();
    }

    private Object covering;

    /** Gedeeld op de gsm. Enkel YouTube: in de app, of anders in wat de tablet voor die link gebruikt. */
    private void openVideo(String shared) {
        String url = dimattie123.vistryx.link.Video.find(shared);
        if (url == null || !url.equals(shared)) throw new IllegalArgumentException();
        closing.expect(null);
        store.paused(false);
        hideCursor();
        TvActivity.lastLaunch = SystemClock.uptimeMillis();
        expectApp(null);
        Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.os.Bundle where = Dex.fullscreen(this, targetDisplay());
        boolean ok = false;
        for (int n = url.startsWith("https://music.") ? 1 : 0; n < 2 && !ok; n++) {
            try {
                startActivity(new Intent(i).setPackage(n == 0 ? "com.google.android.youtube" : null), where);
                ok = true;
            } catch (RuntimeException e) {
                Log.w("Vistryx", "Kon de video niet openen", e);
            }
        }
        if (remote != null) remote.tellAll(ok ? "opened" : "noapp");
    }

    private static final String[] PHONE_BUTTONS = {"up", "down", "left", "right", "ok", "back", "menu"};
    private static final int[] PHONE_KEYS = {KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_MENU};
    private static final int[] PHONE_ACTIONS = {GLOBAL_ACTION_DPAD_UP, GLOBAL_ACTION_DPAD_DOWN, GLOBAL_ACTION_DPAD_LEFT,
        GLOBAL_ACTION_DPAD_RIGHT, GLOBAL_ACTION_DPAD_CENTER, GLOBAL_ACTION_BACK, 0};
    private static final String[] PHONE_MEDIA = {"voldown", "volup", "mute", "play", "prev", "next"};

    /** De speler toont zijn knoppen pas na een tik; hoe lang na die tik we nog eens kijken. Na een druk krijgt de app even om groot te worden. */
    private static final int[] FULL_AGAIN = {300, 400, 500};
    private static final int FULL_WORKS = 1100;
    private int fullTry;

    /**
     * De knop voor volledig scherm van de video zelf, zoals die van YouTube. Sluit ze ook weer: het is dezelfde knop. We tikken er
     * op zoals een vinger, kijken of er iets veranderde, en proberen het anders nog eens langs de weg voor hulpdiensten.
     */
    private void fullScreenOfVideo() {
        if (ourScreen() != null || !screen()) { fullTry++; remote.tellAll("nofull home"); return; }
        handler.post(new FullScreen(++fullTry));
    }

    private final class FullScreen implements Runnable {
        private final int mine;
        private int looks, wakes, presses;
        private boolean check;

        FullScreen(int mine) { this.mine = mine; }

        private void again(int ms) { handler.postDelayed(this, ms); }

        /** Boven het midden, want daar komt de pauzeknop. */
        private void wake() {
            wakes++;
            looks = 0;
            Rect p = nodes().player;
            tap(p.exactCenterX(), p.top + p.height() * .3f, false);
            again(FULL_AGAIN[0]);
        }

        private void end(boolean ok, String how) {
            Report.log("video full screen: " + how + ", presses " + presses + ", wakes " + wakes + ", " + nodes().seen);
            if (!ok) remote.tellAll("nofull");
        }

        @Override public void run() {
            if (mine != fullTry || remote == null) return;
            Nodes n = nodes();
            int r = n.fullScreen();
            if (presses > 0) {
                if (n.fullChanged()) { end(true, "worked"); return; }
                if (r != Nodes.PRESSED && check) { // de knoppen zijn al weg: nog eens tonen om te zien of hij veranderde
                    check = false;
                    if (r == Nodes.HIDDEN) { wake(); return; }
                }
            }
            if (r == Nodes.PRESSED) {
                if (presses == 2) { end(false, "pressed, but nothing changed"); return; }
                n.rememberFull();
                if (presses++ == 0) tap(n.button.exactCenterX(), n.button.exactCenterY(), false); else n.pressFull();
                check = true;
                again(FULL_WORKS);
                return;
            }
            if (wakes > 0 && ++looks < FULL_AGAIN.length) { again(FULL_AGAIN[looks]); return; }
            if (presses > 0) { end(true, "pressed, could not see the result"); return; }
            boolean playing = getSystemService(AudioManager.class).isMusicActive();
            // Stonden de knoppen er toch al, dan verdwenen ze door onze tik, en de eerste tik gebruikt een app soms niet. Dus nog eens.
            if (r == Nodes.HIDDEN && (wakes == 0 ? playing : wakes < 3)) { wake(); return; }
            end(false, playing ? "no button found" : "no button found, nothing playing");
        }
    }

    private void button(String name) {
        if (name.equals("full")) { fullScreenOfVideo(); return; }
        if (name.equals("home")) {
            closing.expect(null); // je gaat zelf weg, de app blijft open
            store.paused(false);
            Dex.openTv(this, targetDisplay());
            return;
        }
        for (int i = 0; i < PHONE_MEDIA.length; i++) if (PHONE_MEDIA[i].equals(name)) { Buttons.media(this, Buttons.VOLUME_DOWN + i); return; }
        for (int i = 0; i < PHONE_BUTTONS.length; i++) if (PHONE_BUTTONS[i].equals(name)) {
            hideCursor();
            TvActivity tv = ourScreen();
            if (tv != null) key(tv, PHONE_KEYS[i]);
            else if (keyboard != null) keyboardAct(PHONE_KEYS[i]);
            else if (PHONE_ACTIONS[i] == GLOBAL_ACTION_BACK) { closing.back(); performGlobalAction(GLOBAL_ACTION_BACK); }
            else if (i < WAYS.length) arrowInApp(i);
            else if (i == 4) okInApp();
            else if (!Can.keys()) nodes().press(true);
            return;
        }
        throw new IllegalArgumentException();
    }

    private static void key(TvActivity tv, int code) {
        long t = SystemClock.uptimeMillis();
        for (int a = KeyEvent.ACTION_DOWN; a <= KeyEvent.ACTION_UP; a++) {
            tv.dispatchKeyEvent(new KeyEvent(t, t, a, code, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0));
        }
    }

    private void typeFromPhone(int del, String s) {
        TvActivity tv = ourScreen();
        if (tv != null) { tv.typeFromPhone(del, s); return; }
        if (!hasField()) return;
        if (!Can.keys()) { nodes().type(del, s); return; }
        if (del > 0) erase(del);
        if (!s.isEmpty()) commit(s);
    }

    void erase(int n) { if (!Can.keys()) nodes().type(n, ""); else getInputMethod().getCurrentInputConnection().deleteSurroundingText(n, 0); }

    private void edit(String what) {
        TvActivity tv = ourScreen();
        boolean enter = what.equals("enter");
        if (!enter && !what.equals("back")) throw new IllegalArgumentException();
        if (tv != null) key(tv, enter ? KeyEvent.KEYCODE_ENTER : KeyEvent.KEYCODE_DEL);
        else if (hasField()) keyboardAction(enter ? KeyboardView.ENTER : KeyboardView.BACKSPACE);
    }

    // ---------------------------------------------------------------- schermen

    @Override public void onDisplayAdded(int id) {
        Report.displays(this, "display " + id + " added");
        askedTablet = -10000;
        boolean tv = Dex.externalDisplay(this) >= 0;
        if (tv) Dex.started();
        if (tv || !tabletDex) scheduleOpen();
        if (targetDisplay() >= 0) session(targetDisplay());
        updateRemote();
    }
    @Override public void onDisplayRemoved(int id) {
        Report.log("display " + id + " removed");
        askedTablet = -10000;
        if (targetDisplay() < 0) ended();
        update();
    }
    @Override public void onDisplayChanged(int id) {
        if (id != Display.DEFAULT_DISPLAY) Report.changed(this, id);
        // Eerst gespiegeld en dan pas DeX: het scherm blijft soms hetzelfde.
        if (id != screenId && id != Display.DEFAULT_DISPLAY && Dex.externalDisplay(this) == id) noticeStart(id);
        if (id != screenId) return;
        int w = width, h = height;
        Display d = getSystemService(DisplayManager.class).getDisplay(id);
        if (d == null) return;
        measure(d);
        if (w != width || h != height) dropScreen(); // andere resolutie: opnieuw opbouwen
    }
    /** DeX op het tabletscherm zelf voegt geen scherm toe, maar verandert wel de configuratie. */
    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (store == null) return;
        askedTablet = -10000;
        boolean now = Dex.onTablet(this);
        if (now && !tabletDex) { Dex.started(); scheduleOpen(); updateRemote(); }
        if (!now && tabletDex) { if (targetDisplay() < 0) ended(); update(); }
        tabletDex = now;
    }
    @Override public void onInterrupt() {}
}
