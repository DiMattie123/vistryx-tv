// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Display;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Wat dit toestel over DeX vertelt, om VISTRYX TV op andere toestellen te laten werken. Er vertrekt niets vanzelf: je leest
 * het en deelt het zelf. Het rapport is in het Engels, omdat ook anderen het invullen. Geen namen van apps of schermen,
 * geen toestel-id's en niets wat je typt.
 */
public final class Report extends Activity {
    private static final int LINES = 80, LONGEST = 2000;
    private static final ArrayDeque<String> LOG = new ArrayDeque<String>();
    private static String window = "not opened yet";

    static synchronized void log(String s) {
        String last = LOG.peekLast();
        if (last != null && last.substring(last.indexOf(' ') + 1).equals(s)) return;
        if (LOG.size() >= LINES) LOG.removeFirst();
        LOG.add(SystemClock.uptimeMillis() / 1000 + "s " + s);
    }

    /** Welk scherm van het systeem kwam vooraan? Van gewone apps noteren we enkel dat het een app was. */
    static void front(Context c, int display, String pkg, String cls, boolean desktop) {
        if (display == Display.DEFAULT_DISPLAY && !desktop) return;
        boolean known = pkg.equals(c.getPackageName()) || pkg.equals("com.android.systemui") || pkg.equals("com.android.settings")
                || pkg.equals("com.sec.android.app.launcher") || pkg.equals("com.sec.android.app.desktoplauncher")
                || pkg.startsWith("com.sec.android.desktopmode") || Dex.isHome(c, pkg, cls) && maker(pkg);
        log("window on display " + display + ": " + (known ? pkg + "/" + cls : "an app") + (desktop ? " (desktop)" : ""));
    }

    /** Startschermen van Samsung en Google mogen met naam in het rapport; een ander startscherm koos je zelf, dus dat noemen we niet. */
    private static boolean maker(String pkg) { return pkg.matches("(com\\.sec|com\\.samsung|com\\.android|com\\.google|dimattie123)\\..*"); }

    /** Deze blijven staan, ook als het log intussen vol is. */
    private static String full = "not asked", app = "none opened yet", intro = "not played yet", pointer = "none yet", phone = "not connected yet";
    static synchronized void full(String s) { full = s; log("full screen: " + s); }
    static synchronized void app(String s) { app = s; log(s); }
    static synchronized void intro(String s) { intro = s; log("intro: " + s); }
    static synchronized void pointer(String s) { if (!pointer.equals(s)) { pointer = s; log("pointer: " + s); } }
    static synchronized void phone(String s) { if (!phone.equals(s)) { phone = s; log("phone app: " + s); } }

    private static boolean watching;

    /** Bewaart waar de app vastliep, zonder de melding zelf, want daar kan een naam in staan. */
    static void watch(Context any) {
        if (watching) return;
        watching = true;
        final Context c = any.getApplicationContext();
        final Thread.UncaughtExceptionHandler was = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override public void uncaughtException(Thread t, Throwable e) {
                try { c.getSharedPreferences("rapport", 0).edit().putString("crash", About.version(c) + ", " + crash(e)).commit(); } catch (RuntimeException x) { /* dan zonder */ }
                if (was != null) was.uncaughtException(t, e);
            }
        });
    }

    static String crash(Throwable e) {
        StringBuilder b = new StringBuilder();
        for (int n = 0; e != null && n < 3; n++, e = e.getCause()) {
            b.append(n == 0 ? "" : "\n  caused by ").append(e.getClass().getName());
            StackTraceElement[] s = e.getStackTrace();
            for (int i = 0; i < Math.min(8, s.length); i++) b.append("\n    ").append(s[i].getClassName()).append('.').append(s[i].getMethodName()).append(':').append(s[i].getLineNumber());
        }
        return b.toString();
    }

    /** Waarom Android ons de laatste keren stopte. */
    private static String exits(Context c) {
        if (Build.VERSION.SDK_INT < 30) return "unknown before Android 11";
        StringBuilder b = new StringBuilder();
        try {
            for (android.app.ApplicationExitInfo x : c.getSystemService(android.app.ActivityManager.class).getHistoricalProcessExitReasons(null, 0, 5))
                b.append(b.length() == 0 ? "" : ", ").append(why(x.getReason())).append(' ').append((System.currentTimeMillis() - x.getTimestamp()) / 60000).append(" min ago");
        } catch (RuntimeException e) { return "unknown"; }
        return b.length() == 0 ? "none" : b.toString();
    }

    private static String why(int r) {
        String[] n = {"unknown", "exit", "signal", "low memory", "crash", "native crash", "not responding", "start failed", "permission change", "too much power or memory", "user", "user stopped", "dependency", "other", "freezer", "package change", "updated"};
        return r >= 0 && r < n.length ? n[r] : "reason " + r;
    }

    private static String settings(Context c) {
        Store s = new Store(c);
        android.os.PowerManager p = c.getSystemService(android.os.PowerManager.class);
        return "language " + dimattie123.vistryx.link.Language.code() + ", open by itself " + s.auto() + ", startup animation " + s.intro() + ", background " + s.background() + ", phone remote " + s.remote()
                + ", stick as mouse " + s.joystickMouse() + ", animations " + android.animation.ValueAnimator.areAnimatorsEnabled() + ", power saving " + (p != null && p.isPowerSaveMode());
    }

    private static String inputs() {
        int pads = 0, mice = 0, keys = 0;
        for (int id : android.view.InputDevice.getDeviceIds()) {
            android.view.InputDevice d = android.view.InputDevice.getDevice(id);
            if (d == null || d.isVirtual()) continue;
            if (d.supportsSource(android.view.InputDevice.SOURCE_GAMEPAD)) pads++;
            else if (d.supportsSource(android.view.InputDevice.SOURCE_MOUSE)) mice++;
            else if (d.getKeyboardType() == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC) keys++;
        }
        return "controllers " + pads + ", mice " + mice + ", keyboards " + keys;
    }

    static void displays(Context c, String why) {
        StringBuilder b = new StringBuilder(why);
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays()) b.append(" | ").append(display(c, d));
        log(b.toString());
    }

    /** Een ander beeldsignaal maakt een tv even zwart. */
    static void changed(Context c, int id) {
        Display d = c.getSystemService(DisplayManager.class).getDisplay(id);
        if (d != null) log("display changed: " + display(c, d) + " mode=" + d.getMode().getModeId());
    }

    /** Hoe groot ons tv-scherm werkelijk is en welke balken er nog staan. */
    @SuppressWarnings("deprecation")
    static void window(Activity a) {
        View v = a.getWindow().getDecorView();
        WindowInsets i = v.getRootWindowInsets();
        Display d = Dex.display(a);
        if (i == null || d == null) return;
        String bars = "insets " + i.getSystemWindowInsetTop() + "," + i.getSystemWindowInsetBottom();
        if (Build.VERSION.SDK_INT >= 30) bars = "visible: status " + i.isVisible(WindowInsets.Type.statusBars()) + ", navigation " + i.isVisible(WindowInsets.Type.navigationBars())
                + ", caption " + i.isVisible(WindowInsets.Type.captionBar());
        window = "display " + d.getDisplayId() + ", window " + v.getWidth() + "x" + v.getHeight() + ", multi-window " + a.isInMultiWindowMode() + ", " + bars
                + "\n  " + anonymous(a.getResources().getConfiguration());
    }

    /** Zonder de provider, het land en de talen van het toestel: het rapport komt openbaar te staan. */
    static String anonymous(android.content.res.Configuration of) {
        android.content.res.Configuration f = new android.content.res.Configuration(of);
        f.mcc = f.mnc = 0;
        f.setLocales(android.os.LocaleList.getEmptyLocaleList());
        return f.toString();
    }

    @SuppressWarnings("deprecation")
    private static String display(Context c, Display d) {
        Point p = new Point();
        d.getRealSize(p);
        boolean dex = false;
        for (Display x : c.getSystemService(DisplayManager.class).getDisplays(Dex.CATEGORY_DESKTOP)) dex |= x.getDisplayId() == d.getDisplayId();
        return "display " + d.getDisplayId() + " " + p.x + "x" + p.y + " " + Math.round(d.getRefreshRate()) + "Hz flags=0x" + Integer.toHexString(d.getFlags())
                + " state=" + d.getState() + " desktopCategory=" + dex;
    }

    private static String hidden(Object o, String type, String field) {
        try { return String.valueOf(Class.forName(type).getField(field).get(o)); }
        catch (ReflectiveOperationException | RuntimeException e) { return "missing"; }
    }

    private static String mode(Context c) {
        try {
            Object m = c.getSystemService("desktopmode"), s = m.getClass().getMethod("getDesktopModeState").invoke(m);
            return "enabled=" + s.getClass().getMethod("getEnabled").invoke(s) + " type=" + s.getClass().getMethod("getDisplayType").invoke(s);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "missing";
        }
    }

    static synchronized String text(Context c) {
        StringBuilder b = new StringBuilder("VISTRYX TV report\n");
        b.append("app ").append(About.version(c)).append(", service ").append(SetupActivity.serviceOn(c) ? "on" : "off").append('\n');
        b.append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(", Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT)
                .append("), SEP ").append(hidden(null, "android.os.Build$VERSION", "SEM_PLATFORM_INT")).append('\n');
        android.content.res.Configuration f = c.getResources().getConfiguration();
        b.append("can: ").append(Can.does(c)).append(Can.asksLayers() ? ", overlay permission " + Can.layers(c) : "").append(", one screen ").append(Dex.oneScreen(c)).append('\n');
        b.append("DeX display used: ").append(Dex.externalDisplay(c)).append(Dex.learned() ? " (learned)" : "").append(", on own screen: ").append(Dex.onTablet(c)).append('\n');
        b.append("semDesktopModeEnabled=").append(hidden(f, "android.content.res.Configuration", "semDesktopModeEnabled"))
                .append(", constant=").append(hidden(null, "android.content.res.Configuration", "SEM_DESKTOP_MODE_ENABLED")).append('\n');
        b.append("desktopmode service: ").append(mode(c)).append('\n');
        PackageManager m = c.getPackageManager();
        b.append("freeform=").append(m.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT))
                .append(", secondary displays=").append(m.hasSystemFeature(PackageManager.FEATURE_ACTIVITIES_ON_SECONDARY_DISPLAYS)).append("\n\nDisplays\n");
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays()) b.append("  ").append(display(c, d)).append('\n');
        b.append("\nHome screens\n");
        for (String cat : Dex.HOMES)
            for (ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), PackageManager.MATCH_DISABLED_COMPONENTS))
                b.append("  ").append(cat.substring(cat.lastIndexOf('.') + 1)).append(' ').append(maker(r.activityInfo.packageName) ? r.activityInfo.packageName + '/' + r.activityInfo.name : "another home app").append('\n');
        b.append("\nTV screen\n  ").append(window).append("\n\nWhat worked\n");
        b.append("  own full screen: ").append(full).append("\n  last app: ").append(app).append(Dex.windowed ? " (now using screen-sized windows)" : "").append("\n  startup animation: ").append(intro)
                .append("\n  pointer: ").append(pointer).append("\n  phone app: ").append(phone).append("\n  inputs: ").append(inputs()).append("\n  settings: ").append(settings(c)).append('\n');
        String crash = c.getSharedPreferences("rapport", 0).getString("crash", null);
        b.append("  stopped before: ").append(exits(c)).append("\n  last crash: ").append(crash == null ? "none" : crash).append("\n\nLog (now ").append(SystemClock.uptimeMillis() / 1000).append("s)\n");
        for (String s : LOG) b.append("  ").append(s).append('\n');
        return b.toString();
    }

    /** Wat er gekopieerd of gedeeld wordt: eerst de eigen woorden, dan het rapport, zo dat GitHub het netjes toont. */
    static String all(String note, String report) {
        note = note.trim();
        return "### What went wrong\n" + (note.isEmpty() ? "(nothing written)" : note) + "\n\n### Report\n```\n" + report.trim() + "\n```\n";
    }

    /** Een taalfout: welke taal, de eigen woorden en enkel de versie van de app. De rest van het rapport helpt daar niet bij. */
    static String language(String note, String report) {
        note = note.trim();
        return "### Language mistake\nLanguage: " + dimattie123.vistryx.link.Language.NAMES[dimattie123.vistryx.link.Language.index()] + "\n\n" + (note.isEmpty() ? "(nothing written)" : note) + "\n\n### Report\n```\n" + brief(report) + "\n```\n";
    }

    /** De naam en de versie van de app: de eerste twee regels. */
    private static String brief(String report) { return report.substring(0, report.indexOf('\n', report.indexOf('\n') + 1)).trim(); }

    private boolean shared, open;

    private android.content.SharedPreferences kept() { return getSharedPreferences("rapport", 0); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dimattie123.vistryx.link.Language.start(this);
    }

    @Override protected void onDestroy() {
        // Al doorgegeven: het volgende rapport begint weer leeg.
        if (shared && isFinishing()) kept().edit().remove("note").remove("language").apply();
        super.onDestroy();
    }

    @Override protected void onResume() {
        super.onResume();
        show(false);
    }

    /** Eén van de twee soorten meldingen. */
    private RadioButton kind(String name, final boolean language, boolean now, Theme th) {
        RadioButton b = new RadioButton(this);
        b.setId(language ? 2 : 1);
        b.setText(name);
        b.setTextSize(16);
        b.setTextColor(th.text);
        b.setButtonTintList(android.content.res.ColorStateList.valueOf(th.text));
        b.setChecked(language == now);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (kept().getBoolean("language", false) == language) return;
                kept().edit().putBoolean("language", language).apply();
                show(true);
            }
        });
        return b;
    }

    private void show(boolean chosen) {
        final boolean language = kept().getBoolean("language", false);
        final String full = text(this), report = language ? brief(full) : full;
        final Theme th = Theme.of(this, new Store(this));
        int p = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, p);
        box.setBackgroundColor(th.light ? th.panel : 0xFF101319);
        TextView about = new TextView(this);
        about.setText(t("Open dit terwijl DeX op je tv of monitor draait. Er wordt niets vanzelf verstuurd: lees het na en deel het zelf.") + "\n\n"
                + t("In het rapport staan je toestel, je Android-versie, je schermen, je instellingen en wat VISTRYX TV deed. Er staan geen namen van je apps, je wifi of je gsm in."));
        about.setTextSize(16);
        about.setTextColor(th.text);
        box.addView(about);
        RadioGroup kinds = new RadioGroup(this);
        kinds.setPadding(0, p, 0, 0);
        RadioButton works = kind(t("Er werkt iets niet"), false, language, th), words = kind(t("Een taalfout melden"), true, language, th);
        kinds.addView(works);
        kinds.addView(words);
        box.addView(kinds);
        TextView ask = new TextView(this);
        ask.setText(language ? t("Welke tekst klopt niet?") : t("Wat liep er mis?"));
        ask.setTextSize(20);
        ask.setTextColor(th.text);
        ask.setPadding(0, p, 0, 0);
        box.addView(ask);
        final EditText note = new EditText(this);
        note.setHint(language ? t("Typ hier de tekst die niet klopt, waar je ze zag en wat er beter zou staan.") : t("Typ hier wat je deed en wat je zag. Het komt boven het rapport te staan."));
        note.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(LONGEST)});
        note.setMinLines(3);
        note.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        note.setTextColor(th.text);
        note.setHintTextColor(th.text & 0xFFFFFF | 0x99000000);
        note.setText(kept().getString("note", ""));
        note.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) { kept().edit().putString("note", s.toString()).apply(); }
        });
        box.addView(note, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout line = new LinearLayout(this);
        line.addView(button(t("Kopiëren"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("VISTRYX TV", (language ? language(note.getText().toString(), full) : all(note.getText().toString(), full))));
                shared = true;
                Toast.makeText(Report.this, t("Gekopieerd"), Toast.LENGTH_SHORT).show();
            }
        }));
        line.addView(button(t("Delen"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, (language ? language(note.getText().toString(), full) : all(note.getText().toString(), full))), null));
                shared = true;
            }
        }));
        final TextView out = new TextView(this);
        final Button show = button(open ? t("Rapport verbergen") : t("Rapport bekijken"), null);
        show.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                open = !open;
                out.setVisibility(open ? View.VISIBLE : View.GONE);
                show.setText(open ? t("Rapport verbergen") : t("Rapport bekijken"));
            }
        });
        line.addView(show);
        box.addView(line);
        out.setVisibility(open ? View.VISIBLE : View.GONE);
        out.setText(report);
        out.setTextSize(12);
        out.setTextColor(th.text);
        out.setTypeface(android.graphics.Typeface.MONOSPACE);
        out.setTextIsSelectable(true);
        box.addView(out);
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setFitsSystemWindows(true);
        s.addView(box);
        setContentView(s);
        if (chosen) (language ? words : works).requestFocus();
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }
}
