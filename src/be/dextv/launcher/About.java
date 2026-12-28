// Gemaakt door DiMattie123 · © 2026
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Calendar;

/** Wie DeX TV maakt, wat het mag en wat van anderen is. */
final class About {
    private About() {}

    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    static String maker() { return t("DeX TV voor Samsung DeX, gemaakt door DiMattie123"); }

    static String details(Context c) {
        return t("Testversie ") + version(c) + " · © " + Calendar.getInstance().get(Calendar.YEAR) + t(" DiMattie123 · Geen product van Samsung");
    }

    static String test() {
        return t("Dit is een testversie, gemaakt door DiMattie123. Er kunnen fouten in zitten en je gebruikt ze op eigen risico. Verwijderen kan altijd, zoals elke app.");
    }

    static String disclaimer() {
        return t("DeX TV is een onafhankelijk project en is niet gemaakt, goedgekeurd of gesponsord door Samsung. Samsung en Samsung DeX zijn merken van Samsung Electronics.");
    }

    static String[] rights() {
        return new String[] {
            t("Toegankelijkheidsdienst: opent DeX TV zodra DeX start, laat je controller als muis werken en typt voor je in andere apps. De dienst ziet daarvoor welke app vooraan staat, welke knoppen je indrukt en waarop je klikt. Je zet hem zelf aan. Zonder de dienst werkt het startscherm ook, maar opent het niet vanzelf."),
            t("Internet en netwerk: enkel om DeX TV Remote op je eigen wifi te laten verbinden, als je dat aanzet. DeX TV stuurt niets naar het internet."),
            t("Bluetooth: om een controller, muis of toetsenbord te zoeken en te koppelen."),
            t("Apps verwijderen: enkel als jij dat kiest, en Android vraagt het je nog eens."),
            t("Trillen: voor je controller."),
            t("Wat je instelt, blijft op je toestel. Android kan je instellingen meenemen in je eigen back-up.")};
    }

    static String[] credits() {
        return new String[] {
            t("Achtergronden: ") + "NASA Blue Marble. Contains modified Copernicus Sentinel data. AWS / Mapzen Terrain Tiles.",
            t("Instrumenten in de achtergrondgeluiden: ") + "VSCO 2 Community Edition (CC0).",
            t("Pictogrammen: ") + "Material Icons, Google (Apache License 2.0)."};
    }

    /** De volledige tekst van de licentie van de pictogrammen. */
    static String licence(Context c) {
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("licenties/apache-2.0.txt"), "UTF-8"))) {
            for (String l = r.readLine(); l != null; l = r.readLine()) b.append(l.trim()).append('\n');
        } catch (IOException e) {
            Log.w("DexTV", "Geen licentietekst", e);
        }
        // Alinea's weer aan elkaar, zodat ze op elk scherm passen.
        return b.toString().trim().replaceAll("(?<!\n)\n(?!\n)", " ");
    }
}
