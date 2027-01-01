// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * Wat kan er op dit toestel? Alle verschillen tussen Android- en DeX-versies staan hier, zodat de app, de
 * afstandsbediening en de simulatie dezelfde regels volgen.
 *
 * Android 8: DeX neemt het hoofdscherm over. Vanaf Android 9 (en op enkele toestellen vanaf 8.1) is DeX een tweede scherm.
 * Android 9 en 10: een dienst kan op een tweede scherm niet tikken of tekenen, wel de app vooraan laten kiezen en klikken.
 * Android 11: tikken en tekenen op elk scherm. Android 13: pijltjes en typen zonder de inhoud van apps te lezen.
 * Android 14: de joystick volgen in andere apps. Android 16: DeX is het bureaublad van Android zelf.
 * One UI 8 had daar geen verborgen taakbalk meer; vanaf One UI 8.5 (Android 16) en in One UI 9 (Android 17) kan het weer.
 */
final class Can {
    static final int FULL = 0, OTHER = 1, NO = 2;

    /** De simulatie zet hier een ander toestel; in de gewone app is dit altijd het echte. */
    static int sdk = Build.VERSION.SDK_INT;
    static boolean sim, simService = true;
    static String simName = "", simAndroid = "";

    /** Staat DeX op een ander scherm dan dat van het toestel? De dienst past dit aan zodra ze het weet. */
    static boolean second = sdk >= 28;

    private Can() {}

    /** Pijltjes en typen in andere apps langs Android zelf. Daaronder langs de knoppen en velden die een app aanduidt. */
    static boolean keys() { return sdk >= 33; }
    static boolean stick() { return sdk >= 34; }
    /** Echte tikken en vegen op het DeX-scherm. */
    static boolean gestures() { return sdk >= 30 || !second; }
    static boolean enter() { return sdk >= 30; }
    static boolean newDex() { return sdk >= 36; }
    /** Moet je "Weergeven over andere apps" toestaan om de muispijl en meldingen te zien? */
    static boolean asksLayers() { return sdk < 30 && second; }
    static boolean layers(Context c) { return !asksLayers() || (sim ? simService : Settings.canDrawOverlays(c)); }
    /** Beperkte instellingen bestaan vanaf Android 13. */
    static boolean restricts() { return sdk >= 33; }
    /** Geavanceerde beveiliging laat vanaf Android 17 enkel nog diensten toe die als hulpmiddel erkend zijn. */
    static boolean advanced() { return sdk >= 37; }

    static String android() { return sim ? simAndroid : Build.VERSION.RELEASE; }
    static String model() { return sim ? simName : Build.MODEL; }

    /** Voor de gsm, na het koppelen: wat ze op dit toestel mag verwachten. Een woord dat ze niet kent, slaat ze over. */
    static String does(Context c) {
        return "does " + (keys() ? "arrows " : "") + (gestures() ? "touch " : "") + (keys() || enter() ? "enter " : "")
                + (layers(c) ? "pointer " : "") + "android=" + android().replace(' ', '_') + " model=" + model();
    }

    static final class Item {
        final String name, how;
        final int state;
        Item(String name, int state, String how) { this.name = name; this.state = state; this.how = how; }
    }

    /** Het overzicht voor dit toestel, in gewone woorden. */
    static List<Item> list() {
        List<Item> l = new ArrayList<Item>();
        l.add(new Item(t("Startscherm, zoeken, tegels, achtergronden en geluid"), FULL, t("Werkt op elk toestel.")));
        // Bevestigd op een echte S26 met Android 17; op Android 16 nog niet geprobeerd.
        l.add(new Item(t("Vanzelf openen met DeX"), sdk == 36 ? OTHER : FULL, newDex()
                ? t("VISTRYX TV wacht tot het bureaublad van het nieuwe DeX verschijnt. Je ziet dat eerst even.") : t("Met de dienst van VISTRYX TV.")));
        l.add(new Item(t("Volledig scherm"), newDex() ? OTHER : FULL, newDex()
                ? t("Met de dienst van VISTRYX TV gaan VISTRYX TV en de apps die je er opent vanzelf naar volledig scherm. Lukt dat bij een app niet, maak ze dan zelf groot.") : t("De balken van DeX verdwijnen in VISTRYX TV.")));
        l.add(new Item(t("Controller, muis en toetsenbord in VISTRYX TV"), FULL, t("Werkt op elk toestel.")));
        l.add(new Item(t("Joystick als muis in andere apps"), stick() ? FULL : NO, stick() ? t("Met de dienst van VISTRYX TV.")
                : t("Kan pas vanaf Android 14. In veel apps werkt de joystick wel als pijltjes.")));
        l.add(new Item(t("Schermtoetsenbord en typen in andere apps"), keys() ? FULL : OTHER, keys() ? t("Met de dienst van VISTRYX TV.")
                : enter() ? t("VISTRYX TV vult de tekst zelf in het veld in. Niet elke app laat dat toe.")
                : t("VISTRYX TV vult de tekst zelf in het veld in, maar Enter bestaat hier niet. Kies in de app zelf de zoekknop.")));
        l.add(new Item(t("Pijltjes van je gsm in andere apps"), keys() ? FULL : OTHER, keys() ? t("Met de dienst van VISTRYX TV.")
                : t("VISTRYX TV springt van knop naar knop. In apps die hun knoppen niet aanduiden, werkt dat niet.")));
        l.add(new Item(t("Muis van je gsm in andere apps"), gestures() ? FULL : OTHER, gestures() ? t("Met de dienst van VISTRYX TV.")
                : t("Klikken, lang drukken en scrollen gaan, slepen niet. Klikken werkt enkel op wat de app als knop aanduidt.")));
        l.add(new Item(t("Pincode, muispijl, volume en opladen boven andere apps"), asksLayers() ? OTHER : FULL, asksLayers()
                ? t("Vraagt op dit toestel de toestemming \"Weergeven over andere apps\". Zonder zie je ze enkel in VISTRYX TV zelf.") : t("Met de dienst van VISTRYX TV.")));
        l.add(new Item(t("Bluetooth zoeken en koppelen"), FULL, sdk >= 31 ? t("Vraagt de toestemming \"Apparaten in de buurt\".")
                : t("Vraagt op dit toestel de toestemming \"Locatie\", en locatie moet aanstaan. Zo werkt Android hier.")));
        l.add(new Item(t("Controller laten trillen"), FULL, sdk >= 31 ? t("Beide motoren.") : t("Hangt af van je controller. Soms trilt maar één van de twee motoren.")));
        l.add(new Item(t("Batterij van de controller tonen"), sdk >= 31 ? FULL : NO, sdk >= 31 ? t("Als de controller ze doorgeeft.") : t("Kan pas vanaf Android 12.")));
        l.add(new Item(t("Taakbalk van DeX verbergen"), sdk == 36 ? OTHER : FULL, sdk == 36 ? t("Kan vanaf One UI 8.5. In One UI 8 zelf had Samsung die keuze weggehaald.") : t("Je regelt het bij Samsung, VISTRYX TV toont de weg.")));
        return l;
    }
}
