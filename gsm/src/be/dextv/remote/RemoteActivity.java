// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.remote;

import static be.dextv.link.Taal.t;

import android.app.Activity;
import be.dextv.link.Video;
import android.os.Build;
import android.os.SystemClock;
import android.content.Intent;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import be.dextv.link.Link;
import java.util.LinkedHashMap;
import java.util.Map;

/** De afstandsbediening: een lijst met tablets, het ingeven van de pincode, en de knoppen. */
public final class RemoteActivity extends Activity {
    private static final int LIST = 0, PIN = 1, REMOTE = 2, SETTINGS = 3, HISTORY = 4, CHOOSE = 5;
    static final int KEYS = 0, MOUSE = 1, APPS = 2, SCREEN = 3;
    private static final int SLOW = 7000;
    /** De eerste versie van DeX TV die deze app begrijpt; aanpassen zodra Link of de opdrachten veranderen. */
    private static final String DEX_TV = "1.18", FAST_FROM = "1.20", SYNC_FROM = "1.22", OPEN_FROM = "1.23", CHOOSE_FROM = "1.24";
    /** Van de tegel: meteen naar de laatste tablet. */
    static final String OPEN = "be.dextv.remote.OPEN";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Tablets store;
    private Conn conn;
    private Finder finder;
    private final Map<String, Tablets.Tablet> found = new LinkedHashMap<String, Tablets.Tablet>();
    private Tablets.Tablet tablet;
    /** De nagebootste tv, of null als het echt is. */
    private Demo demo;

    private float dp;
    private int page = LIST, tab = KEYS, field;
    private boolean started, mirror, typing, waiting;
    private LinearLayout root, rows, content;
    private TextView status, tabletName, pinError, fieldHint;
    private EditText pinField, input;
    private TouchView picture;
    /** Wat de tv van het tekstvak al kreeg. */
    private String typed = "";
    private boolean clearing;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        dp = getResources().getDisplayMetrics().density;
        be.dextv.link.Taal.start(this);
        store = new Tablets(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        look();
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        setContentView(root);
        // Uit de lijst met recente apps komt dezelfde opdracht terug; die is dan al uitgevoerd.
        if (state == null && (getIntent().getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0) take(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        take(i);
    }

    // ---------------------------------------------------------------- delen naar tv en de tegel

    /** Een gedeelde YouTube-link die nog naar de tablet moet, of null. */
    private String link;
    private long linkAt;
    /** Kan deze tablet links openen? Vanaf DeX TV 1.23. */
    private boolean opens;
    /** Kan je bij deze tablet zelf apps kiezen? Vanaf DeX TV 1.24. */
    private boolean chooses;
    private static final int LINK_LIVES = 120000, ANSWER = 4000;

    private void take(Intent i) {
        boolean share = Intent.ACTION_SEND.equals(i.getAction());
        if (!share && !OPEN.equals(i.getAction())) return;
        if (share) {
            CharSequence t = i.getCharSequenceExtra(Intent.EXTRA_TEXT);
            String url = Video.find(t == null ? null : t.toString());
            if (url == null) { say(t("Je kan enkel een YouTube-link naar je tv sturen.")); return; }
            if (store.all().isEmpty()) { say(t("Koppel eerst je tablet, en deel de video dan opnieuw.")); return; }
            link = url;
            linkAt = SystemClock.elapsedRealtime();
        }
        if (store.all().isEmpty() || page == PIN) return;
        store.auto(true);
        if (demo != null) { demo = null; tablet = null; }
        if (page == SETTINGS || page == HISTORY) page = LIST;
        if (!started) return; // onStart verbindt
        if (conn == null) { open(tablet != null ? tablet : store.all().get(0)); return; }
        showRemote();
        watch();
        deliver();
    }

    /** Stuurt de link zodra de tablet er is; na twee minuten verwacht je dat niet meer. */
    private void deliver() {
        if (link != null && SystemClock.elapsedRealtime() - linkAt > LINK_LIVES) link = null;
        if (link == null || conn == null || !conn.up()) return;
        if (opens) {
            conn.send("open " + link);
            link = null;
        } else {
            handler.removeCallbacks(tooOld);
            handler.postDelayed(tooOld, ANSWER);
        }
    }

    private final Runnable tooOld = new Runnable() {
        @Override public void run() {
            if (link == null || opens || conn == null || !conn.up()) return;
            link = null;
            say(t("Delen naar tv vraagt DeX TV ") + OPEN_FROM + t(" op je tablet."));
        }
    };

    private void askTile() {
        if (Build.VERSION.SDK_INT < 33) { say(t("Veeg je snelle instellingen open, kies bewerken en sleep DeX TV Remote erbij.")); return; }
        getSystemService(android.app.StatusBarManager.class).requestAddTileService(new android.content.ComponentName(this, Tile.class), getString(R.string.app_name),
                android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_tile), getMainExecutor(), new java.util.function.Consumer<Integer>() {
            @Override public void accept(Integer r) {
                if (r == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) say(t("De tegel staat al in je snelle instellingen."));
                else if (r == android.app.StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED) say(t("De tegel staat nu in je snelle instellingen."));
                else if (r >= android.app.StatusBarManager.TILE_ADD_REQUEST_ERROR_MISMATCHED_PACKAGE) say(t("Dat lukte niet. Voeg de tegel zelf toe via bewerken in je snelle instellingen."));
            }
        });
    }

    private void look() {
        Tik.on = store.tik();
        int n = store.look();
        Look.set(n == Look.LIGHT || n == Look.PHONE && (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES);
        setTheme(Look.light ? R.style.AppLight : R.style.App); // voor de vensters met een vraag
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Look.bg));
        getWindow().setStatusBarColor(Look.bg);
        getWindow().setNavigationBarColor(Look.bg);
        bars();
    }

    /** Meteen terug naar de laatste tablet, ook na het sluiten van de app. */
    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (demo != null || page == SETTINGS || page == HISTORY) return; // blijft gewoon staan
        Tablets.Tablet last = store.all().isEmpty() ? null : store.all().get(0);
        if (tablet != null && tablet.secret != null) open(tablet);
        else if (tablet == null && last != null && store.auto()) open(last);
        else showList();
    }

    /** Buiten beeld houden we niets open; opnieuw verbinden duurt maar even. */
    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        drop();
        stopFinder();
    }

    private void drop() {
        if (conn != null) conn.stop();
        conn = null;
        handler.removeCallbacks(slow);
        waiting = updating = false;
    }

    private void stopFinder() {
        if (finder != null) finder.stop();
        finder = null;
    }

    // ---------------------------------------------------------------- verbinding

    private void open(Tablets.Tablet t) {
        stopFinder();
        drop();
        demo = null;
        if (tablet == null || !tablet.id.equals(t.id)) shortcuts = null;
        tablet = t;
        mirror = noFast = syncs = opens = chooses = langs = false;
        field = fast = 0;
        if (t.secret != null) showRemote(); else showPin();
        conn = new Conn(this, store, t, new Conn.Listener() {
            @Override public void connecting() {
                if (page != REMOTE) return;
                // Dit komt bij elke nieuwe poging; de uitleg moet na een tijd toch verschijnen, en dan blijven staan.
                if (waiting) return;
                waiting = true;
                handler.postDelayed(slow, SLOW);
                updateStatus(t("Verbinden met ") + tablet.name + "…");
            }
            @Override public void connected(Tablets.Tablet now) {
                handler.removeCallbacks(slow);
                waiting = false;
                tablet = now;
                store.auto(true);
                if (page != SETTINGS && page != HISTORY) {
                    if (page != REMOTE) showRemote();
                    tabletName.setText(now.name);
                    updateStatus(null);
                }
                watch();
                send("version " + code());
                deliver();
            }
            @Override public void pin(int left) {
                if (page != PIN) showPin();
                pinReady(left);
            }
            @Override public void unknown(Tablets.Tablet t) {
                conn = null;
                tablet = null;
                store.auto(false); // niet meteen opnieuw proberen
                showList();
                askAgain(t);
            }
            @Override public void failed(String why) {
                conn = null;
                tablet = null;
                showList();
                say(why);
            }
            @Override public void text(String s) { told(s); }
            @Override public void image(Bitmap b) { if (picture != null && film == null) picture.image(b); }
            @Override public void video(byte[] data) { Film f = film; if (f != null) f.add(data); }
            @Override public void app(String id, String name, Bitmap tile) {
                if (id.startsWith("?")) { thumb(id.substring(1), tile); return; }
                coming.add(new Shortcut(id, name, tile));
                if (coming.size() == expected) showApps();
            }
            @Override public void update(byte[] apk) {
                if (!updating) return; // enkel als je er zelf om vroeg
                updating = false;
                try { Updater.install(RemoteActivity.this, apk); updateResult(); }
                catch (java.io.IOException e) { say(t("Bijwerken lukte niet. Probeer het later opnieuw.")); }
                catch (RuntimeException e) { say(t("Je gsm hield de update tegen. Staat Auto Blocker nog aan?")); }
            }
        });
    }

    private final Runnable slow = new Runnable() {
        @Override public void run() {
            if (page == REMOTE) updateStatus(tablet.name + t(" antwoordt niet. Staat DeX aan, de afstandsbediening aan, en zit je gsm op dezelfde wifi? Ik blijf proberen."));
        }
    };

    private void told(String s) {
        if (s.startsWith("mirror ")) {
            mirror = s.endsWith("1");
            if (!mirror && tab == SCREEN) tab = KEYS;
            if (page == REMOTE) {
                showRemote();
                if (tab == SCREEN) watch();
            }
        } else if (s.startsWith("picture ")) {
            syncs = true;
            boolean m = s.charAt(8) == '1', f = s.charAt(10) == '1';
            if (store.wish() && (m != store.mirror() || f != store.fast())) sendPicture();
            else store.picture(m, f, false);
            if (page == SETTINGS) showSettings();
        } else if (s.startsWith("lang ") && java.util.Arrays.asList(be.dextv.link.Taal.CODES).contains(s.substring(5))) {
            language(s.substring(5));
        } else if (s.startsWith("field ")) {
            field = s.charAt(6) - '0';
            clearInput();
            updateField();
        } else if (s.startsWith("apps ")) {
            expected = Integer.parseInt(s.substring(5));
            coming.clear();
            if (expected == 0) showApps();
        } else if (s.startsWith("fast ")) {
            fast = s.charAt(5) - '0';
            noFast = false;
            if (page == REMOTE && tab == SCREEN) { showRemote(); watch(); }
            if (page == SETTINGS) showSettings();
        } else if (s.startsWith("size ")) {
            String[] f = s.split(" ");
            if (film != null) film.size(Integer.parseInt(f[1]), Integer.parseInt(f[2]));
        } else if (s.startsWith("nofast ")) {
            slowly(t("Vlot beeld lukt nu niet. ") + s.substring(7) + t(" Je ziet nu het gewone beeld."));
        } else if (s.startsWith("adb ")) {
            say(s.equals("adb ok") ? t("Gekoppeld. Het vlotte beeld start nu.") : s.substring(7));
        } else if (s.startsWith("newer ")) {
            offer(s.substring(6));
        } else if (s.equals("can open")) {
            opens = true;
            deliver();
        } else if (s.equals("can choose")) {
            chooses = true;
        } else if (s.startsWith("choice ")) {
            if (page == CHOOSE) fillChoice(s);
        } else if (s.equals("opened")) {
            say(t("De video opent op je tv."));
        } else if (s.equals("noapp")) {
            say(t("Die app kon niet openen op de tv."));
        } else if (s.startsWith("shot ") && picture != null) {
            picture.image(null);
            picture.hint(t("De tablet geeft nu geen beeld door.\nJe kan de knoppen wel gebruiken."));
        }
    }

    void send(String s) {
        if (demo != null) simulate(s);
        else if (conn != null && conn.up()) conn.send(s);
    }
    private boolean up() { return demo != null || conn != null && conn.up(); }

    // ---------------------------------------------------------------- simulatie

    /** Alles is te bekijken en in te drukken, zonder netwerk; er wordt niets bewaard. */
    private void startDemo() {
        stopFinder();
        drop();
        demo = new Demo();
        tablet = new Tablets.Tablet("simulatie", t("Voorbeeld-tv"), "", 0, null);
        demoApps();
        mirror = store.mirror();
        field = 2;
        tab = KEYS;
        showRemote();
    }

    private void demoApps() {
        shortcuts = new java.util.ArrayList<Shortcut>();
        for (String id : demo.chosen) shortcuts.add(new Shortcut(id, Demo.APPS[Integer.parseInt(id)], demo.tile(Integer.parseInt(id))));
    }

    private void stopDemo() {
        demo = null;
        tablet = null;
        hold = 0;
        shortcuts = null;
        mirror = typing = false;
        field = 0;
        tab = KEYS;
        showSettings();
    }

    private void simulate(String s) {
        if (s.equals("list") || s.equals("follow") || s.startsWith("choose")) {
            if (s.startsWith("choose")) demo.chosen = new java.util.ArrayList<String>(picks); else if (s.equals("follow")) demo.chosen = Demo.all();
            if (!s.equals("list")) demo.own = !s.equals("follow");
            demoApps();
            if (s.startsWith("choose")) return;
            fillChoice(demo.choice());
            for (int i = 0; i < Demo.APPS.length; i++) thumb(String.valueOf(i), demo.tile(i));
            return;
        }
        if (s.equals("q") || s.startsWith("v ")) { if (picture != null) picture.image(demo.picture()); return; }
        String did = demo.send(s);
        if (did != null && status != null) status.setText(t("Simulatie: ") + did);
        if (picture != null) picture.image(demo.picture());
    }

    private void showSettings() {
        clear(SETTINGS);
        root.addView(label(t("Instellingen"), 26, Look.text, true));
        TextView sub = label(t("DeX TV Remote"), 15, Look.grey, false);
        sub.setPadding(0, px(4), 0, px(14));
        root.addView(sub);
        rows = line(LinearLayout.VERTICAL);
        rows.setGravity(Gravity.TOP);
        ScrollView s = new ScrollView(this);
        s.addView(rows);
        root.addView(s, lp(-1, 0, 1));
        pictureCards();
        if (demo == null) card(t("Simulatiemodus"), t("Bekijk de app met een nagebootste tv, zonder je tablet"), new Runnable() { @Override public void run() { startDemo(); } }, null);
        final boolean keys = store.volume();
        card(t("Volumeknoppen"), keys ? t("Aan, de knoppen van je gsm regelen je tv terwijl de afstandsbediening open is") : t("Uit, ze regelen je gsm zelf"), new Runnable() {
            @Override public void run() { store.volume(!keys); showSettings(); }
        }, null);
        card(t("Tegel in snelle instellingen"), t("Opent de afstandsbediening vanuit elke app"), new Runnable() { @Override public void run() { askTile(); } }, null);
        card(t("Trillen bij aanraken"), Tik.on ? t("Aan, licht zoals bij typen") : t("Uit"), new Runnable() {
            @Override public void run() {
                store.tik(!Tik.on);
                Tik.on = store.tik();
                showSettings();
                Tik.tap(root);
            }
        }, null);
        card(t("Taal van de app"), be.dextv.link.Taal.NAMES[be.dextv.link.Taal.index()] + (!store.langWish() ? "" : conn != null && conn.up() && !langs ? t("\nVraagt DeX TV ") + LANG_FROM + t(" op je tablet") : t("\nGaat ook op je tablet in zodra je verbindt")), new Runnable() {
            @Override public void run() { askLanguage(); }
        }, null);
        card(t("Thema"), t(LOOKS[store.look()]), new Runnable() { @Override public void run() { askLook(); } }, null);
        TextView dev = label(t("Ontwikkelaarsopties"), 15, Look.grey, false);
        dev.setPadding(px(4), px(14), 0, px(10));
        rows.addView(dev, lp(-1, -2, 0));
        card(t("Updatelog"), t("Wat er per versie nieuw en veranderd is"), new Runnable() { @Override public void run() { showHistory(); } }, null);
        root.addView(wide(t("Terug"), false, new Runnable() { @Override public void run() { leaveSettings(); } }));
        // Dezelfde voettekst als onder de instellingen van DeX TV.
        TextView maker = label(t("DeX TV Remote is gemaakt door DiMattie123"), 13.5f, Look.text, true);
        maker.setGravity(Gravity.CENTER);
        maker.setPadding(0, px(16), 0, 0);
        root.addView(maker, lp(-1, -2, 0));
        root.addView(small(t("Versie ") + versionName() + " · © " + java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + t(" · Licentie: zie LICENSE"), 4));
        root.addView(small(t("Voor DeX TV ") + DEX_TV + t(" of nieuwer, vlot beeld vanaf ") + FAST_FROM, 4));
    }

    /** Kent de verbonden tablet deze instellingen? Vanaf DeX TV 1.22. */
    private boolean syncs;

    /** Dezelfde twee keuzes als op de tablet bij Instellingen > Gsm; wat je hier kiest, verandert ook daar. */
    private void pictureCards() {
        final boolean on = store.mirror(), vlot = store.fast(), linked = conn != null && conn.up();
        String later = !store.wish() ? "" : linked && !syncs ? t("\nVraagt DeX TV ") + SYNC_FROM + t(" op je tablet") : linked ? "" : t("\nGaat in zodra je verbindt met je tablet");
        card(t("Schermmodus"), (on ? t("Aan, je ziet en bedient het DeX-scherm bij Scherm") : t("Uit, enkel de afstandsbediening")) + later, new Runnable() {
            @Override public void run() { choosePicture(!on, vlot); }
        }, null);
        if (on) card(t("Soort beeld"), t(KINDS[vlot ? 1 : 0]) + (vlot && linked && fast == 1 ? t("\nNog één keer koppelen, bij Scherm") : ""), new Runnable() {
            @Override public void run() {
                new AlertDialog.Builder(RemoteActivity.this).setTitle(t("Soort beeld")).setSingleChoiceItems(all(KINDS), vlot ? 1 : 0, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int n) { d.dismiss(); choosePicture(true, n == 1); }
                }).setNegativeButton(t("Annuleren"), null).show();
            }
        }, null);
    }

    private static final String[] KINDS = {"Gewoon, ongeveer 3 beelden per seconde", "Vlot met scrcpy, experimenteel"};

    private void choosePicture(boolean on, boolean vlot) {
        if (on == store.mirror() && vlot == store.fast()) return;
        store.picture(on, vlot, true);
        if (syncs) sendPicture();
        if (page == SETTINGS) showSettings();
    }

    private void sendPicture() {
        if (conn != null && conn.up()) conn.send("set picture " + (store.mirror() ? 1 : 0) + " " + (store.fast() ? 1 : 0));
    }

    /** Terug naar waar je was: de afstandsbediening, de simulatie of de lijst. */
    private void leaveSettings() {
        if (tablet == null) { showList(); return; }
        if (demo != null) {
            mirror = store.mirror();
            if (!mirror && tab == SCREEN) tab = KEYS;
        } else if (conn == null) { open(tablet); return; }
        showRemote();
        watch();
    }

    private static final String LANG_FROM = "1.27";
    /** Kent de verbonden tablet de taalkeuze? */
    private boolean langs;

    private static String[] all(String[] nl) {
        String[] out = new String[nl.length];
        for (int i = 0; i < nl.length; i++) out[i] = t(nl[i]);
        return out;
    }

    /** Enkel de taal van deze app en DeX TV; die van de gsm zelf blijft zoals ze is. */
    private void askLanguage() {
        new AlertDialog.Builder(this).setTitle(t("Taal van de app")).setSingleChoiceItems(be.dextv.link.Taal.NAMES, be.dextv.link.Taal.index(), new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int n) {
                d.dismiss();
                String code = be.dextv.link.Taal.CODES[n];
                if (code.equals(be.dextv.link.Taal.code())) return;
                be.dextv.link.Taal.set(RemoteActivity.this, code);
                store.langWish(true); // tot de tablet hetzelfde zegt
                if (langs && conn != null && conn.up()) conn.send("set lang " + code);
                showSettings();
            }
        }).setNegativeButton(t("Annuleren"), null).show();
    }

    /** De taal van de tablet, bij het verbinden en telkens ze daar verandert. */
    private void language(String code) {
        langs = true;
        String mine = be.dextv.link.Taal.code();
        if (store.langWish() && !code.equals(mine)) { conn.send("set lang " + mine); return; }
        boolean wished = store.langWish();
        store.langWish(false);
        if (!code.equals(mine)) be.dextv.link.Taal.set(this, code);
        else if (!wished) return;
        if (page == SETTINGS) showSettings();
        else if (page == HISTORY) showHistory();
        else if (page == CHOOSE) showChoose();
        else if (page == REMOTE) { showRemote(); watch(); }
    }

    private static final String[] LOOKS = {"Donker", "Licht", "Zoals mijn gsm"};

    private void askLook() {
        new AlertDialog.Builder(this).setTitle(t("Thema")).setSingleChoiceItems(all(LOOKS), store.look(), new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int n) {
                d.dismiss();
                store.look(n);
                look();
                showSettings();
            }
        }).setNegativeButton(t("Annuleren"), null).show();
    }

    private void showHistory() {
        clear(HISTORY);
        root.addView(label(t("Updatelog"), 26, Look.text, true));
        ScrollView s = new ScrollView(this);
        LinearLayout l = line(LinearLayout.VERTICAL);
        s.addView(l);
        LinearLayout.LayoutParams sp = lp(-1, 0, 1);
        sp.topMargin = px(14);
        root.addView(s, sp);
        for (be.dextv.link.History h : be.dextv.link.History.read(this)) {
            LinearLayout c = line(LinearLayout.VERTICAL);
            c.setGravity(Gravity.START);
            c.setPadding(px(18), px(14), px(18), px(16));
            c.setBackground(round(Look.card, 18));
            c.addView(label(t("Versie ") + h.version + (h.version.equals(versionName()) ? t("  ·  deze versie") : ""), 18, Look.text, true));
            TextView d = label(h.date(), 13.5f, Look.grey, false);
            d.setPadding(0, px(3), 0, px(10));
            c.addView(d);
            TextView t = label(h.text(), 15, Look.text, false);
            t.setLineSpacing(px(4), 1);
            c.addView(t);
            LinearLayout.LayoutParams p = lp(-1, -2, 0);
            p.bottomMargin = px(10);
            l.addView(c, p);
        }
        root.addView(wide(t("Terug"), false, new Runnable() { @Override public void run() { showSettings(); } }));
    }

    private String versionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException e) { return ""; }
    }

    private TextView small(String s, float top) {
        TextView t = label(s, 12.5f, Look.grey, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, px(top), 0, 0);
        t.setLayoutParams(lp(-1, -2, 0));
        return t;
    }

    private void button(String name) { send("b " + name); }

    // ---------------------------------------------------------------- bijwerken

    /** later: je wil het nu niet. allowing: je bent in de instellingen van Android. updating: het bestand is onderweg. */
    private boolean later, allowing, updating;

    private long code() { return Updater.code(this); }

    /** Zolang wachten we na het venster van Android op een antwoord, voor we zeggen dat er niets gebeurde. */
    private static final int NO_ANSWER = 10000;
    private final Runnable noAnswer = new Runnable() {
        @Override public void run() { if (Updater.open(RemoteActivity.this)) updateFailed(Updater.blocked()); }
    };

    @Override
    protected void onResume() {
        super.onResume();
        Updater.screen = this;
        updateResult();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (Updater.screen == this) Updater.screen = null;
        handler.removeCallbacks(noAnswer); // het venster van Android staat open
    }

    /** Toont hoe het bijwerken afliep: gelukt, mislukt, of na even wachten geen antwoord. */
    void updateResult() {
        handler.removeCallbacks(noAnswer);
        if (!Updater.open(this)) return;
        if (Updater.done(this)) {
            Updater.seen(this);
            new AlertDialog.Builder(this).setTitle(t("Bijwerken is gelukt"))
                    .setMessage(t("Je gebruikt nu DeX TV Remote ") + versionName() + t(". Wat er nieuw is, lees je bij Instellingen > Updatelog."))
                    .setPositiveButton(t("Oké"), null).show();
        } else if (Updater.failure(this) != null) updateFailed(Updater.failure(this));
        else handler.postDelayed(noAnswer, NO_ANSWER);
    }

    private void updateFailed(String why) {
        Updater.seen(this);
        if (isFinishing()) return;
        new AlertDialog.Builder(this).setTitle(t("Bijwerken is niet gelukt")).setMessage(why)
                .setNegativeButton(t("Sluiten"), null).setPositiveButton(t("Opnieuw"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (conn != null && conn.up()) allowOrFetch();
                        else { later = false; say(t("Verbind eerst met je tablet. Dan komt de vraag vanzelf terug.")); }
                    }
                }).show();
    }

    /** De tablet heeft een nieuwere versie van deze app bij zich. */
    private void offer(String version) {
        if (allowing) { // net terug uit de instellingen van Android
            allowing = false;
            if (getPackageManager().canRequestPackageInstalls()) { fetch(); return; }
        }
        if (later || updating || isFinishing()) return;
        later = true; // eén keer vragen per keer dat je de app opent
        new AlertDialog.Builder(this).setTitle(t("DeX TV Remote bijwerken?"))
                .setMessage(t("Je tablet heeft versie ") + version + t(" bij zich. Ze komt via je wifi van de tablet, niet van het internet.\n\n"
                        + "Heeft je gsm Auto Blocker? Zet die eerst even uit bij Instellingen > Beveiliging en privacy."))
                .setNegativeButton(t("Later"), null).setPositiveButton(t("Bijwerken"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { allowOrFetch(); }
                }).show();
    }

    private void allowOrFetch() {
        if (getPackageManager().canRequestPackageInstalls()) { fetch(); return; }
        allowing = true;
        say(t("Zet de schakelaar aan en keer terug."));
        try {
            startActivity(new android.content.Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + getPackageName())));
        } catch (android.content.ActivityNotFoundException e) {
            allowing = false;
            say(t("Je gsm laat dit niet toe."));
        }
    }

    private void fetch() {
        updating = true;
        send("update");
    }

    /** Het beeld komt enkel binnen terwijl je ernaar kijkt. */
    private void watch() {
        send(page != REMOTE || tab != SCREEN ? "v 0" : filming() ? "v 2" : "v 1");
        if (page == REMOTE && tab == APPS) send("q");
    }

    // ---------------------------------------------------------------- vlot beeld

    /** Van de tablet: 0 = gewoon beeld, 1 = vlot beeld maar nog te koppelen, 2 = vlot beeld. */
    private int fast;
    /** Het lukte niet; tot je opnieuw naar Scherm gaat, volstaat het gewone beeld. */
    private boolean noFast;
    private volatile Film film;

    private boolean filming() { return fast == 2 && !noFast && demo == null; }

    private void slowly(String why) {
        noFast = true;
        say(why);
        if (page == REMOTE && tab == SCREEN) { showRemote(); watch(); }
    }

    private Film film() {
        return new Film(this, new Film.Listener() {
            @Override public void playing(float ratio) { if (picture != null) picture.live(ratio); }
            @Override public void speed(int fps) { if (status != null && up()) status.setText(t("Verbonden · vlot beeld, {0} beelden per seconde", fps)); }
            @Override public void broken() { slowly(t("Je gsm kan het vlotte beeld niet afspelen. Je ziet nu het gewone beeld.")); }
        });
    }

    private void askCode() {
        final EditText e = new EditText(this);
        e.setHint(t("6 cijfers"));
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(6)});
        e.setContentDescription(t("Koppelcode"));
        FrameLayout f = new FrameLayout(this);
        f.setPadding(px(22), px(6), px(22), 0);
        f.addView(e);
        new AlertDialog.Builder(this).setTitle(t("Vlot beeld koppelen")).setMessage(t("Open op je tablet Developer options > Wireless debugging > Pair device with pairing code. "
                + "Laat dat venster open en geef hier de code in.\n\nAlle stappen staan op de tv bij Instellingen > Gsm > Soort beeld.")).setView(f)
                .setNegativeButton(t("Annuleren"), null).setPositiveButton(t("Koppelen"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        if (e.length() != 6) { say(t("De code heeft 6 cijfers.")); return; }
                        say(t("Koppelen…"));
                        send("adb " + e.getText());
                    }
                }).show();
    }

    /** Een app in het tabblad Apps. */
    private static final class Shortcut {
        final String id, name;
        final Bitmap tile;
        Shortcut(String id, String name, Bitmap tile) { this.id = id; this.name = name; this.tile = tile; }
    }
    private final java.util.List<Shortcut> coming = new java.util.ArrayList<Shortcut>();
    private java.util.List<Shortcut> shortcuts;
    private int expected;
    private LinearLayout grid;

    private void showApps() {
        shortcuts = new java.util.ArrayList<Shortcut>(coming);
        if (grid != null) fillApps();
    }

    private void apps() {
        ScrollView s = new ScrollView(this);
        grid = line(LinearLayout.VERTICAL);
        s.addView(grid);
        LinearLayout.LayoutParams p = lp(-1, 0, 1);
        p.setMargins(0, px(14), 0, px(8));
        content.addView(s, p);
        fillApps();
        backAndHome();
    }

    private void fillApps() {
        grid.removeAllViews();
        if (shortcuts == null || shortcuts.isEmpty()) {
            TextView t = label(shortcuts == null ? t("Apps laden…") : t("Hier komen de apps die je kiest. Er staan er nu nog geen in."), 14, Look.grey, false);
            t.setPadding(px(4), px(8), px(4), 0);
            grid.addView(t, lp(-1, -2, 0));
            if (shortcuts != null) grid.addView(chooseButton());
            return;
        }
        LinearLayout row = null;
        for (int i = 0; i < shortcuts.size() || i % 2 != 0; i++) {
            if (i % 2 == 0) { row = line(LinearLayout.HORIZONTAL); grid.addView(row, lp(-1, -2, 0)); }
            LinearLayout.LayoutParams p = lp(0, -2, 1);
            p.setMargins(px(5), px(5), px(5), px(8));
            if (i >= shortcuts.size()) { row.addView(new View(this), p); continue; }
            final Shortcut a = shortcuts.get(i);
            LinearLayout l = line(LinearLayout.VERTICAL);
            android.widget.ImageView v = new android.widget.ImageView(this);
            v.setImageBitmap(a.tile);
            v.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
            v.setBackground(round(Look.card, 14));
            v.setClipToOutline(true);
            v.setForeground(press(0, 14));
            v.setDuplicateParentStateEnabled(true);
            l.addView(v, lp(-1, Math.round((getResources().getDisplayMetrics().widthPixels / 2f - px(28)) * 9 / 16), 0));
            TextView t = label(a.name, 13.5f, Look.text, false);
            t.setSingleLine();
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(px(2), px(6), px(2), 0);
            l.addView(t);
            l.setContentDescription(t("{0} openen op tv", a.name));
            l.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View x) { Tik.tap(x); send("g " + a.id); }
            });
            row.addView(l, p);
        }
        grid.addView(chooseButton());
    }

    // ---------------------------------------------------------------- apps kiezen

    private final java.util.List<String> picks = new java.util.ArrayList<String>();
    private final java.util.Map<String, android.widget.ImageView> thumbs = new java.util.HashMap<String, android.widget.ImageView>();
    private TextView follow;

    private TextView chooseButton() {
        return wide(t("Apps kiezen"), false, new Runnable() {
            @Override public void run() {
                if (demo != null || up() && chooses) showChoose();
                else say(up() ? t("Zelf apps kiezen vraagt DeX TV ") + CHOOSE_FROM + t(" op je tablet.") : t("Er is nu even geen verbinding met je tablet."));
            }
        });
    }

    /** Elke tik gaat meteen naar de tablet, want die bewaart de keuze. */
    private void showChoose() {
        clear(CHOOSE);
        root.addView(label(t("Apps kiezen"), 26, Look.text, true));
        TextView sub = label(t("Wat je aanvinkt, komt in het tabblad Apps op je gsm. De rijen op je tv blijven zoals ze zijn."), 14, Look.grey, false);
        sub.setPadding(0, px(4), 0, px(14));
        root.addView(sub);
        rows = line(LinearLayout.VERTICAL);
        rows.setGravity(Gravity.TOP);
        rows.addView(label(t("Apps laden…"), 14, Look.grey, false));
        ScrollView s = new ScrollView(this);
        s.addView(rows);
        root.addView(s, lp(-1, 0, 1));
        follow = wide(t("Zelfde apps als de rij Jouw apps op je tv"), false, new Runnable() {
            @Override public void run() { if (linked()) send("follow"); }
        });
        follow.setVisibility(View.GONE);
        root.addView(follow);
        root.addView(wide(t("Klaar"), true, new Runnable() { @Override public void run() { leaveChoose(); } }));
        send("v 0");
        send("list");
    }

    private boolean linked() {
        if (up()) return true;
        say(t("Er is nu even geen verbinding met je tablet."));
        return false;
    }

    private void leaveChoose() {
        showRemote();
        watch();
    }

    /** "choice" en of het je eigen keuze is, en dan per regel: gekozen of niet, id en naam. */
    private void fillChoice(String s) {
        String[] all = s.split("\n");
        picks.clear();
        thumbs.clear();
        rows.removeAllViews();
        follow.setVisibility(all[0].endsWith("1") ? View.VISIBLE : View.GONE);
        for (int i = 1; i < all.length; i++) {
            String[] f = all[i].split(" ", 3);
            if (f.length < 3) continue;
            if (f[0].equals("1")) picks.add(f[1]);
            choice(f[1], f[2]);
        }
    }

    private void choice(final String id, final String name) {
        final LinearLayout l = line(LinearLayout.HORIZONTAL);
        l.setPadding(px(10), px(8), px(14), px(8));
        l.setBackground(press(Look.card, 16));
        android.widget.ImageView v = new android.widget.ImageView(this);
        v.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        v.setBackground(round(Look.press, 8));
        v.setClipToOutline(true);
        thumbs.put(id, v);
        l.addView(v, lp(px(80), px(45), 0));
        TextView t = label(name, 16, Look.text, false);
        t.setSingleLine();
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(px(14), 0, px(8), 0);
        l.addView(t, lp(0, -2, 1));
        final android.widget.ImageView mark = new android.widget.ImageView(this);
        l.addView(mark, lp(px(26), px(26), 0));
        mark(l, mark, id, name);
        l.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View x) {
                Tik.tap(x);
                if (!linked()) return;
                if (!picks.remove(id)) picks.add(id);
                mark(l, mark, id, name);
                follow.setVisibility(View.VISIBLE);
                send(("choose " + android.text.TextUtils.join(" ", picks)).trim());
            }
        });
        LinearLayout.LayoutParams p = lp(-1, -2, 0);
        p.bottomMargin = px(8);
        rows.addView(l, p);
    }

    private void mark(View row, android.widget.ImageView mark, String id, String name) {
        boolean on = picks.contains(id);
        mark.setImageResource(on ? R.drawable.ic_check : R.drawable.ic_circle);
        mark.setColorFilter(on ? Look.accent : Look.grey);
        row.setContentDescription(name + (on ? t(", gekozen") : t(", niet gekozen")));
    }

    private void thumb(String id, Bitmap tile) {
        android.widget.ImageView v = page == CHOOSE ? thumbs.get(id) : null;
        if (v != null) v.setImageBitmap(tile);
    }

    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---------------------------------------------------------------- bouwstenen

    private int px(float v) { return Math.round(v * dp); }

    private void clear(int page) {
        this.page = page;
        root.removeAllViews();
        rows = content = grid = null;
        status = tabletName = pinError = fieldHint = null;
        pinField = input = null;
        picture = null;
        film = null;
        int pad = px(18);
        root.setPadding(pad, pad, pad, pad);
        setRequestedOrientation(page != REMOTE || tab != SCREEN || hold < 0 ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : hold > 0 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_USER);
        bars();
    }

    /** Bij Scherm: 0 = draait mee met de gsm, 1 = liggend en -1 = staand, met de knop gekozen, ook als draaien op de gsm vaststaat. */
    private int hold;

    private boolean flat() {
        return page == REMOTE && tab == SCREEN && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    private void hold(int way) {
        hold = way;
        showRemote();
        watch();
    }

    /** Liggend krijgt het beeld het hele scherm. */
    private void bars() {
        int f = Look.light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0;
        if (flat()) f |= View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
        getWindow().getDecorView().setSystemUiVisibility(f);
    }

    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius * dp);
        return g;
    }

    private RippleDrawable press(int color, float radius) {
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(Look.press), round(color, radius), round(-1, radius));
    }

    private static LinearLayout.LayoutParams lp(int w, int h, float weight) { return new LinearLayout.LayoutParams(w, h, weight); }

    private TextView wide(String s, boolean main, final Runnable r) {
        TextView t = label(s, 16, main ? Look.on : Look.text, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(press(main ? Look.accent : Look.card, 26));
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        LinearLayout.LayoutParams p = lp(-1, px(52), 0);
        p.topMargin = px(12);
        t.setLayoutParams(p);
        return t;
    }

    private void icon(LinearLayout row, int image, String name, final Runnable r) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(image);
        b.setColorFilter(Look.text);
        b.setContentDescription(name);
        b.setBackground(press(Look.card, 18));
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { r.run(); }
        });
        Tik.onDown(b);
        LinearLayout.LayoutParams p = row.getOrientation() == LinearLayout.HORIZONTAL ? lp(0, px(56), 1) : lp(px(60), 0, 1);
        p.setMargins(px(4), px(4), px(4), px(4));
        row.addView(b, p);
    }

    private void icon(LinearLayout row, int image, String name, final String button) {
        icon(row, image, name, new Runnable() { @Override public void run() { button(button); } });
    }

    private LinearLayout line(int orientation) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(orientation);
        l.setGravity(Gravity.CENTER);
        return l;
    }

    // ---------------------------------------------------------------- lijst met tablets

    private void showList() {
        clear(LIST);
        LinearLayout top = line(LinearLayout.HORIZONTAL);
        top.addView(label(t("DeX TV Remote"), 26, Look.text, true), lp(0, -2, 1));
        TextView set = label(t("Instellingen"), 14, Look.accent, true);
        set.setPadding(px(14), px(8), px(4), px(8));
        set.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { stopFinder(); showSettings(); } });
        top.addView(set);
        root.addView(top);
        TextView sub = label(t("Tablets op je wifi"), 15, Look.grey, false);
        sub.setPadding(0, px(4), 0, px(14));
        root.addView(sub);
        ScrollView s = new ScrollView(this);
        rows = line(LinearLayout.VERTICAL);
        s.addView(rows);
        root.addView(s, lp(-1, 0, 1));
        root.addView(wide(t("Zelf een adres ingeven"), false, new Runnable() { @Override public void run() { askAddress(); } }));
        root.addView(small(t("Versie ") + versionName() + t(" · voor DeX TV ") + DEX_TV + t(" of nieuwer"), 12));
        fillList();
        if (finder == null && started) finder = new Finder(this, new Finder.Listener() {
            @Override public void found(final Tablets.Tablet t) {
                handler.post(new Runnable() {
                    @Override public void run() {
                        Tablets.Tablet old = found.put(t.id, t);
                        if (page == LIST && (old == null || !old.name.equals(t.name) || !old.host.equals(t.host))) fillList();
                    }
                });
            }
        });
    }

    private void fillList() {
        rows.removeAllViews();
        for (Tablets.Tablet t : store.all()) {
            Tablets.Tablet f = found.get(t.id);
            row(f == null ? t : new Tablets.Tablet(t.id, f.name, f.host, f.port, t.secret), f == null ? t("Gekoppeld, nu niet gevonden") : t("Gekoppeld, klaar om te verbinden"));
        }
        for (Tablets.Tablet t : found.values()) if (store.find(t.id) == null) row(t, t("Nieuw, koppelen met een pincode"));
        TextView t = label((rows.getChildCount() == 0 ? t("Zoeken…\n\n") : "") + t("Staat je tablet er niet bij? Start DeX en zet op de tv bij Instellingen > Gsm de afstandsbediening aan. "
                + "Je gsm en je tablet moeten op dezelfde wifi zitten."), 14, Look.grey, false);
        t.setPadding(px(4), px(12), px(4), px(12));
        rows.addView(t, lp(-1, -2, 0));
    }

    private void row(final Tablets.Tablet t, String sub) {
        card(t.name, sub, new Runnable() { @Override public void run() { open(t); } }, t.secret == null ? null : new Runnable() { @Override public void run() { askForget(t); } });
    }

    private void card(String name, String sub, final Runnable tap, final Runnable hold) {
        LinearLayout l = line(LinearLayout.VERTICAL);
        l.setGravity(Gravity.START);
        l.setPadding(px(18), px(14), px(18), px(14));
        l.setBackground(press(Look.card, 18));
        l.addView(label(name, 18, Look.text, true));
        TextView s = label(sub, 13.5f, Look.grey, false);
        s.setPadding(0, px(3), 0, 0);
        l.addView(s);
        l.setContentDescription(name + ": " + sub);
        l.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { tap.run(); } });
        if (hold != null) l.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) { hold.run(); return true; }
        });
        LinearLayout.LayoutParams p = lp(-1, -2, 0);
        p.bottomMargin = px(10);
        rows.addView(l, p);
    }

    /** Enkel op jouw vraag, want een ander toestel op de wifi kan zich als je tablet voordoen. Het oude geheim blijft tot het nieuwe er is. */
    private void askAgain(final Tablets.Tablet t) {
        new AlertDialog.Builder(this).setTitle(t.name + t(" herkent deze gsm niet")).setMessage(t("Vergat je deze gsm op de tv, bij Instellingen > Gsm? Koppel dan opnieuw. "
                + "Deed je dat niet, koppel dan enkel als de pincode echt op je tv verschijnt."))
                .setNegativeButton(t("Annuleren"), null).setPositiveButton(t("Opnieuw koppelen"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { open(t.with(null)); }
                }).show();
    }

    private void askForget(final Tablets.Tablet t) {
        new AlertDialog.Builder(this).setTitle(t("{0} vergeten?", t.name)).setMessage(t("Om opnieuw te verbinden heb je dan een nieuwe pincode nodig."))
                .setNegativeButton(t("Annuleren"), null).setPositiveButton(t("Vergeten"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        store.forget(t.id);
                        if (page == LIST) fillList();
                    }
                }).show();
    }

    private void askAddress() {
        final EditText e = new EditText(this);
        e.setHint("192.168.0.25");
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(px(22), px(6), px(22), 0);
        f.addView(e);
        new AlertDialog.Builder(this).setTitle(t("Adres van de tablet")).setMessage(t("Het staat op de tv bij Instellingen > Gsm.")).setView(f)
                .setNegativeButton(t("Annuleren"), null).setPositiveButton(t("Verbinden"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Tablets.Tablet t = byAddress(e.getText().toString());
                        if (t == null) say(t("Dat is geen adres zoals 192.168.0.25")); else open(t);
                    }
                }).show();
    }

    /** Enkel een adres op een thuisnetwerk, met eventueel een poort. */
    static Tablets.Tablet byAddress(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})(?::(\\d{1,5}))?").matcher(s.trim());
        if (!m.matches()) return null;
        int[] n = new int[5];
        for (int i = 0; i < 4; i++) if ((n[i] = Integer.parseInt(m.group(i + 1))) > 255) return null;
        n[4] = m.group(5) == null ? Link.PORT : Integer.parseInt(m.group(5));
        boolean home = n[0] == 10 || n[0] == 192 && n[1] == 168 || n[0] == 172 && n[1] >= 16 && n[1] < 32;
        if (!home || n[4] < 1 || n[4] > 65535) return null;
        String host = n[0] + "." + n[1] + "." + n[2] + "." + n[3];
        return new Tablets.Tablet("adres", host, host, n[4], null);
    }

    // ---------------------------------------------------------------- pincode

    private void showPin() {
        clear(PIN);
        root.addView(label(t("Koppelen met"), 15, Look.grey, false));
        root.addView(label(tablet.name, 26, Look.text, true));
        pinError = label(t("Verbinden…"), 15, Look.grey, false);
        pinError.setPadding(0, px(14), 0, px(18));
        root.addView(pinError);
        pinField = new EditText(this);
        pinField.setInputType(InputType.TYPE_CLASS_NUMBER);
        pinField.setFilters(new InputFilter[] {new InputFilter.LengthFilter(6)});
        pinField.setTextSize(34);
        pinField.setLetterSpacing(.3f);
        pinField.setTextColor(Look.text);
        pinField.setGravity(Gravity.CENTER);
        pinField.setContentDescription(t("Pincode"));
        pinField.setBackground(round(Look.card, 18));
        pinField.setEnabled(false);
        pinField.addTextChangedListener(new Watcher() {
            @Override public void afterTextChanged(Editable e) {
                if (e.length() != 6 || conn == null || !pinField.isEnabled()) return;
                pinField.setEnabled(false);
                conn.pin(e.toString());
            }
        });
        root.addView(pinField, lp(-1, px(76), 0));
        root.addView(wide(t("Annuleren"), false, new Runnable() { @Override public void run() { toList(); } }));
    }

    private void pinReady(int left) {
        pinError.setText(left == 0 ? t("Op je tv staat nu een pincode van 6 cijfers. Geef ze hier in.")
                : t("Die pincode klopt niet. Nog ") + (left == 1 ? t("1 poging.") : left + t(" pogingen.")));
        pinError.setTextColor(left == 0 ? Look.grey : Look.bad);
        pinField.setText("");
        pinField.setEnabled(true);
        pinField.requestFocus();
        showKeyboard(pinField);
    }

    private void showKeyboard(final View v) {
        v.postDelayed(new Runnable() {
            @Override public void run() { getSystemService(InputMethodManager.class).showSoftInput(v, 0); }
        }, 120);
    }

    private void toList() {
        drop();
        tablet = null;
        link = null;
        store.auto(false); // je koos zelf voor de lijst
        found.clear();
        showList();
    }

    // ---------------------------------------------------------------- afstandsbediening

    private void showRemote() {
        boolean keep = page == REMOTE && status != null;
        CharSequence was = keep ? status.getText() : "";
        clear(REMOTE);
        boolean flat = flat();
        if (flat) root.setPadding(px(4), px(4), px(4), px(4));
        LinearLayout top = line(LinearLayout.HORIZONTAL);
        tabletName = label(tablet.name, 19, Look.text, true);
        tabletName.setSingleLine();
        tabletName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(tabletName, lp(0, -2, 1));
        TextView other = label(demo != null ? t("Stoppen") : t("Tablets"), 14, Look.accent, true);
        other.setPadding(px(14), px(8), px(4), px(8));
        other.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { if (demo != null) stopDemo(); else toList(); } });
        ImageButton set = new ImageButton(this);
        set.setImageResource(R.drawable.ic_settings);
        set.setColorFilter(Look.accent);
        set.setContentDescription(t("Instellingen"));
        set.setBackground(press(0, 18));
        set.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showSettings(); watch(); } });
        top.addView(set, lp(px(44), px(36), 0));
        top.addView(other);
        status = label("", 13.5f, Look.grey, false);
        status.setPadding(0, px(2), 0, px(10));
        if (!flat) {
            root.addView(top);
            root.addView(status);
            tabs();
        }
        content = line(flat ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.addView(content, lp(-1, 0, 1));
        if (tab == SCREEN) screen(flat); else if (tab == MOUSE) mouse(); else if (tab == APPS) apps(); else keys();
        if (!flat) typeBar();
        status.setText(was);
        updateStatus(up() ? null : was.length() > 0 ? was.toString() : t("Verbinden met ") + tablet.name + "…");
        updateField();
    }

    private void tabs() {
        LinearLayout l = line(LinearLayout.HORIZONTAL);
        l.setBackground(round(Look.card, 22));
        String[] names = {t("Knoppen"), t("Muis"), t("Apps"), t("Scherm")};
        for (int i = 0; i < (mirror ? 4 : 3); i++) {
            final int n = i;
            TextView t = label(names[i], 14.5f, i == tab ? Look.on : Look.text, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(press(i == tab ? Look.text : 0, 22));
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { tab(n); } });
            Tik.onDown(t);
            l.addView(t, lp(0, px(44), 1));
        }
        root.addView(l, lp(-1, px(44), 0));
    }

    void tab(int n) {
        tab = n;
        noFast = false;
        hold = 0;
        showRemote();
        watch();
    }

    private void updateStatus(String busy) {
        if (status == null) return;
        status.setText(busy != null ? busy : demo != null ? t("Simulatie, niet verbonden met je tablet") : t("Verbonden"));
        status.setTextColor(busy == null ? Look.good : Look.grey);
        content.setAlpha(busy == null ? 1 : .4f);
    }

    private void pad(LinearLayout to, float weight) {
        LinearLayout.LayoutParams p = lp(-1, 0, weight);
        p.setMargins(0, px(14), 0, px(14));
        to.addView(new PadView(this, new PadView.Listener() { @Override public void press(String b) { button(b); } }), p);
    }

    private void backAndHome() {
        LinearLayout l = line(LinearLayout.HORIZONTAL);
        icon(l, R.drawable.ic_back, t("Terug"), "back");
        icon(l, R.drawable.ic_home, t("Startscherm van DeX TV"), "home");
        if (tab == SCREEN) icon(l, R.drawable.ic_wide, t("Liggend scherm"), new Runnable() { @Override public void run() { hold(1); } });
        icon(l, R.drawable.ic_keyboard, t("Typen"), new Runnable() { @Override public void run() { toggleTyping(); } });
        content.addView(l, lp(-1, -2, 0));
    }

    private void media() {
        LinearLayout l = line(LinearLayout.HORIZONTAL), v = line(LinearLayout.HORIZONTAL);
        icon(l, R.drawable.ic_prev, t("Vorige"), "prev");
        icon(l, R.drawable.ic_play, t("Afspelen of pauzeren"), "play");
        icon(l, R.drawable.ic_next, t("Volgende"), "next");
        icon(v, R.drawable.ic_voldown, t("Zachter"), "voldown");
        icon(v, R.drawable.ic_mute, t("Dempen"), "mute");
        icon(v, R.drawable.ic_volup, t("Luider"), "volup");
        content.addView(l, lp(-1, -2, 0));
        content.addView(v, lp(-1, -2, 0));
    }

    private void keys() {
        pad(content, 1);
        backAndHome();
        media();
    }

    private TouchView touch(boolean mirror, String hint) {
        return new TouchView(this, mirror, hint, new TouchView.Listener() { @Override public void send(String s) { RemoteActivity.this.send(s); } });
    }

    private void mouse() {
        LinearLayout.LayoutParams p = lp(-1, 0, 1);
        p.setMargins(px(4), px(14), px(4), px(10));
        content.addView(touch(false, t("Beweeg met één vinger, tik om te klikken\nScroll met twee vingers\nHou vast voor lang drukken")), p);
        backAndHome();
    }

    private void screen(boolean flat) {
        picture = touch(true, t("Beeld laden…"));
        FrameLayout both = new FrameLayout(this);
        if (filming()) both.addView(film = film());
        both.addView(picture);
        if (flat) {
            content.addView(both, lp(0, -1, 1));
            LinearLayout l = line(LinearLayout.VERTICAL);
            icon(l, R.drawable.ic_back, t("Terug"), "back");
            icon(l, R.drawable.ic_home, t("Startscherm van DeX TV"), "home");
            icon(l, R.drawable.ic_play, t("Afspelen of pauzeren"), "play");
            icon(l, R.drawable.ic_narrow, t("Staand scherm"), new Runnable() { @Override public void run() { hold(-1); } });
            content.addView(l, lp(-2, -1, 0));
            return;
        }
        LinearLayout.LayoutParams p = lp(-1, Math.round((getResources().getDisplayMetrics().widthPixels - 2 * px(18)) * 9 / 16f), 0);
        p.topMargin = px(14);
        content.addView(both, p);
        if (fast == 1 && demo == null) content.addView(wide(t("Vlot beeld koppelen"), false, new Runnable() { @Override public void run() { askCode(); } }));
        pad(content, 1);
        backAndHome();
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        boolean was = Look.light;
        look();
        if (was != Look.light && page == LIST) showList();
        if (was != Look.light && page == SETTINGS) showSettings();
        if (was != Look.light && page == HISTORY) showHistory();
        if (was != Look.light && page == CHOOSE) showChoose();
        if (page == REMOTE) { showRemote(); watch(); }
    }

    // ---------------------------------------------------------------- typen

    private void typeBar() {
        fieldHint = label("", 13, Look.grey, false);
        fieldHint.setPadding(px(4), px(8), 0, px(4));
        root.addView(fieldHint);
        LinearLayout l = line(LinearLayout.HORIZONTAL);
        input = new EditText(this);
        input.setSingleLine();
        input.setTextSize(16);
        input.setTextColor(Look.text);
        input.setHint(t("Typ hier"));
        input.setHintTextColor(Look.grey);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setFilters(new InputFilter[] {new InputFilter.LengthFilter(1000)});
        input.setBackground(round(Look.card, 18));
        input.setPadding(px(16), 0, px(16), 0);
        typed = "";
        input.addTextChangedListener(new Watcher() {
            @Override public void afterTextChanged(Editable e) { if (!clearing) typedNow(e.toString()); }
        });
        input.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int id, KeyEvent e) {
                if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true;
                send("e enter");
                clearInput();
                return true;
            }
        });
        l.addView(input, lp(0, px(50), 1));
        icon(l, R.drawable.ic_erase, t("Wissen op de tv"), new Runnable() {
            @Override public void run() {
                int n = input.length();
                if (n > 0) input.getText().delete(input.getText().toString().offsetByCodePoints(n, -1), n); else send("e back");
            }
        });
        ((LinearLayout.LayoutParams) l.getChildAt(1).getLayoutParams()).weight = .22f;
        root.addView(l);
    }

    /** Stuurt enkel het verschil, zodat autocorrectie en wissen op de tv gewoon meelopen. */
    private void typedNow(String now) {
        int same = 0, most = Math.min(now.length(), typed.length());
        while (same < most && now.charAt(same) == typed.charAt(same)) same++;
        if (same > 0 && Character.isHighSurrogate(now.charAt(same - 1))) same--;
        int del = typed.length() - same;
        if (del > 0 || same < now.length()) send("t " + del + " " + now.substring(same));
        typed = now;
    }

    private void clearInput() {
        typed = "";
        if (input == null) return;
        clearing = true;
        input.setText("");
        clearing = false;
    }

    private void updateField() {
        if (input == null) return;
        boolean open = typing || field == 1 || field == 3;
        fieldHint.setVisibility(open ? View.VISIBLE : View.GONE);
        ((View) input.getParent()).setVisibility(open ? View.VISIBLE : View.GONE);
        fieldHint.setText(field == 0 ? t("Kies eerst een tekstveld op de tv") : field == 2 ? t("Zoeken in DeX TV") : field == 3 ? t("Wachtwoord op de tv") : t("Typen op de tv"));
        int type = InputType.TYPE_CLASS_TEXT | (field == 3 ? InputType.TYPE_TEXT_VARIATION_PASSWORD : 0);
        if (input.getInputType() != type) { input.setInputType(type); input.setTypeface(Typeface.DEFAULT); }
    }

    private void toggleTyping() {
        if (tab == SCREEN && getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) return;
        typing = input.getVisibility() == View.VISIBLE && ((View) input.getParent()).getVisibility() != View.VISIBLE || !input.hasFocus();
        updateField();
        InputMethodManager m = getSystemService(InputMethodManager.class);
        if (typing) { input.requestFocus(); showKeyboard(input); } else { input.clearFocus(); m.hideSoftInputFromWindow(input.getWindowToken(), 0); }
    }

    // ---------------------------------------------------------------- toetsen van de gsm

    /** De volumeknoppen van de gsm regelen de tv. */
    @Override
    public boolean onKeyDown(int k, KeyEvent e) {
        if (page == REMOTE && up() && store.volume() && (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            button(k == KeyEvent.KEYCODE_VOLUME_UP ? "volup" : "voldown");
            return true;
        }
        return super.onKeyDown(k, e);
    }

    @Override public boolean onKeyUp(int k, KeyEvent e) {
        return page == REMOTE && store.volume() && (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN) || super.onKeyUp(k, e);
    }

    @Override public void onBackPressed() {
        if (page == PIN) toList(); else if (flat()) hold(-1); else if (page == HISTORY) showSettings(); else if (page == CHOOSE) leaveChoose(); else if (page == SETTINGS) leaveSettings(); else if (demo != null) stopDemo(); else super.onBackPressed();
    }

    private abstract static class Watcher implements TextWatcher {
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
        @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
    }

    int pageForTest() { return page; }
    boolean upForTest() { return conn != null && conn.up(); }
    EditText pinFieldForTest() { return pinField; }
    EditText inputForTest() { return input; }
    TouchView pictureForTest() { return picture; }
}
