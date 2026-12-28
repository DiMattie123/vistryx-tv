// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.accessibilityservice.InputMethod;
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
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Build;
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
    private boolean dragging, shooting;
    private View pinView, oldView;
    private long lastShot = -10000;
    private byte[] lastFrame;
    private java.util.concurrent.ExecutorService shots;

    /** Het tv-scherm of de instellingen zijn veranderd. */
    static void refresh() {
        if (instance != null) instance.update();
    }

    private final Runnable openExternal = new Runnable() {
        @Override public void run() {
            int d = targetDisplay();
            // Zijn we al open, dan zou opnieuw openen de opstartanimatie afbreken.
            if (d >= 0 && !TvActivity.resumed && !Dex.sinceStart(TvActivity.lastResumed)) autoOpen(d);
        }
    };

    /** Het bureaublad kwam vooraan en bleef daar: er kwam intussen geen ander venster. */
    private final Runnable openOverDesktop = new Runnable() {
        @Override public void run() {
            int d = targetDisplay();
            if (d >= 0 && !TvActivity.resumed) autoOpen(d);
        }
    };

    private final BroadcastReceiver dexReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            askedTablet = -10000;
            store.paused(false);
            Report.displays(c, Dex.ENTER.equals(i.getAction()) ? "DeX enter" : "DeX exit");
            if (Dex.ENTER.equals(i.getAction())) { Dex.started(); scheduleOpen(); }
            else { Dex.introDue = false; update(); }
        }
    };

    // ---------------------------------------------------------------- levensloop

    @Override
    protected void onServiceConnected() {
        be.dextv.link.Taal.start(this);
        store = new Store(this);
        closing = new Closing(this, store);
        instance = this;
        Fast.tidy(this, store);
        store.serviceSeen(true);
        tabletDex = Dex.onTablet(this);
        // Stopte DeX terwijl de dienst niet draaide, dan telt afsluiten niet meer.
        if (targetDisplay() < 0) store.paused(false);
        if (!registered) {
            registered = true;
            pad = new Pad(padListener);
            getSystemService(DisplayManager.class).registerDisplayListener(this, handler);
            IntentFilter f = new IntentFilter(Dex.ENTER);
            f.addAction(Dex.EXIT);
            // Het eerste bericht zegt hoe het nu is; pas een verandering daarna is het tonen waard.
            charging.first(registerReceiver(charging, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(dexReceiver, f, RECEIVER_EXPORTED);
            else registerReceiver(dexReceiver, f);
            IntentFilter sound = new IntentFilter(VOLUME_CHANGED);
            sound.addAction(MUTE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(volumeReceiver, sound, RECEIVER_EXPORTED);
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
        handler.removeCallbacks(openExternal);
        handler.postDelayed(openExternal, 2500);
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
        int d = Dex.externalDisplay(this);
        if (d >= 0) return d;
        if (store.autoInternal() && onTablet()) {
            return Display.DEFAULT_DISPLAY;
        }
        return -1;
    }

    /** Moet de joystick in de app vooraan de muis zijn? */
    private boolean mouseHere() {
        if (Build.VERSION.SDK_INT < 34 || TvActivity.focused || targetDisplay() < 0) return false;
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
        if (targetDisplay() < 0) {
            closeKeyboard();
            dropScreen();
        } else if (TvActivity.focused) {
            closing.front(getPackageName());
            closeKeyboard();
        }
        boolean mouse = mouseHere();
        pad.stickIsMouse = mouse;
        pad.configure(store);
        buttons = Buttons.of(store);
        if (!mouse) hideCursor();
        int want = Build.VERSION.SDK_INT >= 34 && (mouse || keyboard != null) ? InputDevice.SOURCE_JOYSTICK : 0;
        if (want == motionSources) return;
        motionSources = want;
        if (want == 0) pad.stop();
        AccessibilityServiceInfo i = getServiceInfo();
        if (i == null || Build.VERSION.SDK_INT < 34) return;
        i.setMotionEventSources(want);
        setServiceInfo(i);
    }

    // ---------------------------------------------------------------- gebeurtenissen

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (store == null) return;
        noticeDesktop(e);
        int target = targetDisplay();
        if (target < 0) return;
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (!sameDisplay(e, target)) return;
            if (e.getEventType() != AccessibilityEvent.TYPE_VIEW_FOCUSED) closing.clicked(e, front);
            if (e.getEventType() != AccessibilityEvent.TYPE_VIEW_FOCUSED && e.getEventType() != AccessibilityEvent.TYPE_VIEW_CLICKED) return;
            CharSequence cls = e.getClassName();
            if (cls != null && cls.toString().contains("EditText")) fieldChosen();
            return;
        }
        if (Build.VERSION.SDK_INT >= 34 && e.getDisplayId() == target && "com.android.systemui".contentEquals(e.getPackageName() == null ? "" : e.getPackageName())) menuOnTv = true;
        if (!isActivity(e.getPackageName(), e.getClassName())) return;
        String p = e.getPackageName().toString();
        boolean desktop = isDesktop(e);
        if (Build.VERSION.SDK_INT >= 34) {
            // Alles op het tabletscherm zelf met rust laten.
            if (e.getDisplayId() != target) return;
        } else if (desktop && target != Display.DEFAULT_DISPLAY && !p.equals("com.sec.android.app.desktoplauncher")) {
            return;
        }
        if (!p.equals(front)) {
            front = p;
            closing.front(p);
            // Zonder eigen icoon is het een stuk van het systeem.
            if (!desktop && getPackageManager().getLaunchIntentForPackage(p) != null) Running.opened(this, store, p);
            game = isGame(this, p);
            closeKeyboard();
            update();
        }
        handler.removeCallbacks(openOverDesktop);
        long now = SystemClock.uptimeMillis();
        if (!desktop) {
            if (!p.equals(getPackageName())) lastOther = now;
        } else if (now - Math.max(lastOther, TvActivity.lastLaunch) >= JUST_OPENED) {
            handler.postDelayed(openOverDesktop, STAYS);
        }
    }

    private boolean isDesktop(AccessibilityEvent e) {
        String p = e.getPackageName().toString(), cls = e.getClassName().toString();
        return Dex.isDesktop(this, p, cls)
                || Build.VERSION.SDK_INT >= 34 && e.getDisplayId() > Display.DEFAULT_DISPLAY && Dex.isHome(this, p, cls);
    }

    /** Een bureaublad op een ander scherm dan dat van het toestel is DeX, ook als Samsung het niet zo noemt. */
    private void noticeDesktop(AccessibilityEvent e) {
        if (Build.VERSION.SDK_INT < 34 || e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                || !isActivity(e.getPackageName(), e.getClassName())) return;
        boolean desktop = isDesktop(e);
        Report.front(this, e.getDisplayId(), e.getPackageName().toString(), e.getClassName().toString(), desktop);
        if (!desktop || !Dex.learn(this, e.getDisplayId())) return;
        Report.log("learned display " + e.getDisplayId());
        Dex.started();
        update();
    }

    private static boolean sameDisplay(AccessibilityEvent e, int target) {
        return Build.VERSION.SDK_INT < 34 || e.getDisplayId() == target;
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
                if (k == KeyEvent.KEYCODE_BUTTON_A || Build.VERSION.SDK_INT < 33) return -1;
                performGlobalAction(GLOBAL_ACTION_DPAD_CENTER);
                break;
            case Buttons.BACK:
                if (k == KeyEvent.KEYCODE_BUTTON_B) return -1;
                performGlobalAction(GLOBAL_ACTION_BACK);
                break;
            case Buttons.KEYBOARD:
                if (textField() == null) return -1;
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
        if (Build.VERSION.SDK_INT < 34 || TvActivity.focused || front.isEmpty()) return;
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
            if (Build.VERSION.SDK_INT < 33) return;
            performGlobalAction(dx < 0 ? GLOBAL_ACTION_DPAD_LEFT : dx > 0 ? GLOBAL_ACTION_DPAD_RIGHT
                    : dy < 0 ? GLOBAL_ACTION_DPAD_UP : GLOBAL_ACTION_DPAD_DOWN);
        }

        @Override public void trigger(int code, boolean down) {
            onKeyEvent(new KeyEvent(down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, code));
        }
    };

    /** Bereidt tekenen op het DeX-scherm voor. */
    private boolean screen() {
        int target = targetDisplay();
        if (target < 0) return false;
        if (screen != null && screenId == target) return true;
        dropScreen();
        Display d = getSystemService(DisplayManager.class).getDisplay(target);
        if (d == null) return false;
        screenId = target;
        screen = createDisplayContext(d);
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
        closeKeyboard();
        remove(cursorLayer);
        cursorLayer = null;
        hideOld.run();
        remove(pinView);
        pinView = null;
        remove(chargeView);
        chargeView = null;
        remove(volumeView);
        volumeView = null;
        cursor = null;
        cursorShown = false;
        screen = null;
        screenId = -1;
    }

    private void remove(View v) {
        if (v == null) return;
        try { windows.removeViewImmediate(v); } catch (RuntimeException e) { Log.w("DexTV", "Venster was al weg", e); }
    }

    private WindowManager.LayoutParams layer(int w, int h, int flags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                flags | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.setFitInsetsTypes(0);
        p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        return p;
    }

    private boolean showCursor() {
        if (!screen()) return false;
        if (cursorLayer == null) {
            FrameLayout f = new FrameLayout(screen);
            cursor = new CursorView(screen, u);
            f.addView(cursor, new FrameLayout.LayoutParams(-2, -2));
            try {
                windows.addView(f, layer(width, height, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE));
            } catch (RuntimeException e) {
                Log.w("DexTV", "Kon de muispijl niet tonen", e);
                return false;
            }
            cursorLayer = f;
            cursor.at(cx, cy);
        }
        cursorLayer.setVisibility(View.VISIBLE);
        cursorShown = true;
        handler.removeCallbacks(hideLater);
        handler.postDelayed(hideLater, HIDE_CURSOR);
        return true;
    }

    private final Runnable hideLater = new Runnable() { @Override public void run() { hideCursor(); } };

    private void hideCursor() {
        cursorShown = false;
        handler.removeCallbacks(hideLater);
        // De hele laag, want een onzichtbaar venster over het scherm kost ook rekenkracht, bijvoorbeeld in een game.
        if (cursorLayer != null) cursorLayer.setVisibility(View.GONE);
    }

    private final Runnable longClick = new Runnable() {
        @Override public void run() {
            if (Math.hypot(cx - downX, cy - downY) > 8 * u) return; // slepen
            heldLong = true;
            gesture(downX, downY, downX, downY, 700, null);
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
        gesture(downX, downY, drag ? cx : downX, drag ? cy : downY, drag ? 350 : 50, null);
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

    private boolean gesture(float x1, float y1, float x2, float y2, int ms, GestureResultCallback cb) {
        Path p = new Path();
        p.moveTo(x1, y1);
        if (x1 != x2 || y1 != y2) p.lineTo(x2, y2);
        return dispatchGesture(new GestureDescription.Builder().setDisplayId(screenId)
                .addStroke(new GestureDescription.StrokeDescription(p, 0, ms)).build(), cb, handler);
    }

    // ---------------------------------------------------------------- schermtoetsenbord

    @Override
    public InputMethod onCreateInputMethod() {
        return new Typing(this);
    }

    /** Laat ons typen in het gekozen veld zonder het gewone toetsenbord te vervangen (Android 13+). */
    private static final class Typing extends InputMethod {
        private final DexHomeService s;
        Typing(DexHomeService s) { super(s); this.s = s; }

        @Override public void onStartInput(EditorInfo e, boolean restarting) {
            super.onStartInput(e, restarting);
            s.handler.removeCallbacks(s.closeLater);
            if (s.textField() == null) s.closeKeyboard(); else s.fieldChosen();
            if (!restarting && s.remote != null) s.remote.newField();
            s.tellField();
        }

        @Override public void onFinishInput() {
            super.onFinishInput();
            s.handler.postDelayed(s.closeLater, 300);
        }
    }

    private final Runnable closeLater = new Runnable() { @Override public void run() { closeKeyboard(); tellField(); } };

    /** Het actieve tekstveld, of null. */
    EditorInfo textField() {
        if (Build.VERSION.SDK_INT < 33) return null;
        InputMethod m = getInputMethod();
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
        @Override public void run() { if (textField() != null) openKeyboard(); }
    };

    KeyboardView keyboardForTest() { return keyboard; }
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
            windows.addView(v, keyboardPlace);
        } catch (RuntimeException e) {
            Log.w("DexTV", "Kon het toetsenbord niet tonen", e);
            return;
        }
        keyboard = v;
        // De muispijl moet boven het toetsenbord liggen.
        boolean shown = cursorShown;
        remove(cursorLayer);
        cursorLayer = null;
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
        if (textField() == null) { closeKeyboard(); return; }
        commit(s);
    }

    void commit(String s) { getInputMethod().getCurrentInputConnection().commitText(s, 1, null); }

    private void keyboardAction(int what) {
        if (what == KeyboardView.CLOSE) { closeKeyboard(); return; }
        if (what == KeyboardView.SWAP) {
            place(keyboardPlace.y > height / 3);
            windows.updateViewLayout(keyboard, keyboardPlace);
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
        int style = ourScreen() != null ? store.charge() : ChargeView.CAPSULE;
        final ChargeView v = chargeView = new ChargeView(screen, width / 1920f, style, level, full);
        try {
            WindowManager.LayoutParams p = layer(v.wantWidth(), v.wantHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
            if (style != ChargeView.CAPSULE) {
                p.x = (width - p.width) / 2;
                p.y = (height - p.height) / 2;
            }
            windows.addView(v, p);
        } catch (RuntimeException e) {
            Log.w("DexTV", "Kon de oplaadmelding niet tonen", e);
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

    /** Toont de gekozen animatie meteen, vanuit de instellingen. */
    static boolean previewCharging(int level) {
        if (instance == null) return false;
        instance.showCharging(level, false, 8);
        return instance.chargeView != null;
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
        final int style = store.volumeStyle();
        if (volumeView != null && volumeView.style() != style) { remove(volumeView); volumeView = null; }
        if (volumeView == null) {
            final VolumeView[] own = new VolumeView[1];
            final VolumeView v = own[0] = new VolumeView(screen, width / 1920f, style, before, new Runnable() {
                @Override public void run() {
                    remove(own[0]);
                    if (volumeView == own[0]) volumeView = null;
                }
            });
            try {
                WindowManager.LayoutParams p = layer(v.wantWidth(), v.wantHeight(), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
                if (style == VolumeView.BALKJE) {
                    p.x = (width - p.width) / 2;
                    p.y = height - p.height - VolumeView.bottom(width / 1920f);
                } else if (chargeView != null && ((WindowManager.LayoutParams) chargeView.getLayoutParams()).x == 0) {
                    p.y = Math.round(132 * width / 1920f); // onder de oplaadmelding
                }
                windows.addView(v, p);
            } catch (RuntimeException e) {
                Log.w("DexTV", "Kon het volume niet tonen", e);
                return;
            }
            volumeView = v;
        }
        volumeView.set(volume, muted, end);
    }

    /** Toont de gekozen animatie meteen, vanuit de instellingen. */
    static boolean previewVolume() {
        if (instance == null) return false;
        instance.readVolume();
        instance.showVolume(instance.volume, 0);
        return instance.volumeView != null;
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
                Log.w("DexTV", "Afstandsbediening start niet", e);
                remoteError = t("De afstandsbediening kon niet starten. Zet ze uit en weer aan.");
                return;
            }
        }
        remote.language(be.dextv.link.Taal.code());
        remote.mirror(store.remoteMirror());
        remote.picture(store.remoteMirror(), store.fast());
        remote.fast(!store.fast() || !store.remoteMirror() ? 0 : store.fastPaired() ? 2 : 1);
        film();
        tellField();
    }

    /** Schakelt de tablet uit via de koppeling van het vlotte beeld, of opent anders het aan/uit-menu. False: de dienst staat uit. */
    static boolean powerOff() {
        final DexHomeService s = instance;
        if (s == null) return false;
        if (!s.store.powerDirect() || !s.store.fastPaired()) { s.powerMenu(); return true; }
        s.tell(t("Je tablet wordt uitgeschakeld…"));
        if (s.fast == null) s.fast = new Fast(s, s.store, s.handler);
        s.fast.powerOff(new Fast.Paired() {
            @Override public void done(String problem) {
                if (problem != null) s.powerMenu();
                else s.handler.postDelayed(new Runnable() { @Override public void run() { if (instance == s) s.powerMenu(); } }, STILL_ON);
            }
        });
        return true;
    }

    /** Draait de dienst zo lang na de opdracht nog, dan ging de tablet niet uit. */
    private static final int STILL_ON = 20000;

    /**
     * Het menu van Android zelf. Een app kan niet kiezen op welk scherm het komt: gewone Android neemt het hoofdscherm, dus de tablet.
     * Merken we het niet op de tv, dan zeggen we daar waar je moet kijken.
     */
    private void powerMenu() {
        menuOnTv = false;
        if (!performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)) { tell(t("Het aan/uit-menu opent niet. Hou de aan/uit-knop van je tablet ingedrukt.")); return; }
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (menuOnTv) return;
                TvActivity a = ourScreen();
                if (a != null) a.lookAtTablet(); else tell(t("Kies Power off in het aan/uit-menu op je tablet."));
            }
        }, 1200);
    }

    private boolean menuOnTv;

    private void tell(String s) { Toast.makeText(screen() ? screen : this, s, Toast.LENGTH_LONG).show(); }

    // Vlot beeld met scrcpy, experimenteel; zie Fast.
    private Fast fast;
    private boolean filming;
    private int filmed;

    /** Loopt enkel terwijl een gsm ernaar kijkt. */
    private void film() {
        final Remote to = remote;
        int display = targetDisplay();
        boolean want = to != null && display >= 0 && to.filmed();
        if (filming && (!want || display != filmed)) { filming = false; fast.stop(); }
        if (!want || filming) return;
        if (fast == null) fast = new Fast(this, store, handler);
        filming = true;
        filmed = display;
        fast.start(display, new Fast.Screen() {
            @Override public void size(int w, int h) { to.size(w, h); }
            @Override public void video(boolean config, boolean key, byte[] data) { to.video(config, key, data); }
            @Override public void failed(final String why) {
                handler.post(new Runnable() {
                    @Override public void run() {
                        if (remote != to || !filming) return;
                        filming = false;
                        fast.stop();
                        to.noVideo(why);
                        updateRemote();
                    }
                });
            }
        });
    }

    private void stopRemote() {
        remoteError = null;
        dragging = false;
        scrollX = scrollY = 0;
        if (remote == null) return;
        remote.stop();
        remote = null;
        filming = false;
        if (fast != null) fast.end();
        fast = null;
        lastFrame = null;
        handler.removeCallbacks(shoot);
        if (shots != null) shots.shutdown();
        shots = null;
        shooting = false;
    }

    private final Remote.Host remoteHost = new Remote.Host() {
        @Override public void command(String line) {
            try { obey(line); } catch (IllegalArgumentException e) { Log.w("DexTV", "Onbekende opdracht van de gsm"); }
        }

        @Override public void pin(String name, String pin) {
            remove(pinView);
            pinView = null;
            if (pin != null) hideOld.run();
            if (pin != null && screen()) showPin(name, pin);
        }

        @Override public void fast(String code, final Fast.Paired out) {
            if (!store.fast()) return;
            if (fast == null) fast = new Fast(DexHomeService.this, store, handler);
            fast.pair(code, new Fast.Paired() {
                @Override public void done(String problem) {
                    out.done(problem);
                    updateRemote();
                    if (Remote.listener != null) Remote.listener.run();
                }
            });
        }

        @Override public boolean tooOld() { return showOld(); }

        @Override public void picture(boolean mirror, boolean vlot) {
            store.remoteMirror(mirror);
            store.fast(vlot);
            updateRemote();
            if (Remote.listener != null) Remote.listener.run(); // staan de instellingen open op de tv, dan volgen ze
        }

        @Override public void language(String code) {
            if (code.equals(be.dextv.link.Taal.code())) return;
            be.dextv.link.Taal.set(DexHomeService.this, code);
            updateRemote();
            TvActivity.languageChanged();
        }

        @Override public void clients(String joined) {
            if (joined != null && screen()) Toast.makeText(screen, joined + t(" is verbonden als afstandsbediening"), Toast.LENGTH_SHORT).show();
            film();
            if (remote == null || !remote.watched()) return;
            lastFrame = null; // wie begint te kijken, moet ook een stilstaand beeld krijgen
            handler.removeCallbacks(shoot);
            handler.post(shoot);
        }
    };

    /** De pincode staat boven elke app, zodat je ze op de tv altijd ziet. */
    private void showPin(String name, String pin) {
        pinView = box(190, new float[] {17, 44, 12.5f}, name + t(" wil verbinden"), pin.substring(0, 3) + " " + pin.substring(3),
                t("Geef deze pincode in op je gsm. Herken je dit toestel niet? Doe dan niets."));
    }

    /** Een gsm-app van voor 1.4 kan niet veilig koppelen, en weet zelf niet waarom het niet lukt. */
    private boolean showOld() {
        if (pinView != null || !screen()) return false;
        hideOld.run();
        oldView = box(170, new float[] {20, 14, 14}, t("Werk eerst de app op je gsm bij"), t("Je gsm heeft een oude versie van DeX TV Remote, en die kan niet veilig koppelen."),
                t("Installeer op je gsm versie ") + (remote == null ? t("1.4 of nieuwer") : remote.newest()) + t(", en koppel dan opnieuw."));
        handler.postDelayed(hideOld, Remote.OLD_TIME);
        return oldView != null;
    }

    private final Runnable hideOld = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            remove(oldView);
            oldView = null;
        }
    };

    /** Een venster met drie regels in het midden van de tv, of null als dat niet lukt. */
    private View box(int high, float[] sizes, String... lines) {
        Theme th = Theme.of(this, store);
        android.widget.LinearLayout l = new android.widget.LinearLayout(screen);
        l.setOrientation(android.widget.LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        int pad = Math.round(26 * u);
        l.setPadding(pad, pad, pad, pad);
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(th.panel);
        g.setCornerRadius(18 * u);
        l.setBackground(g);
        for (int i = 0; i < 3; i++) {
            android.widget.TextView t = new android.widget.TextView(screen);
            t.setText(lines[i]);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, sizes[i] * u);
            t.setTextColor(i == 2 ? th.sub : th.text);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Math.round(4 * u), 0, Math.round(4 * u));
            l.addView(t);
        }
        int w = Math.round(400 * u), h = Math.round(high * u);
        WindowManager.LayoutParams p = layer(w, h, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        p.x = (width - w) / 2;
        p.y = (height - h) / 2;
        try {
            windows.addView(l, p);
            return l;
        } catch (RuntimeException e) {
            Log.w("DexTV", "Kon het venster niet tonen", e);
            return null;
        }
    }

    View pinForTest() { return pinView; }
    View oldForTest() { return oldView; }

    /** Ons eigen scherm als het vooraan staat. Dat krijgt opdrachten rechtstreeks, ook als je net de tablet aanraakte. */
    private TvActivity ourScreen() {
        return TvActivity.current != null && (TvActivity.focused || front.equals(getPackageName())) ? TvActivity.current : null;
    }

    private void tellField() {
        if (remote == null) return;
        EditorInfo e = textField();
        int state = ourScreen() != null ? 2 : e == null ? 0 : 1;
        if (state == 1) {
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
            case 'c': showCursor(); gesture(cx, cy, cx, cy, 50, null); break;
            case 'l': showCursor(); gesture(cx, cy, cx, cy, 700, null); break;
            case 'd': showCursor(); dragging = true; dragX = cx; dragY = cy; break;
            case 'u':
                if (dragging) gesture(dragX, dragY, cx, cy, 350, null);
                dragging = false;
                break;
            case 's':
                scrollX += number(p, 1, -1, 1) * height;
                scrollY += number(p, 2, -1, 1) * height;
                scrollFromPhone();
                break;
            case 'p': case 'h': {
                float x = place(p, 1, width), y = place(p, 2, height);
                hideCursor();
                gesture(x, y, x, y, what == 'p' ? 50 : 700, null);
                break;
            }
            case 'w':
                hideCursor();
                gesture(place(p, 1, width), place(p, 2, height), place(p, 3, width), place(p, 4, height), Math.round(number(p, 5, 50, 1500)), null);
                break;
            default: throw new IllegalArgumentException();
        }
    }

    private static float place(String[] p, int i, int size) { return Math.min(size - 1, number(p, i, 0, 1) * size); }

    /** Android voert één veeg tegelijk uit; wat intussen bijkomt, zit in de volgende. */
    private void scrollFromPhone() {
        if (swiping || remote == null || !screen()) return;
        float dx = Math.abs(scrollX) > Math.abs(scrollY) ? scrollX : 0, dy = dx == 0 ? scrollY : 0;
        if (Math.abs(dx + dy) < 12 * u) return;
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
        try {
            startActivity(App.intent(n, Running.list(this, store).contains(n.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    Dex.fullscreen(this, targetDisplay()));
            store.addRecent(id);
        } catch (RuntimeException e) {
            Log.w("DexTV", "Kon de app niet openen", e);
            if (remote != null) remote.tellAll("noapp");
        }
    }

    /** Gedeeld op de gsm. Enkel YouTube: in de app, of anders in wat de tablet voor die link gebruikt. */
    private void openVideo(String shared) {
        String url = be.dextv.link.Video.find(shared);
        if (url == null || !url.equals(shared)) throw new IllegalArgumentException();
        closing.expect(null);
        store.paused(false);
        hideCursor();
        TvActivity.lastLaunch = SystemClock.uptimeMillis();
        Intent i = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        android.os.Bundle where = Dex.fullscreen(this, targetDisplay());
        boolean ok = false;
        for (int n = url.startsWith("https://music.") ? 1 : 0; n < 2 && !ok; n++) {
            try {
                startActivity(new Intent(i).setPackage(n == 0 ? "com.google.android.youtube" : null), where);
                ok = true;
            } catch (RuntimeException e) {
                Log.w("DexTV", "Kon de video niet openen", e);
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

    private void button(String name) {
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
            else if (PHONE_ACTIONS[i] != 0 && (Build.VERSION.SDK_INT >= 33 || PHONE_ACTIONS[i] == GLOBAL_ACTION_BACK)) performGlobalAction(PHONE_ACTIONS[i]);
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
        if (textField() == null) return;
        if (del > 0) erase(del);
        if (!s.isEmpty()) commit(s);
    }

    void erase(int n) { getInputMethod().getCurrentInputConnection().deleteSurroundingText(n, 0); }

    private void edit(String what) {
        TvActivity tv = ourScreen();
        boolean enter = what.equals("enter");
        if (!enter && !what.equals("back")) throw new IllegalArgumentException();
        if (tv != null) key(tv, enter ? KeyEvent.KEYCODE_ENTER : KeyEvent.KEYCODE_DEL);
        else if (textField() != null) keyboardAction(enter ? KeyboardView.ENTER : KeyboardView.BACKSPACE);
    }

    // Android staat hoogstens één schermbeeld per 333 ms toe. Een vloeiende opname kan enkel van het tabletscherm, niet van DeX op de tv.
    private static final int SHOT = 345, SHOT_WIDTH = 1280;

    private final Runnable shoot = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            if (remote == null || shooting || !remote.watched()) return;
            long wait = lastShot + SHOT - SystemClock.uptimeMillis();
            if (wait <= 0 && !remote.ready()) wait = 40;
            if (wait > 0) { handler.postDelayed(this, wait); return; }
            if (!screen()) return;
            if (shots == null) shots = java.util.concurrent.Executors.newSingleThreadExecutor();
            shooting = true;
            lastShot = SystemClock.uptimeMillis();
            capture(remote, screenId, shots);
        }
    };

    void capture(final Remote to, int display, java.util.concurrent.Executor on) {
        try {
            takeScreenshot(display, on, new TakeScreenshotCallback() {
                @Override public void onSuccess(ScreenshotResult r) { shot(to, jpeg(r), -1); }
                @Override public void onFailure(int code) { shot(to, null, code); }
            });
        } catch (RuntimeException e) {
            Log.w("DexTV", "Geen schermbeeld", e);
            shot(to, null, 0);
        }
    }

    void shot(final Remote to, final byte[] jpeg, final int error) {
        handler.post(new Runnable() {
            @Override public void run() {
                if (remote != to) return;
                shooting = false;
                if (jpeg != null) {
                    if (!java.util.Arrays.equals(jpeg, lastFrame)) { lastFrame = jpeg; to.frame(jpeg); }
                    shoot.run();
                } else {
                    boolean soon = error == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT;
                    if (!soon) to.tellAll("shot " + error);
                    handler.postDelayed(shoot, soon ? 150 : 3000);
                }
            }
        });
    }

    private static byte[] jpeg(ScreenshotResult r) {
        android.hardware.HardwareBuffer h = r.getHardwareBuffer();
        try {
            android.graphics.Bitmap hard = android.graphics.Bitmap.wrapHardwareBuffer(h, r.getColorSpace());
            return hard == null ? null : small(hard.copy(android.graphics.Bitmap.Config.ARGB_8888, false));
        } catch (RuntimeException e) {
            Log.w("DexTV", "Schermbeeld onleesbaar", e);
            return null;
        } finally {
            h.close();
        }
    }

    static byte[] small(android.graphics.Bitmap b) {
        if (b.getWidth() > SHOT_WIDTH) b = android.graphics.Bitmap.createScaledBitmap(b, SHOT_WIDTH, Math.round(b.getHeight() * (float) SHOT_WIDTH / b.getWidth()), true);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 65, o);
        return o.toByteArray();
    }

    // ---------------------------------------------------------------- schermen

    @Override public void onDisplayAdded(int id) {
        Report.displays(this, "display " + id + " added");
        askedTablet = -10000;
        boolean tv = Dex.externalDisplay(this) >= 0;
        if (tv) Dex.started();
        if (tv || !tabletDex) scheduleOpen();
        updateRemote();
    }
    @Override public void onDisplayRemoved(int id) {
        Report.log("display " + id + " removed");
        askedTablet = -10000;
        if (targetDisplay() < 0) store.paused(false);
        update();
    }
    @Override public void onDisplayChanged(int id) {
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
        if (!now && tabletDex) { if (targetDisplay() < 0) store.paused(false); update(); }
        tabletDex = now;
    }
    @Override public void onInterrupt() {}
}
