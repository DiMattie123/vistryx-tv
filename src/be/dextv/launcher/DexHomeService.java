package be.dextv.launcher;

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
 * Werkt enkel op het DeX-scherm en doet drie dingen:
 * 1. het tv-scherm openen telkens wanneer het DeX-bureaublad vooraan komt (DeX laat niet toe
 *    zijn eigen startscherm te vervangen);
 * 2. de joystick als muis laten werken in andere apps;
 * 3. een schermtoetsenbord tonen wanneer je met de controller een tekstveld kiest.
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
            if (Dex.ENTER.equals(i.getAction())) { Dex.started(); scheduleOpen(); }
            else { Dex.introDue = false; update(); }
        }
    };

    // ---------------------------------------------------------------- levensloop

    @Override
    protected void onServiceConnected() {
        store = new Store(this);
        closing = new Closing(this, store);
        instance = this;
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
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(dexReceiver, f, RECEIVER_EXPORTED);
            else registerReceiver(dexReceiver, f);
        }
        update();
    }

    @Override
    public void onDestroy() {
        if (instance == this) instance = null;
        if (registered) {
            getSystemService(DisplayManager.class).unregisterDisplayListener(this);
            unregisterReceiver(dexReceiver);
            closeKeyboard();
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
        if (!isActivity(e.getPackageName(), e.getClassName())) return;
        String p = e.getPackageName().toString();
        boolean desktop = Dex.isDesktop(this, p, e.getClassName().toString());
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
        if (screen()) Toast.makeText(screen, on ? "Joystick is nu de muis in deze app"
                : "Joystick werkt weer gewoon in deze app", Toast.LENGTH_SHORT).show();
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
        }

        @Override public void onFinishInput() {
            super.onFinishInput();
            s.handler.postDelayed(s.closeLater, 300);
        }
    }

    private final Runnable closeLater = new Runnable() { @Override public void run() { closeKeyboard(); } };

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

    // ---------------------------------------------------------------- schermen

    @Override public void onDisplayAdded(int id) {
        askedTablet = -10000;
        boolean tv = Dex.externalDisplay(this) >= 0;
        if (tv) Dex.started();
        if (tv || !tabletDex) scheduleOpen();
    }
    @Override public void onDisplayRemoved(int id) {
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
        if (now && !tabletDex) { Dex.started(); scheduleOpen(); }
        if (!now && tabletDex) { if (targetDisplay() < 0) store.paused(false); update(); }
        tabletDex = now;
    }
    @Override public void onInterrupt() {}
}
