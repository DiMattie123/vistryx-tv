// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Language.t;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.Intent;
import android.graphics.Bitmap;
import android.hardware.BatteryState;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.view.InputDevice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * De instellingen achter het tandwiel, per rubriek. Wat Android niet aan gewone apps toelaat
 * (wifi kiezen, bluetooth uitzetten), opent het scherm van Android zelf.
 */
final class SettingsMenu {
    private static final int NETWORK = 0, BLUETOOTH = 1, CONTROLLER = 2, PHONE = 3, SOUND = 4, LOOK = 5, APPS = 6, DEX = 7, SYSTEM = 8;
    static final String[] SECTIONS = {"settings.network", "settings.bluetooth", "settings.controller", "settings.phone", "settings.sound", "settings.appearance", "common.apps", "settings.dex", "settings.system"};
    static final int[] ICONS = {R.drawable.ic_net, R.drawable.ic_bluetooth, R.drawable.ic_controller, R.drawable.ic_phone, R.drawable.ic_sound,
            R.drawable.ic_look, R.drawable.ic_apps, R.drawable.ic_dex, R.drawable.ic_system};
    static final int[] COLORS = {0xFF4C7FB8, 0xFF5B6FC0, 0xFF5A9673, 0xFF7C8F3F, 0xFFB26F4B, 0xFF8B6AAE, 0xFF4A939A, 0xFFC97634, 0xFF6F7884};
    private static final int ASK_BLUETOOTH = 1;
    private static final String[] CURVES = {"joystick.curveEven", "common.normal", "joystick.curvePrecise"};
    private static final String[] STRENGTHS = {"common.off", "common.soft", "common.normal", "vibration.strong"};
    private static final String[] THEMES = {"common.dark", "common.light", "theme.sameAsDevice"};
    private static final int[] EDGES = {0, 2, 3, 5, 7};

    private final TvActivity a;
    private final Store store;
    private final Bt bt;
    /** Welke rubriek openstaat en later ververst mag worden. */
    private boolean btOpen;
    private Runnable page;
    /** Regel met de stand van de joysticks, als de dode zone openstaat. */
    private android.widget.TextView live;
    private int stickL, stickR;

    SettingsMenu(TvActivity a, Store store) {
        this.a = a;
        this.store = store;
        bt = new Bt(a, new Runnable() { @Override public void run() { if (btOpen) bluetooth(-1); } });
    }

    /** Het paneel is gesloten of vervangen. */
    /** Het venster is dicht: niet verder naar bluetooth zoeken, want dat stoort de controller. */
    void shut() { bt.close(); }

    void closed() { btOpen = false; page = null; live = null; Remote.listener = null; }

    /** Terug van een Android-scherm: toon de nieuwe toestand. */
    void refresh() { if (page != null) page.run(); }

    void destroy() { bt.close(); loader.shutdownNow(); }

    /** Eerste pagina van een rubriek; terug gaat naar de lijst met rubrieken. */
    private TvActivity.Panel top(final int section) {
        TvActivity.Panel p = a.panel(t(SECTIONS[section]), new Runnable() { @Override public void run() { main(section); } });
        p.section = section;
        return p;
    }

    private Runnable android(final String action) {
        return new Runnable() {
            @Override public void run() {
                if (!a.start(new Intent(action), false)) a.start(new Intent(Settings.ACTION_SETTINGS), true);
            }
        };
    }

    // ---------------------------------------------------------------- hoofdmenu

    /** Opent het venster met de keuze op een rubriek. */
    void main(int section) {
        a.toRail();
        page(section);
    }

    /** Toont een rubriek naast de lijst, als die er nog niet staat. */
    void open(int section) { if (!a.windowShows(section)) page(section); }

    private void page(int section) {
        if (section != BLUETOOTH) bt.close();
        switch (section) {
            case NETWORK: wifi(0); break;
            case BLUETOOTH: bluetooth(0); break;
            case CONTROLLER: controller(0); break;
            case PHONE: phone(0); break;
            case SOUND: sound(0); break;
            case LOOK: look(0); break;
            case APPS: apps(0); break;
            case DEX: dex(0); break;
            default: system(0);
        }
    }

    private void dex(int focus) {
        TvActivity.Panel p = top(DEX);
        final boolean auto = store.auto();
        if (SetupActivity.hasService(a)) {
            boolean on = SetupActivity.serviceOn(a);
            p.check(t("dex.alwaysOpen"), !auto ? t("dex.openYourself")
                    : on ? t("dex.startsAutomatically") : t("dex.needsService"), auto, new Runnable() {
                @Override public void run() { store.auto(!auto); dex(a.panelFocus()); }
            });
            final boolean tablet = store.autoInternal();
            if (auto) p.check(t("dex.onDeviceScreen"), tablet ? t("dex.onDeviceScreenOn") : t("dex.onDeviceScreenOff"), tablet, new Runnable() {
                @Override public void run() { store.autoInternal(!tablet); dex(a.panelFocus()); }
            });
            p.item(t("service.name"), on ? t("service.stateOn") : t("service.stateOff"), new Runnable() {
                @Override public void run() { service(toDex(a.panelFocus())); }
            });
        }
        if (Can.asksLayers()) p.item(t("overlay.title"), Can.layers(a) ? t("overlay.allowed") : t("overlay.about"), new Runnable() {
            @Override public void run() { if (!a.start(SetupActivity.layers(a), false)) a.start(new Intent(Settings.ACTION_SETTINGS), true); }
        });
        p.item(t("taskbar.title"), t("taskbar.hideOrShow"), new Runnable() {
            @Override public void run() { taskbar(toDex(a.panelFocus()), 0); }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { dex(a.panelFocus()); } };
    }

    private Runnable toDex(final int focus) {
        return new Runnable() { @Override public void run() { dex(focus); } };
    }

    /** Toont de stappen, met de keuze op de stap die nu nodig is; na een bezoek aan Android kijken we opnieuw. */
    void service(final Runnable back) {
        boolean on = SetupActivity.serviceOn(a);
        if (!on && !store.serviceWanted()) { choice(back); return; }
        TvActivity.Panel p = a.panel(on ? t("service.isOn") : t("service.isOff"), back);
        p.note(on ? About.bank() : t("service.steps"));
        int now = on ? 0 : a.serviceSteps(p);
        p.item(on ? t("common.done") : t("common.later"), new Runnable() {
            @Override public void run() { if (back == null) a.closeOverlay(); else back.run(); }
        });
        if (on) p.item(t("service.turnOff"), t("service.turnOffAbout"), new Runnable() {
            @Override public void run() {
                if (!DexHomeService.turnOff()) { a.start(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), true); return; }
                without(back);
            }
        });
        else p.item(t("service.continueWithout"), t("service.continueWithoutAbout"), new Runnable() { @Override public void run() { without(back); } });
        p.show(now);
        page = new Runnable() { @Override public void run() { service(back); } };
    }

    private void without(Runnable back) {
        store.serviceWanted(false);
        a.say(t("service.continuingWithout"));
        if (back == null) a.closeOverlay(); else back.run();
    }

    /** Eerst uitleggen wat je kiest, met de zin over bank-apps, en dan pas de stappen. */
    private void choice(final Runnable back) {
        TvActivity.Panel p = a.panel(t("service.extras"), back);
        p.note(About.choice());
        p.note(About.bank());
        p.item(t("service.continueWithout"), null, new Runnable() {
            @Override public void run() { if (back == null) a.closeOverlay(); else back.run(); }
        });
        p.item(t("service.turnOn"), t("service.turnOnAbout"), new Runnable() {
            @Override public void run() { store.serviceWanted(true); service(back); }
        });
        p.show(0);
        page = null;
    }

    /** Enkel Samsung kan de taakbalk regelen, dus leggen we de weg uit en openen we hun instellingen. */
    private void taskbar(final Runnable back, int focus) {
        TvActivity.Panel p = a.panel(t("taskbar.title"), back);
        p.note(t("taskbar.samsungSetting"));
        if (Can.newDex()) {
            p.note(t("taskbar.stepsNewDex"));
            p.note(t("taskbar.optionMissing"));
        } else {
            p.note(t("taskbar.steps"));
            p.note(t("taskbar.onlyWhileDexRuns"));
        }
        p.item(t("taskbar.openSettings"), Can.newDex() ? t("taskbar.pathNewDex") : t("taskbar.path"), new Runnable() {
            @Override public void run() {
                a.start(Dex.settings(), true);
            }
        });
        p.note("");
        p.note(t("dex.titleBarNote"));
        p.show(focus);
        page = new Runnable() { @Override public void run() { taskbar(back, a.panelFocus()); } };
    }

    // ---------------------------------------------------------------- netwerk

    private String network() {
        // De simulatie vraagt geen enkele toestemming, en zonder weigert Android deze vraag met een crash.
        if (Can.sim) return t("network.connectedViaPrefix") + t("network.wifi");
        ConnectivityManager m = a.getSystemService(ConnectivityManager.class);
        Network n = m.getActiveNetwork();
        NetworkCapabilities c = n == null ? null : m.getNetworkCapabilities(n);
        if (c == null) return t("network.notConnected");
        String via = c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? t("network.wifi")
                : c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? t("network.cable")
                : c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? t("network.mobile") : t("network.other");
        if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return t("network.connectedViaPrefix") + via + t("network.noInternetSuffix");
        return t("network.connectedViaPrefix") + via;
    }

    private void wifi(int focus) {
        TvActivity.Panel p = top(NETWORK);
        p.note(network());
        p.item(t("network.chooseWifi"), t("network.chooseWifiAbout"), android(Settings.ACTION_WIFI_SETTINGS));
        if (Can.sdk >= 29) p.item(t("network.internetConnections"), t("network.internetConnectionsAbout"), android("android.settings.panel.action.INTERNET_CONNECTIVITY"));
        p.item(t("network.moreSettings"), t("network.moreSettingsAbout"), android(Settings.ACTION_WIRELESS_SETTINGS));
        p.show(focus);
        page = new Runnable() { @Override public void run() { wifi(a.panelFocus()); } };
    }

    // ---------------------------------------------------------------- bluetooth

    /** focus -1: verversen met behoud van de plaats. */
    private void bluetooth(int focus) {
        if (focus < 0) focus = a.panelFocus();
        bt.open();
        TvActivity.Panel p = top(BLUETOOTH);
        List<String> pads = controllers();
        for (String s : pads) p.note(s);
        if (!bt.supported()) {
            p.item(t("bluetooth.pairDevices"), t("bluetooth.pairDevicesAbout"), android(Settings.ACTION_BLUETOOTH_SETTINGS));
        } else if (!bt.allowed()) {
            p.item(t("bluetooth.findAndPair"), Can.sdk >= 31 ? t("bluetooth.asksPermission") : t("bluetooth.asksLocation"), new Runnable() {
                @Override public void run() { if (Can.sim) a.say(t("simulation.opens", t("simulation.androidScreen"))); else a.requestPermissions(Bt.PERMISSIONS, ASK_BLUETOOTH); }
            });
        } else if (bt.locationOff()) {
            p.item(t("bluetooth.turnOnLocation"), t("bluetooth.turnOnLocationAbout"), android(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        } else if (!bt.on()) {
            p.item(t("bluetooth.turnOn"), t("bluetooth.offNow"), new Runnable() {
                @Override public void run() { a.start(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), true); }
            });
        } else {
            boolean busy = bt.searching();
            p.item(busy ? t("bluetooth.searching") : t("bluetooth.searchNew"), bt.result != null ? bt.result
                    : t("bluetooth.pairingModeHint"), new Runnable() {
                @Override public void run() { bt.search(); bluetooth(-1); }
            });
            for (final BluetoothDevice d : new ArrayList<BluetoothDevice>(bt.found)) {
                p.item(bt.name(d), d.getAddress().equals(bt.busyWith) ? t("bluetooth.pairing") : t("bluetooth.newDevice"), new Runnable() {
                    @Override public void run() { bt.pair(d); bluetooth(-1); }
                });
            }
            for (BluetoothDevice d : bt.paired()) {
                p.item(bt.name(d), t("bluetooth.pairedManage"), android(Settings.ACTION_BLUETOOTH_SETTINGS));
            }
        }
        p.item(t("bluetooth.androidScreen"), t("bluetooth.androidScreenAbout"), android(Settings.ACTION_BLUETOOTH_SETTINGS));
        p.show(focus);
        btOpen = true;
        page = new Runnable() { @Override public void run() { bluetooth(-1); } };
    }

    boolean permission(int code) {
        if (code != ASK_BLUETOOTH) return false;
        bluetooth(0);
        return true;
    }

    /** Aangesloten controllers, met batterij als die bekend is. */
    private static List<String> controllers() {
        List<String> out = new ArrayList<String>();
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice d = InputDevice.getDevice(id);
            if (d == null || !d.supportsSource(InputDevice.SOURCE_GAMEPAD) || !d.supportsSource(InputDevice.SOURCE_JOYSTICK)) continue;
            String s = d.getName() + t("controller.connectedSuffix");
            if (Build.VERSION.SDK_INT >= 31) {
                BatteryState b = d.getBatteryState();
                if (b.isPresent() && b.getCapacity() >= 0) s += t("controller.batterySuffix") + Math.round(b.getCapacity() * 100) + "%";
            }
            if (!out.contains(s)) out.add(s);
        }
        return out;
    }

    // ---------------------------------------------------------------- controller

    private interface Choice { void set(int v); }

    /** Regel met een waarde die je met links en rechts verandert; kiezen gaat een stap verder en begint weer vooraan. */
    private void slider(TvActivity.Panel p, String label, String shown, String about, final int now, final int min, final int max,
            final int step, final Choice c) {
        p.item(label + "  ◀ " + shown + " ▶", about, new Runnable() {
            @Override public void run() { c.set(now + step > max ? min : now + step); }
        }).adjust = new TvActivity.Adjust() {
            @Override public void by(int d) { c.set(Math.max(min, Math.min(max, now + d * step))); }
        };
    }

    private void controller(int focus) {
        TvActivity.Panel p = top(CONTROLLER);
        List<String> pads = controllers();
        for (String s : pads) p.note(s);
        if (pads.isEmpty()) p.note(t("controller.noneConnected"));
        final boolean kb = store.padKeyboard();
        p.item(t("common.buttons"), t(Buttons.NAMES[preset()]), new Runnable() { @Override public void run() { buttons(-1); } });
        p.item(t("joystick.title"), store.joystickMouse() ? t("joystick.asMouse") : t("joystick.asArrows"), new Runnable() {
            @Override public void run() { sticks(0); }
        });
        p.item(t("joystick.deadZone"), t("joystick.leftPrefix") + store.deadZone(false) + t("joystick.percentRightPrefix") + store.deadZone(true) + "%", new Runnable() {
            @Override public void run() { deadZones(0); }
        });
        p.item(t("vibration.title"), t(STRENGTHS[store.rumbleStrength()]), new Runnable() { @Override public void run() { rumble(0); } });
        p.check(t("common.onScreenKeyboard"), t("keyboard.opensOnTextField"), kb, new Runnable() {
            @Override public void run() { store.padKeyboard(!kb); controller(4); }
        });
        p.item(t("controller.pair"), t("controller.pairAbout"), new Runnable() { @Override public void run() { bluetooth(0); } });
        if (SetupActivity.hasService(a)) p.item(t("controller.serviceForOtherApps"), SetupActivity.serviceOn(a) ? t("service.stateOn") : t("service.stateOff"), new Runnable() {
            @Override public void run() { service(toController(a.panelFocus())); }
        });
        p.item(t("controller.resetAll"), t("controller.resetAllAbout"), new Runnable() {
            @Override public void run() {
                store.resetController();
                a.hideCursor();
                a.buttonsChanged();
                a.say(t("controller.resetDone"));
                controller(0);
            }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { controller(a.panelFocus()); } };
    }

    private Runnable toController(final int focus) {
        return new Runnable() { @Override public void run() { controller(focus); } };
    }

    private int preset() { return Math.max(0, Math.min(Buttons.CUSTOM, store.buttons())); }

    private void buttons(int focus) {
        final int cur = preset();
        if (focus < 0) focus = cur;
        TvActivity.Panel p = a.panel(t("common.buttons"), toController(0));
        for (int i = 0; i < Buttons.NAMES.length; i++) {
            final int n = i;
            p.item(t(Buttons.NAMES[i]) + (i == cur ? "  ✓" : ""), t(Buttons.ABOUT[i]), new Runnable() {
                @Override public void run() {
                    if (n == Buttons.CUSTOM) { Buttons.startCustom(store); a.buttonsChanged(); custom(0); return; }
                    store.buttons(n);
                    a.buttonsChanged();
                    buttons(n);
                }
            });
        }
        p.note("");
        p.note(t("controller.fixedButtonsNote"));
        p.show(focus);
        page = new Runnable() { @Override public void run() { buttons(a.panelFocus()); } };
    }

    private void custom(int focus) {
        TvActivity.Panel p = a.panel(t("controller.layout.custom"), new Runnable() { @Override public void run() { buttons(Buttons.CUSTOM); } });
        Buttons b = Buttons.of(store);
        for (int i = 0; i < Buttons.CODES.length; i++) {
            final int n = i;
            p.item(t(Buttons.LABELS[i]), t(Buttons.ACTIONS[b.at(i)]), new Runnable() { @Override public void run() { assign(n); } });
        }
        p.item(t("controller.startOver"), t("controller.startOverAbout"), new Runnable() {
            @Override public void run() { store.customButtons(""); a.buttonsChanged(); custom(0); }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { custom(a.panelFocus()); } };
    }

    private void assign(final int button) {
        TvActivity.Panel p = a.panel(t(Buttons.LABELS[button]), new Runnable() { @Override public void run() { custom(button); } });
        int now = Buttons.of(store).at(button);
        for (int i = 0; i < Buttons.ACTIONS.length; i++) {
            final int n = i;
            p.item(t(Buttons.ACTIONS[i]) + (i == now ? "  ✓" : ""), new Runnable() {
                @Override public void run() {
                    if (!Buttons.assign(store, button, n)) {
                        a.say(t("controller.keepOpenAndBack"));
                        return;
                    }
                    a.buttonsChanged();
                    custom(button);
                }
            });
        }
        p.show(now);
        page = null;
    }

    private void sticks(int focus) {
        TvActivity.Panel p = a.panel(t("joystick.title"), toController(1));
        final boolean stick = store.joystickMouse(), swap = store.sticksSwapped(), inv = store.scrollInverted();
        if (!Can.stick()) p.note(t("joystick.onlyInVistryx"));
        p.check(t("joystick.asMouse"), t("joystick.asMouseOff"), stick, new Runnable() {
            @Override public void run() {
                store.joystickMouse(!stick);
                if (stick) a.hideCursor();
                DexHomeService.refresh();
                sticks(0);
            }
        });
        slider(p, t("joystick.sensitivity"), store.pointerSpeed() + "", t("joystick.sensitivityAbout"), store.pointerSpeed(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.pointerSpeed(v); DexHomeService.refresh(); sticks(1); }
        });
        slider(p, t("joystick.acceleration"), t(CURVES[store.pointerCurve()]), t("joystick.accelerationAbout"), store.pointerCurve(), 0, 2, 1, new Choice() {
            @Override public void set(int v) { store.pointerCurve(v); DexHomeService.refresh(); sticks(2); }
        });
        slider(p, t("joystick.scrollSpeed"), store.scrollSpeed() + "", t("joystick.scrollSpeedAbout"), store.scrollSpeed(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.scrollSpeed(v); DexHomeService.refresh(); sticks(3); }
        });
        p.check(t("joystick.invertScrolling"), null, inv, new Runnable() {
            @Override public void run() { store.scrollInverted(!inv); DexHomeService.refresh(); sticks(4); }
        });
        p.check(t("joystick.swap"), t("joystick.swapAbout"), swap, new Runnable() {
            @Override public void run() { store.sticksSwapped(!swap); DexHomeService.refresh(); sticks(5); }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { sticks(a.panelFocus()); } };
    }

    private void deadZones(int focus) {
        TvActivity.Panel p = a.panel(t("joystick.deadZone"), toController(2));
        p.note(t("joystick.deadZoneAbout"));
        for (int i = 0; i < 2; i++) {
            final boolean right = i == 1;
            final int n = i;
            slider(p, right ? t("joystick.right") : t("joystick.left"), store.deadZone(right) + "%", null, store.deadZone(right), 4, 60, 2, new Choice() {
                @Override public void set(int v) { store.deadZone(right, v); DexHomeService.refresh(); deadZones(n); }
            });
        }
        android.widget.TextView t = p.note("");
        t.setPadding(t.getPaddingLeft(), t.getPaddingLeft(), t.getPaddingRight(), 0);
        p.show(focus);
        live = t;
        showStick();
        page = new Runnable() { @Override public void run() { deadZones(a.panelFocus()); } };
    }

    /** Toont op het scherm van de dode zone hoe ver de joysticks nu uitwijken. */
    void stick(android.view.MotionEvent e) {
        stickL = Pad.deflection(e, false);
        stickR = Pad.deflection(e, true);
        if (live != null) showStick();
    }

    private void showStick() {
        live.setText(t("joystick.deflectionLeftPrefix") + stickL + t("joystick.percentRightPrefix") + stickR + t("joystick.deflectionHintSuffix"));
    }

    private void rumble(int focus) {
        TvActivity.Panel p = a.panel(t("vibration.title"), toController(3));
        slider(p, t("common.strength"), t(STRENGTHS[store.rumbleStrength()]), t("vibration.controllerOnly"), store.rumbleStrength(), 0, 3, 1, new Choice() {
            @Override public void set(int v) {
                store.rumbleStrength(v);
                if (v == 0) Rumble.stop(); else Rumble.test(store);
                rumble(0);
            }
        });
        int[] kinds = {Rumble.CLICK, Rumble.TYPE, Rumble.INTRO, Rumble.MOVE};
        String[] names = {t("vibration.onClick"), t("vibration.onTyping"), t("vibration.onStartup"), t("vibration.onMove")};
        String[] about = {null, t("vibration.onTypingAbout"), t("vibration.onStartupAbout"), t("vibration.onMoveAbout")};
        for (int i = 0; i < kinds.length; i++) {
            final int kind = kinds[i], at = i + 1;
            final boolean on = store.rumble(kind);
            p.check(names[i], about[i], on, new Runnable() {
                @Override public void run() { store.rumble(kind, !on); rumble(at); }
            });
        }
        p.item(t("vibration.test"), t("vibration.testAbout"), new Runnable() {
            @Override public void run() {
                if (store.rumbleStrength() == 0) a.say(t("vibration.isOff"));
                else if (!Rumble.available()) a.say(t("vibration.noController"));
                else Rumble.test(store);
            }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { rumble(a.panelFocus()); } };
    }

    // ---------------------------------------------------------------- gsm

    private void phone(int focus) {
        TvActivity.Panel p = top(PHONE);
        final boolean on = store.remote();
        p.check(t("phone.asRemote"), t("phone.asRemoteAbout"), on, new Runnable() {
            @Override public void run() { store.remote(!on); DexHomeService.refresh(); phone(0); }
        });
        String[] pin = DexHomeService.pin();
        if (pin != null) p.note(pin[0] + t("phone.wantsToConnectSuffix") + "\n" + pin[1].substring(0, 3) + " " + pin[1].substring(3));
        final Remote r = DexHomeService.remote();
        String address = r == null ? null : r.address();
        if (on && !SetupActivity.serviceOn(a)) {
            p.item(t("service.name"), t("service.stateOff"), new Runnable() {
                @Override public void run() { service(new Runnable() { @Override public void run() { phone(0); } }); }
            });
        } else if (on && Can.sim) {
            p.note(t("phone.connectSteps", Can.simName) + "192.168.0.25");
        } else if (on && r == null) {
            p.note(DexHomeService.remoteError() != null ? DexHomeService.remoteError() : t("phone.worksWhenDexActive"));
        } else if (on && address == null) {
            p.note(t("phone.deviceNotOnWifi"));
        } else if (on) {
            p.note(t("phone.connectSteps", r.name()) + address);
        }
        for (final String[] f : store.phones()) {
            p.item(f[2], r != null && r.connected(f[0]) ? t("phone.connectedForget") : t("phone.pairedForget"), new Runnable() {
                @Override public void run() { forget(f); }
            });
        }
        p.show(focus);
        page = new Runnable() { @Override public void run() { phone(a.panelFocus()); } };
        final Runnable mine = page;
        Remote.listener = new Runnable() { @Override public void run() { if (page == mine) mine.run(); } };
    }

    private void forget(final String[] f) {
        TvActivity.Panel p = a.panel(t("common.askForget", f[2]), new Runnable() { @Override public void run() { phone(0); } });
        p.note(t("phone.forgetWarning"));
        p.item(t("common.forget"), new Runnable() {
            @Override public void run() {
                Remote r = DexHomeService.remote();
                if (r != null) r.forget(f[0]); else store.removePhone(f[0]);
                phone(0);
            }
        });
        p.item(t("common.cancel"), new Runnable() { @Override public void run() { phone(0); } });
        p.show(1);
        page = null;
    }

    // ---------------------------------------------------------------- geluid

    private int volume() {
        AudioManager m = a.getSystemService(AudioManager.class);
        int max = m.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        return max == 0 ? 0 : Math.round(100f * m.getStreamVolume(AudioManager.STREAM_MUSIC) / max);
    }

    private void sound(int focus) {
        final AudioManager m = a.getSystemService(AudioManager.class);
        TvActivity.Panel p = top(SOUND);
        if (m.isVolumeFixed()) {
            p.note(t("sound.useTvRemote"));
        } else {
            p.item(t("sound.volumePrefix") + volume() + "% ▶", t("sound.volumeAbout"), new Runnable() {
                @Override public void run() { change(m, 1); }
            }).adjust = new TvActivity.Adjust() { @Override public void by(int d) { change(m, d); } };
            final boolean mute = m.isStreamMute(AudioManager.STREAM_MUSIC);
            p.check(t("common.mute"), null, mute, new Runnable() {
                @Override public void run() {
                    m.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                    sound(1);
                }
            });
        }
        final int intro = store.intro();
        p.item(t("startup.title"), intro == 2 ? t("startup.withSound") : intro == 1 ? t("startup.withoutSound") : t("common.off"), new Runnable() {
            @Override public void run() { store.intro((intro + 2) % 3); sound(a.panelFocus()); }
        });
        if (!Ambient.kinds(a).isEmpty()) {
            Ambient.Kind k = Ambient.chosen(a, store);
            p.item(t("sound.ambient"), k == null ? t("common.off") : t(k.name), new Runnable() {
                @Override public void run() { ambient(-1, a.panelFocus()); }
            });
        }
        if (!Sounds.styles(a).isEmpty()) p.item(t("sound.effects"), store.sounds().isEmpty() ? t("common.off") : t("common.on"), new Runnable() {
            @Override public void run() { effects(0, a.panelFocus()); }
        });
        p.item(t("sound.more"), t("sound.moreAbout"), android(Settings.ACTION_SOUND_SETTINGS));
        p.show(focus);
    }

    /** Kies je een geluid, dan hoor je het meteen. */
    private void ambient(int focus, final int from) {
        TvActivity.Panel p = a.panel(t("sound.ambient"), new Runnable() { @Override public void run() { sound(from); } });
        p.note(t("sound.ambientAbout"));
        List<Ambient.Kind> kinds = Ambient.kinds(a);
        Ambient.Kind now = Ambient.chosen(a, store);
        for (int i = -1; i < kinds.size(); i++) {
            Ambient.Kind k = i < 0 ? null : kinds.get(i);
            final String file = k == null ? "" : k.file;
            final int at = i + 1;
            boolean on = file.equals(now == null ? "" : now.file);
            if (on && focus < 0) focus = at;
            p.item((k == null ? t("common.off") : t(k.name)) + (on ? "  ✓" : ""), k == null ? null : t(k.about), new Runnable() {
                @Override public void run() { store.ambient(file); a.move(); ambient(at, from); }
            });
        }
        final int last = kinds.size() + 1;
        slider(p, t("common.strength"), store.ambientStrength() + "", t("sound.strengthAbout"), store.ambientStrength(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.ambientStrength(v); a.move(); ambient(last, from); }
        });
        p.show(focus);
        page = null;
    }

    /** Er is één stijl: enkel aan of uit, en hoe luid. */
    private void effects(int focus, final int from) {
        TvActivity.Panel p = a.panel(t("sound.effects"), new Runnable() { @Override public void run() { sound(from); } });
        p.note(t("sound.effectsAbout"));
        final boolean on = !store.sounds().isEmpty();
        p.check(t("sound.effects"), null, on, new Runnable() {
            @Override public void run() {
                store.sounds(on ? "" : Sounds.styles(a).get(0).file);
                Sounds.prepare(a, store);
                if (!on) Sounds.test(store.sounds(), Sounds.OPEN); // zo hoor je meteen dat ze aanstaan
                effects(0, from);
            }
        });
        slider(p, t("common.strength"), store.soundsStrength() + "", t("sound.strengthAbout"), store.soundsStrength(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.soundsStrength(v); effects(1, from); }
        });
        p.show(focus);
        page = null;
    }

    private void change(AudioManager m, int d) {
        int v = m.getStreamVolume(AudioManager.STREAM_MUSIC) + d;
        m.setStreamVolume(AudioManager.STREAM_MUSIC,
                Math.max(0, Math.min(m.getStreamMaxVolume(AudioManager.STREAM_MUSIC), v)), 0);
        sound(0);
    }

    // ---------------------------------------------------------------- uiterlijk

    private void look(int focus) {
        TvActivity.Panel p = top(LOOK);
        final int theme = store.theme(), edge = store.overscan();
        p.item(t("theme.menus"), t(THEMES[theme]), new Runnable() {
            @Override public void run() { store.theme((theme + 1) % 3); look(0); }
        });
        p.item(t("background.title"), Background.name(store.background()), new Runnable() { @Override public void run() { backgrounds(-1); } });
        final boolean live = store.liveBackground();
        p.check(t("background.moving"), live ? t("background.movingOn") : t("background.movingOff"), live, new Runnable() {
            @Override public void run() { store.liveBackground(!live); a.move(); look(2); }
        });
        final boolean rotate = store.rotate();
        p.check(t("background.rotate"), rotate ? null : t("background.rotateAbout"), rotate, new Runnable() {
            @Override public void run() { store.rotate(!rotate); a.rotate(true); look(3); }
        });
        if (rotate) p.slide(t("background.rotateEvery"), store.rotateMinutes(), 1, 60, 5, new TvActivity.Slide() {
            @Override public String text(int v) { return v == 1 ? t("background.oneMinute") : v + t("background.minutesSuffix"); }
            @Override public void set(int v) { store.rotateMinutes(v); a.rotate(false); }
        });
        final boolean rest = store.rest();
        p.check(t("display.restScreen"), t("display.restScreenAbout"), rest, new Runnable() {
            @Override public void run() { int at = a.panelFocus(); store.rest(!rest); a.watch(); look(at); }
        });
        p.item(t("tiles.title"), t(TILES[store.tiles() - 1]), new Runnable() {
            @Override public void run() { tileRow = a.panelFocus(); examples.clear(); tiles(store.tiles()); }
        });
        p.item(t("display.edge"), edge == 0 ? t("display.edgeNone") : edge + t("display.edgePercentSuffix"), new Runnable() {
            @Override public void run() {
                int next = 0, at = a.panelFocus();
                for (int s : EDGES) if (s > edge) { next = s; break; }
                store.overscan(next);
                a.build();
                look(at);
            }
        });
        p.item(t("display.android"), t("display.androidAbout"), android(Settings.ACTION_DISPLAY_SETTINGS));
        p.show(focus);
    }

    // In de volgorde van App.FLOW en App.ICON.
    private static final String[] TILES = {"tiles.seamless", "tiles.iconOnColor"};
    private int tileRow;
    /** De voorbeelden per soort, opnieuw gemaakt telkens je de pagina opent. */
    private final java.util.Map<Integer, Bitmap> examples = new java.util.HashMap<Integer, Bitmap>();

    /** Elke soort met een voorbeeld van je eigen apps. */
    private void tiles(int focus) {
        TvActivity.Panel p = a.panel(t("tiles.title"), new Runnable() { @Override public void run() { look(tileRow); } });
        p.note(t("tiles.about"));
        for (int i = 0; i < TILES.length; i++) {
            final int n = i + 1;
            example(p.picture(null, t(TILES[i]) + (n == store.tiles() ? "  ✓" : ""), new Runnable() {
                @Override public void run() {
                    if (n != store.tiles()) {
                        store.tiles(n);
                        a.loadApps();
                        DexHomeService.tilesChanged();
                    }
                    tiles(n);
                }
            }), n);
        }
        p.show(focus - 1);
        page = null;
    }

    private void example(final android.widget.ImageView v, final int style) {
        Bitmap b = examples.get(style);
        if (b != null) { v.setImageBitmap(b); return; }
        final java.util.List<String> ids = a.exampleApps();
        loader.execute(new Runnable() {
            @Override public void run() {
                final Bitmap got = mosaic(App.some(a, ids, 320, 180, style));
                v.post(new Runnable() { @Override public void run() { examples.put(style, got); v.setImageBitmap(got); } });
            }
        });
    }

    /** Vier tegels, twee aan twee. */
    private static Bitmap mosaic(java.util.List<App> apps) {
        int gap = 16;
        Bitmap out = Bitmap.createBitmap(640 + 3 * gap, 360 + 3 * gap, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(out);
        c.drawColor(0xFF0E1116);
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < apps.size() && i < 4; i++) {
            int x = gap + i % 2 * (320 + gap), y = gap + i / 2 * (180 + gap);
            android.graphics.BitmapShader s = new android.graphics.BitmapShader(apps.get(i).card, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setTranslate(x, y);
            s.setLocalMatrix(m);
            p.setShader(s);
            c.drawRoundRect(x, y, x + 320, y + 180, 20, 20, p);
        }
        return out;
    }

    void backgrounds(int focus) {
        TvActivity.Panel p = a.panel(t("background.choose"), new Runnable() { @Override public void run() { look(1); } });
        final boolean live = store.liveBackground();
        int cur = store.background();
        for (int i = 0; i < Background.IMAGES.length; i++) {
            final int n = i + 1;
            if (n == cur && focus < 0) focus = i;
            preview(p.picture(null, Background.name(n) + (live && Background.moves(a, n) ? t("background.movesSuffix") : "") + (n == cur ? "  ✓" : ""), new Runnable() {
                @Override public void run() { store.background(n); a.loadBackground(); backgrounds(-1); }
            }), n);
        }
        p.show(Math.max(0, focus));
    }

    /** Verkleinde beelden, één keer geladen. */
    private final java.util.Map<Integer, Bitmap> previews = new java.util.HashMap<Integer, Bitmap>();
    private final java.util.concurrent.ExecutorService loader = java.util.concurrent.Executors.newSingleThreadExecutor();

    private void preview(final android.widget.ImageView v, final int n) {
        Bitmap b = previews.get(n);
        if (b != null) { v.setImageBitmap(b); return; }
        loader.execute(new Runnable() {
            @Override public void run() {
                final Bitmap got = Background.load(a, n, true);
                v.post(new Runnable() {
                    @Override public void run() { if (got != null) { previews.put(n, got); v.setImageBitmap(got); } }
                });
            }
        });
    }

    // ---------------------------------------------------------------- apps en systeem

    private static String storage() {
        StatFs s = new StatFs(Environment.getDataDirectory().getPath());
        return String.format(dimattie123.vistryx.link.Language.locale(), "%.1f GB", s.getAvailableBytes() / 1e9) + t("apps.storageFreeSuffix");
    }

    private void apps(int focus) {
        TvActivity.Panel p = top(APPS);
        int n = hiddenApps();
        p.item(t("apps.showOrHide"), n == 0 ? t("apps.allVisible") : n == 1 ? t("apps.oneHidden") : n + t("apps.hiddenSuffix"), new Runnable() {
            @Override public void run() { visibility(0); }
        });
        int m = 0;
        if (a.apps() != null) for (App x : a.apps()) if (store.kind(x) == App.MEDIA) m++;
        p.item(t("apps.rowStreaming"), m == 1 ? t("apps.one") : m + t("apps.countSuffix"), new Runnable() { @Override public void run() { media(0); } });
        int tv = tvApps().size();
        p.item(t("tvScreen.title"), tv == 0 ? t("tvScreen.none") : tv == 1 ? t("apps.one") : tv + t("apps.countSuffix"), new Runnable() {
            @Override public void run() { tvScreens(0); }
        });
        final boolean row = store.openRow();
        p.check(t("apps.showStillOpenRow"), t("apps.showStillOpenRowAbout"), row, new Runnable() {
            @Override public void run() { int at = a.panelFocus(); store.openRow(!row); a.changed(); apps(at); }
        });
        p.item(t("apps.manageAll"), t("sound.moreAbout"), android(Settings.ACTION_APPLICATION_SETTINGS));
        p.item(t("apps.storage"), storage(), android(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
        p.show(focus);
    }

    private int hiddenApps() {
        List<String> hidden = store.list(Store.HIDDEN);
        int n = 0;
        if (a.apps() != null) for (App x : a.apps()) if (hidden.contains(x.id)) n++;
        return n;
    }

    /** Alle apps met een schakelaar; deelt de lijst met "Verbergen" op een tegel. */
    private void visibility(int focus) {
        TvActivity.Panel p = a.panel(t("apps.showOrHide"), new Runnable() { @Override public void run() { apps(0); } });
        p.note(t("apps.showOrHideAbout"));
        if (a.apps() == null) p.note(t("common.loadingApps"));
        final List<String> hidden = store.list(Store.HIDDEN);
        p.item(t("apps.showAll"), new Runnable() {
            @Override public void run() {
                store.save(Store.HIDDEN, new ArrayList<String>());
                a.changed();
                visibility(0);
            }
        });
        if (a.apps() != null) for (final App x : a.apps()) p.app(x, !hidden.contains(x.id), new TvActivity.Flip() {
            @Override public void set(boolean on) {
                List<String> l = store.list(Store.HIDDEN);
                l.remove(x.id);
                if (!on) l.add(x.id);
                store.save(Store.HIDDEN, l);
                a.changed();
            }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { visibility(a.panelFocus()); } };
    }

    /** Zelf kiezen welke apps in de rij Streaming en muziek horen. */
    private void media(int focus) {
        TvActivity.Panel p = a.panel(t("apps.rowStreaming"), new Runnable() { @Override public void run() { apps(1); } });
        p.note(t("apps.streamingAbout"));
        if (a.apps() == null) p.note(t("common.loadingApps"));
        p.item(t("apps.chooseAutomatically"), t("apps.chooseAutomaticallyAbout"), new Runnable() {
            @Override public void run() { store.resetMedia(); a.changed(); media(0); }
        });
        if (a.apps() != null) for (final App x : a.apps()) p.app(x, store.kind(x) == App.MEDIA, new TvActivity.Flip() {
            @Override public void set(boolean on) { store.media(x, on); a.changed(); }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { media(a.panelFocus()); } };
    }

    private List<App> tvApps() {
        List<App> out = new ArrayList<App>();
        if (a.apps() != null) for (App x : a.apps()) if (x.tv != null) out.add(x);
        return out;
    }

    /** Apps die een apart tv-scherm meebrengen, met per app de keuze. */
    private void tvScreens(int focus) {
        TvActivity.Panel p = a.panel(t("tvScreen.title"), new Runnable() { @Override public void run() { apps(2); } });
        List<App> all = tvApps();
        if (a.apps() == null) p.note(t("common.loadingApps"));
        else if (all.isEmpty()) p.note(t("tvScreen.noneAbout"));
        else p.note(t("tvScreen.about"));
        p.note(t("tvScreen.ownSetting"));
        for (final App x : all) p.app(x, store.tvScreen(x.component.getPackageName()), new TvActivity.Flip() {
            @Override public void set(boolean on) { store.tvScreen(x.component.getPackageName(), on); }
        });
        // Zonder iets om te kiezen zou de focus naar het startscherm achter dit venster springen.
        if (all.isEmpty()) p.item(t("common.back"), new Runnable() { @Override public void run() { apps(2); } });
        p.show(focus);
        page = new Runnable() { @Override public void run() { tvScreens(a.panelFocus()); } };
    }

    /** Enkel de taal van VISTRYX TV en VISTRYX TV Remote, nooit die van de tablet of de gsm. */
    private void language(int focus) {
        TvActivity.Panel p = a.panel(t("language.app"), new Runnable() { @Override public void run() { system(1); } });
        p.note(t("language.appAbout"));
        for (int i = 0; i < dimattie123.vistryx.link.Language.CODES.length; i++) {
            final int n = i;
            p.item(dimattie123.vistryx.link.Language.NAMES[i] + (i == dimattie123.vistryx.link.Language.index() ? "  ✓" : ""), new Runnable() {
                @Override public void run() {
                    dimattie123.vistryx.link.Language.set(a, dimattie123.vistryx.link.Language.CODES[n]);
                    DexHomeService.refresh(); // ook naar een verbonden gsm
                    a.rebuildLanguage(); // eerst het venster van de instellingen terug, daarin hoort deze pagina
                    a.toPane();
                    a.menu.language(n);
                }
            });
        }
        p.show(focus);
        page = null;
    }

    private void system(int focus) {
        TvActivity.Panel p = top(SYSTEM);
        p.item(t("system.physicalKeyboard"), t("system.physicalKeyboardAbout"), android(Settings.ACTION_HARD_KEYBOARD_SETTINGS));
        p.item(t("language.app"), dimattie123.vistryx.link.Language.NAMES[dimattie123.vistryx.link.Language.index()], new Runnable() {
            @Override public void run() { language(dimattie123.vistryx.link.Language.index()); }
        });
        p.item(t("language.device"), Locale.getDefault().getDisplayName(dimattie123.vistryx.link.Language.locale()), android(Settings.ACTION_LOCALE_SETTINGS));
        p.item(t("system.dateAndTime"), null, android(Settings.ACTION_DATE_SETTINGS));
        p.item(t("system.accessibility"), null, android(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        p.item(t("system.softwareUpdate"), t("system.androidPrefix") + Can.android() + ", " + Can.model(), android(Settings.ACTION_DEVICE_INFO_SETTINGS));
        p.item(t("about.title"), t("about.summary"), new Runnable() { @Override public void run() { about(0); } });
        p.item(t("system.allSettings"), null, android(Settings.ACTION_SETTINGS));
        p.show(focus);
    }

    private Runnable toAbout(final int focus) {
        return new Runnable() { @Override public void run() { about(focus); } };
    }

    private void about(int focus) {
        TvActivity.Panel p = a.panel(t("about.title"), new Runnable() { @Override public void run() { system(6); } });
        p.note(About.test());
        p.note(About.disclaimer());
        p.item(t("rights.title"), new Runnable() { @Override public void run() { rights(toAbout(0)); } });
        p.item(t("works.title"), t("system.androidPrefix") + Can.android() + ", " + Can.model(), new Runnable() { @Override public void run() { works(); } });
        p.item(t("licenses.title"), t("licenses.about"), new Runnable() { @Override public void run() { licences(); } });
        p.item(t("report.title"), t("report.titleAbout"), new Runnable() {
            @Override public void run() { a.start(new Intent(a, Report.class), true); }
        });
        p.show(focus);
        page = null;
    }

    /** Welke rechten VISTRYX TV vraagt. */
    void rights(final Runnable back) {
        TvActivity.Panel p = a.panel(t("rights.title"), back);
        for (String s : About.rights()) p.note(s);
        p.item(t("common.back"), back);
        p.show(0);
        page = null;
    }

    /** Elke functie, en hoe ze hier werkt. */
    private void works() {
        TvActivity.Panel p = a.panel(t("works.title"), toAbout(1));
        p.note(t("works.legend"));
        for (final Can.Item i : Can.list())
            p.item((i.state == Can.FULL ? "✓  " : i.state == Can.OTHER ? "~  " : "✕  ") + i.name, i.how, new Runnable() { @Override public void run() { } });
        p.show(0);
        page = null;
    }

    private void licences() {
        TvActivity.Panel p = a.panel(t("licenses.title"), toAbout(2));
        // Elk stuk is te kiezen, zodat je er met de pijltjes door bladert en bovenaan begint.
        Runnable none = new Runnable() { @Override public void run() { } };
        for (String[] s : About.credits()) p.item(s[0].trim(), s[1], none);
        for (String s : About.licence(a).split("\n\n+")) p.item("", s.trim(), none);
        p.item(t("common.back"), toAbout(2));
        p.show(0);
        page = null;
    }
}
