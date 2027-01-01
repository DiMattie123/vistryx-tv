// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import dimattie123.vistryx.link.Language;

/** Eenmalig instellen, op de tablet of in DeX. */
public class SetupActivity extends Activity {
    private LinearLayout box;
    private Store store;
    private Theme th;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Language.start(this);
        store = new Store(this);
        ScrollView s = new ScrollView(this);
        s.setFillViewport(true);
        s.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @SuppressWarnings("deprecation")
            @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
                v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
                return i;
            }
        });
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(28), dp(28), dp(28), dp(40));
        s.addView(box);
        setContentView(s);
        dimattie123.vistryx.link.AskLanguage.show(this, new Runnable() {
            @Override public void run() { languageChanged(); }
        });
    }

    /** Dit scherm terwijl het vooraan staat. Wie hier kijkt, heeft het toestel zelf in handen. */
    static SetupActivity open;

    @Override protected void onResume() { super.onResume(); open = this; fill(); }

    @Override protected void onPause() { if (open == this) open = null; super.onPause(); }

    /** Een gsm wil koppelen, of is daarmee klaar: de pincode staat dan ook hier. */
    static void pinChanged() {
        final SetupActivity s = open;
        if (s == null) return;
        s.fill();
        if (s.pinTitle != null) s.box.post(new Runnable() { @Override public void run() { if (s.pinTitle != null) ((ScrollView) s.box.getParent()).smoothScrollTo(0, s.pinTitle.getTop()); } });
    }

    private View pinTitle;

    /** De variant zonder dienst (build.sh met ZONDER_DIENST=1) opent niet vanzelf en werkt niet in andere apps. */
    static boolean hasService(android.content.Context c) {
        if (Can.sim) return true;
        try {
            c.getPackageManager().getServiceInfo(new android.content.ComponentName(c, DexHomeService.class), 0);
            return true;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** Staat de dienst van DeX TV of TV Launcher (de voorgangers en oude testversies) aan? Twee diensten tegelijk zitten elkaar in de weg. */
    static boolean otherOn(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        return on != null && ((":" + on).contains(":be.dextv.launcher/") || (":" + on).contains(":be.dextv.experiment/") || (":" + on).contains(":dimattie123.tvlauncher/"));
    }

    static boolean serviceOn(Context c) {
        if (Can.sim) return Can.simService;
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
        // Donkere iconen in de balken.
        if (Build.VERSION.SDK_INT >= 30) getWindow().getInsetsController().setSystemBarsAppearance(th.light ? 24 : 0, 24);
        else ((View) box.getParent()).setSystemUiVisibility(th.light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        boolean on = serviceOn(this);
        language();
        text(t("VISTRYX TV instellen"), 28, 0xFFFFFFFF, 20);
        text(t("Het tv-scherm verschijnt enkel in Samsung DeX. Het gewone startscherm van je toestel verandert niet."), 16, 0xFFB4B9C2, 8);

        text(About.test(), 16, 0xFFB4B9C2, 8);
        if (otherOn(this)) text(t("Let op: DeX TV of TV Launcher staat ook aan bij Toegankelijkheid. Zet één van de twee diensten uit, anders openen ze allebei en reageren ze allebei op je controller."), 16, 0xFFFFFFFF, 14);

        if (hasService(this)) phone(on);

        text(t("Wat VISTRYX TV mag, en waarom"), 20, 0xFFFFFFFF, 28);
        for (String s : About.rights()) text(s, 16, 0xFFB4B9C2, 8);

        if (hasService(this)) service(on);
        else text(t("Dit is de variant zonder dienst. Open VISTRYX TV in DeX met het app-icoon. Vanzelf openen, de Xbox-knop, de "
                + "joystick-muis in andere apps en het schermtoetsenbord daar werken in deze variant niet."), 16, 0xFFB4B9C2, 20);

        if (Can.sdk >= 33) text(t("Zonder toegankelijkheidsdienst"), 20, 0xFFFFFFFF, 28);
        if (Can.sdk >= 33) text(t("Maak in Instellingen > Modi en routines een routine: als Samsung DeX aan staat, open de app VISTRYX TV. "
                + "De Xbox-knop, de joystick-muis in andere apps en het schermtoetsenbord werken dan niet."), 16, 0xFFB4B9C2, 6);

        text(t("Bediening"), 20, 0xFFFFFFFF, 28);
        text(t("Xbox (standaard, aan te passen bij Instellingen > Controller): A openen, B terug, X zoeken, Y opties, LB/RB tabblad, Menu instellingen, Xbox-knop tv-scherm.\n"
                + "Schermtoetsenbord: kies een tekstveld met A, of druk op de View-knop.\n"
                + "Toetsenbord: pijltjes, Enter, Esc terug, Menu-toets opties, gewoon typen om te zoeken, Ctrl+Esc tv-scherm.\n"
                + "Muis: klikken, rechtsklikken voor opties, scrollen."), 16, 0xFFB4B9C2, 6);
        if (!Dex.isDex(this)) button(t("Voorbeeld bekijken"), new Intent(this, PreviewActivity.class));

        text(t("Wat werkt op dit toestel"), 20, 0xFFFFFFFF, 28);
        for (Can.Item i : Can.list()) {
            text((i.state == Can.FULL ? "✓  " : i.state == Can.OTHER ? "~  " : "✕  ") + i.name, 16, i.state == Can.FULL ? 0xFF81C995 : 0xFFFFFFFF, 12);
            text(i.how, 14, 0xFFB4B9C2, 2);
        }

        text(t("Werkt VISTRYX TV niet goed op dit toestel?"), 20, 0xFFFFFFFF, 28);
        text(t("Het rapport toont wat je toestel over DeX vertelt. Daarmee kan VISTRYX TV erop aangepast worden."), 16, 0xFFB4B9C2, 6);
        button(t("Rapport bekijken"), new Intent(this, Report.class));

        text(About.maker(), 13, 0xFFB4B9C2, 36);
        ((TextView) box.getChildAt(box.getChildCount() - 1)).setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        text(About.details(this), 12, 0xFFB4B9C2, 4);
        text(About.disclaimer(), 12, 0xFFB4B9C2, 4);
    }

    /**
     * Android vergrendelt de dienst bij elke installatie uit een bestand, ook bij een update. De regel
     * "toestaan" verschijnt pas nadat je de dienst één keer hebt proberen aan te zetten.
     * 2 = nog niet geprobeerd, 1 = geprobeerd maar niet toegestaan, 0 = toegestaan, -1 = onbekend.
     */
    static int restricted(Context c) {
        if (!Can.restricts() || Can.sim) return Can.sim && Can.restricts() ? 2 : 0;
        if (Build.VERSION.SDK_INT < 33) return 0;
        try {
            int m = c.getSystemService(AppOpsManager.class).unsafeCheckOpRawNoThrow("android:access_restricted_settings",
                    android.os.Process.myUid(), c.getPackageName());
            return m == AppOpsManager.MODE_ERRORED ? 2 : m == AppOpsManager.MODE_IGNORED ? 1 : 0;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    static Intent layers(Context c) {
        return new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + c.getPackageName()));
    }

    private static Intent accessibility() { return new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS); }

    /**
     * De lijst Instellingen > Apps. Niet rechtstreeks de pagina van VISTRYX TV: op de Tab S7 FE ontbreekt daar het menu met
     * "Beperkte instellingen toestaan" als een andere app ze opent.
     */
    static Intent appList() { return new Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS); }

    /** Toont altijd beide wegen, met een vinkje bij wat al in orde is; bij terugkeer kijken we opnieuw. */
    private void steps() {
        int r = restricted(this);
        text(t("De dienst van VISTRYX TV staat uit"), 20, 0xFFFFFFFF, 28);
        if (!Can.restricts()) {
            text(t("Zonder de dienst opent VISTRYX TV niet vanzelf en werkt de Xbox-knop niet in andere apps."), 16, 0xFFB4B9C2, 6);
            text(t("Zoek VISTRYX TV Beta bij de geïnstalleerde diensten of apps en zet het aan"), 16, 0xFFB4B9C2, 6);
            button(t("Toegankelijkheid openen"), accessibility());
            return;
        }
        text(t("Zonder de dienst opent VISTRYX TV niet vanzelf en werkt de Xbox-knop niet in andere apps. Android vraagt dit na elke "
                + "update opnieuw als je die uit een bestand installeert."), 16, 0xFFB4B9C2, 6);
        step(1, t("Probeer de dienst aan te zetten"), r == 0 || r == 1, t("Kies Geïnstalleerde apps (Installed apps) en tik op het grijze "
                + "\"{0}\". Sluit de melding. Pas daarna verschijnt de keuze voor stap 2.", getString(R.string.service_name)));
        button(t("1. Toegankelijkheid (Accessibility)"), accessibility());
        step(2, t("Geef toestemming"), r == 0, t("Kies VISTRYX TV Beta in de lijst, tik rechtsboven op ⋮ en kies \"Beperkte instellingen toestaan\" (Allow restricted settings). Zie je geen ⋮? Open "
                + "dan zelf Instellingen > Apps > VISTRYX TV Beta."));
        button(t("2. Apps"), appList());
        step(3, t("Zet de dienst aan"), false, t("Ga terug naar Geïnstalleerde apps > \"{0}\" en zet de schakelaar aan.", getString(R.string.service_name)));
        button(t("3. Toegankelijkheid (Accessibility)"), accessibility());
    }

    private void step(int n, String title, boolean done, String how) {
        text(n + ". " + title + (done ? "  ✓" : ""), 18, done ? 0xFF81C995 : 0xFFFFFFFF, 16);
        text(how, 16, 0xFFB4B9C2, 4);
    }

    /** Al aan te zetten voor DeX start: anders heb je daar eerst een muis of controller nodig om de gsm toe te laten. */
    private void phone(boolean service) {
        text(t("Gsm als afstandsbediening"), 20, 0xFFFFFFFF, 28);
        text(t("Zet dit hier al aan, dan heb je in DeX geen muis of controller nodig om te beginnen. Je gebruikt de app VISTRYX TV Remote, op dezelfde wifi."), 16, 0xFFB4B9C2, 6);
        String[] pin = DexHomeService.pin();
        pinTitle = null;
        if (pin != null) {
            text(pin[0] + t(" wil verbinden"), 20, 0xFFFFFFFF, 20);
            pinTitle = box.getChildAt(box.getChildCount() - 1);
            text(pin[1].substring(0, 3) + " " + pin[1].substring(3), 44, 0xFFFFFFFF, 4);
            text(t("Geef deze pincode in op je gsm. Herken je dit toestel niet? Doe dan niets."), 16, 0xFFB4B9C2, 4);
        }
        toggle(t("Mijn gsm gebruiken zodra DeX start"), store.remote(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) {
                store.remote(c);
                DexHomeService.refresh();
                v.post(new Runnable() { @Override public void run() { if (!isDestroyed()) fill(); } });
            }
        });
        if (!store.remote()) return;
        if (!service) {
            text(t("Nog één stap: dit werkt enkel als ook de dienst van VISTRYX TV aanstaat."), 16, 0xFFFFFFFF, 6);
            button(t("Naar de dienst"), new View.OnClickListener() {
                @Override public void onClick(View v) { ((ScrollView) box.getParent()).smoothScrollTo(0, serviceTitle.getTop()); }
            });
            return;
        }
        text(t("✓  Klaar. Start DeX, open VISTRYX TV Remote op je gsm en kies \"{0}\". De eerste keer verschijnt een pincode op je tv, en ook hier als dit scherm open staat. Die geef je in op je gsm.", Can.sim ? Can.simName : dimattie123.vistryx.link.Link.deviceName(this)), 16, 0xFF81C995, 6);
        if (!Can.sim && Remote.ip() == null) text(t("Je toestel met DeX zit niet op wifi. Verbind het met hetzelfde netwerk als je gsm."), 16, 0xFFFFFFFF, 6);
    }

    /** Waar "Naar de dienst" naartoe gaat. */
    private View serviceTitle;

    /** Alles over de toegankelijkheidsdienst. */
    private void service(boolean on) {
        text(t("Extra functies met de dienst"), 20, 0xFFFFFFFF, 28);
        serviceTitle = box.getChildAt(box.getChildCount() - 1);
        text(About.choice(), 16, 0xFFB4B9C2, 6);
        text(About.bank(), 16, 0xFFB4B9C2, 14);
        if (on) {
            text(t("✓  De dienst van VISTRYX TV staat aan"), 20, 0xFF81C995, 28);
            button(t("Dienst uitzetten"), new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (!DexHomeService.turnOff()) { startActivity(accessibility()); return; }
                    store.serviceWanted(false);
                    // Android heeft even nodig om de dienst uit te zetten.
                    v.postDelayed(new Runnable() { @Override public void run() { if (!isDestroyed()) fill(); } }, 500);
                }
            });
            button(t("Toegankelijkheid openen"), accessibility());
        } else {
            steps();
        }

        if (!on && Can.advanced()) text(t("Lukt het niet? Kijk of Geavanceerde beveiliging (Advanced Protection) aanstaat bij Beveiliging en privacy. Vanaf Android 17 laat die deze dienst niet toe. Of je ze uitzet, kies je zelf: ze beschermt je hele toestel."), 16, 0xFFB4B9C2, 14);

        if (Can.newDex()) {
            text(t("De eerste keer met je tv"), 20, 0xFFFFFFFF, 28);
            text(t("Sluit je tv aan, ontgrendel je toestel en kies Start als Samsung DeX dat vraagt. Zie je op de tv gewoon het scherm van je toestel? Kies dan Instellingen > Verbonden apparaten > Samsung DeX > Connected display > Extend. "
                    + "Enkel jij kan dat kiezen, een app niet. Daarna opent VISTRYX TV vanzelf."), 16, 0xFFB4B9C2, 6);
        }

        if (Can.asksLayers()) {
            boolean may = Can.layers(this);
            text(t("Weergeven over andere apps") + (may ? "  ✓" : ""), 20, may ? 0xFF81C995 : 0xFFFFFFFF, 28);
            text(t("Zo zie je de pincode, de muispijl, het schermtoetsenbord en de meldingen over volume en opladen ook boven andere apps. Op dit toestel is daar deze aparte toestemming voor nodig."), 16, 0xFFB4B9C2, 6);
            if (!may) button(t("Toestemming geven"), layers(this));
        }

        if (serviceOn(this) && !Can.sim && !getSystemService(android.os.PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            text(t("Batterij"), 20, 0xFFFFFFFF, 28);
            text(t("Opent VISTRYX TV soms niet vanzelf? Kies dan bij de batterij van deze app \"Onbeperkt\", anders kan je toestel de dienst stilleggen om batterij te sparen."), 16, 0xFFB4B9C2, 6);
            button(t("Batterij van VISTRYX TV openen"), new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + getPackageName())));
        }

        toggle(t("Altijd openen bij Samsung DeX"), store.auto(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton v, boolean c) { store.auto(c); }
        });
        toggle(t("Ook als DeX op het scherm van je toestel zelf draait"), store.autoInternal(), new CompoundButton.OnCheckedChangeListener() {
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

    /** Helemaal bovenaan, met een wereldbol en het Engels erbij: zo vind je ze ook als je de taal niet kan lezen. */
    private void language() {
        String s = t("Taal van de app");
        button("\uD83C\uDF10  " + s + (Language.index() == 1 ? "" : " (Language)") + ": " + Language.NAMES[Language.index()], new View.OnClickListener() {
            @Override public void onClick(View v) { askLanguage(); }
        });
    }

    private void askLanguage() {
        new AlertDialog.Builder(this).setTitle(t("Taal van de app")).setSingleChoiceItems(Language.NAMES, Language.index(), new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int n) {
                d.dismiss();
                if (n == Language.index()) return;
                Language.set(SetupActivity.this, Language.CODES[n]);
                languageChanged();
            }
        }).setNegativeButton(t("Annuleren"), null).show();
    }

    /** Ook naar een verbonden gsm en het tv-scherm. */
    private void languageChanged() {
        DexHomeService.refresh();
        TvActivity.languageChanged();
        fill();
    }

    private void button(String s, final Intent i) {
        button(s, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (Can.sim && (i.getComponent() == null || i.getComponent().getClassName().equals(Report.class.getName()))) {
                    android.widget.Toast.makeText(SetupActivity.this, t("Simulatie: hier opent {0}", t("een scherm van Android")), android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                try { startActivity(i); } catch (android.content.ActivityNotFoundException e) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                }
            }
        });
    }

    private void button(String s, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        if (th.light) {
            b.setTextColor(0xFFFFFFFF);
            b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(th.focus));
        }
        b.setOnClickListener(l);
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
