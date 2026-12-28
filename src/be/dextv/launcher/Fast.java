// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import static be.dextv.link.Taal.t;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Handler;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import be.dextv.adb.Adb;
import be.dextv.adb.Identity;
import be.dextv.adb.Pairing;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Vlot schermbeeld (experimenteel): start scrcpy op deze tablet via zijn eigen draadloze foutopsporing. Dat werkt na één
 * keer koppelen met een code van Android. Foutopsporing staat daarna enkel aan terwijl een gsm kijkt.
 */
final class Fast {
    /** Komt binnen op een eigen thread. */
    interface Screen {
        void size(int w, int h);
        /** Een stuk H.264. */
        void video(boolean config, boolean key, byte[] data);
        /** Het lukte niet, of het viel weg; de tekst zegt waarom. */
        void failed(String why);
    }
    interface Paired { void done(String problem); }
    /** Zoekt waar foutopsporing van deze tablet luistert; 0 als dat niet lukt. */
    interface Ports { int find(String type, int millis); }

    static final String CONNECT = "_adb-tls-connect._tcp", PAIR = "_adb-tls-pairing._tcp";
    static final String VERSION = "5.2", SHA = "24c077cb675b72adfa759e9d46a561585201a999fba172e196de85c71aae7e56";
    private static final String FILE = "/data/local/tmp/dextv-scrcpy-" + VERSION + ".jar", WIFI = "adb_wifi_enabled";
    /** 960 x 540, dus meer dan 480p, en tot 60 beelden per seconde. */
    private static final String OPTIONS = "tunnel_forward=true audio=false control=false cleanup=false send_dummy_byte=false send_device_meta=false "
            + "video_codec=h264 max_size=960 max_fps=60 video_bit_rate=5000000 video_codec_options=i-frame-interval=1";
    /** Zo lang krijgt de afsluiting om te beginnen, voor wij de verbinding dichtdoen. */
    private static final int STARTS = 3000;
    private static final int LINGER = 60000, BIGGEST = 4 << 20;

    private final Context c;
    private final Store store;
    private final Handler main;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    /** Welke kijkbeurt nu geldt; een oudere stopt zichzelf. */
    private final AtomicInteger turn = new AtomicInteger();
    private volatile Adb adb;
    private volatile Adb.Stream film;
    private volatile boolean stopped;
    /** Enkel op de werkthread. */
    private boolean turnedOn;
    static Ports portsForTest;

    Fast(Context c, Store store, Handler main) {
        this.c = c;
        this.store = store;
        this.main = main;
    }

    private static final class Problem extends IOException {
        Problem(String why) { super(why); }
    }

    private void work(Runnable r) {
        try { worker.execute(r); } catch (RejectedExecutionException e) { /* net gestopt */ }
    }

    static void forget(Context c, Store store) {
        store.fastPaired(false);
        store.powerDirect(false);
        if (!key(c).delete()) Log.i("DexTV", "Geen adb-sleutel om te wissen");
    }

    private static File key(Context c) { return new File(c.getNoBackupFilesDir(), "adb-sleutel"); }

    // ---------------------------------------------------------------- koppelen

    void pair(final String code, final Paired out) {
        work(new Runnable() {
            @Override public void run() {
                String problem = null;
                try {
                    int port = port(PAIR, 6000);
                    if (port == 0) throw new Problem(t("Ik vind het venster met de code niet. Laat het open staan op je tablet, en kijk of die op wifi zit."));
                    Identity me = new Identity(key(c));
                    Pairing.pair("127.0.0.1", port, code, me);
                    store.fastPaired(true);
                    Adb a = connect();
                    // Zo kan DeX TV draadloze foutopsporing zelf aanzetten als je kijkt, en weer uit.
                    a.run("pm grant " + c.getPackageName() + " " + Manifest.permission.WRITE_SECURE_SETTINGS);
                    rest();
                } catch (Pairing.WrongCode e) {
                    problem = t("Die code klopt niet. Open een nieuwe code op je tablet en probeer het opnieuw.");
                } catch (IOException e) {
                    Log.w("DexTV", "Koppelen met foutopsporing mislukt", e);
                    problem = e instanceof Problem ? e.getMessage() : t("Koppelen lukte niet. Open een nieuwe code op je tablet en probeer het opnieuw.");
                } catch (RuntimeException | LinkageError e) {
                    Log.w("DexTV", "Koppelen met foutopsporing mislukt", e);
                    problem = t("Koppelen werkt niet op deze tablet.");
                }
                final String p = problem;
                main.post(new Runnable() { @Override public void run() { out.done(p); } });
            }
        });
    }

    // ---------------------------------------------------------------- tablet uitschakelen

    /** Schakelt de tablet uit via de koppeling. De tekst zegt waarom dat niet lukte; anders is de opdracht gegeven. */
    void powerOff(final Paired out) {
        work(new Runnable() {
            @Override public void run() {
                String problem = null;
                try {
                    Adb a = connect();
                    // Dit is de gewone afsluiting van Android. Het commando wacht tot de tablet uit is, dus wij wachten er niet op.
                    a.open("exec:svc power shutdown");
                    SystemClock.sleep(STARTS);
                } catch (Adb.NotPaired e) {
                    store.fastPaired(false);
                    problem = t("Android kent DeX TV niet meer.");
                } catch (IOException | RuntimeException | LinkageError e) {
                    Log.w("DexTV", "Uitschakelen mislukt", e);
                    problem = t("De koppeling werkt nu niet.");
                }
                rest(); // foutopsporing blijft niet aanstaan voor de volgende start
                if (problem == null) store.adbLeft(true); // misschien haalde dat het niet voor de tablet uitging
                final String p = problem;
                main.post(new Runnable() { @Override public void run() { out.done(p); } });
            }
        });
    }

    // ---------------------------------------------------------------- kijken

    void start(final int display, final Screen out) {
        final int mine = turn.incrementAndGet();
        main.removeCallbacks(off);
        work(new Runnable() {
            @Override public void run() {
                String why;
                try {
                    watch(mine, display, out);
                    why = t("Het beeld viel weg.");
                } catch (Problem e) {
                    why = e.getMessage();
                } catch (Adb.NotPaired e) {
                    store.fastPaired(false);
                    why = t("Android kent DeX TV niet meer. Koppel opnieuw.");
                } catch (IOException e) {
                    Log.w("DexTV", "Vlot beeld mislukt", e);
                    why = t("scrcpy kon niet starten.");
                } catch (RuntimeException | LinkageError e) {
                    Log.w("DexTV", "Vlot beeld mislukt", e);
                    why = t("Dit werkt niet op deze tablet.");
                }
                if (turn.get() == mine) out.failed(why);
            }
        });
    }

    void stop() {
        turn.incrementAndGet();
        Adb.Stream f = film;
        if (f != null) f.close();
        main.removeCallbacks(off);
        main.postDelayed(off, LINGER); // wie zo terugkomt, heeft meteen weer beeld
    }

    /** De dienst stopt. */
    void end() {
        stopped = true;
        turn.incrementAndGet();
        Adb.Stream f = film;
        if (f != null) f.close();
        main.removeCallbacks(off);
        off.run();
        worker.shutdown();
    }

    private final Runnable off = new Runnable() {
        @Override public void run() { work(new Runnable() { @Override public void run() { rest(); } }); }
    };

    /** Verbinding dicht en foutopsporing uit. */
    private void rest() {
        Adb a = adb;
        adb = null;
        if (a != null) a.close();
        boolean ours = a != null || turnedOn;
        turnedOn = false;
        if (!ours || !allowed()) return;
        Settings.Global.putInt(c.getContentResolver(), WIFI, 0);
        store.adbLeft(false);
    }

    /** Ging de tablet uit of stopte de app voor foutopsporing dicht was, dan doen we dat nu. */
    static void tidy(Context c, Store store) {
        if (!store.adbLeft()) return;
        store.adbLeft(false);
        if (allowed(c)) Settings.Global.putInt(c.getContentResolver(), WIFI, 0);
    }

    private boolean allowed() { return allowed(c); }

    private static boolean allowed(Context c) {
        return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    private void watch(int mine, int display, Screen out) throws IOException {
        if (turn.get() != mine) return;
        Adb a;
        try { a = connect(); install(a); }
        catch (Adb.NotPaired | Problem e) { throw e; }
        catch (IOException e) { rest(); a = connect(); install(a); } // de vorige verbinding bleek weg
        String name = String.format(java.util.Locale.ROOT, "%08x", new java.security.SecureRandom().nextInt() & 0x7fffffff);
        final Adb.Stream server = a.open("exec:CLASSPATH=" + FILE + " app_process / com.genymobile.scrcpy.Server " + VERSION
                + " scid=" + name + " display_id=" + display + " " + OPTIONS + " 2>&1");
        final StringBuffer said = new StringBuffer();
        new Thread("scrcpy") {
            @Override public void run() {
                try {
                    for (byte[] b; (b = server.read()) != null; ) if (said.length() < 4000) said.append(new String(b, "UTF-8"));
                } catch (IOException e) { /* gestopt */ }
            }
        }.start();
        try {
            Adb.Stream s = null;
            for (long end = SystemClock.elapsedRealtime() + 8000; s == null; ) {
                try { s = a.open("localabstract:scrcpy_" + name); }
                catch (java.io.EOFException e) { // scrcpy luistert nog niet
                    if (turn.get() != mine) return;
                    if (SystemClock.elapsedRealtime() > end) throw e;
                    SystemClock.sleep(100);
                }
            }
            film = s;
            if (turn.get() != mine) return;
            read(new DataInputStream(s.input()), mine, out);
        } finally {
            if (turn.get() == mine) Log.w("DexTV", "scrcpy: " + said);
            if (film != null) film.close();
            film = null;
            server.close();
        }
    }

    /** Het formaat staat in doc/develop.md van scrcpy. */
    private void read(DataInputStream in, int mine, Screen out) throws IOException {
        try {
            if (in.readInt() != 0x68323634) throw new Problem(t("scrcpy kan het DeX-scherm niet opnemen."));
            while (turn.get() == mine) {
                long head = in.readLong();
                int n = in.readInt();
                if (head < 0) { out.size((int) head, n); continue; }
                if (n < 0 || n > BIGGEST) throw new IOException("Onverwacht stuk beeld");
                byte[] b = new byte[n];
                in.readFully(b);
                if (turn.get() == mine) out.video((head >> 62 & 1) != 0, (head >> 61 & 1) != 0, b);
            }
        } catch (java.io.EOFException e) { /* scrcpy stopte */ }
    }

    /** Zet scrcpy klaar waar adb het kan starten, en kijkt na of het de echte is. */
    private void install(Adb a) throws IOException {
        String check = "sha256sum " + FILE + " 2>/dev/null";
        if (a.run(check).startsWith(SHA)) return;
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        InputStream in = c.getAssets().open("scrcpy/scrcpy-server");
        try { byte[] b = new byte[65536]; for (int n; (n = in.read(b)) > 0; ) all.write(b, 0, n); } finally { in.close(); }
        Adb.Stream s = a.open("exec:head -c " + all.size() + " > " + FILE + " && echo klaar");
        try { s.write(all.toByteArray()); s.read(); } finally { s.close(); }
        if (!a.run(check).startsWith(SHA)) throw new Problem(t("scrcpy kon niet op de tablet gezet worden."));
    }

    // ---------------------------------------------------------------- verbinden

    private Adb connect() throws IOException {
        Adb a = adb;
        if (a != null) {
            try { a.run("true"); return a; } catch (IOException e) { a.close(); adb = null; }
        }
        boolean on = Settings.Global.getInt(c.getContentResolver(), WIFI, 0) == 1;
        if (!on && !allowed()) throw new Problem(t("Zet draadloze foutopsporing aan op je tablet."));
        if (stopped) throw new Problem(t("DeX TV stopt.")); // dan niets meer aanzetten
        if (!on) { store.adbLeft(true); turnedOn = true; Settings.Global.putInt(c.getContentResolver(), WIFI, 1); }
        Identity me = new Identity(key(c));
        for (int i = 0; i < 3 && !stopped; i++) {
            int port = port(CONNECT, 4000);
            if (port == 0) continue;
            try { return adb = new Adb("127.0.0.1", port, me); }
            catch (java.net.ConnectException e) { SystemClock.sleep(300); } // een oud adres
        }
        if (Settings.Global.getInt(c.getContentResolver(), WIFI, 0) != 1)
            throw new Problem(t("Android hield draadloze foutopsporing tegen. Zet ze aan op je tablet en vink Always allow on this network aan."));
        throw new Problem(t("Ik vind draadloze foutopsporing niet. Zit de tablet op wifi?"));
    }

    private int port(String type, int millis) {
        return portsForTest != null ? portsForTest.find(type, millis) : new Search(c, type).run(millis);
    }

    /** Android maakt de poort bekend via mDNS; we nemen enkel de aankondiging van deze tablet zelf. */
    private static final class Search implements NsdManager.DiscoveryListener {
        private final NsdManager nsd;
        private final String type;
        private int port;
        private boolean busy, failed;
        private final java.util.ArrayDeque<NsdServiceInfo> queue = new java.util.ArrayDeque<NsdServiceInfo>();

        Search(Context c, String type) {
            nsd = c.getSystemService(NsdManager.class);
            this.type = type;
        }

        int run(int millis) {
            nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, this);
            long end = SystemClock.elapsedRealtime() + millis;
            synchronized (this) {
                try {
                    for (long left; port == 0 && !failed && (left = end - SystemClock.elapsedRealtime()) > 0; ) wait(left);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
            if (!failed) try { nsd.stopServiceDiscovery(this); } catch (IllegalArgumentException e) { /* al gestopt */ }
            return port;
        }

        /** Android zoekt maar één dienst tegelijk op. */
        private synchronized void next() {
            if (busy || queue.isEmpty() || port != 0) return;
            busy = true;
            nsd.resolveService(queue.poll(), new NsdManager.ResolveListener() {
                @Override public void onResolveFailed(NsdServiceInfo i, int code) { done(0); }
                @Override public void onServiceResolved(NsdServiceInfo i) { done(ours(i.getHost()) ? i.getPort() : 0); }
            });
        }

        private synchronized void done(int found) {
            busy = false;
            if (found != 0) { port = found; notifyAll(); } else next();
        }

        private static boolean ours(InetAddress a) {
            try { return a != null && NetworkInterface.getByInetAddress(a) != null; } catch (IOException e) { return false; }
        }

        @Override public synchronized void onServiceFound(NsdServiceInfo i) { queue.add(i); next(); }
        @Override public void onServiceLost(NsdServiceInfo i) {}
        @Override public void onDiscoveryStarted(String t) {}
        @Override public void onDiscoveryStopped(String t) {}
        @Override public synchronized void onStartDiscoveryFailed(String t, int code) { failed = true; notifyAll(); }
        @Override public void onStopDiscoveryFailed(String t, int code) {}
    }
}
