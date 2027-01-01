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
        l.add(new Item(t("works.homeScreen"), FULL, t("works.everyDevice")));
        // Bevestigd op een echte S26 met Android 17; op Android 16 nog niet geprobeerd.
        l.add(new Item(t("works.opensWithDex"), sdk == 36 ? OTHER : FULL, newDex()
                ? t("works.opensWithNewDex") : t("works.withService")));
        l.add(new Item(t("works.fullScreen"), newDex() ? OTHER : FULL, newDex()
                ? t("works.fullScreenNewDex") : t("works.fullScreenOldDex")));
        l.add(new Item(t("works.input"), FULL, t("works.everyDevice")));
        l.add(new Item(t("works.joystickMouse"), stick() ? FULL : NO, stick() ? t("works.withService")
                : t("works.joystickMouseAndroid14")));
        l.add(new Item(t("works.typing"), keys() ? FULL : OTHER, keys() ? t("works.withService")
                : enter() ? t("works.typingFillsText")
                : t("works.typingNoEnter")));
        l.add(new Item(t("works.phoneArrows"), keys() ? FULL : OTHER, keys() ? t("works.withService")
                : t("works.phoneArrowsJump")));
        l.add(new Item(t("works.phoneMouse"), gestures() ? FULL : OTHER, gestures() ? t("works.withService")
                : t("works.phoneMouseNoDrag")));
        l.add(new Item(t("works.overlays"), asksLayers() ? OTHER : FULL, asksLayers()
                ? t("works.overlaysPermission") : t("works.withService")));
        l.add(new Item(t("works.bluetooth"), FULL, sdk >= 31 ? t("works.bluetoothNearby")
                : t("works.bluetoothLocation")));
        l.add(new Item(t("works.vibration"), FULL, sdk >= 31 ? t("works.vibrationBoth") : t("works.vibrationDepends")));
        l.add(new Item(t("works.controllerBattery"), sdk >= 31 ? FULL : NO, sdk >= 31 ? t("works.controllerBatteryReported") : t("works.controllerBatteryAndroid12")));
        l.add(new Item(t("works.hideTaskbar"), sdk == 36 ? OTHER : FULL, sdk == 36 ? t("works.hideTaskbarOneUi85") : t("works.hideTaskbarSamsung")));
        return l;
    }
}
