// Gemaakt door DiMattie123 · © 2026
package dimattie123.vistryx.launcher;

import static dimattie123.vistryx.link.Taal.t;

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
    static final String[] SECTIONS = {"Netwerk", "Bluetooth", "Controller", "Gsm", "Geluid", "Uiterlijk", "Apps", "Samsung DeX", "Systeem"};
    static final int[] ICONS = {R.drawable.ic_net, R.drawable.ic_bluetooth, R.drawable.ic_controller, R.drawable.ic_phone, R.drawable.ic_sound,
            R.drawable.ic_look, R.drawable.ic_apps, R.drawable.ic_dex, R.drawable.ic_system};
    static final int[] COLORS = {0xFF4C7FB8, 0xFF5B6FC0, 0xFF5A9673, 0xFF7C8F3F, 0xFFB26F4B, 0xFF8B6AAE, 0xFF4A939A, 0xFFC97634, 0xFF6F7884};
    private static final int ASK_BLUETOOTH = 1;
    private static final String[] CURVES = {"Gelijkmatig", "Normaal", "Precies"};
    private static final String[] STRENGTHS = {"Uit", "Zacht", "Normaal", "Sterk"};
    private static final String[] THEMES = {"Donker", "Licht", "Zoals je toestel"};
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
            p.check(t("Altijd openen bij Samsung DeX"), !auto ? t("Open zelf, of druk op de Xbox-knop")
                    : on ? t("VISTRYX TV start vanzelf met DeX") : t("Werkt pas als de dienst van VISTRYX TV aanstaat"), auto, new Runnable() {
                @Override public void run() { store.auto(!auto); dex(a.panelFocus()); }
            });
            final boolean tablet = store.autoInternal();
            if (auto) p.check(t("Ook op het scherm van je toestel"), tablet ? t("Ook als DeX zonder tv draait") : t("Enkel als DeX op de tv staat"), tablet, new Runnable() {
                @Override public void run() { store.autoInternal(!tablet); dex(a.panelFocus()); }
            });
            p.item(t("Dienst van VISTRYX TV"), on ? t("Staat aan") : t("Staat uit, kies om aan te zetten"), new Runnable() {
                @Override public void run() { service(toDex(a.panelFocus())); }
            });
        }
        if (Can.asksLayers()) p.item(t("Weergeven over andere apps"), Can.layers(a) ? t("Toegestaan") : t("Nodig voor de muispijl en meldingen in andere apps"), new Runnable() {
            @Override public void run() { if (!a.start(SetupActivity.layers(a), false)) a.start(new Intent(Settings.ACTION_SETTINGS), true); }
        });
        p.item(t("Taakbalk van DeX"), t("Verbergen of tonen in apps"), new Runnable() {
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
        TvActivity.Panel p = a.panel(on ? t("De dienst van VISTRYX TV staat aan") : t("De dienst van VISTRYX TV staat uit"), back);
        p.note(on ? t("Alles is in orde.") : t("Dat gebeurt na elke update. Zonder de dienst opent VISTRYX TV niet vanzelf en werkt de Xbox-knop niet in andere apps. Volg deze stappen in volgorde:"));
        int now = on ? 0 : a.serviceSteps(p);
        p.item(on ? t("Klaar") : t("Later"), new Runnable() {
            @Override public void run() { if (back == null) a.closeOverlay(); else back.run(); }
        });
        p.show(now);
        page = new Runnable() { @Override public void run() { service(back); } };
    }

    /** Enkel Samsung kan de taakbalk regelen, dus leggen we de weg uit en openen we hun instellingen. */
    private void taskbar(final Runnable back, int focus) {
        TvActivity.Panel p = a.panel(t("Taakbalk van DeX"), back);
        p.note(t("Samsung laat andere apps de taakbalk niet zelf aan- of uitzetten. Je regelt het één keer bij Samsung, en dan geldt het voor alle apps."));
        if (Can.newDex()) {
            p.note(t("Kies Verbonden apparaten (Connected devices), dan Samsung DeX en Connected display, en zet onderaan Auto hide taskbar (Taakbalk automatisch verbergen) aan of uit."));
            p.note(t("Zie je die keuze niet? Ze bestaat pas vanaf One UI 8.5, dus werk je toestel dan eerst bij."));
        } else {
            p.note(t("Kies links bovenaan Samsung DeX, dan Taskbar, en zet Auto hide taskbar (Taakbalk automatisch verbergen) aan of uit."));
            p.note(t("Die keuze staat er alleen terwijl DeX draait, dus open ze hier en niet op je toestel zelf. Er bestaat ook een Taskbar bij Display, maar die is van het toestel zelf."));
        }
        p.item(t("Instellingen openen"), Can.newDex() ? t("Samsung DeX > Connected display > Auto hide taskbar") : t("Samsung DeX > Taskbar > Auto hide taskbar"), new Runnable() {
            @Override public void run() {
                a.start(Dex.settings(), true);
            }
        });
        p.note("");
        p.note(t("De titelbalk bovenaan is van DeX. Die verdwijnt alleen als een app zelf volledig scherm vraagt, zoals bij het afspelen van een video."));
        p.show(focus);
        page = new Runnable() { @Override public void run() { taskbar(back, a.panelFocus()); } };
    }

    // ---------------------------------------------------------------- netwerk

    private String network() {
        // De simulatie vraagt geen enkele toestemming, en zonder weigert Android deze vraag met een crash.
        if (Can.sim) return t("Verbonden via ") + t("wifi");
        ConnectivityManager m = a.getSystemService(ConnectivityManager.class);
        Network n = m.getActiveNetwork();
        NetworkCapabilities c = n == null ? null : m.getNetworkCapabilities(n);
        if (c == null) return t("Niet verbonden");
        String via = c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? t("wifi")
                : c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? t("netwerkkabel")
                : c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? t("mobiel netwerk") : t("ander netwerk");
        if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return t("Verbonden via ") + via + t(", geen internet");
        return t("Verbonden via ") + via;
    }

    private void wifi(int focus) {
        TvActivity.Panel p = top(NETWORK);
        p.note(network());
        p.item(t("Wifi-netwerk kiezen"), t("Opent het wifi-scherm van Android"), android(Settings.ACTION_WIFI_SETTINGS));
        if (Can.sdk >= 29) p.item(t("Internetverbindingen"), t("Alles in één overzicht"), android("android.settings.panel.action.INTERNET_CONNECTIVITY"));
        p.item(t("Meer netwerkinstellingen"), t("Vliegtuigstand, VPN en meer"), android(Settings.ACTION_WIRELESS_SETTINGS));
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
            p.item(t("Apparaten koppelen"), t("Opent het bluetooth-scherm van Android"), android(Settings.ACTION_BLUETOOTH_SETTINGS));
        } else if (!bt.allowed()) {
            p.item(t("Apparaten zoeken en koppelen"), Can.sdk >= 31 ? t("Android vraagt eerst je toestemming") : t("Android vraagt eerst je locatie, want daar hoort bluetooth zoeken hier bij"), new Runnable() {
                @Override public void run() { if (Can.sim) a.say(t("Simulatie: hier opent {0}", t("een scherm van Android"))); else a.requestPermissions(Bt.PERMISSIONS, ASK_BLUETOOTH); }
            });
        } else if (bt.locationOff()) {
            p.item(t("Zet eerst locatie aan"), t("Zonder locatie vindt Android op dit toestel geen bluetooth-apparaten"), android(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
        } else if (!bt.on()) {
            p.item(t("Bluetooth aanzetten"), t("Nu uit"), new Runnable() {
                @Override public void run() { a.start(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), true); }
            });
        } else {
            boolean busy = bt.searching();
            p.item(busy ? t("Zoeken…") : t("Nieuw apparaat zoeken"), bt.result != null ? bt.result
                    : t("Zet je controller, muis of toetsenbord in koppelstand"), new Runnable() {
                @Override public void run() { bt.search(); bluetooth(-1); }
            });
            for (final BluetoothDevice d : new ArrayList<BluetoothDevice>(bt.found)) {
                p.item(bt.name(d), d.getAddress().equals(bt.busyWith) ? t("Koppelen…") : t("Nieuw, kies om te koppelen"), new Runnable() {
                    @Override public void run() { bt.pair(d); bluetooth(-1); }
                });
            }
            for (BluetoothDevice d : bt.paired()) {
                p.item(bt.name(d), t("Gekoppeld, beheren in Android"), android(Settings.ACTION_BLUETOOTH_SETTINGS));
            }
        }
        p.item(t("Bluetooth-scherm van Android"), t("Uitzetten, verbinden of vergeten"), android(Settings.ACTION_BLUETOOTH_SETTINGS));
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
            String s = d.getName() + t(" verbonden");
            if (Build.VERSION.SDK_INT >= 31) {
                BatteryState b = d.getBatteryState();
                if (b.isPresent() && b.getCapacity() >= 0) s += t(", batterij ") + Math.round(b.getCapacity() * 100) + "%";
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
        if (pads.isEmpty()) p.note(t("Nog geen controller verbonden"));
        final boolean kb = store.padKeyboard();
        p.item(t("Knoppen"), t(Buttons.NAMES[preset()]), new Runnable() { @Override public void run() { buttons(-1); } });
        p.item(t("Joystick en muis"), store.joystickMouse() ? t("Joystick als muis") : t("Joystick als pijltjes"), new Runnable() {
            @Override public void run() { sticks(0); }
        });
        p.item(t("Dode zone"), t("Links ") + store.deadZone(false) + t("%, rechts ") + store.deadZone(true) + "%", new Runnable() {
            @Override public void run() { deadZones(0); }
        });
        p.item(t("Trillen"), t(STRENGTHS[store.rumbleStrength()]), new Runnable() { @Override public void run() { rumble(0); } });
        p.check(t("Schermtoetsenbord"), t("Opent als je met de controller een tekstveld kiest"), kb, new Runnable() {
            @Override public void run() { store.padKeyboard(!kb); controller(4); }
        });
        p.item(t("Controller koppelen"), t("Via bluetooth"), new Runnable() { @Override public void run() { bluetooth(0); } });
        if (SetupActivity.hasService(a)) p.item(t("Dienst voor andere apps"), SetupActivity.serviceOn(a) ? t("Staat aan") : t("Staat uit, kies om aan te zetten"), new Runnable() {
            @Override public void run() { service(toController(a.panelFocus())); }
        });
        p.item(t("Alles van de controller herstellen"), t("Terug naar de beginwaarden"), new Runnable() {
            @Override public void run() {
                store.resetController();
                a.hideCursor();
                a.buttonsChanged();
                a.say(t("De controllerinstellingen zijn hersteld"));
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
        TvActivity.Panel p = a.panel(t("Knoppen"), toController(0));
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
        p.note(t("De Xbox-knop opent altijd VISTRYX TV, en het pijltjeskruis blijft pijltjes. In games houden alle knoppen hun gewone "
                + "werking.\n\nVastgelopen? Hou View en Menu samen 3 seconden ingedrukt voor de standaardindeling."));
        p.show(focus);
        page = new Runnable() { @Override public void run() { buttons(a.panelFocus()); } };
    }

    private void custom(int focus) {
        TvActivity.Panel p = a.panel(t("Eigen indeling"), new Runnable() { @Override public void run() { buttons(Buttons.CUSTOM); } });
        Buttons b = Buttons.of(store);
        for (int i = 0; i < Buttons.CODES.length; i++) {
            final int n = i;
            p.item(t(Buttons.LABELS[i]), t(Buttons.ACTIONS[b.at(i)]), new Runnable() { @Override public void run() { assign(n); } });
        }
        p.item(t("Herbeginnen"), t("Alle knoppen weer zoals standaard"), new Runnable() {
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
                        a.say(t("Zet \"Openen\" en \"Terug\" eerst op een andere knop, anders kan je niet meer verder."));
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
        TvActivity.Panel p = a.panel(t("Joystick en muis"), toController(1));
        final boolean stick = store.joystickMouse(), swap = store.sticksSwapped(), inv = store.scrollInverted();
        if (!Can.stick()) p.note(t("Op dit toestel werkt dit enkel in VISTRYX TV zelf. In andere apps kan het pas vanaf Android 14."));
        p.check(t("Joystick als muis"), t("Uit: de joystick werkt als pijltjes"), stick, new Runnable() {
            @Override public void run() {
                store.joystickMouse(!stick);
                if (stick) a.hideCursor();
                DexHomeService.refresh();
                sticks(0);
            }
        });
        slider(p, t("Gevoeligheid"), store.pointerSpeed() + "", t("Hoe snel de muis beweegt"), store.pointerSpeed(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.pointerSpeed(v); DexHomeService.refresh(); sticks(1); }
        });
        slider(p, t("Versnelling"), t(CURVES[store.pointerCurve()]), t("Hoe de muis reageert op een kleine duw"), store.pointerCurve(), 0, 2, 1, new Choice() {
            @Override public void set(int v) { store.pointerCurve(v); DexHomeService.refresh(); sticks(2); }
        });
        slider(p, t("Scrolsnelheid"), store.scrollSpeed() + "", t("Met de andere joystick"), store.scrollSpeed(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.scrollSpeed(v); DexHomeService.refresh(); sticks(3); }
        });
        p.check(t("Scrollen omkeren"), null, inv, new Runnable() {
            @Override public void run() { store.scrollInverted(!inv); DexHomeService.refresh(); sticks(4); }
        });
        p.check(t("Joysticks omwisselen"), t("Rechts bewegen, links scrollen"), swap, new Runnable() {
            @Override public void run() { store.sticksSwapped(!swap); DexHomeService.refresh(); sticks(5); }
        });
        p.show(focus);
        page = new Runnable() { @Override public void run() { sticks(a.panelFocus()); } };
    }

    private void deadZones(int focus) {
        TvActivity.Panel p = a.panel(t("Dode zone"), toController(2));
        p.note(t("Hoe ver je de joystick moet duwen voor er iets gebeurt. Beweegt de muis of de selectie vanzelf? Zet ze hoger. "
                + "Reageert ze te laat? Zet ze lager."));
        for (int i = 0; i < 2; i++) {
            final boolean right = i == 1;
            final int n = i;
            slider(p, right ? t("Rechterstick") : t("Linkerstick"), store.deadZone(right) + "%", null, store.deadZone(right), 4, 60, 2, new Choice() {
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
        live.setText(t("Uitwijking nu: links ") + stickL + t("%, rechts ") + stickR + t("%\nLaat de joysticks los om te zien hoeveel ze uit zichzelf afwijken."));
    }

    private void rumble(int focus) {
        TvActivity.Panel p = a.panel(t("Trillen"), toController(3));
        slider(p, t("Sterkte"), t(STRENGTHS[store.rumbleStrength()]), t("Enkel de controller trilt, niet je toestel"), store.rumbleStrength(), 0, 3, 1, new Choice() {
            @Override public void set(int v) {
                store.rumbleStrength(v);
                if (v == 0) Rumble.stop(); else Rumble.test(store);
                rumble(0);
            }
        });
        int[] kinds = {Rumble.CLICK, Rumble.TYPE, Rumble.INTRO, Rumble.MOVE};
        String[] names = {t("Bij klikken"), t("Bij typen"), t("Bij de opstartanimatie"), t("Bij bewegen")};
        String[] about = {null, t("Op het schermtoetsenbord en bij zoeken"), t("Mee met de bas van het geluid"), t("Een tikje telkens je van tegel wisselt")};
        for (int i = 0; i < kinds.length; i++) {
            final int kind = kinds[i], at = i + 1;
            final boolean on = store.rumble(kind);
            p.check(names[i], about[i], on, new Runnable() {
                @Override public void run() { store.rumble(kind, !on); rumble(at); }
            });
        }
        p.item(t("Nu testen"), t("Laat de controller even trillen"), new Runnable() {
            @Override public void run() {
                if (store.rumbleStrength() == 0) a.say(t("Trillen staat uit. Zet eerst de sterkte hoger."));
                else if (!Rumble.available()) a.say(t("Android ziet geen controller die kan trillen. Probeer hem eens met een USB-kabel."));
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
        p.check(t("Gsm als afstandsbediening"), t("Met de app VISTRYX TV Remote, op dezelfde wifi"), on, new Runnable() {
            @Override public void run() { store.remote(!on); DexHomeService.refresh(); phone(0); }
        });
        final Remote r = DexHomeService.remote();
        String address = r == null ? null : r.address();
        if (on && !SetupActivity.serviceOn(a)) {
            p.item(t("Dienst van VISTRYX TV"), t("Staat uit, kies om aan te zetten"), new Runnable() {
                @Override public void run() { service(new Runnable() { @Override public void run() { phone(0); } }); }
            });
        } else if (on && Can.sim) {
            p.note(t("Open de app VISTRYX TV Remote op je gsm en kies \"") + Can.simName + t("\". De eerste keer verschijnt hier een pincode.\n\n"
                    + "Vindt je gsm dit toestel niet? Geef daar dan zelf dit adres in: ") + "192.168.0.25");
        } else if (on && r == null) {
            p.note(DexHomeService.remoteError() != null ? DexHomeService.remoteError() : t("De afstandsbediening werkt zodra DeX actief is."));
        } else if (on && address == null) {
            p.note(t("Je toestel met DeX zit niet op wifi. Verbind het met hetzelfde netwerk als je gsm."));
        } else if (on) {
            p.note(t("Open de app VISTRYX TV Remote op je gsm en kies \"") + r.name() + t("\". De eerste keer verschijnt hier een pincode.\n\n"
                    + "Vindt je gsm dit toestel niet? Geef daar dan zelf dit adres in: ") + address);
        }
        for (final String[] f : store.phones()) {
            p.item(f[2], r != null && r.connected(f[0]) ? t("Verbonden, kies om te vergeten") : t("Gekoppeld, kies om te vergeten"), new Runnable() {
                @Override public void run() { forget(f); }
            });
        }
        p.show(focus);
        page = new Runnable() { @Override public void run() { phone(a.panelFocus()); } };
        final Runnable mine = page;
        Remote.listener = new Runnable() { @Override public void run() { if (page == mine) mine.run(); } };
    }

    private void forget(final String[] f) {
        TvActivity.Panel p = a.panel(t("{0} vergeten?", f[2]), new Runnable() { @Override public void run() { phone(0); } });
        p.note(t("Deze gsm kan VISTRYX TV dan pas weer bedienen na een nieuwe pincode."));
        p.item(t("Vergeten"), new Runnable() {
            @Override public void run() {
                Remote r = DexHomeService.remote();
                if (r != null) r.forget(f[0]); else store.removePhone(f[0]);
                phone(0);
            }
        });
        p.item(t("Annuleren"), new Runnable() { @Override public void run() { phone(0); } });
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
            p.note(t("Regel het volume met de afstandsbediening van je tv."));
        } else {
            p.item(t("Volume  ◀ ") + volume() + "% ▶", t("Links en rechts om aan te passen"), new Runnable() {
                @Override public void run() { change(m, 1); }
            }).adjust = new TvActivity.Adjust() { @Override public void by(int d) { change(m, d); } };
            final boolean mute = m.isStreamMute(AudioManager.STREAM_MUSIC);
            p.check(t("Dempen"), null, mute, new Runnable() {
                @Override public void run() {
                    m.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, 0);
                    sound(1);
                }
            });
        }
        final int intro = store.intro();
        p.item(t("Opstartanimatie"), intro == 2 ? t("Met geluid") : intro == 1 ? t("Zonder geluid") : t("Uit"), new Runnable() {
            @Override public void run() { store.intro((intro + 2) % 3); sound(a.panelFocus()); }
        });
        if (!Ambient.kinds(a).isEmpty()) {
            Ambient.Kind k = Ambient.chosen(a, store);
            p.item(t("Achtergrondgeluid"), k == null ? t("Uit") : t(k.name), new Runnable() {
                @Override public void run() { ambient(-1, a.panelFocus()); }
            });
        }
        final List<Ambient.Kind> styles = Sounds.styles(a);
        if (!styles.isEmpty()) {
            String name = t("Uit");
            for (Ambient.Kind k : styles) if (k.file.equals(store.sounds())) name = t(k.name);
            p.item(t("Geluidseffecten"), name, new Runnable() { @Override public void run() { effects(-1, a.panelFocus()); } });
        }
        final boolean music = store.musicPlayer();
        p.check(t("Muziekspeler op het startscherm"), t("Verschijnt zodra er muziek speelt"), music, new Runnable() {
            @Override public void run() { int at = a.panelFocus(); store.musicPlayer(!music); a.followMusic(true); a.changed(); sound(at); }
        });
        if (music) p.item(t("Titel en hoes van de muziek"), MusicAccess.granted(a) ? t("Aan") : t("Uit. Hiervoor is een toestemming nodig"), new Runnable() {
            @Override public void run() { musicTitles(a.panelFocus()); }
        });
        p.item(t("Meer geluidsinstellingen"), t("Opent Android"), android(Settings.ACTION_SOUND_SETTINGS));
        p.show(focus);
    }

    /** Uitleg voor je naar Android gaat: daar klinkt de toestemming veel ruimer dan wat we ermee doen. */
    private void musicTitles(final int from) {
        TvActivity.Panel p = a.panel(t("Titel en hoes van de muziek"), new Runnable() { @Override public void run() { sound(from); } });
        p.note(t("Android geeft de titel, de artiest en de hoes enkel aan apps met toegang tot meldingen. VISTRYX TV gebruikt die toegang alleen voor de muziekspeler, leest je meldingen niet en bewaart of verstuurt niets.\n\nZonder die toegang werken de knoppen van de speler ook."));
        p.item(MusicAccess.granted(a) ? t("Toegang uitzetten in Android") : t("Toegang geven in Android"), t("Zet VISTRYX TV Test aan of uit bij toegang tot meldingen"), new Runnable() {
            @Override public void run() {
                if (!a.start(MusicAccess.page(a, true), false) && !a.start(MusicAccess.page(a, false), false)) a.start(new Intent(Settings.ACTION_SETTINGS), true);
            }
        });
        p.show(0);
        page = null;
    }

    /** Kies je een geluid, dan hoor je het meteen. */
    private void ambient(int focus, final int from) {
        TvActivity.Panel p = a.panel(t("Achtergrondgeluid"), new Runnable() { @Override public void run() { sound(from); } });
        p.note(t("Speelt zolang VISTRYX TV vooraan staat. Open je een app of speelt er al muziek, dan stopt het vanzelf."));
        List<Ambient.Kind> kinds = Ambient.kinds(a);
        Ambient.Kind now = Ambient.chosen(a, store);
        for (int i = -1; i < kinds.size(); i++) {
            Ambient.Kind k = i < 0 ? null : kinds.get(i);
            final String file = k == null ? "" : k.file;
            final int at = i + 1;
            boolean on = file.equals(now == null ? "" : now.file);
            if (on && focus < 0) focus = at;
            p.item((k == null ? t("Uit") : t(k.name)) + (on ? "  ✓" : ""), k == null ? null : t(k.about), new Runnable() {
                @Override public void run() { store.ambient(file); a.move(); ambient(at, from); }
            });
        }
        final int last = kinds.size() + 1;
        slider(p, t("Sterkte"), store.ambientStrength() + "", t("Naast het gewone volume"), store.ambientStrength(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.ambientStrength(v); a.move(); ambient(last, from); }
        });
        p.show(focus);
        page = null;
    }

    /** Kies je een stijl, dan kan je ze eerst beluisteren. */
    private void effects(int focus, final int from) {
        TvActivity.Panel p = a.panel(t("Geluidseffecten"), new Runnable() { @Override public void run() { sound(from); } });
        p.note(t("Klinken in VISTRYX TV als je bladert, iets opent of teruggaat, ook met je gsm. Kies een stijl om ze te testen."));
        final List<Ambient.Kind> styles = Sounds.styles(a);
        if (focus < 0) {
            focus = 0;
            for (int i = 0; i < styles.size(); i++) if (styles.get(i).file.equals(store.sounds())) focus = i + 1;
        }
        p.item(t("Uit") + (store.sounds().isEmpty() ? "  ✓" : ""), null, new Runnable() {
            @Override public void run() { store.sounds(""); effects(0, from); }
        });
        for (int i = 0; i < styles.size(); i++) {
            final Ambient.Kind k = styles.get(i);
            final int at = i + 1;
            p.item(t(k.name) + (k.file.equals(store.sounds()) ? "  ✓" : ""), t(k.about), new Runnable() {
                @Override public void run() { effect(k, at, 0, from); }
            });
        }
        slider(p, t("Sterkte"), store.soundsStrength() + "", t("Naast het gewone volume"), store.soundsStrength(), 1, 10, 1, new Choice() {
            @Override public void set(int v) { store.soundsStrength(v); effects(styles.size() + 1, from); }
        });
        p.show(focus);
        page = null;
    }

    private static final int[] EFFECTS = {Sounds.MOVE, Sounds.OPEN, Sounds.BACK, Sounds.HOME, Sounds.END, Sounds.TYPE};
    private static final String[] EFFECT_NAMES = {"Ander blok", "Openen of kiezen", "Terug", "Naar het startscherm", "Einde van de rij", "Letter typen"};

    private void effect(final Ambient.Kind k, final int at, int focus, final int from) {
        TvActivity.Panel p = a.panel(t(k.name), new Runnable() { @Override public void run() { Sounds.stopTest(); effects(at, from); } });
        p.note(t("Druk op een geluid om het te horen."));
        final boolean on = k.file.equals(store.sounds());
        p.item(on ? t("Deze stijl staat aan  ✓") : t("Deze stijl gebruiken"), null, new Runnable() {
            @Override public void run() {
                store.sounds(k.file);
                Sounds.prepare(a, store);
                effect(k, at, 0, from);
                Sounds.test(k.file, Sounds.OPEN);
            }
        });
        p.item(t("Alles beluisteren"), null, new Runnable() { @Override public void run() { Sounds.test(k.file, EFFECTS); } });
        for (int i = 0; i < EFFECTS.length; i++) {
            final int kind = EFFECTS[i];
            p.item(t(EFFECT_NAMES[i]), null, new Runnable() { @Override public void run() { Sounds.test(k.file, kind); } });
        }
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
        p.item(t("Thema van de menu's"), t(THEMES[theme]), new Runnable() {
            @Override public void run() { store.theme((theme + 1) % 3); look(0); }
        });
        p.item(t("Achtergrond"), Background.name(store.background()), new Runnable() { @Override public void run() { backgrounds(-1); } });
        final boolean live = store.liveBackground();
        p.check(t("Bewegende achtergronden"), live ? t("Pauzeert bij batterijbesparing") : t("Alles staat stil"), live, new Runnable() {
            @Override public void run() { store.liveBackground(!live); a.move(); look(2); }
        });
        final boolean rotate = store.rotate();
        p.check(t("Achtergronden afwisselen"), rotate ? null : t("Kies zelf om de hoeveel tijd"), rotate, new Runnable() {
            @Override public void run() { store.rotate(!rotate); a.rotate(true); look(3); }
        });
        if (rotate) p.slide(t("Wisselen om de"), store.rotateMinutes(), 1, 60, 5, new TvActivity.Slide() {
            @Override public String text(int v) { return v == 1 ? t("1 minuut") : v + t(" minuten"); }
            @Override public void set(int v) { store.rotateMinutes(v); a.rotate(false); }
        });
        final boolean rest = store.rest();
        p.check(t("Rustscherm"), t("Na 1 minuut enkel de achtergrond en de tijd"), rest, new Runnable() {
            @Override public void run() { int at = a.panelFocus(); store.rest(!rest); a.watch(); look(at); }
        });
        p.item(t("Tegels van je apps"), t(TILES[store.tiles() - 1]), new Runnable() {
            @Override public void run() { tileRow = a.panelFocus(); examples.clear(); tiles(store.tiles()); }
        });
        p.item(t("Beeldrand"), edge == 0 ? t("Geen") : edge + t("%, voor tv's die de randen afsnijden"), new Runnable() {
            @Override public void run() {
                int next = 0, at = a.panelFocus();
                for (int s : EDGES) if (s > edge) { next = s; break; }
                store.overscan(next);
                a.build();
                look(at);
            }
        });
        p.item(t("Beeldscherm van Android"), t("Resolutie, lettergrootte en meer"), android(Settings.ACTION_DISPLAY_SETTINGS));
        p.show(focus);
    }

    // In de volgorde van App.FLOW en App.ICON.
    private static final String[] TILES = {"A: Doorlopend", "B: Icoon op kleur"};
    private int tileRow;
    /** De voorbeelden per soort, opnieuw gemaakt telkens je de pagina opent. */
    private final java.util.Map<Integer, Bitmap> examples = new java.util.HashMap<Integer, Bitmap>();

    /** Elke soort met een voorbeeld van je eigen apps. */
    private void tiles(int focus) {
        TvActivity.Panel p = a.panel(t("Tegels van je apps"), new Runnable() { @Override public void run() { look(tileRow); } });
        p.note(t("De voorbeelden tonen je eigen apps. A en B maakt VISTRYX TV zelf uit het icoon van elke app. "
                + "Past een icoon niet bij A, dan krijgt die app een tegel zoals in B. Je gsm toont dezelfde tegels."));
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
        TvActivity.Panel p = a.panel(t("Kies je achtergrond"), new Runnable() { @Override public void run() { look(1); } });
        final boolean live = store.liveBackground();
        int cur = store.background();
        for (int i = 0; i < Background.IMAGES.length; i++) {
            final int n = i + 1;
            if (n == cur && focus < 0) focus = i;
            preview(p.picture(null, Background.name(n) + (live && Background.moves(a, n) ? t(" · beweegt") : "") + (n == cur ? "  ✓" : ""), new Runnable() {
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
        return String.format(dimattie123.vistryx.link.Taal.locale(), "%.1f GB", s.getAvailableBytes() / 1e9) + t(" vrij");
    }

    private void apps(int focus) {
        TvActivity.Panel p = top(APPS);
        int n = hiddenApps();
        p.item(t("Apps tonen of verbergen"), n == 0 ? t("Alles is zichtbaar") : n == 1 ? t("1 app verborgen") : n + t(" apps verborgen"), new Runnable() {
            @Override public void run() { visibility(0); }
        });
        int m = 0;
        if (a.apps() != null) for (App x : a.apps()) if (store.kind(x) == App.MEDIA) m++;
        p.item(t("Streaming en muziek"), m == 1 ? t("1 app") : m + t(" apps"), new Runnable() { @Override public void run() { media(0); } });
        int tv = tvApps().size();
        p.item(t("Tv-schermen van apps"), tv == 0 ? t("Geen app met een apart tv-scherm") : tv == 1 ? t("1 app") : tv + t(" apps"), new Runnable() {
            @Override public void run() { tvScreens(0); }
        });
        final boolean row = store.openRow();
        p.check(t("Rij \"Nog open\" tonen"), t("Het groene bolletje op open apps blijft altijd"), row, new Runnable() {
            @Override public void run() { int at = a.panelFocus(); store.openRow(!row); a.changed(); apps(at); }
        });
        p.item(t("Alle apps beheren"), t("Opent Android"), android(Settings.ACTION_APPLICATION_SETTINGS));
        p.item(t("Opslag"), storage(), android(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));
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
        TvActivity.Panel p = a.panel(t("Apps tonen of verbergen"), new Runnable() { @Override public void run() { apps(0); } });
        p.note(t("Met een vinkje staat de app op het startscherm. Een verborgen app vind je nog altijd met zoeken."));
        if (a.apps() == null) p.note(t("Apps laden…"));
        final List<String> hidden = store.list(Store.HIDDEN);
        p.item(t("Alles tonen"), new Runnable() {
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
        TvActivity.Panel p = a.panel(t("Streaming en muziek"), new Runnable() { @Override public void run() { apps(1); } });
        p.note(t("Met een vinkje hoort de app bij de rij Streaming en muziek. Apps die al bij Jouw apps staan, zie je alleen daar."));
        if (a.apps() == null) p.note(t("Apps laden…"));
        p.item(t("Automatisch kiezen"), t("Vergeet je eigen keuzes"), new Runnable() {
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
        TvActivity.Panel p = a.panel(t("Tv-schermen van apps"), new Runnable() { @Override public void run() { apps(2); } });
        List<App> all = tvApps();
        if (a.apps() == null) p.note(t("Apps laden…"));
        else if (all.isEmpty()) p.note(t("Geen van je apps brengt een apart tv-scherm mee. Installeer je er later een, dan verschijnt ze hier vanzelf."));
        else p.note(t("Deze apps brengen een apart tv-scherm mee. Met een vinkje opent VISTRYX TV dat scherm, zonder vinkje het gewone."));
        p.note(t("Sommige apps kiezen zelf hun scherm en hebben daar een eigen instelling voor. Bij VLC heet die Android TV interface."));
        for (final App x : all) p.app(x, store.tvScreen(x.component.getPackageName()), new TvActivity.Flip() {
            @Override public void set(boolean on) { store.tvScreen(x.component.getPackageName(), on); }
        });
        // Zonder iets om te kiezen zou de focus naar het startscherm achter dit venster springen.
        if (all.isEmpty()) p.item(t("Terug"), new Runnable() { @Override public void run() { apps(2); } });
        p.show(focus);
        page = new Runnable() { @Override public void run() { tvScreens(a.panelFocus()); } };
    }

    /** Enkel de taal van VISTRYX TV en VISTRYX TV Remote, nooit die van de tablet of de gsm. */
    private void language(int focus) {
        TvActivity.Panel p = a.panel(t("Taal van de app"), new Runnable() { @Override public void run() { system(1); } });
        p.note(t("Geldt voor VISTRYX TV en voor VISTRYX TV Remote op je gsm. De taal van je toestellen zelf verandert niet."));
        for (int i = 0; i < dimattie123.vistryx.link.Taal.CODES.length; i++) {
            final int n = i;
            p.item(dimattie123.vistryx.link.Taal.NAMES[i] + (i == dimattie123.vistryx.link.Taal.index() ? "  ✓" : ""), new Runnable() {
                @Override public void run() {
                    dimattie123.vistryx.link.Taal.set(a, dimattie123.vistryx.link.Taal.CODES[n]);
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
        p.item(t("Fysiek toetsenbord"), t("Kies hier Belgisch voor AZERTY"), android(Settings.ACTION_HARD_KEYBOARD_SETTINGS));
        p.item(t("Taal van de app"), dimattie123.vistryx.link.Taal.NAMES[dimattie123.vistryx.link.Taal.index()], new Runnable() {
            @Override public void run() { language(dimattie123.vistryx.link.Taal.index()); }
        });
        p.item(t("Taal van je toestel"), Locale.getDefault().getDisplayName(dimattie123.vistryx.link.Taal.locale()), android(Settings.ACTION_LOCALE_SETTINGS));
        p.item(t("Datum en tijd"), null, android(Settings.ACTION_DATE_SETTINGS));
        p.item(t("Toegankelijkheid"), null, android(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        p.item(t("Software-update en info"), t("Android ") + Can.android() + ", " + Can.model(), android(Settings.ACTION_DEVICE_INFO_SETTINGS));
        p.item(t("Over VISTRYX TV"), t("Rechten, licenties en rapport"), new Runnable() { @Override public void run() { about(0); } });
        p.item(t("Alle instellingen van Android"), null, android(Settings.ACTION_SETTINGS));
        p.show(focus);
    }

    private Runnable toAbout(final int focus) {
        return new Runnable() { @Override public void run() { about(focus); } };
    }

    private void about(int focus) {
        TvActivity.Panel p = a.panel(t("Over VISTRYX TV"), new Runnable() { @Override public void run() { system(6); } });
        p.note(About.test());
        p.note(About.disclaimer());
        p.item(t("Wat VISTRYX TV mag, en waarom"), new Runnable() { @Override public void run() { rights(toAbout(0)); } });
        p.item(t("Wat werkt op dit toestel"), t("Android ") + Can.android() + ", " + Can.model(), new Runnable() { @Override public void run() { works(); } });
        p.item(t("Licenties"), t("Wat van anderen is"), new Runnable() { @Override public void run() { licences(); } });
        p.item(t("Rapport over dit toestel"), t("Werkt er iets niet? Stuur dit dan mee"), new Runnable() {
            @Override public void run() { a.start(new Intent(a, Report.class), true); }
        });
        p.show(focus);
        page = null;
    }

    /** Welke rechten VISTRYX TV vraagt. */
    void rights(final Runnable back) {
        TvActivity.Panel p = a.panel(t("Wat VISTRYX TV mag, en waarom"), back);
        for (String s : About.rights()) p.note(s);
        p.item(t("Terug"), back);
        p.show(0);
        page = null;
    }

    /** Elke functie, en hoe ze hier werkt. */
    private void works() {
        TvActivity.Panel p = a.panel(t("Wat werkt op dit toestel"), toAbout(1));
        p.note(t("✓ werkt gewoon   ~ werkt anders   ✕ kan hier niet\nDit volgt uit de regels van Android en Samsung. Of het bij jou echt zo is, blijkt pas op het toestel zelf."));
        for (final Can.Item i : Can.list())
            p.item((i.state == Can.FULL ? "✓  " : i.state == Can.OTHER ? "~  " : "✕  ") + i.name, i.how, new Runnable() { @Override public void run() { } });
        p.show(0);
        page = null;
    }

    private void licences() {
        TvActivity.Panel p = a.panel(t("Licenties"), toAbout(2));
        // Elk stuk is te kiezen, zodat je er met de pijltjes door bladert en bovenaan begint.
        Runnable none = new Runnable() { @Override public void run() { } };
        for (String[] s : About.credits()) p.item(s[0].trim(), s[1], none);
        for (String s : About.licence(a).split("\n\n+")) p.item("", s.trim(), none);
        p.item(t("Terug"), toAbout(2));
        p.show(0);
        page = null;
    }
}
