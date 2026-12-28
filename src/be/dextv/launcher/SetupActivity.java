// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.app.Activity;
import android.app.AppOpsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Eenmalig instellen, op de tablet of in DeX. */
public class SetupActivity extends Activity {
    private LinearLayout box;
    private Store store;
    private Theme th;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        be.dextv.link.Taal.start(this);
        store = new Store(this);
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                android.graphics.Insets x = i.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(x.left, x.top, x.right, x.bottom);
                return i;
            }
        });
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(28), dp(28), dp(40));
        s.addView(box);
        setContentView(s);
    }

    @Override protected void onResume() { super.onResume(); fill(); }

    /** De variant zonder dienst (build.sh met ZONDER_DIENST=1) opent niet vanzelf en werkt niet in andere apps. */
    static boolean hasService(android.content.Context c) {
        try {
            c.getPackageManager().getServiceInfo(new android.content.ComponentName(c, DexHomeService.class), 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    static boolean serviceOn(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on == null) return false;
        ComponentName me = new ComponentName(c, DexHomeService.class);
        for (String s : on.split(":")) if (me.equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }

    private void fill() {
        box.removeAllViews();
        th = Theme.of(this, store);
        ((View) box.getParent()).setBackgroundColor(th.light ? th.panel : 0xFF101319);
        getWindow().getInsetsController().setSystemBarsAppearance(th.light ? 24 : 0, 24); // donkere iconen in de balken
        boolean on = serviceOn(this);
        text(t("DeX TV instellen"), 28, 0xFFFFFFFF, 0);
        text(t("Het tv-scherm verschijnt enkel in Samsung DeX. Je gewone startscherm op de tablet verandert niet."), 16, 0xFFB4B9C2, 8);

        if (hasService(this)) service(on);
        else text(t("Dit is de variant zonder dienst. Open DeX TV in DeX met het app-icoon. Vanzelf openen, de Xbox-knop, de "
                + "joystick-muis in andere apps en het schermtoetsenbord daar werken in deze variant niet."), 16, 0xFFB4B9C2, 20);

        text(t("Logo en opstartanimatie"), 20, 0xFFFFFFFF, 28);
        logos();
        text(t("Gekozen: ") + Logo.name(store.logo()) + t(". Je app-icoon verandert mee. Of de animatie speelt en geluid maakt, "
                + "kies je in het tv-scherm bij het tandwiel."), 16, 0xFFB4B9C2, 8);

        text(t("Zonder toegankelijkheidsdienst"), 20, 0xFFFFFFFF, 28);
        text(t("Maak in Instellingen > Modi en routines een routine: als Samsung DeX aan staat, open de app DeX TV. "
                + "De Xbox-knop, de joystick-muis in andere apps en het schermtoetsenbord werken dan niet."), 16, 0xFFB4B9C2, 6);

        text(t("Bediening"), 20, 0xFFFFFFFF, 28);
        text(t("Xbox (standaard, aan te passen bij Instellingen > Controller): A openen, B terug, X zoeken, Y opties, LB/RB tabblad, Menu instellingen, Xbox-knop tv-scherm.\n"
                + "Schermtoetsenbord: kies een tekstveld met A, of druk op de View-knop.\n"
                + "Toetsenbord: pijltjes, Enter, Esc terug, Menu-toets opties, gewoon typen om te zoeken, Ctrl+Esc tv-scherm.\n"
                + "Muis: klikken, rechtsklikken voor opties, scrollen."), 16, 0xFFB4B9C2, 6);
        if (!Dex.isDex(this)) button(t("Voorbeeld bekijken"), new Intent(this, PreviewActivity.class));

        text(t("Werkt DeX TV niet goed op dit toestel?"), 20, 0xFFFFFFFF, 28);
        text(t("Het rapport toont wat je toestel over DeX vertelt. Daarmee kan DeX TV erop aangepast worden."), 16, 0xFFB4B9C2, 6);
        button(t("Rapport bekijken"), new Intent(this, Report.class));

        text(About.maker(this), 13, 0xFFB4B9C2, 36);
        ((TextView) box.getChildAt(box.getChildCount() - 1)).setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        text(About.details(this), 12, 0xFFB4B9C2, 4);
    }

    /**
     * Android vergrendelt de dienst bij elke installatie uit een bestand, ook bij een update. De regel
     * "toestaan" verschijnt pas nadat je de dienst één keer hebt proberen aan te zetten.
     * 2 = nog niet geprobeerd, 1 = geprobeerd maar niet toegestaan, 0 = toegestaan, -1 = onbekend.
     */
    static int restricted(Context c) {
        try {
            int m = c.getSystemService(AppOpsManager.class).unsafeCheckOpRawNoThrow("android:access_restricted_settings",
                    android.os.Process.myUid(), c.getPackageName());
            return m == AppOpsManager.MODE_ERRORED ? 2 : m == AppOpsManager.MODE_IGNORED ? 1 : 0;
        } catch (RuntimeException e) {
            return -1; // Android 11 en 12 kennen dit niet
        }
    }

    private static Intent accessibility() { return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS); }

    /**
     * De lijst Instellingen > Apps. Niet rechtstreeks de pagina van DeX TV: op de Tab S7 FE ontbreekt daar het menu met
     * "Beperkte instellingen toestaan" als een andere app ze opent.
     */
    static Intent appList() { return new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS); }

    /** Toont altijd beide wegen, met een vinkje bij wat al in orde is; bij terugkeer kijken we opnieuw. */
    private void steps() {
        int r = restricted(this);
        text(t("De dienst van DeX TV staat uit"), 20, 0xFFFFFFFF, 28);
        text(t("Zonder de dienst opent DeX TV niet vanzelf en werkt de Xbox-knop niet in andere apps. Android vraagt dit na elke "
                + "update opnieuw als je die uit een bestand installeert."), 16, 0xFFB4B9C2, 6);
        step(1, t("Probeer de dienst aan te zetten"), r == 0 || r == 1, t("Kies Geïnstalleerde apps (Installed apps) en tik op het grijze "
                + "\"DeX TV Test: openen en controller\". Sluit de melding. Pas daarna verschijnt de keuze voor stap 2."));
        button(t("1. Toegankelijkheid (Accessibility)"), accessibility());
        step(2, t("Geef toestemming"), r == 0, t("Kies DeX TV Test in de lijst, tik rechtsboven op ⋮ en kies \"Beperkte instellingen toestaan\" (Allow restricted settings). Zie je geen ⋮? Open "
                + "dan zelf Instellingen > Apps > DeX TV Test."));
        button(t("2. Apps"), appList());
        step(3, t("Zet de dienst aan"), false, t("Ga terug naar Geïnstalleerde apps > \"DeX TV Test: openen en controller\" en zet de schakelaar aan."));
        button(t("3. Toegankelijkheid (Accessibility)"), accessibility());
    }

    private void step(int n, String title, boolean done, String how) {
        text(n + ". " + title + (done ? "  ✓" : ""), 18, done ? 0xFF81C995 : 0xFFFFFFFF, 16);
        text(how, 16, 0xFFB4B9C2, 4);
    }

    /** Alles over de toegankelijkheidsdienst. */
    private void service(boolean on) {
        if (on) {
            text(t("✓  De dienst van DeX TV staat aan"), 20, 0xFF81C995, 28);
            button(t("Toegankelijkheid openen"), accessibility());
        } else {
            steps();
        }

        toggle(t("Altijd openen bij Samsung DeX"), store.auto(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) { store.auto(c); }
        });
        toggle(t("Ook als DeX op het tabletscherm zelf draait"), store.autoInternal(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) { store.autoInternal(c); }
        });

        text(t("Controller"), 20, 0xFFFFFFFF, 28);
        toggle(t("Joystick werkt als muis (uit = pijltjes)"), store.joystickMouse(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) {
                store.joystickMouse(c);
                DexHomeService.refresh();
            }
        });
        toggle(t("Schermtoetsenbord als ik met de controller een tekstveld kies"), store.padKeyboard(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) { store.padKeyboard(c); }
        });
        text(t("Muis en toetsenbord worden vanzelf herkend. In games werkt de joystick standaard gewoon. "
                + "Hou de Xbox-knop ingedrukt om dat per app om te wisselen."), 16, 0xFFB4B9C2, 6);
    }

    private void logos() {
        LinearLayout line = new LinearLayout(this);
        for (int i : Logo.NUMBERS) {
            final int n = i;
            ImageView v = new ImageView(this);
            v.setImageResource(Logo.still(n));
            v.setAdjustViewBounds(true);
            v.setContentDescription(Logo.name(n));
            v.setFocusable(true);
            int b = dp(3);
            v.setPadding(b, b, b, b);
            v.setBackgroundColor(n == store.logo() ? 0xFF8AB4F8 : 0x00000000);
            v.setForeground(getDrawable(android.R.drawable.list_selector_background));
            v.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) {
                    Logo.choose(SetupActivity.this, store, n);
                    fill();
                }
            });
            line.addView(v, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        box.addView(line, lp);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void text(String s, float size, int color, int top) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color == 0xFFFFFFFF ? th.text : color == 0xFFB4B9C2 ? th.sub : th.light ? 0xFF1E7B34 : color);
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(top), 0, 0);
        box.addView(t);
    }

    private void button(String s, final Intent i) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        if (th.light) {
            b.setTextColor(0xFFFFFFFF);
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(th.focus));
        }
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(i); } catch (android.content.ActivityNotFoundException e) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                }
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.topMargin = dp(10);
        box.addView(b, lp);
    }

    private void toggle(String s, boolean on, CompoundButton.OnCheckedChangeListener l) {
        Switch w = new Switch(this);
        w.setText(s);
        w.setTextSize(16);
        w.setTextColor(th.text);
        w.setChecked(on);
        w.setMinHeight(dp(52));
        w.setOnCheckedChangeListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        box.addView(w, lp);
    }
}
