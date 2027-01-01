// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import dimattie123.vistryx.link.Saved;
import dimattie123.vistryx.remote.Demo;

/** Prepares the chosen device at every start. The screens themselves are those of the real apps. */
public final class SimApp extends Application {
    static final class Device {
        final String name, android;
        final int sdk;
        /** Is DeX a second display here? */
        final boolean second;
        Device(String name, String android, int sdk, boolean second) { this.name = name; this.android = android; this.sdk = sdk; this.second = second; }
        @Override public String toString() { return name + " · Android " + android; }
    }

    static final Device[] DEX = {
        new Device("Galaxy S9", "8.0", 26, false), new Device("Galaxy Note9", "8.1", 27, true), new Device("Galaxy S9", "9", 28, true),
        new Device("Galaxy S9", "10", 29, true), new Device("Galaxy S20", "11", 30, true), new Device("Galaxy S10", "12", 31, true),
        new Device("Galaxy S20", "13", 33, true), new Device("Galaxy Tab S7 FE", "14", 34, true), new Device("Galaxy Z Fold5", "15", 35, true),
        new Device("Galaxy S26", "16", 36, true), new Device("Galaxy S26", "17", 37, true)};
    static final Device[] PHONES = {
        new Device("Galaxy S9", "8.0", 26, true), new Device("Galaxy S9", "10", 29, true), new Device("Galaxy S10", "12", 31, true),
        new Device("Galaxy S26", "16", 36, true), new Device("Galaxy S26", "17", 37, true)};

    @Override public void onCreate() {
        super.onCreate();
        apply(this);
    }

    static SharedPreferences prefs(Context c) {
        SharedPreferences p = Saved.open(c, "simulation", "simulatie");
        Saved.rename(p, "gsm", "phone");
        Saved.rename(p, "rechten", "permissions");
        return p;
    }

    static int dex(Context c) { return Math.min(DEX.length - 1, prefs(c).getInt("dex", DEX.length - 1)); }
    static int phone(Context c) { return Math.min(PHONES.length - 1, prefs(c).getInt("phone", PHONES.length - 1)); }

    static void apply(Context c) {
        Device d = DEX[dex(c)];
        Can.sim = true;
        Can.simService = prefs(c).getBoolean("permissions", true);
        Can.simName = d.name;
        Can.simAndroid = d.android;
        Can.sdk = d.sdk;
        Can.second = d.second;
        Demo.imitate(Can.does(c).substring(5), d.name, PHONES[phone(c)].sdk);
    }
}
