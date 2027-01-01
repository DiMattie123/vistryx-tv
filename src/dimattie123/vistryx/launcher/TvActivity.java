// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.os.Looper;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Het tv-scherm: bovenbalk, uitgelichte app en rijen met tegels. */
public class TvActivity extends Activity {
    static final int HOME = 0, APPS = 1, GAMES = 2, SEARCH = 3;
    private static final String[] TABS = {"Voor jou", "Apps", "Games"};
    private static final String[] KEYS = {"1234567890", "azertyuiop", "qsdfghjklm", "wxcvbn'-"};
    private static final int WHITE = 0xFFF1F3F4, GREY = 0xFFB4B9C2, DARK = 0xFF17191E;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Store store;
    private List<App> apps;
    private int loadSeq;
    private float u;
    float unit() { return u; }
    private int width, height, builtWidth, builtHeight;

    private FrameLayout root;
    private Backdrop backdrop;
    private LiveView live;
    private ShootingStar star;
    private boolean front;
    private ScrollView scroll;
    private LinearLayout page;
    private TextView heroTitle, heroSub, queryView;
    private LinearLayout results;
    private Nav nav = new Nav();
    private Nav.Lane resultLane, webLane;
    private int tab = HOME;
    private String query = "";
    private int deadKey;

    private FrameLayout overlay;
    private Nav overlayNav;
    private View beforeOverlay;
    private Runnable overlayBack;
    SettingsMenu menu;
    private Updates updates;

    private ScrollView overlayScroll;
    private boolean dirty, mouse, longFired;
    private float mouseX = -1, mouseY = -1;
    private int pressedKey;
    private View pressedView;

    /** Staat het tv-scherm nu vooraan? Dan verwerkt het de controller zelf. */
    static boolean focused;
    /** Het tv-scherm zolang het vooraan staat, voor de gsm. */
    static TvActivity current;

    private static final int PAD = 0, KEYBOARD = 1, MOUSE = 2;
    private int input = PAD;
    /** Je drukte op de controller en bewoog daarna geen muis: dan staat er nergens een pijl. */
    private boolean padOnly;
    private App heroApp;
    private Pad pad;
    private Splash splash;
    private CursorView cursor;
    private float cx = -1, cy;

    private TextView clock, restClock;
    private BatteryView battery;
    private int batteryLevel = -1;
    private boolean batteryPlugged;
    private final BroadcastReceiver power = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { power(i); }
    };

    /** Een andere taal, hier of op de gsm gekozen: alles opnieuw opbouwen, en open instellingen blijven open. */
    static void languageChanged() {
        TvActivity a = current;
        if (a != null && a.root != null) a.rebuildLanguage();
    }

    void rebuildLanguage() {
        boolean open = window != null;
        int section = open ? window.section : 0;
        build();
        if (open) menu.main(section);
    }

    int batteryLevel() { return batteryLevel < 0 ? 64 : batteryLevel; }

    /** Android stuurt dit bij elke procent en telkens de lader in of uit gaat, en meteen één keer bij het registreren. */
    private void power(Intent i) {
        if (i == null) return;
        int l = i.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1), max = i.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, 100);
        batteryLevel = l < 0 || max <= 0 ? -1 : Math.round(100f * l / max);
        batteryPlugged = i.getIntExtra(android.os.BatteryManager.EXTRA_PLUGGED, 0) != 0;
        if (battery != null) battery.set(batteryLevel, batteryPlugged);
    }

    private Ambient ambient;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            String now = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(new java.util.Date());
            clock.setText(now);
            restClock.setText(now);
            // Elke minuut een beetje verschuiven, zodat de cijfers niet in een oude tv branden.
            if (resting) restClock.setTranslationX(-u * (System.currentTimeMillis() / 60000 % 8));
            handler.removeCallbacks(this);
            handler.postDelayed(this, 60000 - System.currentTimeMillis() % 60000);
        }
    };

    private final BroadcastReceiver packages = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            // Een ander logo wisselt enkel ons eigen icoon.
            if (i.getData() != null && getPackageName().equals(i.getData().getSchemeSpecificPart())) return;
            // Een update stuurt meerdere berichten kort na elkaar, en zolang een andere app vooraan staat, wachten we.
            if (i.getData() != null) stale.add(i.getData().getSchemeSpecificPart());
            loadSeq++;
            reloadSoon(1500);
        }
    };

    /** Pakketten die veranderden sinds we de apps laadden. */
    private final Set<String> stale = new HashSet<String>();
    private final Runnable reload = new Runnable() { @Override public void run() { loadApps(); } };

    private void reloadSoon(int ms) {
        handler.removeCallbacks(reload);
        if (front && (apps == null || !stale.isEmpty())) handler.postDelayed(reload, ms);
    }

    boolean isPreview() { return false; }

    // ---------------------------------------------------------------- levensloop

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        dimattie123.vistryx.link.Language.start(this);
        Report.watch(this);
        store = new Store(this);
        pad = new Pad(padListener);
        menu = new SettingsMenu(this, store);
        ambient = new Ambient(this);
        Sounds.prepare(this, store);
        updates = new Updates(this, handler, new Updates.Listener() {
            @Override public void changed(String pkg, float progress) {
                for (Nav.Lane l : nav.lanes) for (View v : l.views) {
                    if (v instanceof CardView && ((CardView) v).app.component.getPackageName().equals(pkg)) ((CardView) v).update(progress);
                }
                if (heroApp != null && heroApp.component.getPackageName().equals(pkg)) updateHero(heroApp);
            }
        });
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false); else hideBars();
        if (Build.VERSION.SDK_INT >= 30 && !Can.newDex()) {
            // Net als een videospeler: zo vraagt een app van oudsher om zonder balken te staan.
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
            ignoreCaption();
        }
        build();
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_CHANGED);
        f.addDataScheme("package");
        registerReceiver(packages, f);
        if (leaveIfNotDex()) return;
        loadApps();
        // Niet opnieuw als Android het scherm herstelt nadat je uit een app terugkomt.
        if (state == null) Dex.introDue = true;
    }

    private boolean askedService;

    /** De weg langs de schermen van Android, in de enige volgorde die Android toelaat. Geeft de stap die nu nodig is. */
    int serviceSteps(Panel p) {
        final Intent access = new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS);
        if (!Can.restricts()) {
            step(p, t("Accessibility"), t("Zoek VISTRYX TV Beta bij de geïnstalleerde diensten of apps en zet het aan"), access);
            return 0;
        }
        int r = SetupActivity.restricted(this);
        step(p, t("1. Accessibility") + (r == 0 || r == 1 ? "  ✓" : ""), t("Installed apps > tik op het grijze VISTRYX TV Beta > OK"), access);
        step(p, t("2. Apps") + (r == 0 ? "  ✓" : ""), t("VISTRYX TV Beta > ⋮ rechtsboven > Allow restricted settings"), SetupActivity.appList());
        step(p, t("3. Accessibility"), t("Installed apps > VISTRYX TV Beta > aanzetten"), access);
        return r == 0 ? 2 : r == 1 ? 1 : 0;
    }

    private void step(Panel p, String label, String how, final Intent to) {
        p.item(label, how, new Runnable() { @Override public void run() { if (!start(new Intent(to), false)) start(new Intent(Settings.ACTION_SETTINGS), true); } });
    }

    /** De vraag naar de taal staat in beeld; die kan je niet wegklikken. */
    private boolean asking;

    /** De allereerste keer: kies een taal, voor de opstartanimatie en het startscherm. */
    private void askLanguage() {
        Panel p = panel(t("Kies je taal"), null);
        p.small = true;
        p.note(t("Je kan dit later veranderen bij Instellingen > Systeem."));
        for (int i : dimattie123.vistryx.link.Language.ORDER) {
            final String code = dimattie123.vistryx.link.Language.CODES[i];
            p.item(dimattie123.vistryx.link.Language.NAMES[i], new Runnable() {
                @Override public void run() {
                    dimattie123.vistryx.link.Language.set(TvActivity.this, code);
                    DexHomeService.refresh();
                    rebuildLanguage(); // gaat daarna verder met opstarten, zie build
                }
            });
        }
        p.show(0);
        overlay.setBackgroundColor(0xFF05080F); // het startscherm nog niet tonen
        asking = true;
    }

    /** De eerste keer: wat voor versie dit is. */
    private void notice() {
        final boolean service = SetupActivity.hasService(this) && !SetupActivity.serviceOn(this);
        Panel p = panel(t("Welkom bij de bètaversie van VISTRYX TV"), null);
        p.note(About.test());
        p.note(About.disclaimer());
        p.item(t("Verder"), service ? t("Het startscherm werkt meteen") : null, new Runnable() {
            @Override public void run() {
                store.noticeSeen(true);
                closeOverlay();
                askedService = true;
            }
        });
        if (service) p.item(t("Extra functies bekijken"), t("Vanzelf openen, volledig scherm, gsm als afstandsbediening"), new Runnable() {
            @Override public void run() {
                store.noticeSeen(true);
                closeOverlay();
                askedService = true;
                menu.service(null);
            }
        });
        p.item(t("Wat VISTRYX TV mag, en waarom"), new Runnable() {
            @Override public void run() { menu.rights(new Runnable() { @Override public void run() { notice(); } }); }
        });
        p.show(0);
    }

    /** Na een update staat de dienst uit. Koos je er eerder voor, vraag het dan één keer per keer dat VISTRYX TV opent. */
    private final Runnable askService = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            if (!focused || splash != null || overlay != null) return;
            if (!store.noticeSeen()) { notice(); return; }
            if (askedService || !store.serviceWanted()
                    || !SetupActivity.hasService(TvActivity.this) || SetupActivity.serviceOn(TvActivity.this)) return;
            askedService = true;
            menu.service(null);
        }
    };

    /** Staat dit scherm vooraan? */
    static boolean resumed;
    /** Ons scherm zolang het (deels) te zien kan zijn, ook als een andere app de bediening heeft. */
    static TvActivity started;
    /** Op welk scherm we het laatst te zien waren. */
    static int shownOn = -1;
    static long lastResumed = -100000, lastLaunch = -100000;

    /** Dekt het scherm zwart af en speelt de opstartanimatie zodra Samsungs eigen animatie weg is. */
    private void introIfDue() {
        if (!Dex.introDue) return;
        Dex.introDue = false;
        if (store.intro() == 0) return;
        cover();
        covered = SystemClock.uptimeMillis();
        handler.postDelayed(introAnyway, 9000);
        if (ready()) introWhenReady.run();
    }

    /** Op het nieuwe DeX blijft de focus soms op het toestel zelf, en dan komt ze hier pas als je iets aanraakt. */
    private boolean ready() { return focused || front && Can.newDex(); }

    private long covered;

    /** Op het oude DeX volstaat meestal hoe we openen; staat er toch een venster met titelbalk, dan vragen we het vanaf Android 14 nog eens. */
    private FullScreen full;
    private boolean fullAsked;

    private void askFull() {
        if (fullAsked || !front || isPreview() || Can.sim || Build.VERSION.SDK_INT < 34) return;
        fullAsked = true;
        if (full == null) full = new FullScreen(this, handler);
        full.ask();
    }

    /** Is ons venster even groot als het scherm? */
    @android.annotation.TargetApi(30)
    boolean coversScreen() {
        return getWindowManager().getCurrentWindowMetrics().getBounds().contains(getWindowManager().getMaximumWindowMetrics().getBounds());
    }

    /** Het oude DeX laat soms een strook vrij voor een balk, ook op volledig scherm: dan is ons beeld lager dan het venster. */
    @android.annotation.TargetApi(30)
    boolean cut() {
        return !Can.newDex() && root != null && root.getHeight() > 0 && getWindowManager().getCurrentWindowMetrics().getBounds().height() - root.getHeight() > 8;
    }

    /** Op volledig scherm hoort er geen titelbalk te zijn; toch houdt het oude DeX er soms plaats voor vrij. Die plaats nemen we zelf in. */
    @android.annotation.TargetApi(30)
    private void ignoreCaption() {
        getWindow().getDecorView().setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                if (!isInMultiWindowMode()) {
                    int bars = WindowInsets.Type.captionBar() | WindowInsets.Type.statusBars();
                    i = new WindowInsets.Builder(i).setInsets(bars, android.graphics.Insets.NONE).build();
                }
                return v.onApplyWindowInsets(i);
            }
        });
    }

    /** Android beslist bij een verandering van instellingen opnieuw of het venster een titelbalk krijgt. Dat vragen we hier nog eens. */
    void dropCaption() {
        hideBars();
        View d = getWindow().getDecorView();
        d.dispatchConfigurationChanged(getResources().getConfiguration());
        d.requestApplyInsets();
        d.requestLayout();
    }

    /** Op een Tab S7 FE kwam de titelbalk ook midden in het gebruik terug: ons beeld wordt dan plots lager. */
    private final View.OnLayoutChangeListener lower = new View.OnLayoutChangeListener() {
        @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
            if (b - t == ob - ot || ob == ot || v != root || !cut() || isInMultiWindowMode()) return;
            Report.log("full screen: picture became lower, " + sizeForReport());
            handler.post(again);
        }
    };
    private final Runnable again = new Runnable() { @Override public void run() { if (cut()) dropCaption(); } };

    /** Helemaal opnieuw beginnen, met de opstartanimatie die nog moest komen. */
    void afresh() {
        if (splash != null) Dex.introDue = true;
        recreate();
    }

    @android.annotation.TargetApi(30)
    String sizeForReport() {
        android.graphics.Rect r = getWindowManager().getCurrentWindowMetrics().getBounds();
        return "window " + r.width() + "x" + r.height() + " at " + r.left + "," + r.top + ", title bar " + titleBar() + (captionShown() ? " visible" : " hidden") + ", picture " + root.getWidth() + "x" + root.getHeight();
    }

    @android.annotation.TargetApi(30)
    private boolean captionShown() {
        WindowInsets i = root.getRootWindowInsets();
        return i != null && i.isVisible(WindowInsets.Type.captionBar());
    }

    @android.annotation.TargetApi(30)
    int titleBar() {
        WindowInsets i = root.getRootWindowInsets();
        return i == null ? 0 : i.getInsetsIgnoringVisibility(WindowInsets.Type.captionBar()).top;
    }

    /**
     * Samsungs titelbalk op het nieuwe DeX, gemeten op een S26: 40 hoog, met van rechts af de knoppen sluiten (op 30),
     * volledig scherm (op 75), vergroten en verkleinen, telkens 44 uit elkaar.
     */
    static final float BAR = 40, FULL_BUTTON = 75;

    /** Tikt op Samsungs eigen knop voor volledig scherm. Geeft false als dat hier niet kan. */
    @android.annotation.TargetApi(30)
    boolean tapFullScreen() {
        android.graphics.Rect r = getWindowManager().getCurrentWindowMetrics().getBounds();
        // Soms zegt Samsung dat er geen titelbalk is terwijl ze er staat.
        float h = titleBar() > 0 ? titleBar() : BAR * getResources().getDisplayMetrics().density;
        return front && DexHomeService.tapOn(Dex.display(this).getDisplayId(), r.right - FULL_BUTTON * h / BAR, r.top + h / 2f);
    }

    private final Runnable introWhenReady = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            if (splash == null || !ready()) return;
            long wait = Dex.introDelay();
            // Eerst de tegels, anders hapert de animatie terwijl ze opgebouwd worden.
            if (wait <= 0 && apps == null && SystemClock.uptimeMillis() - covered < 1500) wait = 50;
            if (wait <= 0 && full != null && full.busy()) wait = 100; // eerst het volledige scherm, dan de animatie
            if (wait > 0) handler.postDelayed(this, wait); else introAnyway.run();
        }
    };

    private final Runnable introAnyway = new Runnable() {
        @Override public void run() {
            handler.removeCallbacks(this);
            if (splash != null) splash.begin();
        }
    };

    private void cover() {
        if (splash != null) splash.stop();
        hideCursor();
        splash = new Splash(this, Logo.video(), store.intro() != 1, new Runnable() {
            @Override public void run() { Rumble.intro(store, Logo.BASS); }
        }, new Runnable() {
            @Override public void run() { splash = null; Rumble.stop(); move(); handler.postDelayed(askService, 700); }
        });
        // Buiten root, zodat het laden van de apps erachter gewoon doorgaat.
        addContentView(splash, new FrameLayout.LayoutParams(-1, -1));
    }

    @Override
    protected void onDestroy() {
        if (full != null && !isChangingConfigurations()) full.closed();
        unregisterReceiver(packages);
        menu.destroy();
        live.release();
        ambient.play(null, 1);
        pad.stop();
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private final Runnable measured = new Runnable() {
        @Override public void run() { if (resumed) Report.window(TvActivity.this); }
    };

    @Override
    protected void onResume() {
        super.onResume();
        if (leaveIfNotDex()) return;
        if (!isPreview()) {
            store.paused(false);
            // Zelf geopend op een DeX-scherm dat we nog niet kenden.
            if (Dex.learn(this, Dex.display(this).getDisplayId())) Report.log("learned display " + Dex.display(this).getDisplayId() + " from the TV screen");
            handler.postDelayed(measured, 3000);
        }
        tick.run();
        Running.listener = runningChanged;
        if (apps != null && !Running.list(this, store).equals(running)) dirty = true;
        if (dirty && overlay == null) { dirty = false; rebuild(); }
        if (away) handler.postDelayed(back, 400); // voor het geval de focus uitblijft
        resumed = !isPreview();
        current = this;
        if (resumed) { lastResumed = SystemClock.uptimeMillis(); shownOn = Dex.display(this).getDisplayId(); }
        front = true;
        // Openen we onszelf opnieuw, dan pauzeert Android ons even zonder dat de focus weggaat of terugkomt.
        if (hasWindowFocus()) focused = true;
        askFull();
        DexHomeService.screenChanged();
        if (!dimattie123.vistryx.link.Language.chosen(this)) { if (!asking) askLanguage(); }
        else if (asking) rebuildLanguage(); // intussen op een ander scherm of op de gsm gekozen
        else introIfDue();
        move();
        watch();
        rotate(false);
        if (loadSeq > 1) reloadSoon(600);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (!isPreview()) started = this;
        updates.start();
        power(registerReceiver(power, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (started == this) started = null;
        updates.stop();
        unregisterReceiver(power);
        // De app bedekt ons volledig: ons laatste beeld blijft staan voor de weg terug.
        handler.removeCallbacks(windowed);
        handler.removeCallbacks(enlarge);
        if (opened != null) Report.app("covers the whole screen");
        opened = null;
        live.release(); // geheugen vrij voor de app die nu vooraan staat
        if (zoom != null) away = true;
        handler.removeCallbacks(tick);
        // Nu bijwerken, dan hapert de terugweg niet.
        if (dirty && overlay == null && !isFinishing()) { dirty = false; rebuild(); }
    }

    @Override
    protected void onPause() {
        super.onPause();
        focused = resumed = front = fullAsked = false;
        if (full != null) full.stop();
        if (current == this) current = null;
        if (Running.listener == runningChanged) Running.listener = null;
        move();
        watch();
        rotate(false);
        viewHeld = menuHeld = restoring = false;
        handler.removeCallbacks(restoreButtons);
        handler.removeCallbacks(introAnyway);
        handler.removeCallbacks(reload);
        if (splash != null) {
            splash.stop();
            // Kwam DeX er tijdens het starten nog tussen, dan speelt de animatie straks opnieuw.
            if (Dex.starting()) Dex.introDue = true;
        }
        pad.stop();
        DexHomeService.refresh();
        DexHomeService.screenChanged();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Home-knop terwijl we al open zijn: terug naar het begin.
        active();
        fullAsked = false;
        askFull();
        if (asking) return;
        closeOverlay();
        show(HOME, false);
        if (splash == null) Sounds.play(Sounds.HOME);
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (!leaveIfNotDex()) root.post(new Runnable() {
            @Override public void run() {
                measureScreen();
                if (width == builtWidth && height == builtHeight) return;
                build();
                loadApps(); // tegels opnieuw tekenen op de nieuwe grootte
            }
        });
    }

    /** Wordt de tv losgekoppeld, dan mag dit scherm niet op de tablet blijven staan. */
    private boolean leaveIfNotDex() {
        if (isPreview() || Dex.isDex(this)) return false;
        finishAndRemoveTask();
        return true;
    }

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        focused = has;
        watch();
        if (has) {
            hideBars();
            menu.refresh();
            handler.removeCallbacks(enlarge);
            if (away) returned();
            askFull();
            introWhenReady.run();
            handler.postDelayed(askService, 700);
        } else {
            handler.removeCallbacks(enlarge);
            if (opened != null && SystemClock.uptimeMillis() - lastLaunch < 5000) handler.postDelayed(enlarge, 1500);
            if (zoom != null && !away) {
                away = true;
                handler.postDelayed(windowed, 1500);
            }
            cancelPress();
            pad.stop();
            hideCursor();
        }
        DexHomeService.refresh();
    }

    @SuppressWarnings("deprecation")
    void hideBars() {
        if (Build.VERSION.SDK_INT < 30) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            return;
        }
        WindowInsetsController c = getWindow().getInsetsController();
        if (c == null) return;
        c.hide(WindowInsets.Type.systemBars());
        c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    }

    /** Vier apps voor de voorbeelden in de instellingen: eerst uit Jouw apps, aangevuld met andere. */
    List<String> exampleApps() {
        List<String> out = new ArrayList<String>();
        if (apps == null) return out;
        Set<String> there = new HashSet<String>();
        for (App a : apps) there.add(a.id);
        for (String id : store.list(Store.FAV)) if (out.size() < 4 && there.contains(id)) out.add(id);
        for (App a : apps) if (out.size() < 4 && !out.contains(a.id)) out.add(a.id);
        return out;
    }

    void loadApps() {
        final int seq = ++loadSeq;
        final int w = Math.round(150 * u), h = Math.round(84 * u);
        final List<App> old = apps;
        final Set<String> changed = new HashSet<String>(stale);
        new Thread(new Runnable() {
            @Override public void run() {
                final List<App> l = App.load(getApplicationContext(), w, h, old, changed);
                handler.post(new Runnable() {
                    @Override public void run() {
                        if (seq != loadSeq || isDestroyed()) return;
                        boolean firstTime = apps == null;
                        apps = l;
                        stale.clear();
                        firstFavorites();
                        // Een open menu blijft staan; het startscherm volgt zodra het dichtgaat.
                        if (overlay != null) { dirty = true; if (firstTime) menu.refresh(); }
                        else if (firstTime) show(tab, false); else rebuild();
                    }
                });
            }
        }).start();
    }

    private void firstFavorites() {
        if (store.has(Store.FAV)) return;
        List<String> f = new ArrayList<String>();
        for (App a : apps) if (a.kind == App.MEDIA && f.size() < 8) f.add(a.id);
        store.save(Store.FAV, f);
    }

    // ---------------------------------------------------------------- opbouw

    private void measureScreen() {
        if (Build.VERSION.SDK_INT >= 30) {
            android.graphics.Rect b = getWindowManager().getCurrentWindowMetrics().getBounds();
            width = b.width();
            height = b.height();
        } else {
            android.graphics.Point p = new android.graphics.Point();
            // Zonder venster eromheen verdwijnen de balken, dus telt het hele scherm.
            if (isInMultiWindowMode()) Dex.display(this).getSize(p); else Dex.display(this).getRealSize(p);
            width = p.x;
            height = p.y;
        }
        // Alles schaalt mee met de tv: 960 eenheden breed, ongeacht resolutie of DeX-schaal.
        u = Math.min(width / 960f, height / 500f);
    }

    private View focused() { return root.findFocus(); }

    private int px(float v) { return Math.round(v * u); }

    void build() {
        measureScreen();
        builtWidth = width;
        builtHeight = height;
        boolean asked = asking;
        asking = false;
        overlay = null;
        overlayNav = null;
        window = null;
        overlayBox = overlayTitle = null;
        cursor = null;
        if (zoom != null) endZoom();
        resting = false;
        root = new FrameLayout(this);
        if (Build.VERSION.SDK_INT >= 30 && !Can.newDex() && !isPreview()) root.addOnLayoutChangeListener(lower);
        arrow();
        backdrop = new Backdrop(this, u);
        if (live != null) live.release();
        if (star != null) star.run(false);
        live = new LiveView(this, backdrop);
        star = new ShootingStar(this);
        root.addView(live, new FrameLayout.LayoutParams(-1, -1));
        root.addView(backdrop);
        root.addView(star, new FrameLayout.LayoutParams(-1, -1));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.setClipToPadding(false);
        scroll.setOnScrollChangeListener(new View.OnScrollChangeListener() {
            @Override public void onScrollChange(View v, int x, int y, int ox, int oy) { updateDim(); }
        });
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setClipChildren(false);
        page.setClipToPadding(false);
        scroll.addView(page);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        int mx = width * store.overscan() / 100, my = height * store.overscan() / 100;
        lp.setMargins(mx, my, mx, my);
        root.addView(scroll, lp);
        restClock = new TextView(this);
        style(restClock, 17, WHITE, true);
        restClock.setGravity(Gravity.CENTER_VERTICAL);
        restClock.setShadowLayer(3 * u, 0, u, 0x99000000);
        restClock.setAlpha(0);
        // Precies waar de klok van de bovenbalk staat.
        lp = new FrameLayout.LayoutParams(-2, px(34), Gravity.END | Gravity.TOP);
        lp.setMargins(0, my + px(14), mx + px(40), 0);
        root.addView(restClock, lp);
        setContentView(root);
        // setContentView haalt ook de opstartanimatie weg. Zonder dit speelt enkel het geluid verder.
        if (splash != null) {
            if (splash.getParent() != null) ((ViewGroup) splash.getParent()).removeView(splash);
            addContentView(splash, new FrameLayout.LayoutParams(-1, -1));
        }
        hideBars();
        DexHomeService.screenChanged();
        loadBackground();
        rebuild();
        if (!asked) return;
        if (!dimattie123.vistryx.link.Language.chosen(this)) { askLanguage(); return; }
        if (front) introIfDue();
        handler.postDelayed(askService, 700);
    }

    private void updateDim() {
        backdrop.dim(tab == HOME ? Math.min(1f, scroll.getScrollY() / (150f * u)) : 1f);
    }

    /** Bouwt de huidige pagina opnieuw op en zet de focus terug waar ze stond. */
    void rebuild() {
        View f = focused();
        Object tag = f == null ? null : f.getTag();
        int y = scroll.getScrollY();
        fill();
        View to = tag == null ? null : page.findViewWithTag(tag);
        if (to == null) to = nav.first();
        if (to != null) to.requestFocus();
        final int fy = y;
        scroll.post(new Runnable() {
            @Override public void run() {
                View v = focused();
                if (v != null && !mouse) align(v); else scroll.scrollTo(0, fy);
            }
        });
    }

    private void show(int t, boolean keepTabFocus) {
        tab = t;
        scroll.scrollTo(0, 0);
        fill();
        View to = keepTabFocus && t < TABS.length ? nav.lanes.get(0).views.get(t + 1)
                : t == SEARCH ? nav.lanes.get(2).views.get(0) // de letter a
                : nav.first();
        if (to != null) to.requestFocus();
        updateDim();
    }

    private void fill() {
        page.removeAllViews();
        running = Running.list(this, store);
        nav = new Nav();
        heroTitle = heroSub = queryView = null;
        results = null;
        resultLane = webLane = null;
        page.addView(topBar());
        if (tab == SEARCH) { searchPage(); updateDim(); return; }
        if (tab == HOME) page.addView(hero());
        if (apps == null) {
            page.addView(message(t("Apps laden…")));
        } else if (tab == HOME) {
            homePage();
        } else {
            gridPage();
        }
        updateDim();
    }

    private View topBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(px(40), px(14), px(40), px(6));
        Nav.Lane lane = nav.lane(false);
        Glyph s = new Glyph(this, Glyph.SEARCH);
        s.setContentDescription(t("Zoeken"));
        s.setSelected(tab == SEARCH);
        wire(s, lane, "tab:zoek", new Runnable() { @Override public void run() { show(SEARCH, false); } });
        bar.addView(s, new LinearLayout.LayoutParams(px(34), px(34)));
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            TextView v = pill(t(TABS[i]), 14);
            v.setSelected(tab == i);
            wire(v, lane, "tab:" + i, new Runnable() { @Override public void run() { show(t, true); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(32));
            lp.leftMargin = px(6);
            bar.addView(v, lp);
        }
        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        Glyph g = new Glyph(this, Glyph.SETTINGS);
        g.setContentDescription(t("Instellingen"));
        wire(g, lane, "tab:inst", new Runnable() { @Override public void run() { menu.main(0); } });
        bar.addView(g, new LinearLayout.LayoutParams(px(34), px(34)));
        Glyph off = new Glyph(this, Glyph.POWER);
        off.setContentDescription(isPreview() ? t("Voorbeeld sluiten") : t("VISTRYX TV afsluiten"));
        wire(off, lane, "tab:uit", new Runnable() { @Override public void run() { askLeave(); } });
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(px(34), px(34));
        op.leftMargin = px(4);
        bar.addView(off, op);
        clock = new TextView(this);
        TextView c = clock;
        tick.run();
        style(c, 17, WHITE, true);
        c.setPadding(px(14), 0, 0, 0);
        bar.addView(c);
        battery = new BatteryView(this, u);
        battery.set(batteryLevel, batteryPlugged);
        bar.addView(battery);
        for (int i = 0; i < TABS.length; i++) if (tab == i) lane.last = i + 1;
        return bar;
    }

    private View hero() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.BOTTOM);
        l.setPadding(px(46), 0, px(330), px(14));
        heroTitle = new TextView(this);
        style(heroTitle, 36, Color.WHITE, true);
        heroTitle.setMaxLines(2);
        heroTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        heroSub = new TextView(this);
        style(heroSub, 13, GREY, false);
        heroSub.setPadding(0, px(6), 0, 0);
        l.addView(heroTitle);
        l.addView(heroSub);
        l.setLayoutParams(new LinearLayout.LayoutParams(-1, px(178)));
        updateHero(null);
        return l;
    }

    /** Hint volgens wat je het laatst gebruikte. */
    private void input(int kind) {
        if (padOnly != (kind == PAD)) {
            padOnly = kind == PAD;
            arrow();
        }
        if (input == kind) return;
        input = kind;
        if (kind != PAD) hideCursor();
        updateHero(heroApp);
    }

    private String padHint() {
        Buttons b = Buttons.of(store);
        String options = b.keyFor(Buttons.OPTIONS);
        return "   •   " + b.keyFor(Buttons.OPEN) + t(": openen") + (options == null ? "" : "   •   " + options + t(": opties"));
    }

    /** De knopindeling is gewijzigd. */
    void buttonsChanged() {
        DexHomeService.refresh();
        updateHero(heroApp);
    }

    private void updateHero(App a) {
        heroApp = a;
        backdrop.show(a);
        if (heroTitle == null) return;
        if (a == null) {
            int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            heroTitle.setText(h < 6 ? t("Goedenacht") : h < 12 ? t("Goedemorgen") : h < 18 ? t("Goedemiddag") : t("Goedenavond"));
            heroSub.setText(t("Waar heb je zin in?"));
        } else {
            heroTitle.setText(a.label);
            int kind = store.kind(a);
            String k = kind == App.MEDIA ? t("Streaming en muziek") : kind == App.GAME ? t("Game") : t("App");
            float up = updates.of(a.component.getPackageName());
            if (up != Updates.NONE) {
                heroSub.setText(up == Updates.DONE ? t("Bijgewerkt") : t("Wordt bijgewerkt   •   ") + Math.round(up * 100) + "%");
                return;
            }
            if (running.contains(a.component.getPackageName())) k += t("   •   Nog open");
            heroSub.setText(k + (input == PAD ? padHint()
                    : input == KEYBOARD ? t("   •   Enter: openen   •   Menu-toets: opties")
                    : t("   •   Klik: openen   •   Rechtsklik: opties")));
        }
    }

    /** Pakketten die openstonden toen het startscherm het laatst opgebouwd werd. */
    private List<String> running = new ArrayList<String>();
    private final Runnable runningChanged = new Runnable() {
        @Override public void run() {
            if (apps == null || Running.list(TvActivity.this, store).equals(running)) return;
            if (overlay == null) rebuild(); else dirty = true;
        }
    };

    private void homePage() {
        List<String> hidden = store.list(Store.HIDDEN), fav = store.list(Store.FAV);
        List<App> media = new ArrayList<App>(), games = new ArrayList<App>(), other = new ArrayList<App>();
        for (App a : apps) {
            if (hidden.contains(a.id) || fav.contains(a.id)) continue; // niet dubbel tonen
            int kind = store.kind(a);
            (kind == App.MEDIA ? media : kind == App.GAME ? games : other).add(a);
        }
        row(t("Jouw apps"), byIds(fav, hidden));
        List<App> open = new ArrayList<App>();
        if (store.openRow()) for (String pkg : running) for (App a : apps) {
            if (a.component.getPackageName().equals(pkg) && !hidden.contains(a.id)) open.add(a);
        }
        row(t("Nog open"), open);
        row(t(ROWS[App.MEDIA]), ordered(media, App.MEDIA));
        row(t(ROWS[App.GAME]), ordered(games, App.GAME));
        row(t(ROWS[App.OTHER]), ordered(other, App.OTHER));
        page.addView(new View(this), new LinearLayout.LayoutParams(1, px(150)));
    }

    /** Titels van de rijen per soort app, zie App. */
    private static final String[] ROWS = {"Meer apps", "Streaming en muziek", "Games"};

    /** Je eigen volgorde; apps die je nog niet verplaatste, volgen alfabetisch. */
    private List<App> ordered(List<App> row, int kind) {
        List<App> out = new ArrayList<App>();
        for (String id : store.list("order" + kind)) for (App a : row) if (a.id.equals(id)) out.add(a);
        for (App a : row) if (!out.contains(a)) out.add(a);
        return out;
    }

    private List<App> byIds(List<String> ids, List<String> hidden) {
        List<App> out = new ArrayList<App>();
        for (String id : ids) {
            App a = find(id);
            if (a != null && !hidden.contains(id)) out.add(a);
        }
        return out;
    }

    private App find(String id) {
        for (App a : apps) if (a.id.equals(id)) return a;
        return null;
    }

    private void row(String title, List<App> list) {
        if (list.isEmpty()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClipChildren(false);
        TextView t = new TextView(this);
        t.setText(title);
        style(t, 14, WHITE, true);
        t.setPadding(px(46), px(4), 0, px(2));
        box.addView(t);
        box.addView(strip(list, nav.lane(false), title));
        page.addView(box);
    }

    private HorizontalScrollView strip(List<App> list, Nav.Lane lane, String name) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setFocusable(false);
        h.setClipToPadding(false);
        h.setClipChildren(false);
        LinearLayout l = new LinearLayout(this);
        l.setClipChildren(false);
        l.setClipToPadding(false);
        l.setPadding(px(41), px(4), px(41), px(6));
        for (App a : list) l.addView(card(a, lane, name, 150, 84));
        h.addView(l);
        return h;
    }

    private void gridPage() {
        List<String> hidden = store.list(Store.HIDDEN);
        Nav.Lane lane = null;
        LinearLayout line = null;
        int n = 0;
        for (App a : apps) {
            if (hidden.contains(a.id) || (tab == GAMES && store.kind(a) != App.GAME)) continue;
            if (n++ % 6 == 0) {
                lane = nav.lane(true);
                line = new LinearLayout(this);
                line.setClipChildren(false);
                line.setClipToPadding(false);
                line.setPadding(px(41), px(4), px(41), px(4));
                page.addView(line);
            }
            line.addView(card(a, lane, "grid", 134, 75));
        }
        if (n == 0) page.addView(message(tab == GAMES
                ? t("Geen games gevonden. Games uit de Play Store verschijnen hier vanzelf.") : t("Geen apps gevonden.")));
        page.addView(new View(this), new LinearLayout.LayoutParams(1, px(60)));
    }

    private CardView card(final App a, Nav.Lane lane, String name, int w, int h) {
        CardView v = new CardView(this, a, u, px(w), px(h));
        v.update(updates.of(a.component.getPackageName()));
        v.open = running.contains(a.component.getPackageName());
        if (v.open) v.setContentDescription(a.label + t(", nog open"));
        wire(v, lane, name + "|" + a.id, new Runnable() { @Override public void run() { open(a); } });
        final View cv = v;
        v.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View x) { Sounds.play(Sounds.OPEN); menu(a, 0); return true; }
        });
        v.setOnContextClickListener(new View.OnContextClickListener() {
            @Override public boolean onContextClick(View x) { cv.requestFocus(); Sounds.play(Sounds.OPEN); menu(a, 0); return true; }
        });
        return v;
    }

    private TextView message(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        style(t, 16, GREY, false);
        t.setPadding(px(46), px(24), px(46), 0);
        return t;
    }

    // ---------------------------------------------------------------- zoeken

    private void searchPage() {
        queryView = new TextView(this);
        style(queryView, 24, WHITE, false);
        queryView.setPadding(px(46), px(4), px(46), px(8));
        queryView.setSingleLine();
        page.addView(queryView);
        for (int r = 0; r < KEYS.length; r++) {
            LinearLayout l = new LinearLayout(this);
            l.setPadding(px(43), 0, 0, 0);
            Nav.Lane lane = nav.lane(true);
            for (int i = 0; i < KEYS[r].length(); i++) {
                final String k = KEYS[r].substring(i, i + 1);
                key(l, lane, k, 34, new Runnable() { @Override public void run() { setQuery(query + k, false); } });
            }
            if (r == 0) key(l, lane, t("Wissen"), 72, new Runnable() {
                @Override public void run() { setQuery("", false); }
            });
            if (r == 1) key(l, lane, "⌫", 72, new Runnable() { @Override public void run() { backspace(false); } });
            if (r == 2) key(l, lane, t("Spatie"), 72, new Runnable() {
                @Override public void run() { setQuery(query + " ", false); }
            });
            page.addView(l);
        }
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        results.setClipChildren(false);
        results.setPadding(0, px(8), 0, px(20));
        page.addView(results);
        resultLane = nav.lane(false);
        webLane = nav.lane(false);
        fillResults();
    }

    private void key(LinearLayout l, Nav.Lane lane, String label, int w, Runnable r) {
        TextView v = pill(label, 14);
        v.setPadding(0, 0, 0, 0);
        v.setBackground(states(0x1FFFFFFF, 0x1FFFFFFF, 6));
        wire(v, lane, "key:" + label, r);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(w), px(28));
        lp.setMargins(px(3), px(3), px(3), px(3));
        l.addView(v, lp);
    }

    private void setQuery(String q, boolean typed) {
        query = q.length() > 60 ? q.substring(0, 60) : q;
        if (tab != SEARCH) { tab = SEARCH; scroll.scrollTo(0, 0); fill(); typed = true; }
        else fillResults();
        // Wie op een echt toetsenbord typt, opent met Enter meteen het eerste resultaat.
        if (typed) {
            View v = !resultLane.views.isEmpty() ? resultLane.views.get(0)
                    : !webLane.views.isEmpty() ? webLane.views.get(0) : nav.first();
            if (v != null) v.requestFocus();
        }
    }

    private void backspace(boolean typed) {
        if (!query.isEmpty()) setQuery(query.substring(0, query.length() - 1), typed);
    }

    private void fillResults() {
        queryView.setText(query.isEmpty() ? t("Typ om te zoeken") : query + "▏");
        queryView.setTextColor(query.isEmpty() ? 0xFF80868F : WHITE);
        results.removeAllViews();
        resultLane.views.clear();
        webLane.views.clear();
        resultLane.last = webLane.last = 0;
        final String q = query.trim(), plain = App.plain(query);
        if (plain.isEmpty() || apps == null) return;
        List<App> hits = new ArrayList<App>();
        for (int rank = 0; rank < 3; rank++) {
            for (App a : apps) if (a.match(plain) == rank && hits.size() < 12) hits.add(a);
        }
        if (hits.isEmpty()) results.addView(message(t("Geen app met die naam. Zoek verder:")));
        else results.addView(strip(hits, resultLane, "zoek"));
        LinearLayout l = new LinearLayout(this);
        l.setPadding(px(43), px(10), 0, 0);
        web(l, t("Zoek op YouTube"), new Runnable() { @Override public void run() { searchYouTube(q); } });
        web(l, t("Zoek met Google"), new Runnable() { @Override public void run() { searchGoogle(q); } });
        results.addView(l);
    }

    private void web(LinearLayout l, String label, Runnable r) {
        TextView v = pill(label, 13);
        v.setBackground(states(0x1FFFFFFF, 0x1FFFFFFF, 16));
        wire(v, webLane, "web:" + label, r);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(32));
        lp.setMargins(px(3), 0, px(6), 0);
        l.addView(v, lp);
    }

    private void searchYouTube(String q) {
        Intent i = new Intent(Intent.ACTION_SEARCH).setPackage("com.google.android.youtube").putExtra("query", q);
        if (!start(i, false)) start(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))), true);
    }

    private void searchGoogle(String q) {
        Intent i = new Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q);
        if (!start(i, false)) start(new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))), true);
    }

    // ---------------------------------------------------------------- acties

    boolean start(Intent i, boolean complain) {
        if (Can.sim) { say(t("Simulatie: hier opent {0}", simulated(i))); return true; }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            int d = Dex.display(this).getDisplayId();
            // De dienst tikt op Samsungs knop. Zonder dienst vragen we de app hieronder zelf nog eens.
            boolean service = !isPreview() && DexHomeService.expectApp(i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage());
            startActivity(i, isPreview() ? null : Dex.fullscreen(this, d));
            lastLaunch = SystemClock.uptimeMillis();
            opened = Can.newDex() && !service && !isPreview() && !Dex.windowed && i.getComponent() != null && Intent.ACTION_MAIN.equals(i.getAction()) ? new Intent(i) : null;
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            if (complain) Toast.makeText(this, t("Dit kon niet geopend worden."), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    /** De app die we net openden, zolang ze nog in een klein venster kan blijken te staan. */
    private Intent opened;

    /** De app heeft de focus, maar wij zijn nog te zien: ze kwam in een klein venster. Dan vragen we ze opnieuw, zo groot als het scherm. */
    private final Runnable enlarge = new Runnable() {
        @Override public void run() {
            // Gepauzeerd: de app komt waarschijnlijk wel over ons heen, maar start traag. Dan nog even geduld.
            if (!front && SystemClock.uptimeMillis() - lastLaunch < 4000) { handler.postDelayed(this, 1000); return; }
            Intent i = opened;
            opened = null;
            if (i == null || focused) return;
            Report.app("opened in a small window, asked again for the whole screen");
            Dex.windowed = true;
            i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { startActivity(i, Dex.fullscreen(TvActivity.this, Dex.display(TvActivity.this).getDisplayId())); }
            catch (RuntimeException e) { android.util.Log.w("Vistryx", "Kon de app niet vergroten", e); }
        }
    };

    /** Wat er op een echt toestel zou openen. */
    private String simulated(Intent i) {
        if (i.getComponent() != null && apps != null) for (App a : apps) if (a.component.equals(i.getComponent())) return a.label;
        return i.getComponent() != null && i.getComponent().getPackageName().equals(getPackageName()) ? t("Rapport over dit toestel") : t("een scherm van Android");
    }

    // Overgang tussen tv-scherm en app
    private ZoomView zoom;
    private boolean away;

    private void open(final App a) {
        if (zoom != null) return;
        if (!ValueAnimator.areAnimatorsEnabled()) { launch(a); return; }
        android.graphics.RectF from = tileOf(a);
        if (from == null) from = new android.graphics.RectF(width * .42f, height * .42f, width * .58f, height * .58f);
        hideCursor();
        away = false;
        zoom = new ZoomView(this, a, from, u);
        zoom.setZ(30);
        root.addView(zoom, new FrameLayout.LayoutParams(-1, -1));
        sound();
        Runnable go = new Runnable() {
            @Override public void run() {
                if (launch(a)) handler.postDelayed(notAway, 2500); else returned();
            }
        };
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        android.graphics.RectF onScreen = new android.graphics.RectF(from);
        onScreen.offset(at[0], at[1]);
        if (isPreview() || Can.sim || !DexHomeService.cover(a, onScreen)) { zoom.open(go); return; }
        // Onder de zwevende kaart; voor de weg terug begint het beeld weer hier.
        zoom.setVisibility(View.INVISIBLE);
        final ZoomView z = zoom;
        handler.postDelayed(new Runnable() { @Override public void run() { if (zoom == z) z.full(); } }, OpeningView.DARK);
        handler.postDelayed(go, OpeningView.DARK);
    }

    /** De app kwam niet vooraan. */
    private final Runnable notAway = new Runnable() { @Override public void run() { if (!away) returned(); } };
    /** De app draait in een venster: wij blijven zichtbaar en horen er dan gewoon uit te zien. */
    private final Runnable windowed = new Runnable() { @Override public void run() { endZoom(); } };
    private final Runnable back = new Runnable() { @Override public void run() { returned(); } };

    /** Terug op het tv-scherm: het beeld krimpt tot de tegel van de app. */
    private void returned() {
        handler.removeCallbacks(back);
        handler.removeCallbacks(notAway);
        handler.removeCallbacks(windowed);
        DexHomeService.uncover();
        if (zoom == null) return;
        final ZoomView z = zoom;
        zoom = null;
        // Sommige tv-schermen weigeren op een toestel dat geen tv is en sluiten zichzelf meteen.
        String pkg = z.app.component.getPackageName();
        if (away && z.app.tv != null && store.tvScreen(pkg) && SystemClock.uptimeMillis() - lastLaunch < 6000 && store.tvHint(pkg)) {
            Toast.makeText(this, t("Werkt het tv-scherm van deze app niet? Druk op Y op de tegel en zet Tv-scherm uit."), Toast.LENGTH_LONG).show();
        }
        away = false;
        sound();
        root.post(new Runnable() { // na een eventuele herbouw van de tegels
            @Override public void run() {
                z.close(tileOf(z.app), new Runnable() { @Override public void run() { root.removeView(z); } });
            }
        });
    }

    private void endZoom() {
        handler.removeCallbacks(back);
        handler.removeCallbacks(notAway);
        handler.removeCallbacks(windowed);
        if (zoom == null) return;
        zoom.stop();
        root.removeView(zoom);
        zoom = null;
        away = false;
        sound();
    }

    /** Waar de tegel van deze app nu staat, of null als ze niet volledig in beeld is. */
    private android.graphics.RectF tileOf(App a) {
        View f = focused();
        if (f instanceof CardView && ((CardView) f).app.id.equals(a.id)) return visible((CardView) f);
        for (Nav.Lane l : nav.lanes) for (View v : l.views) {
            if (v instanceof CardView && ((CardView) v).app.id.equals(a.id)) {
                android.graphics.RectF r = visible((CardView) v);
                if (r != null) return r;
            }
        }
        return null;
    }

    private android.graphics.RectF visible(CardView v) {
        android.graphics.RectF r = v.tile(root);
        return r.right > 0 && r.bottom > 0 && r.left < width && r.top < height ? r : null;
    }

    private boolean launch(App a) {
        Intent i = App.start(this, store, a.component, running.contains(a.component.getPackageName()));
        if (start(i, true) && !Can.sim) {
            Running.opened(this, store, a.component.getPackageName());
            dirty = true;
            return true;
        }
        return false;
    }

    /** Sluit de app zoals je dat zelf zou doen, zie CloseApp. Kan de dienst het hier niet, dan opent de pagina waar jij het kan. */
    private void closeApp(App a) {
        if (Can.sim) { say(t("Simulatie: hier sluit {0}", a.label)); Running.forget(store, a.component.getPackageName()); rebuild(); return; }
        android.graphics.RectF from = tileOf(a);
        if (from != null) { int[] at = new int[2]; root.getLocationOnScreen(at); from = new android.graphics.RectF(from); from.offset(at[0], at[1]); }
        hideCursor();
        if (!isPreview() && DexHomeService.close(a, from)) return;
        if (start(DexHomeService.page(a), true)) Toast.makeText(this, t("Tik op \"Gedwongen stoppen\" om {0} te sluiten.", a.label), Toast.LENGTH_LONG).show();
    }

    /** Label van de tegel waarvoor het menu openstaat: de rij en de app. */
    private String menuTag = "";

    private void menu(final App a, int focus) {
        final boolean fav = store.list(Store.FAV).contains(a.id);
        if (overlay == null) menuTag = focused() == null ? "" : String.valueOf(focused().getTag());
        // Nog open en Onlangs geopend volgen de tijd, daar valt niets te verplaatsen.
        final boolean movable = menuTag.startsWith((fav ? t("Jouw apps") : t(ROWS[store.kind(a)])) + "|");
        Panel p = new Panel(a.label, null);
        final boolean open = running.contains(a.component.getPackageName());
        final int extra = open ? 2 : 0;
        p.item(open ? t("Verdergaan") : t("Openen"), new Runnable() { @Override public void run() { closeOverlay(); open(a); } });
        if (open) p.item(t("App sluiten"), new Runnable() { @Override public void run() { closeOverlay(); closeApp(a); } });
        if (open) p.item(t("Uit \"Nog open\" halen"), new Runnable() {
            @Override public void run() { Running.forget(store, a.component.getPackageName()); closeOverlay(); rebuild(); }
        });
        p.item(fav ? t("Verwijderen uit \"Jouw apps\"") : t("Toevoegen aan \"Jouw apps\""), new Runnable() {
            @Override public void run() {
                List<String> l = store.list(Store.FAV);
                if (!l.remove(a.id)) l.add(a.id);
                store.save(Store.FAV, l);
                closeOverlay();
                rebuild();
            }
        });
        if (movable) {
            p.item(t("Naar links verplaatsen"), new Runnable() { @Override public void run() { shift(a, -1); } });
            p.item(t("Naar rechts verplaatsen"), new Runnable() { @Override public void run() { shift(a, 1); } });
        }
        final String name = a.component.getPackageName();
        final int tv = a.tv == null ? 0 : 1;
        if (tv == 1) {
            final boolean on = store.tvScreen(name);
            p.item(t("Tv-scherm van deze app: ") + (on ? t("aan") : t("uit")), new Runnable() {
                @Override public void run() { store.tvScreen(name, !on); menu(a, (movable ? 4 : 2) + extra); }
            });
        }
        if (Can.stick()) {
            final boolean on = DexHomeService.mouseIn(this, store, name);
            p.item(t("Joystick in deze app: ") + (on ? t("muis") : t("gewoon")), new Runnable() {
                @Override public void run() {
                    store.padChoice(name, on ? 0 : 1);
                    menu(a, (movable ? 4 : 2) + extra + tv);
                }
            });
        }
        p.item(t("Verbergen"), new Runnable() {
            @Override public void run() {
                List<String> l = store.list(Store.HIDDEN);
                if (!l.contains(a.id)) l.add(a.id);
                store.save(Store.HIDDEN, l);
                closeOverlay();
                rebuild();
            }
        });
        final Uri pkg = Uri.fromParts("package", a.component.getPackageName(), null);
        p.item(t("App-info"), new Runnable() {
            @Override public void run() {
                closeOverlay();
                start(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg), true);
            }
        });
        p.item(t("App van je toestel verwijderen…"), new Runnable() {
            @Override public void run() { closeOverlay(); start(new Intent(Intent.ACTION_DELETE, pkg), true); }
        });
        p.show(focus);
    }

    private void shift(App a, int d) {
        List<String> hidden = store.list(Store.HIDDEN), fav = store.list(Store.FAV), l = fav;
        boolean own = fav.contains(a.id);
        int kind = store.kind(a);
        String key = own ? Store.FAV : "order" + kind;
        if (!own) {
            // Vul de bewaarde volgorde aan met de apps die er nog niet in staan.
            List<App> row = new ArrayList<App>();
            for (App x : apps) if (store.kind(x) == kind) row.add(x);
            l = store.list(key);
            for (App x : ordered(row, kind)) if (!l.contains(x.id)) l.add(x.id);
        }
        int i = l.indexOf(a.id), n = i + d;
        // Apps overslaan die niet in deze rij te zien zijn.
        for (; n >= 0 && n < l.size(); n += d) {
            App x = find(l.get(n));
            if (x != null && !hidden.contains(x.id) && (own || !fav.contains(x.id) && store.kind(x) == kind)) break;
        }
        if (n < 0 || n >= l.size()) return;
        l.remove(i);
        l.add(n, a.id);
        store.save(key, l);
        int row = nav.laneOf(beforeOverlay) >= 0 ? 0 : -1;
        Object tag = beforeOverlay == null ? null : beforeOverlay.getTag();
        closeOverlay();
        rebuild();
        View v = tag == null ? null : page.findViewWithTag(tag);
        if (row == 0 && v != null) v.requestFocus();
        menu(a, (d < 0 ? 2 : 3) + (running.contains(a.component.getPackageName()) ? 2 : 0));
    }

    /** Het pictogram staat vlak naast het tandwiel, dus vragen we het eerst; de keuze staat veilig op Annuleren. */
    private void askLeave() {
        if (isPreview()) { leave(); return; }
        Panel p = panel(t("VISTRYX TV afsluiten?"), null);
        p.small = true;
        p.note(t("Na Afsluiten zie je het gewone DeX-bureaublad."));
        p.button(t("Annuleren"), false, new Runnable() { @Override public void run() { closeOverlay(); } });
        p.button(t("Afsluiten"), true, new Runnable() { @Override public void run() { leave(); } });
        p.item(t("Toestel uitschakelen"), t("Opent het aan/uit-menu van Android"), new Runnable() {
            @Override public void run() { powerOff(); }
        });
        p.show(0);
    }

    /** Het menu van Android staat niet op de tv, dus wacht hier niet voor niets. */
    void lookAtTablet() {
        if (overlay != null) { say(t("Kies Power off in het aan/uit-menu op je toestel.")); return; } // niet door een ander venster heen
        Panel p = panel(t("Kijk op je toestel"), null);
        p.small = true;
        p.note(t("Zie je het aan/uit-menu niet op de tv? Dan staat het op het scherm van je toestel. Kies daar Power off."));
        p.button(t("Oké"), false, new Runnable() { @Override public void run() { closeOverlay(); } });
        p.show(0);
    }

    private void powerOff() {
        closeOverlay();
        if (!DexHomeService.powerOff()) say(t("Zet eerst de dienst van VISTRYX TV aan bij Instellingen > Samsung DeX."));
    }

    /** Sluit af. De dienst opent ons pas weer als DeX opnieuw start of als je er zelf om vraagt. */
    void leave() {
        closeOverlay();
        if (isPreview()) { finish(); return; }
        store.paused(true);
        say(SetupActivity.hasService(this) ? t("VISTRYX TV is afgesloten. Open het weer met de Xbox-knop of het app-icoon.")
                : t("VISTRYX TV is afgesloten. Open het weer met het app-icoon."));
        finishAndRemoveTask();
        overridePendingTransition(0, android.R.anim.fade_out);
    }

    // ---------------------------------------------------------------- achtergrond

    private int backgroundSeq;

    void loadBackground() {
        final int seq = ++backgroundSeq, n = store.background(), w = width, h = height;
        swapped = SystemClock.elapsedRealtime();
        rotate(false);
        move();
        new Thread(new Runnable() {
            @Override public void run() {
                Bitmap raw = Background.load(getApplicationContext(), n, false);
                final Bitmap b = raw == null ? null : Backdrop.bake(raw, w, h);
                if (raw != null) raw.recycle();
                handler.post(new Runnable() {
                    @Override public void run() { if (seq == backgroundSeq && !isDestroyed()) backdrop.picture(b); }
                });
            }
        }).start();
    }

    // Afwisselen
    private long swapped;

    /** Plant de volgende achtergrond. start: net aangezet, dus vanaf nu tellen. */
    void rotate(boolean start) {
        handler.removeCallbacks(swap);
        if (!front || !store.rotate()) return;
        if (start) swapped = SystemClock.elapsedRealtime();
        long left = swapped + store.rotateMinutes() * 60000L - SystemClock.elapsedRealtime();
        handler.postDelayed(swap, Math.max(left, 4000)); // niet tijdens de overgang terug uit een app
    }

    private final Runnable swap = new Runnable() {
        @Override public void run() {
            // Niet terwijl je in een menu bezig bent.
            if (splash != null || zoom != null || overlay != null && !resting) { handler.postDelayed(this, 4000); return; }
            final int seq = ++backgroundSeq, n = Background.after(store.background()), w = width, h = height;
            swapped = SystemClock.elapsedRealtime();
            rotate(false);
            new Thread(new Runnable() {
                @Override public void run() {
                    final Bitmap raw = Background.load(getApplicationContext(), n, false);
                    final Bitmap b = raw == null ? null : Backdrop.bake(raw, w, h);
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (b == null || seq != backgroundSeq || isDestroyed()) return;
                            backdrop.cover(new Runnable() {
                                @Override public void run() {
                                    if (seq != backgroundSeq || isDestroyed()) return;
                                    store.background(n);
                                    move();
                                    backdrop.cross(b, resting ? raw : null);
                                }
                            });
                        }
                    });
                }
            }).start();
        }
    };

    /** Beweegt de achtergrond enkel als dat mag, wij vooraan staan en de opstartanimatie klaar is. */
    void move() {
        int n = store.background();
        boolean on = store.liveBackground() && LiveView.allowed(this);
        live.scene(on && Background.live(this, n) ? n : 0);
        live.run(front && splash == null);
        star.run(on && front && splash == null && n == Background.STARS);
        sound();
    }

    /** Het achtergrondgeluid speelt enkel op het tv-scherm zelf. */
    private void sound() {
        Ambient.Kind k = front && splash == null && zoom == null ? Ambient.chosen(this, store) : null;
        ambient.play(k == null ? null : k.file, store.ambientStrength());
    }

    // ---------------------------------------------------------------- rustscherm

    /** Na zoveel milliseconden zonder invoer blijft enkel de achtergrond over, en later mag het scherm van Android uitgaan. */
    private static final int REST = 60000, SLEEP = 2 * 3600000;
    private boolean resting;
    private long lastInput;
    private int restSeq;
    /** Wat het scherm wakker maakte, doet verder niets tot je het loslaat. */
    private int wakeKey;
    private boolean wakeStick, wakeTouch;

    /** Begint opnieuw te tellen, of stopt als we niet vooraan staan of het rustscherm uit staat. */
    void watch() {
        active();
        handler.removeCallbacks(idle);
        handler.removeCallbacks(sleep);
        boolean on = front && focused && store.rest();
        // Anders gaat het scherm uit voor het rustscherm er is.
        root.setKeepScreenOn(on);
        if (on) handler.postDelayed(idle, REST);
    }

    private final Runnable idle = new Runnable() {
        @Override public void run() {
            long left = lastInput + REST - SystemClock.uptimeMillis();
            if (splash != null || zoom != null) left = Math.max(left, 2000);
            if (left > 0) handler.postDelayed(this, left); else rest();
        }
    };

    private final Runnable sleep = new Runnable() { @Override public void run() { root.setKeepScreenOn(false); } };

    private void rest() {
        resting = true;
        handler.removeCallbacks(sleep);
        handler.postDelayed(sleep, SLEEP);
        final int seq = ++restSeq, n = store.background();
        new Thread(new Runnable() {
            @Override public void run() {
                final Bitmap b = Background.load(getApplicationContext(), n, false);
                handler.post(new Runnable() {
                    @Override public void run() { 
                        if (seq != restSeq || !resting) return;
                        if (n == store.background()) hideAll(b); else rest(); // net gewisseld
                    }
                });
            }
        }).start();
    }

    private void hideAll(Bitmap clear) {
        hideCursor();
        cancelPress();
        tick.run();
        backdrop.rest(true, clear);
        fade(scroll, 0);
        if (overlay != null) fade(overlay, 0);
        fade(restClock, 1);
        root.setPointerIcon(android.view.PointerIcon.getSystemIcon(this, android.view.PointerIcon.TYPE_NULL));
    }

    private void fade(View v, float to) { v.animate().alpha(to).setDuration(to == 0 == (v != restClock) ? 1200 : 250).start(); }

    /** Er is invoer. Geeft true als die het scherm wakker maakte. */
    private boolean active() {
        lastInput = SystemClock.uptimeMillis();
        if (!resting) return false;
        resting = false;
        restSeq++;
        backdrop.rest(false, null);
        fade(scroll, 1);
        if (overlay != null) fade(overlay, 1);
        fade(restClock, 0);
        arrow();
        watch();
        return true;
    }

    /** Volume en muziek regelen mag zonder het scherm wakker te maken. */
    private boolean soundKey(int k) {
        switch (k) {
            case KeyEvent.KEYCODE_VOLUME_UP: case KeyEvent.KEYCODE_VOLUME_DOWN: case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_MEDIA_PLAY: case KeyEvent.KEYCODE_MEDIA_PAUSE: case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_NEXT: case KeyEvent.KEYCODE_MEDIA_PREVIOUS: case KeyEvent.KEYCODE_MEDIA_STOP: return true;
            default: return KeyEvent.isGamepadButton(k) && Buttons.of(store).action(k) >= Buttons.VOLUME_DOWN;
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) wakeTouch = false;
        if (active()) wakeTouch = true;
        if (!wakeTouch) return super.dispatchTouchEvent(e);
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) wakeTouch = false;
        return true;
    }

    boolean restingForTest() { return resting; }
    Ambient ambientForTest() { return ambient; }

    LiveView liveForTest() { return live; }
    ShootingStar starForTest() { return star; }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        menu.permission(code);
    }

    void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---------------------------------------------------------------- vensters en zijpaneel

    /** Regel die op links en rechts reageert, zoals het volume. */
    interface Adjust { void by(int d); }

    static final class Row extends LinearLayout {
        Adjust adjust;
        Row(Context c) { super(c); }
    }

    Panel panel(String title, Runnable back) { return new Panel(title, back); }

    /** Het instellingenvenster: links de rubrieken met pictogram, rechts de pagina van de gekozen rubriek. */
    private final class Window {
        final Theme th;
        final FrameLayout pane = new FrameLayout(TvActivity.this);
        final List<Row> rail = new ArrayList<Row>();
        int section = -1;
        /** Staat rechts de eerste pagina van een rubriek, of een pagina dieper? */
        boolean top;

        Window(Theme th) {
            this.th = th;
            overlayNav = new Nav();
            LinearLayout left = column(px(12), px(20), px(12), px(10));
            TextView t = new TextView(TvActivity.this);
            t.setText(t("Instellingen"));
            style(t, 20, th.text, true);
            t.setPadding(px(10), px(4), 0, px(16));
            left.addView(t);
            for (int i = 0; i < SettingsMenu.SECTIONS.length; i++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(35));
                lp.bottomMargin = px(1);
                left.addView(railRow(i), lp);
            }
            ScrollView ls = new ScrollView(TvActivity.this);
            ls.setFocusable(false);
            ls.setVerticalScrollBarEnabled(false);
            ls.setBackground(corners(18, 0));
            ls.addView(left);
            LinearLayout cols = new LinearLayout(TvActivity.this);
            cols.addView(ls, new LinearLayout.LayoutParams(px(206), -1));
            cols.addView(pane, new LinearLayout.LayoutParams(0, -1, 1));

            LinearLayout foot = column(px(22), px(8), px(22), px(10));
            foot.setBackground(corners(0, 18));
            TextView a = new TextView(TvActivity.this), b = new TextView(TvActivity.this);
            a.setText(About.maker());
            style(a, 10, th.sub, true);
            a.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            b.setText(About.details(TvActivity.this));
            style(b, 9.5f, th.sub, false);
            b.setPadding(0, px(3), 0, 0);
            foot.addView(a);
            foot.addView(b);

            LinearLayout all = column(0, 0, 0, 0);
            all.setBackground(round(th.panel, 18));
            all.setClipToOutline(true);
            all.setClickable(true);
            all.addView(cols, new LinearLayout.LayoutParams(-1, 0, 1));
            all.addView(foot);
            int room = 96 - 2 * store.overscan();
            overlay.addView(all, new FrameLayout.LayoutParams(Math.min(px(780), width * room / 100),
                    Math.min(px(462), height * room / 100), Gravity.CENTER));
            overlayBox = all;
        }

        /** Eigen afgeronde hoeken, want niet elk toestel knipt de inhoud van een vlak bij. */
        private GradientDrawable corners(float top, float bottom) {
            GradientDrawable g = round(th.rail, 0);
            g.setCornerRadii(new float[] {top * u, top * u, 0, 0, bottom * u, bottom * u, bottom * u, bottom * u});
            return g;
        }

        private LinearLayout column(int l, int t, int r, int b) {
            LinearLayout v = new LinearLayout(TvActivity.this);
            v.setOrientation(LinearLayout.VERTICAL);
            v.setPadding(l, t, r, b);
            return v;
        }

        private Row railRow(final int i) {
            Row l = new Row(TvActivity.this);
            l.setGravity(Gravity.CENTER_VERTICAL);
            l.setPadding(px(8), 0, px(8), 0);
            l.setContentDescription(t(SettingsMenu.SECTIONS[i]));
            StateListDrawable d = new StateListDrawable();
            d.addState(new int[] {android.R.attr.state_focused}, round(th.focus, 10));
            d.addState(new int[] {android.R.attr.state_selected}, round(th.selected, 10));
            l.setBackground(d);
            ImageView icon = new ImageView(TvActivity.this);
            icon.setImageResource(SettingsMenu.ICONS[i]);
            icon.setBackground(round(SettingsMenu.COLORS[i], 7));
            icon.setPadding(px(5), px(5), px(5), px(5));
            l.addView(icon, new LinearLayout.LayoutParams(px(26), px(26)));
            TextView t = new TextView(TvActivity.this);
            t.setText(t(SettingsMenu.SECTIONS[i]));
            style(t, 14, th.text, true);
            t.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {th.onFocus, th.text}));
            t.setDuplicateParentStateEnabled(true);
            t.setPadding(px(12), 0, 0, 0);
            l.addView(t);
            wire(l, overlayNav.lane(false), null, new Runnable() {
                @Override public void run() {
                    menu.open(i);
                    if (!mouse) focusAt(0);
                }
            });
            l.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View x, boolean on) {
                    if (!on || window != Window.this) return;
                    inPane = false;
                    // Met de muis pas na een klik, anders wisselt de pagina telkens je langs een rubriek beweegt.
                    if (!mouse) menu.open(i);
                }
            });
            rail.add(l);
            return l;
        }

        void focusAt(int i) {
            View v = viewAt(overlayNav, rail.size(), i);
            if (v != null) v.requestFocus();
        }

        void put(Panel p, View content, int focus) {
            boolean in = inPane;
            top = p.section >= 0;
            if (top) section = p.section;
            for (int i = 0; i < rail.size(); i++) rail.get(i).setSelected(i == section);
            List<Nav.Lane> lanes = overlayNav.lanes;
            lanes.subList(rail.size(), lanes.size()).clear();
            lanes.addAll(p.n.lanes);
            for (Nav.Lane l : p.n.lanes) for (View v : l.views) v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View x, boolean on) { if (on && window == Window.this) inPane = true; }
            });
            View old = pane.getChildAt(0);
            pane.addView(content, new FrameLayout.LayoutParams(-1, -1));
            // Eerst de nieuwe focus, dan pas de oude pagina weg: anders springt ze even naar de rubrieken.
            if (in) focusAt(focus);
            else if (!mouse || !rail.contains(focused())) rail.get(section).requestFocus();
            if (old != null) pane.removeView(old);
        }

        boolean move(View f, int dx, int dy) {
            int at = f == null ? -1 : overlayNav.laneOf(f), first = rail.size();
            if (at < 0) return rail.get(section).requestFocus();
            if (at < first) {
                if (dx > 0) { menu.open(at); focusAt(0); return true; }
                return dy != 0 && at + dy >= 0 && at + dy < first && rail.get(at + dy).requestFocus();
            }
            View to = overlayNav.next(f, dx, dy);
            if (to != null && overlayNav.laneOf(to) >= first) return to.requestFocus();
            if (dx >= 0) return false;
            back(); // links van de pagina staan de rubrieken
            return true;
        }
    }

    private Window window;
    /** Staat de keuze rechts in het instellingenvenster, en niet bij de rubrieken? */
    private boolean inPane;
    /** Het vlak van het open venster of paneel, en de titel waarmee je met de muis teruggaat. */
    private View overlayBox, overlayTitle;

    /** Zet de keuze bij de rubrieken voor de volgende pagina getoond wordt. */
    void toRail() { inPane = false; }
    void toPane() { inPane = true; }

    boolean windowShows(int section) { return window != null && window.top && window.section == section; }

    /** De i-de keuze vanaf een baan, of de laatste als er minder zijn. */
    private static View viewAt(Nav n, int lane, int i) {
        View v = null;
        for (; lane < n.lanes.size(); lane++) for (View x : n.lanes.get(lane).views) {
            v = x;
            if (i-- <= 0) return v;
        }
        return v;
    }

    /** Welke regel van het open paneel de focus heeft. */
    int panelFocus() {
        View f = focused();
        if (overlayNav == null || f == null || window != null && !inPane) return 0;
        int i = 0;
        for (int l = window == null ? 0 : window.rail.size(); l < overlayNav.lanes.size(); l++) {
            for (View v : overlayNav.lanes.get(l).views) { if (v == f) return i; i++; }
        }
        return 0;
    }

    final class Panel {
        final LinearLayout list = new LinearLayout(TvActivity.this);
        final Nav n = new Nav();
        final Runnable back;
        /** Rubriek van het instellingenvenster, of -1 voor een pagina dieper of een zijpaneel. */
        int section = -1;
        /** Klein venster in het midden, voor een korte vraag. */
        boolean small;
        final TextView title;
        private LinearLayout grid;
        private int gridUsed;
        final Theme th = Theme.of(TvActivity.this, store);

        Panel(String title, Runnable back) {
            this.back = back;
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(px(18), px(26), px(18), px(26));
            TextView t = this.title = new TextView(TvActivity.this);
            t.setText(back == null ? title : "‹  " + title);
            style(t, 20, th.text, true);
            t.setPadding(px(14), px(4), px(14), px(14));
            if (back != null) t.setOnClickListener(new View.OnClickListener() { // voor de muis
                @Override public void onClick(View v) { back(); }
            });
            list.addView(t);
        }

        TextView note(String s) {
            TextView t = new TextView(TvActivity.this);
            t.setText(s);
            style(t, 12.5f, th.sub, false);
            t.setPadding(px(14), 0, px(14), px(12));
            list.addView(t);
            return t;
        }

        void item(String label, Runnable r) { item(label, null, r); }

        Row item(String label, String sub, Runnable r) {
            Row v = row(label, r);
            LinearLayout col = new LinearLayout(TvActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setDuplicateParentStateEnabled(true);
            if (!label.isEmpty()) col.addView(line(label, 14, th.text, th.onFocus, true));
            if (sub != null) {
                TextView t = line(sub, 11.5f, th.sub, th.light ? 0xFFDCE6F8 : 0xFF4A505A, false);
                t.setPadding(0, px(3), 0, 0);
                col.addView(t);
            }
            v.setPadding(px(14), px(sub == null ? 11 : 7), px(14), px(sub == null ? 11 : 7));
            v.setContentDescription(sub == null ? label : label + ": " + sub);
            v.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
            return v;
        }

        /** Regel met een vinkje dat je aan- en uitzet. */
        void check(String label, String sub, boolean on, Runnable r) {
            Row v = item(label, sub, r);
            mark(v, tick(v), label, on);
        }

        private void mark(Row v, TextView t, String label, boolean on) {
            v.setContentDescription(label + (on ? t(": aan") : t(": uit")));
            t.setText(on ? "✓" : "");
            StateListDrawable d = new StateListDrawable();
            int box = th.light ? 0xFF1A5FD0 : 0xFFF1F3F4, inv = th.light ? 0xFFFFFFFF : 0xFF17191E;
            d.addState(new int[] {android.R.attr.state_focused}, box(on, inv));
            d.addState(new int[] {}, box(on, box));
            t.setBackground(d);
        }

        /** Regel met een schuifbalk: links en rechts, slepen met de muis, of kiezen om er step bij te doen. */
        void slide(String label, final int value, final int min, final int max, final int step, final Slide s) {
            final int[] now = {value};
            final SlideBar bar = new SlideBar(TvActivity.this, u, th.light ? 0xFF1A5FD0 : 0xFFF1F3F4, th.onFocus);
            final TextView shown = line("", 14, th.text, th.onFocus, true);
            final Row[] self = new Row[1];
            final String name = label;
            final Slide put = new Slide() {
                @Override public String text(int v) { return s.text(v); }
                @Override public void set(int v) {
                    v = Math.max(min, Math.min(max, v));
                    if (v != now[0]) s.set(v);
                    now[0] = v;
                    bar.at((v - min) / (float) (max - min));
                    shown.setText(s.text(v));
                    self[0].setContentDescription(name + ": " + s.text(v));
                }
            };
            Row v = self[0] = row(label, new Runnable() {
                @Override public void run() {
                    android.graphics.Rect r = new android.graphics.Rect();
                    if (cursorShown() && bar.getGlobalVisibleRect(r) && r.contains((int) cx, (int) cy)) {
                        put.set(min + Math.round(bar.part(cx - r.left) * (max - min)));
                    } else put.set(now[0] >= max ? min : now[0] + step);
                }
            });
            v.adjust = new Adjust() { @Override public void by(int d) { put.set(now[0] + d); } };
            v.setOrientation(LinearLayout.VERTICAL);
            v.setGravity(Gravity.START);
            v.setPadding(px(14), px(8), px(14), px(4));
            LinearLayout top = new LinearLayout(TvActivity.this);
            top.setDuplicateParentStateEnabled(true);
            top.addView(line(label, 14, th.text, th.onFocus, true), new LinearLayout.LayoutParams(0, -2, 1));
            top.addView(shown);
            v.addView(top, new LinearLayout.LayoutParams(-1, -2));
            v.addView(bar, new LinearLayout.LayoutParams(-1, px(24)));
            bar.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View x, MotionEvent e) {
                    int act = e.getActionMasked();
                    if (act == MotionEvent.ACTION_DOWN) {
                        mouse = true;
                        self[0].requestFocus();
                        x.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
                        put.set(min + Math.round(bar.part(e.getX()) * (max - min)));
                    }
                    return true;
                }
            });
            put.set(value);
        }

        private TextView tick(Row v) {
            TextView t = line("", 15, th.light ? 0xFFFFFFFF : 0xFF17191E, th.light ? 0xFF1A5FD0 : 0xFFFFFFFF, true);
            t.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(20), px(20));
            lp.leftMargin = px(12);
            v.addView(t, lp);
            return t;
        }

        private GradientDrawable box(boolean on, int color) {
            GradientDrawable g = round(on ? color : 0, 4);
            g.setStroke(Math.max(1, px(1.6f)), color);
            return g;
        }

        private Row row(String label, Runnable r) {
            grid = null;
            Row l = new Row(TvActivity.this);
            l.setGravity(Gravity.CENTER_VERTICAL);
            StateListDrawable d = new StateListDrawable();
            d.addState(new int[] {android.R.attr.state_focused}, round(th.focus, 10));
            l.setBackground(d);
            l.setContentDescription(label);
            wire(l, n.lane(false), null, r);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = px(2);
            list.addView(l, lp);
            return l;
        }

        private TextView line(String s, float size, int color, int focusColor, boolean bold) {
            TextView t = new TextView(TvActivity.this);
            t.setText(s);
            style(t, size, color, bold);
            t.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {focusColor, color}));
            t.setDuplicateParentStateEnabled(true);
            return t;
        }

        /** Regel met een voorbeeldbeeld; zonder beeld een kleurverloop. */
        ImageView picture(Bitmap image, String label, Runnable r) {
            if (window != null) return tile(image, label, r);
            Row l = row(label, r);
            l.setPadding(px(6), px(5), px(10), px(5));
            ImageView i = thumb(image);
            l.addView(i, new LinearLayout.LayoutParams(px(96), px(54)));
            TextView t = line(label, 14, th.text, th.onFocus, true);
            t.setPadding(px(14), 0, 0, 0);
            l.addView(t);
            return i;
        }

        /** In het venster staan voorbeeldbeelden met drie naast elkaar. */
        private ImageView tile(Bitmap image, String label, Runnable r) {
            Row l = cell(3, label, r);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setGravity(Gravity.START);
            l.setPadding(px(5), px(5), px(5), px(7));
            ImageView i = thumb(image);
            l.addView(i, new LinearLayout.LayoutParams(-1, px(90)));
            TextView t = line(label, 12, th.text, th.onFocus, true);
            t.setPadding(px(4), px(6), 0, 0);
            l.addView(t);
            return i;
        }

        /** Vakje in een rooster met een vast aantal kolommen. */
        private Row cell(int columns, String label, Runnable r) {
            if (grid == null || gridUsed == columns) {
                grid = new LinearLayout(TvActivity.this);
                grid.setWeightSum(columns);
                list.addView(grid, new LinearLayout.LayoutParams(-1, -2));
                n.lane(true);
                gridUsed = 0;
            }
            gridUsed++;
            Row l = new Row(TvActivity.this);
            StateListDrawable d = new StateListDrawable();
            d.addState(new int[] {android.R.attr.state_focused}, round(th.focus, 11));
            l.setBackground(d);
            l.setContentDescription(label);
            wire(l, n.lanes.get(n.lanes.size() - 1), null, r);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
            lp.setMargins(px(1), 0, px(1), px(4));
            grid.addView(l, lp);
            return l;
        }

        /** Knop naast de vorige. Een rode knop met focus wordt feller en krijgt een rand, zodat je het verschil altijd ziet. */
        void button(String label, boolean red, Runnable r) {
            boolean first = grid == null;
            if (first) {
                grid = new LinearLayout(TvActivity.this);
                grid.setClipChildren(false);
                grid.setClipToPadding(false);
                grid.setPadding(px(10), px(6), px(10), px(6));
                list.setClipChildren(false);
                list.addView(grid, new LinearLayout.LayoutParams(-1, -2));
                n.lane(false);
            }
            final TextView t = new TextView(TvActivity.this);
            t.setText(label);
            style(t, 14, red ? 0xFFFFFFFF : th.text, true);
            t.setGravity(Gravity.CENTER);
            if (!red) t.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_focused}, {}}, new int[] {th.onFocus, th.text}));
            GradientDrawable on = round(red ? 0xFFE0453A : th.focus, 10);
            if (red) on.setStroke(px(2.5f), th.light ? th.text : 0xFFFFFFFF);
            StateListDrawable d = new StateListDrawable();
            d.addState(new int[] {android.R.attr.state_focused}, on);
            d.addState(new int[] {}, round(red ? 0xFFA8332B : th.selected, 10));
            t.setBackground(d);
            wire(t, n.lanes.get(n.lanes.size() - 1), null, r);
            t.setOnFocusChangeListener(new View.OnFocusChangeListener() {
                @Override public void onFocusChange(View v, boolean has) {
                    v.animate().scaleX(has ? 1.04f : 1).scaleY(has ? 1.04f : 1).setDuration(120).start();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(42), 1);
            if (!first) lp.leftMargin = px(12);
            grid.addView(t, lp);
        }

        /** App met icoon en schakelaar, twee naast elkaar. Schakelt ter plekke, zodat de lijst niet verspringt. */
        void app(final App app, boolean on, final Flip flip) {
            final boolean[] now = {on};
            final Row[] self = new Row[1];
            final TextView[] mark = new TextView[1];
            self[0] = cell(2, "", new Runnable() {
                @Override public void run() {
                    now[0] = !now[0];
                    flip.set(now[0]);
                    mark(self[0], mark[0], app.label, now[0]);
                }
            });
            self[0].setGravity(Gravity.CENTER_VERTICAL);
            self[0].setPadding(px(9), px(6), px(11), px(6));
            ImageView i = new ImageView(TvActivity.this);
            if (app.icon != null) {
                Bitmap b = Bitmap.createBitmap(px(28), px(28), Bitmap.Config.ARGB_8888);
                app.icon.setBounds(0, 0, b.getWidth(), b.getHeight());
                app.icon.draw(new android.graphics.Canvas(b));
                i.setImageBitmap(b);
            }
            self[0].addView(i, new LinearLayout.LayoutParams(px(28), px(28)));
            TextView t = line(app.label, 13, th.text, th.onFocus, true);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(px(11), 0, 0, 0);
            self[0].addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            mark[0] = tick(self[0]);
            mark(self[0], mark[0], app.label, on);
        }

        private ImageView thumb(Bitmap image) {
            ImageView i = new ImageView(TvActivity.this);
            i.setBackground(image == null ? new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                    new int[] {0xFF0E1116, 0xFF35507A}) : round(0xFF0E1116, 0));
            if (image != null) i.setImageBitmap(image);
            i.setScaleType(ImageView.ScaleType.CENTER_CROP);
            i.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 7 * u);
                }
            });
            i.setClipToOutline(true);
            return i;
        }

        void show(int focus) {
            if (section >= 0 || window != null) { showInWindow(focus); return; }
            openOverlay(th);
            overlayBack = back;
            ScrollView s = scroller();
            int o = store.overscan();
            if (small) {
                s.setBackground(round(th.panel, 18));
                overlay.addView(s, new FrameLayout.LayoutParams(px(330), -2, Gravity.CENTER));
            } else {
                s.setBackgroundColor(th.panel);
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(330), -1, Gravity.END);
                lp.setMargins(0, height * o / 100, width * o / 100, height * o / 100);
                overlay.addView(s, lp);
            }
            overlayBox = s;
            overlayNav = n;
            View v = viewAt(n, 0, focus);
            if (v != null) v.requestFocus();
        }

        private ScrollView scroller() {
            ScrollView s = new ScrollView(TvActivity.this);
            s.setFocusable(false);
            s.setClickable(true);
            s.addView(list);
            overlayScroll = s;
            overlayTitle = back == null ? null : title;
            return s;
        }

        private void showInWindow(int focus) {
            boolean in = inPane;
            if (window == null || window.th.light != th.light) {
                openOverlay(th);
                window = new Window(th);
            }
            inPane = in;
            menu.closed();
            overlayBack = back;
            overlay.setBackgroundColor(th.light ? 0x99000000 : 0xC4000000);
            list.setPadding(px(18), px(20), px(18), px(20));
            if (section >= 0) title.setText(title.getText().toString().replace("‹  ", ""));
            window.put(this, scroller(), focus);
            if (cursorShown()) cursor.bringToFront();
        }
    }

    /** Wat op het startscherm staat is veranderd; bouw het opnieuw op zodra het venster dichtgaat. */
    void changed() { dirty = true; }

    List<App> apps() { return apps; }

    interface Flip { void set(boolean on); }

    interface Slide { String text(int v); void set(int v); }

    private void openOverlay(Theme th) {
        asking = false;
        closeOverlay();
        beforeOverlay = focused();
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(th.shade);
        overlay.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Sounds.play(Sounds.BACK); closeOverlay(); }
        });
        // Wat het venster niet zelf kan scrollen, mag niet bij de startpagina eronder terechtkomen.
        overlay.setOnGenericMotionListener(new View.OnGenericMotionListener() {
            @Override public boolean onGenericMotion(View v, MotionEvent e) { return e.getActionMasked() == MotionEvent.ACTION_SCROLL; }
        });
        root.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        if (cursorShown()) cursor.bringToFront();
    }

    boolean closeOverlay() {
        if (overlay == null || asking) return false;
        View back = beforeOverlay;
        // Eerst de focus terugzetten, anders springt ze even naar een willekeurige plek.
        overlayNav = null;
        overlayBack = null;
        window = null;
        inPane = false;
        overlayBox = overlayTitle = null;
        menu.closed();
        if (back != null && back.isAttachedToWindow()) back.requestFocus();
        root.removeView(overlay);
        overlay = null;
        menu.shut();
        if (dirty) { dirty = false; rebuild(); }
        return true;
    }

    // ---------------------------------------------------------------- stijl

    private void style(TextView t, float size, int color, boolean bold) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
    }

    private TextView pill(String s, float size) {
        TextView t = new TextView(this);
        t.setText(s);
        style(t, size, WHITE, true);
        t.setTextColor(new ColorStateList(
                new int[][] {{android.R.attr.state_focused}, {}}, new int[] {DARK, WHITE}));
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(14), 0, px(14), 0);
        t.setBackground(states(0x00000000, 0x33FFFFFF, 16));
        return t;
    }

    private StateListDrawable states(int normal, int selected, float radius) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[] {android.R.attr.state_focused}, round(0xFFF1F3F4, radius));
        d.addState(new int[] {android.R.attr.state_selected}, round(selected, radius));
        d.addState(new int[] {}, round(normal, radius));
        return d;
    }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * u);
        return g;
    }

    // ---------------------------------------------------------------- invoer

    /** Maakt een view bedienbaar met controller, toetsenbord, muis en aanraking. */
    private void wire(final View v, Nav.Lane lane, String tag, final Runnable action) {
        lane.views.add(v);
        v.setTag(tag);
        v.setFocusable(true);
        v.setFocusableInTouchMode(true);
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) { Sounds.play(onLetter() ? Sounds.TYPE : Sounds.OPEN); action.run(); }
        });
        v.setOnHoverListener(new View.OnHoverListener() {
            @Override public boolean onHover(View x, MotionEvent e) {
                if (mouse && e.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT && !x.isFocused() && x.requestFocus()) Sounds.play(Sounds.MOVE);
                return false;
            }
        });
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View x, MotionEvent e) {
                // Anders dient de eerste klik enkel om focus te geven.
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { mouse = true; x.requestFocus(); }
                return false;
            }
        });
        v.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View x, boolean on) {
                if (!on || overlayNav != null) return;
                nav.remember(x);
                updateHero(x instanceof CardView ? ((CardView) x).app : null);
                if (!mouse) align(x);
            }
        });
    }

    /** Scrolt zo dat de rij met focus op een vaste, rustige plek staat. */
    private void align(View v) {
        int lane = nav.laneOf(v);
        if (lane < 0) return;
        int y = 0;
        if (tab == HOME && lane > 1) y = top(v) - px(150);
        else if ((tab == APPS || tab == GAMES) && lane > 2) y = top(v) - px(170);
        else if (tab == SEARCH && lane > KEYS.length) y = top(v) - px(300);
        y = Math.max(0, y);
        if (y != scroll.getScrollY()) scroll.smoothScrollTo(0, y);
        if (v instanceof CardView && v.getParent().getParent() instanceof HorizontalScrollView) {
            HorizontalScrollView h = (HorizontalScrollView) v.getParent().getParent();
            int x = Math.max(0, v.getLeft() - px(41) - v.getWidth());
            if (x != h.getScrollX()) h.smoothScrollTo(x, 0);
        }
    }

    private int top(View v) {
        int y = 0;
        for (View p = v; p != page && p != null; p = (View) p.getParent()) y += p.getTop();
        return y;
    }

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (splash != null || zoom != null) return true;
        if (Pad.isStick(e)) {
            boolean moved = Pad.moved(e, store);
            if (moved && active()) wakeStick = true;
            if (wakeStick) {
                wakeStick = moved;
                return true;
            }
            if (moved) input(PAD); // een trillende joystick mag de muispijl niet wegnemen
            pad.stickIsMouse = store.joystickMouse();
            pad.configure(store);
            Rumble.from(e);
            menu.stick(e);
            pad.feed(e);
            return true;
        }
        if (e.isFromSource(android.view.InputDevice.SOURCE_MOUSE)) {
            // Scrollen onder een stilstaande muis mag de focus niet verplaatsen.
            if (e.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT
                    && (Math.abs(e.getRawX() - mouseX) > 1 || Math.abs(e.getRawY() - mouseY) > 1)) {
                boolean known = mouseX >= 0;
                mouseX = e.getRawX();
                mouseY = e.getRawY();
                if (known) {
                    mouse = true;
                    padOnly = false;
                    root.setPointerIcon(null);
                    DexHomeService.usbMouseAt(mouseX, mouseY);
                    input(MOUSE);
                    if (active()) return true;
                }
            }
            if (e.getActionMasked() == MotionEvent.ACTION_SCROLL && active()) return true;
        }
        return super.dispatchGenericMotionEvent(e);
    }

    private final Pad.Listener padListener = new Pad.Listener() {
        @Override public void pointer(float dx, float dy) {
            active();
            if (cx < 0) { cx = width / 2f; cy = height / 2f; }
            cx = Math.max(0, Math.min(width - 1, cx + dx * width));
            cy = Math.max(0, Math.min(height - 1, cy + dy * width));
            showCursor();
            hoverCursor();
        }

        @Override public void scroll(float x, float y) {
            active();
            if (overlay != null) {
                overlayScroll.scrollBy(0, Math.round(y * 9 * u));
                return;
            }
            if (Math.abs(y) > Math.abs(x)) { scroll.scrollBy(0, Math.round(y * 9 * u)); return; }
            View f = focused();
            if (f instanceof CardView && f.getParent().getParent() instanceof HorizontalScrollView) {
                ((View) f.getParent().getParent()).scrollBy(Math.round(x * 9 * u), 0);
            }
        }

        @Override public void arrow(int dx, int dy) {
            active();
            hideCursor();
            move(dx, dy);
        }

        @Override public void trigger(int code, boolean down) {
            dispatchKeyEvent(new KeyEvent(down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, code));
        }
    };

    private void showCursor() {
        mouse = true;
        if (cursor == null) {
            cursor = new CursorView(this, u);
            cursor.setZ(20);
            root.addView(cursor, new FrameLayout.LayoutParams(-2, -2));
        }
        // Eén pijl tegelijk: die van een usb-muis komt terug zodra ze beweegt.
        cursor.bringToFront();
        cursor.setVisibility(View.VISIBLE);
        arrow();
        cursor.at(cx, cy);
    }

    void hideCursor() {
        if (cursor == null) return;
        cursor.setVisibility(View.GONE);
        arrow();
    }

    /** De pijl van Android zelf (usb-muis): weg in rust, naast onze eigen pijl en zodra je de controller gebruikt. */
    private void arrow() {
        root.setPointerIcon(resting || padOnly || cursorShown() ? android.view.PointerIcon.getSystemIcon(this, android.view.PointerIcon.TYPE_NULL) : null);
    }

    private boolean cursorShown() { return cursor != null && cursor.getVisibility() == View.VISIBLE; }

    /** Geeft de focus aan wat onder de muispijl ligt, of geeft null als daar niets is. */
    private View hoverCursor() { return hover(cx, cy); }

    /** De muis van de gsm tekent de service; de plaats is die op het scherm. */
    void hoverAt(float x, float y) {
        if (splash != null || zoom != null || active()) return;
        hideCursor();
        mouse = true;
        input(MOUSE);
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        hover(x - at[0], y - at[1]);
    }

    /** Een tik van de gsm op een toestel waar de dienst zelf niet kan tikken. */
    void tapAt(float x, float y, boolean hold) {
        int[] at = new int[2];
        root.getLocationOnScreen(at);
        final float px = x - at[0], py = y - at[1];
        final long t = SystemClock.uptimeMillis();
        touch(t, t, MotionEvent.ACTION_DOWN, px, py);
        handler.postDelayed(new Runnable() { @Override public void run() { touch(t, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, px, py); } }, hold ? 700 : 50);
    }

    private void touch(long down, long now, int action, float x, float y) {
        MotionEvent e = MotionEvent.obtain(down, now, action, x, y, 0);
        dispatchTouchEvent(e);
        e.recycle();
    }

    /** Scrollen van de gsm, zoals met een muiswiel: positief is terug naar boven. */
    void scrollAt(float x, float y, float dy) {
        active();
        hoverAt(x, y);
        (overlay != null ? overlayScroll : scroll).scrollBy(0, -Math.round(dy));
    }

    private View hover(float x, float y) {
        android.graphics.Rect r = new android.graphics.Rect();
        View f = focused();
        Nav n = overlayNav != null ? overlayNav : nav;
        if (f != null && n.laneOf(f) >= 0 && f.getGlobalVisibleRect(r) && r.contains((int) x, (int) y)) return f;
        for (Nav.Lane l : n.lanes) for (View v : l.views) {
            if (!v.getGlobalVisibleRect(r) || !r.contains((int) x, (int) y)) continue;
            if (!v.isFocused() && v.requestFocus()) Sounds.play(Sounds.MOVE);
            return v;
        }
        return null;
    }

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            longFired = true;
            if (pressedView instanceof CardView && overlay == null) Sounds.play(Sounds.OPEN);
            if (pressedView instanceof CardView && overlay == null) menu(((CardView) pressedView).app, 0);
        }
    };

    private void cancelPress() {
        handler.removeCallbacks(longPress);
        pressedKey = 0;
        pressedView = null;
    }

    /** De toetsen waarmee je de vraag naar de taal beantwoordt. */
    private static boolean answers(int k) {
        return k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_TAB || k == KeyEvent.KEYCODE_BUTTON_A
                || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN, first = down && e.getRepeatCount() == 0;
        if (first) wakeKey = 0;
        if (down && !soundKey(k) && active()) wakeKey = k;
        if (wakeKey != 0 && wakeKey == k) {
            if (!down) wakeKey = 0;
            return true;
        }
        if (splash != null && !e.isSystem() || splash != null && k == KeyEvent.KEYCODE_BACK) {
            if (first) splash.end(); // elke knop slaat de animatie over
            return true;
        }
        if (zoom != null && !e.isSystem()) return true; // er gaat al een app open
        if (KeyEvent.isGamepadButton(k) && k != KeyEvent.KEYCODE_BUTTON_MODE) {
            Rumble.from(e);
            if (e.getDeviceId() > 0 && (k == KeyEvent.KEYCODE_BUTTON_L2 || k == KeyEvent.KEYCODE_BUTTON_R2)) Pad.triggerKeys = true;
            rescue(k, down);
            input(PAD);
            int action = Buttons.of(store).action(k);
            if (first && action != Buttons.NONE) {
                Rumble.play(store, action == Buttons.OPEN && onLetter() ? Rumble.TYPE : Rumble.CLICK);
            }
            if (action == Buttons.MOUSE) {
                if (first) switchMouse();
                return true;
            }
            if (action >= Buttons.VOLUME_DOWN) {
                if (down) Buttons.media(this, action);
                return true;
            }
            k = action == Buttons.KEYBOARD ? KeyEvent.KEYCODE_BUTTON_X : Buttons.role(action);
            if (k == 0) return true;
        }
        if (down) input(DexHomeService.fromPad(e) ? PAD : KEYBOARD);
        if (asking && !answers(k)) return !e.isSystem() || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_MENU || k == KeyEvent.KEYCODE_SEARCH || super.dispatchKeyEvent(e);
        if (k == KeyEvent.KEYCODE_BUTTON_A && first && cursorShown() && hoverCursor() == null) {
            android.graphics.Rect r = new android.graphics.Rect();
            if (overlayTitle != null && overlayTitle.getGlobalVisibleRect(r) && r.contains((int) cx, (int) cy)) back();
            else if (overlayBox == null || !overlayBox.getGlobalVisibleRect(r) || !r.contains((int) cx, (int) cy)) closeOverlay(); // ernaast geklikt
            return true;
        }
        switch (k) {
            case KeyEvent.KEYCODE_DPAD_LEFT: return down ? move(-1, 0) : true;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return down ? move(1, 0) : true;
            case KeyEvent.KEYCODE_DPAD_UP: return down ? move(0, -1) : true;
            case KeyEvent.KEYCODE_DPAD_DOWN: return down ? move(0, 1) : true;
            case KeyEvent.KEYCODE_TAB: return down ? move(e.isShiftPressed() ? -1 : 1, 0) : true;

            case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                press(k, first, !down);
                return true;

            case KeyEvent.KEYCODE_BUTTON_B:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_ESCAPE:
                if (e.isCtrlPressed()) break;
                if (first) back();
                return true;

            case KeyEvent.KEYCODE_BUTTON_X:
            case KeyEvent.KEYCODE_SEARCH:
                if (first) { closeOverlay(); show(SEARCH, false); Sounds.play(Sounds.OPEN); }
                return true;

            case KeyEvent.KEYCODE_BUTTON_Y:
            case KeyEvent.KEYCODE_MENU:
                if (first && closeOverlay()) Sounds.play(Sounds.BACK);
                else if (first) {
                    View f = focused();
                    if (f instanceof CardView) { Sounds.play(Sounds.OPEN); menu(((CardView) f).app, 0); }
                }
                return true;

            case KeyEvent.KEYCODE_BUTTON_START:
                if (first && closeOverlay()) Sounds.play(Sounds.BACK);
                else if (first) { Sounds.play(Sounds.OPEN); menu.main(0); }
                return true;

            case KeyEvent.KEYCODE_BUTTON_L1:
            case KeyEvent.KEYCODE_PAGE_UP:
                if (first && overlay == null) { show(((tab == SEARCH ? 0 : tab) + 2) % 3, false); Sounds.play(Sounds.MOVE); }
                return true;
            case KeyEvent.KEYCODE_BUTTON_R1:
            case KeyEvent.KEYCODE_PAGE_DOWN:
                if (first && overlay == null) { show(tab == SEARCH ? 0 : (tab + 1) % 3, false); Sounds.play(Sounds.MOVE); }
                return true;

            case KeyEvent.KEYCODE_DEL:
                if (down && tab == SEARCH && overlay == null) { mouse = false; Sounds.play(Sounds.TYPE); backspace(true); }
                return true;
            default:
        }
        if (down && overlay == null && type(e)) return true;
        return super.dispatchKeyEvent(e);
    }

    /** Typen start meteen een zoekopdracht. Android levert het teken volgens de ingestelde AZERTY-indeling. */
    private boolean type(KeyEvent e) {
        if (e.isCtrlPressed() || e.isMetaPressed()
                || (e.getMetaState() & KeyEvent.META_ALT_LEFT_ON) != 0) return false;
        int c = e.getUnicodeChar();
        if (c == 0) return false;
        if ((c & KeyCharacterMap.COMBINING_ACCENT) != 0) { // ^ en ¨ op AZERTY
            deadKey = c & KeyCharacterMap.COMBINING_ACCENT_MASK;
            return true;
        }
        if (deadKey != 0) {
            int combined = KeyCharacterMap.getDeadChar(deadKey, c);
            if (combined != 0) c = combined;
            deadKey = 0;
        }
        if (Character.isISOControl(c) || (c == ' ' && query.isEmpty())) return false;
        mouse = false;
        Sounds.play(Sounds.TYPE);
        setQuery((tab == SEARCH ? query : "") + new String(Character.toChars(c)), true);
        return true;
    }

    /** Getypt op de gsm: wist eerst del tekens en zoekt dan verder. */
    void typeFromPhone(int del, String s) {
        active();
        if (overlay != null || splash != null || zoom != null) return;
        String q = tab == SEARCH ? query : "";
        if (q.isEmpty() && s.trim().isEmpty() && del == 0) return;
        mouse = false;
        Sounds.play(Sounds.TYPE);
        setQuery(q.substring(0, Math.max(0, q.length() - del)) + s, true);
    }

    private boolean move(int dx, int dy) {
        mouse = false;
        hideCursor();
        Nav n = overlayNav != null ? overlayNav : nav;
        View f = focused();
        if (dx != 0 && overlayNav != null && f instanceof Row && ((Row) f).adjust != null) {
            ((Row) f).adjust.by(dx);
            Sounds.play(Sounds.OPEN);
            return true;
        }
        if (window != null) {
            boolean went = window.move(f, dx, dy);
            if (went && input == PAD) Rumble.play(store, Rumble.MOVE);
            Sounds.play(went ? Sounds.MOVE : Sounds.END);
            return true;
        }
        View to = f == null ? n.first() : n.next(f, dx, dy);
        if (to != null && to != f) {
            to.requestFocus();
            if (input == PAD) Rumble.play(store, Rumble.MOVE);
            Sounds.play(Sounds.MOVE);
        } else Sounds.play(Sounds.END);
        return true;
    }

    /** Staat de focus op een letter van het zoekscherm? */
    private boolean onLetter() {
        if (tab != SEARCH || overlay != null) return false;
        int lane = nav.laneOf(focused());
        return lane > 0 && lane <= KEYS.length;
    }

    private void switchMouse() {
        boolean on = !store.joystickMouse();
        store.joystickMouse(on);
        if (!on) hideCursor();
        DexHomeService.refresh();
        menu.refresh();
        say(on ? t("De joystick is nu de muis") : t("De joystick werkt weer als pijltjes"));
    }

    /** View en Menu samen drie seconden ingedrukt: altijd terug naar de standaardindeling. */
    private void rescue(int k, boolean down) {
        if (k == KeyEvent.KEYCODE_BUTTON_SELECT) viewHeld = down;
        else if (k == KeyEvent.KEYCODE_BUTTON_START) menuHeld = down;
        else return;
        if (!viewHeld || !menuHeld) { restoring = false; handler.removeCallbacks(restoreButtons); return; }
        if (!restoring) { restoring = true; handler.postDelayed(restoreButtons, 3000); }
    }

    private boolean viewHeld, menuHeld, restoring;
    private final Runnable restoreButtons = new Runnable() {
        @Override public void run() {
            store.buttons(0);
            buttonsChanged();
            menu.refresh();
            say(t("Je controller heeft weer de standaardindeling"));
        }
    };

    private void press(int key, boolean first, boolean up) {
        if (first) {
            if (!cursorShown()) mouse = false;
            cancelPress();
            pressedKey = key;
            pressedView = focused();
            longFired = false;
            handler.postDelayed(longPress, 550);
        } else if (up && pressedKey == key) {
            View v = pressedView;
            boolean wasLong = longFired;
            cancelPress();
            if (!wasLong && v != null && v == focused()) v.performClick();
        }
    }

    @Override public void onBackPressed() { back(); }

    /** Terug sluit nooit het startscherm zelf. */
    private void back() {
        if (asking) return;
        mouse = false;
        if (overlayBack != null && !(window != null && window.top && !inPane)) { Sounds.play(Sounds.BACK); overlayBack.run(); return; }
        if (closeOverlay()) { Sounds.play(Sounds.BACK); return; }
        if (tab != HOME) {
            Sounds.play(Sounds.BACK);
            query = "";
            show(HOME, false);
            return;
        }
        View f = nav.first();
        if (f == null) return;
        HorizontalScrollView h = f instanceof CardView ? (HorizontalScrollView) f.getParent().getParent() : null;
        if (h != null) h.smoothScrollTo(0, 0);
        Sounds.play(f.isFocused() ? Sounds.END : Sounds.BACK);
        f.requestFocus();
    }

    // Voor de tests.
    List<App> appsForTest() { return apps; }
    int tabForTest() { return tab; }
    String queryForTest() { return query; }
    Splash splashForTest() { return splash; }
    ZoomView zoomForTest() { return zoom; }
    boolean paneForTest() { return inPane; }
    boolean overlayForTest() { return overlay != null; }
}
