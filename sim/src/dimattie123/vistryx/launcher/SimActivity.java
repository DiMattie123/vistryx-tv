// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import dimattie123.vistryx.link.Language;
import dimattie123.vistryx.remote.RemoteActivity;

/** Kies een toestel en bekijk de schermen van VISTRYX TV en de afstandsbediening zoals ze zich daar aanpassen. Zonder DeX, dienst of netwerk. */
public final class SimActivity extends Activity {
    private static final int TEXT = 0xFFE8EAED, GREY = 0xFFB4B9C2, CARD = 0xFF1C2029, BLUE = 0xFF8AB4F8, GREEN = 0xFF81C995, AMBER = 0xFFFDD663, RED = 0xFFF28B82;
    private LinearLayout box;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Language.start(this);
        final ScrollView s = new ScrollView(this);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @SuppressWarnings("deprecation")
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
                return i;
            }
        });
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(32));
        s.addView(box);
        setContentView(s);
        dimattie123.vistryx.link.AskLanguage.show(this, new Runnable() { @Override public void run() { fill(); } });
    }

    @Override protected void onResume() { super.onResume(); fill(); }

    private void fill() {
        box.removeAllViews();
        SimApp.apply(this);
        text(t("VISTRYX TV Simulatie"), 26, TEXT, 0);
        text(t("Kies een toestel en bekijk hoe de menu's zich daar aanpassen. Dit zijn de echte schermen van VISTRYX TV en de afstandsbediening, maar er is geen DeX, geen dienst en geen verbinding. "
                + "Of alles op een echt toestel ook zo werkt, bewijst dit niet."), 14, GREY, 6);

        text(t("Toestel met DeX"), 15, BLUE, 24);
        card(SimApp.DEX[SimApp.dex(this)].toString(), SimApp.DEX[SimApp.dex(this)].second ? Can.newDex() ? t("Het nieuwe DeX van One UI 8 en nieuwer") : t("DeX op een tweede scherm")
                : t("DeX neemt het hoofdscherm over"), new Runnable() { @Override public void run() { choose("dex", t("Toestel met DeX"), SimApp.DEX, SimApp.dex(SimActivity.this)); } });
        final boolean rights = Can.simService;
        card(rights ? t("Dienst en toestemmingen: aan") : t("Dienst en toestemmingen: uit"), t("Tik om te wisselen en de uitleg bij het instellen te zien veranderen"), new Runnable() {
            @Override public void run() { SimApp.prefs(SimActivity.this).edit().putBoolean("rechten", !rights).apply(); fill(); }
        });
        button(t("VISTRYX TV bekijken"), PreviewActivity.class);
        button(t("Instellen en toestemmingen bekijken"), SetupActivity.class);

        text(t("Gsm met de afstandsbediening"), 15, BLUE, 28);
        card(SimApp.PHONES[SimApp.phone(this)].toString(), t("Bedient het toestel hierboven"), new Runnable() {
            @Override public void run() { choose("gsm", t("Gsm met de afstandsbediening"), SimApp.PHONES, SimApp.phone(SimActivity.this)); }
        });
        button(t("Afstandsbediening bekijken"), RemoteActivity.class);

        card(t("Taal"), Language.NAMES[Language.index()], new Runnable() {
            @Override public void run() {
                new AlertDialog.Builder(SimActivity.this).setTitle(t("Taal")).setSingleChoiceItems(Language.NAMES, Language.index(), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int n) { d.dismiss(); Language.set(SimActivity.this, Language.CODES[n]); fill(); }
                }).show();
            }
        });

        text(t("Wat werkt op {0}", SimApp.DEX[SimApp.dex(this)]), 15, BLUE, 28);
        text(t("✓ werkt gewoon   ~ werkt anders   ✕ kan daar niet"), 13, GREY, 4);
        for (Can.Item i : Can.list()) {
            text((i.state == Can.FULL ? "✓  " : i.state == Can.OTHER ? "~  " : "✕  ") + i.name, 15, i.state == Can.FULL ? GREEN : i.state == Can.OTHER ? AMBER : RED, 14);
            text(i.how, 13, GREY, 2);
        }
        card(t("Licenties"), t("Van deze app en van anderen"), new Runnable() {
            @Override public void run() {
                StringBuilder b = new StringBuilder();
                for (String[] s : About.credits()) b.append(s[0]).append(s[1]).append("\n\n");
                new AlertDialog.Builder(SimActivity.this).setTitle(t("Licenties")).setMessage(b.append(About.licence(SimActivity.this))).setPositiveButton(t("Sluiten"), null).show();
            }
        });
        text(t("Gemaakt door DiMattie123. Geen product van Samsung."), 12, GREY, 28);
    }

    private void choose(final String key, String title, SimApp.Device[] all, int now) {
        String[] names = new String[all.length];
        for (int i = 0; i < all.length; i++) names[i] = all[i].toString();
        new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(names, now, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int n) {
                d.dismiss();
                SimApp.prefs(SimActivity.this).edit().putInt(key, n).apply();
                fill();
            }
        }).show();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String s, float size, int color, float top) {
        TextView v = new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        box.addView(v, p);
        return v;
    }

    private GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(16));
        return g;
    }

    private void card(String name, String sub, final Runnable r) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(16), dp(12), dp(16), dp(12));
        l.setBackground(round(CARD));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        box.addView(l, p);
        LinearLayout old = box;
        box = l;
        text(name, 17, TEXT, 0);
        text(sub, 13, GREY, 2);
        box = old;
        l.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
    }

    private void button(String s, final Class<?> c) {
        TextView v = text(s, 16, 0xFF101319, 10);
        v.setGravity(Gravity.CENTER);
        v.setPadding(dp(12), dp(14), dp(12), dp(14));
        v.setBackground(round(BLUE));
        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { startActivity(new Intent(SimActivity.this, c)); } });
    }
}
