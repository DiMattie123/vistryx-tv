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

    static String maker() { return t("about.maker"); }

    static String details(Context c) {
        return t("common.versionPrefix") + version(c) + " · © " + Calendar.getInstance().get(Calendar.YEAR) + t("about.makerSuffix");
    }

    static String test() {
        return t("about.beta");
    }

    /** Staat bij elke plek waar je de dienst aanzet. We weten niet waar een bank precies op let, dus beloven we niets. */
    static String bank() {
        return t("about.bankApps");
    }

    /** Wat je krijgt en mist: de dienst is een keuze. */
    static String choice() {
        return t("service.choiceOn") + "\n\n"
                + t("service.choiceOff");
    }

    static String disclaimer() {
        return t("about.disclaimer");
    }

    static String[] rights() {
        java.util.List<String> l = new java.util.ArrayList<String>(java.util.Arrays.asList(
            t("rights.accessibility"),
            t("rights.network"),
            Can.sdk >= 31 ? t("rights.bluetooth")
                    : t("rights.bluetoothLocation"),
            t("rights.uninstall"),
            t("rights.vibration"),
            t("rights.settings")));
        if (!Can.keys()) l.add(1, t("rights.readApps"));
        if (!Can.newDex()) l.add(1, t("rights.closeApps"));
        if (Can.newDex()) l.add(1, t("rights.windowPosition"));
        l.add(1, t("rights.videoFullScreen"));
        l.add(2, t("rights.youtubeOk"));
        if (Can.asksLayers()) l.add(t("rights.overlay"));
        return l.toArray(new String[0]);
    }

    /** Onze eigen licentie, en wat van anderen is. De namen en vaste zinnen staan zoals de makers ze vragen, dus die vertalen we niet; zie ook COPYRIGHT.txt. */
    static String[][] credits() {
        return new String[][] {
            {t("licenses.thisApp"), dimattie123.vistryx.link.AppLicense.about()},
            {t("licenses.bluePlanet"), "NASA Blue Marble. NASA Goddard Space Flight Center, image by Reto Stöckli, enhancements by Robert Simmon. "
                + "City lights: data courtesy Marc Imhoff (NASA GSFC) and Christopher Elvidge (NOAA NGDC), image by Craig Mayhew and Robert Simmon (NASA GSFC). "
                + "Image files taken from threejs-earth, Copyright (c) 2023 franky-adl, MIT License."},
            {t("licenses.noise"), "Noise function after 'Hash without Sine', Copyright (c) 2014 David Hoskins, MIT License."},
            {t("licenses.phonePairing"), "Pairing (SPAKE2) follows BoringSSL, Copyright 2016 The BoringSSL Authors, Apache License 2.0."},
            {t("licenses.colors"), "Contains modified Copernicus Sentinel data 2021, 2022, 2023."},
            {t("licenses.heightsNorthernLights"), "© Kartverket, kartverket.no, CC BY 4.0, creativecommons.org/licenses/by/4.0"},
            {t("licenses.heightsStarryNight"), "Produced using Copernicus data and information funded by the European Union - EU-DEM layers."},
            {t("licenses.heightsOthers"), "3DEP data courtesy of the U.S. Geological Survey."},
            {t("licenses.heightsAll"), "Mapzen Terrain Tiles (AWS)."},
            {t("licenses.modified"), t("licenses.modifiedAbout")},
            {t("licenses.instruments"), "VSCO 2 Community Edition, Versilian Studios, Sam Gossner & Simon Dalzell, CC0 1.0."},
            {t("licenses.lettering"), "Outfit, © 2021 The Outfit Project Authors, SIL Open Font License 1.1."},
            {t("licenses.icons"), "Material Icons, Google, Apache License 2.0. " + t("licenses.fullTextBelow")}};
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
