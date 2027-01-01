// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * What is possible on this device? All differences between Android and DeX versions are here, so the app, the remote
 * and the simulation follow the same rules.
 *
 * Android 8: DeX takes over the main display. From Android 9 on (and on a few devices from 8.1) DeX is a second
 * display. Android 9 and 10: a service can't tap or draw on a second display, but it can let the app in front choose
 * and click. Android 11: tapping and drawing on every display. Android 13: arrows and typing without reading the
 * content of apps. Android 14: following the joystick in other apps. Android 16: DeX is the desktop of Android itself.
 * One UI 8 no longer had a hidden taskbar there; from One UI 8.5 (Android 16) and in One UI 9 (Android 17) it is
 * possible again.
 */
final class Can {
    static final int FULL = 0, OTHER = 1, NO = 2;

    /** The simulation puts another device here; in the normal app this is always the real one. */
    static int sdk = Build.VERSION.SDK_INT;
    static boolean sim, simService = true;
    static String simName = "", simAndroid = "";

    /** Is DeX on another display than that of the device? The service adjusts this as soon as it knows. */
    static boolean second = sdk >= 28;

    private Can() {}

    /**
     * Arrows and typing in other apps through Android itself. Below that version, through the buttons and fields that
     * an app marks.
     */
    static boolean keys() { return sdk >= 33; }
    static boolean stick() { return sdk >= 34; }
    /** Real taps and swipes on the DeX display. */
    static boolean gestures() { return sdk >= 30 || !second; }
    static boolean enter() { return sdk >= 30; }
    static boolean newDex() { return sdk >= 36; }
    /** Do you have to allow "Appear on top" to see the pointer and messages? */
    static boolean asksLayers() { return sdk < 30 && second; }
    static boolean layers(Context c) { return !asksLayers() || (sim ? simService : Settings.canDrawOverlays(c)); }
    /** Restricted settings exist from Android 13 on. */
    static boolean restricts() { return sdk >= 33; }
    /** From Android 17 on, Advanced Protection only allows services that are recognised as an accessibility tool. */
    static boolean advanced() { return sdk >= 37; }

    static String android() { return sim ? simAndroid : Build.VERSION.RELEASE; }
    static String model() { return sim ? simName : Build.MODEL; }

    /** For the phone, after pairing: what it can expect on this device. It skips a word it doesn't know. */
    static String does(Context c) {
        return "does " + (keys() ? "arrows " : "") + (gestures() ? "touch " : "") + (keys() || enter() ? "enter " : "")
                + (layers(c) ? "pointer " : "") + "android=" + android().replace(' ', '_') + " model=" + model();
    }

    static final class Item {
        final String name, how;
        final int state;
        Item(String name, int state, String how) { this.name = name; this.state = state; this.how = how; }
    }

    /** The overview for this device, in plain words. */
    static List<Item> list() {
        List<Item> l = new ArrayList<Item>();
        l.add(new Item(t("works.homeScreen"), FULL, t("works.everyDevice")));
        // Confirmed on a real S26 with Android 17; not tried on Android 16 yet.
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
