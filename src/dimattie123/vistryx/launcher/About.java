// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.content.pm.PackageManager;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Calendar;

/** Wie VISTRYX TV maakt, wat het mag en wat van anderen is. */
final class About {
    private About() {}

    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    static String maker() { return t("VISTRYX TV voor Samsung DeX, gemaakt door DiMattie123"); }

    static String details(Context c) {
        return t("Versie ") + version(c) + " · © " + Calendar.getInstance().get(Calendar.YEAR) + t(" DiMattie123 · Geen product van Samsung");
    }

    static String test() {
        return t("Dit is een bètaversie, gemaakt door DiMattie123. Er kunnen fouten in zitten en je gebruikt ze op eigen risico. Verwijderen kan altijd, zoals elke app.");
    }

    /** Staat bij elke plek waar je de dienst aanzet. We weten niet waar een bank precies op let, dus beloven we niets. */
    static String bank() {
        return t("Goed om te weten: sommige bank-apps kunnen zichzelf blokkeren zolang deze app geïnstalleerd is. Gebeurt dat, verwijder deze app dan.");
    }

    /** Wat je krijgt en mist: de dienst is een keuze. */
    static String choice() {
        return t("De dienst is een keuze. Zet je hem aan, dan opent VISTRYX TV vanzelf met DeX, gaan apps naar volledig scherm, sluit je apps met één druk, werkt je controller ook in andere apps en kan je gsm als afstandsbediening dienen.") + "\n\n"
                + t("Laat je hem uit, dan werken het startscherm, je apps, zoeken, de achtergronden en de instellingen gewoon. Je opent VISTRYX TV dan zelf met het app-icoon.");
    }

    static String disclaimer() {
        return t("VISTRYX TV is een onafhankelijk project en is niet gemaakt, goedgekeurd of gesponsord door Samsung. Samsung, Samsung DeX en DeX zijn merken van Samsung Electronics.");
    }

    static String[] rights() {
        java.util.List<String> l = new java.util.ArrayList<String>(java.util.Arrays.asList(
            t("Toegankelijkheidsdienst: opent VISTRYX TV zodra DeX start, laat je controller als muis werken en typt voor je in andere apps. De dienst ziet daarvoor welke app vooraan staat, welke knoppen je indrukt en waarop je klikt. Je zet hem zelf aan. Zonder de dienst werkt het startscherm ook, maar opent het niet vanzelf."),
            t("Internet en netwerk: enkel om VISTRYX TV Remote op je eigen wifi te laten verbinden, als je dat aanzet. VISTRYX TV stuurt niets naar het internet."),
            Can.sdk >= 31 ? t("Bluetooth: om een controller, muis of toetsenbord te zoeken en te koppelen.")
                    : t("Bluetooth en locatie: om een controller, muis of toetsenbord te zoeken. Op dit toestel hoort bluetooth zoeken bij de locatie. VISTRYX TV vraagt je plaats nooit op."),
            t("Apps verwijderen: enkel als jij dat kiest, en Android vraagt het je nog eens."),
            t("Trillen: voor je controller."),
            t("Wat je instelt, blijft op je toestel. Android kan je instellingen meenemen in je eigen back-up.")));
        if (!Can.keys()) l.add(1, t("Inhoud van apps lezen: op dit toestel kan de dienst enkel klikken en typen in andere apps door te lezen welke knoppen en velden er op het scherm staan. Die inhoud dient om de app te bedienen, er wordt niets van bewaard of verstuurd."));
        if (!Can.newDex()) l.add(1, t("Apps sluiten: sluit je een app vanuit VISTRYX TV, dan opent de dienst de pagina van die app in Instellingen, leest hij die pagina en tikt hij op \"Gedwongen stoppen\". Android geeft dat enkel samen met het recht om elk scherm te lezen. Er wordt niets van bewaard of verstuurd."));
        if (Can.newDex()) l.add(1, t("Plaats van vensters: het nieuwe DeX opent apps in een klein venster. Opende je een app vanuit VISTRYX TV, dan kijkt de dienst waar dat venster staat en tikt hij op de knop voor volledig scherm, of op het kruisje als je de app sluit. Hij ziet ook op welke knop van de titelbalk je klikt, om te weten dat een app dicht is. Android geeft dat enkel samen met het recht om de inhoud van vensters te lezen. Verder leest, bewaart en verstuurt VISTRYX TV die inhoud niet."));
        l.add(1, t("Volledig scherm van een video: druk je op je gsm op die knop, dan leest de dienst op dat moment de knoppen van de app vooraan en drukt hij op die voor volledig scherm. Er wordt niets van bewaard of verstuurd."));
        l.add(2, t("OK in YouTube: YouTube opent een video niet met de OK-toets. Daarom leest de dienst op dat moment wat daar gekozen is en tikt hij erop. Er wordt niets van bewaard of verstuurd."));
        if (Can.asksLayers()) l.add(t("Weergeven over andere apps: om de pincode, de muispijl en meldingen boven andere apps te tonen. Je kiest dat zelf."));
        return l.toArray(new String[0]);
    }

    /** Onze eigen licentie, en wat van anderen is. De namen en vaste zinnen staan zoals de makers ze vragen, dus die vertalen we niet; zie ook COPYRIGHT.txt. */
    static String[][] credits() {
        return new String[][] {
            {t("Deze app: "), dimattie123.vistryx.link.AppLicense.about()},
            {t("Achtergrond Blauwe planeet: "), "NASA Blue Marble. NASA Goddard Space Flight Center, image by Reto Stöckli, enhancements by Robert Simmon. "
                + "City lights: data courtesy Marc Imhoff (NASA GSFC) and Christopher Elvidge (NOAA NGDC), image by Craig Mayhew and Robert Simmon (NASA GSFC). "
                + "Image files taken from threejs-earth, Copyright (c) 2023 franky-adl, MIT License."},
            {t("Ruis in bewegende achtergronden: "), "Noise function after 'Hash without Sine', Copyright (c) 2014 David Hoskins, MIT License."},
            {t("Koppelen met je gsm: "), "Pairing (SPAKE2) follows BoringSSL, Copyright 2016 The BoringSSL Authors, Apache License 2.0."},
            {t("Kleuren van Avondbergen, Noorderlicht, Sterrennacht, Bergmeer en Ochtendmist: "), "Contains modified Copernicus Sentinel data 2021, 2022, 2023."},
            {t("Berghoogtes van Noorderlicht: "), "© Kartverket, kartverket.no, CC BY 4.0, creativecommons.org/licenses/by/4.0"},
            {t("Berghoogtes van Sterrennacht: "), "Produced using Copernicus data and information funded by the European Union - EU-DEM layers."},
            {t("Berghoogtes van Avondbergen, Bergmeer en Ochtendmist: "), "3DEP data courtesy of the U.S. Geological Survey."},
            {t("Alle berghoogtes: "), "Mapzen Terrain Tiles (AWS)."},
            {t("Bewerkt: "), t("Deze gegevens zijn bewerkt tot nieuwe beelden, met eigen licht, lucht, mist en water. De makers ervan hebben VISTRYX TV niet nagekeken of goedgekeurd. De andere achtergronden zijn volledig zelf gemaakt.")},
            {t("Instrumenten in de achtergrondgeluiden en de opstartanimatie: "), "VSCO 2 Community Edition, Versilian Studios, Sam Gossner & Simon Dalzell, CC0 1.0."},
            {t("Letters in de opstartanimatie: "), "Outfit, © 2021 The Outfit Project Authors, SIL Open Font License 1.1."},
            {t("Pictogrammen: "), "Material Icons, Google, Apache License 2.0. " + t("De volledige tekst van de licenties staat hieronder.")}};
    }

    /** De teksten van de MIT-licentie, de Apache-licentie en onze eigen licentie. */
    static String licence(Context c) { return text(c, "mit.txt") + "\n\n" + text(c, "apache-2.0.txt") + "\n\n" + text(c, "app-license.txt"); }

    private static String text(Context c, String file) {
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("licenses/" + file), "UTF-8"))) {
            for (String l = r.readLine(); l != null && !dimattie123.vistryx.link.AppLicense.ends(l); l = r.readLine()) b.append(l.trim()).append('\n');
        } catch (IOException e) {
            Log.w("Vistryx", "Geen licentietekst", e);
        }
        // Alinea's weer aan elkaar, zodat ze op elk scherm passen.
        return b.toString().trim().replaceAll("(?<!\n)\n(?!\n)", " ");
    }
}
