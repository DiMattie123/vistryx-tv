// Gemaakt door DiMattie123 · © 2026
package dimattie123.tvlauncher.launcher;

import static dimattie123.tvlauncher.link.Taal.t;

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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayDeque;
import java.util.Locale;

/**
 * Wat dit toestel over DeX vertelt, om TV Launcher op andere toestellen te laten werken. Er vertrekt niets vanzelf: je leest
 * het en deelt het zelf. Het rapport is in het Engels, omdat ook anderen het invullen. Geen namen van apps of schermen,
 * geen toestel-id's en niets wat je typt.
 */
public final class Report extends Activity {
    private static final int LINES = 40;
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
                || pkg.startsWith("com.sec.android.desktopmode") || Dex.isHome(c, pkg, cls);
        log("window on display " + display + ": " + (known ? pkg + "/" + cls : "an app") + (desktop ? " (desktop)" : ""));
    }

    static void displays(Context c, String why) {
        StringBuilder b = new StringBuilder(why);
        for (Display d : c.getSystemService(DisplayManager.class).getDisplays()) b.append(" | ").append(display(c, d));
        log(b.toString());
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
                + "\n  " + a.getResources().getConfiguration();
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
        StringBuilder b = new StringBuilder("TV Launcher report\n");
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
                b.append("  ").append(cat.substring(cat.lastIndexOf('.') + 1)).append(' ').append(r.activityInfo.packageName).append('/').append(r.activityInfo.name).append('\n');
        b.append("\nTV screen\n  ").append(window).append("\n\nLog\n");
        for (String s : LOG) b.append("  ").append(s).append('\n');
        return b.toString();
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dimattie123.tvlauncher.link.Taal.start(this);
    }

    @Override protected void onResume() {
        super.onResume();
        final String report = text(this);
        final Theme th = Theme.of(this, new Store(this));
        int p = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(p, p, p, p);
        box.setBackgroundColor(th.light ? th.panel : 0xFF101319);
        TextView about = new TextView(this);
        about.setText(t("Open dit terwijl DeX op je tv of monitor draait. Er wordt niets vanzelf verstuurd: lees het na en deel het zelf."));
        about.setTextSize(16);
        about.setTextColor(th.text);
        box.addView(about);
        LinearLayout line = new LinearLayout(this);
        line.addView(button(t("Kopiëren"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("TV Launcher", report));
                Toast.makeText(Report.this, t("Gekopieerd"), Toast.LENGTH_SHORT).show();
            }
        }));
        line.addView(button(t("Delen"), new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report), null));
            }
        }));
        box.addView(line);
        TextView out = new TextView(this);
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
    }

    private Button button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }
}
