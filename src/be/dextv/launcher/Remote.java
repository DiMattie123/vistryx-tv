// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.launcher;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import be.dextv.link.Link;
import be.dextv.link.Pair;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

/**
 * Laat de app op je gsm DeX TV bedienen. Antwoordt enkel toestellen op hetzelfde lokale netwerk; er gaat niets via het
 * internet. Een nieuwe gsm moet de pincode ingeven die op de tv verschijnt. Wat niet in een thread staat, loopt op de hoofdthread.
 */
final class Remote {
    interface Host {
        void command(String line);
        /** Een gsm kwam erbij (met zijn naam), of er veranderde iets anders (null). */
        void clients(String joined);
        /** Toon deze pincode op de tv, of haal ze weg (null). */
        void pin(String name, String pin);
        /** Koppel met draadloze foutopsporing; out krijgt null als het lukte. */
        void fast(String code, Fast.Paired out);
        /** Op de gsm gekozen: schermbeeld aan of uit, en vlot of gewoon. */
        void picture(boolean mirror, boolean fast);
        /** Een gsm met een oudere app wil koppelen; dat kan niet meer. */
        boolean tooOld();
        /** Op de gsm is een andere taal gekozen. */
        void language(String code);
    }

    private static final int MAX = 8, HELLO = 6000, SILENCE = 10000, TRIES = 3, PAIR_TIME = 90000;
    /** Na drie foute pincodes, over alle toestellen samen; elke keer langer tot er een koppeling lukt. */
    private static final int[] PAUSES = {30000, 60000, 300000};
    /** Vreemden: zoveel tegelijk per adres en samen, zo lang voor het koppelen begint, en zoveel berichten. */
    private static final int STRANGERS = 2, ALL_STRANGERS = 4, STRANGER_TIME = 10000, STRANGER_WORDS = 100;
    /** Zoveel pincodes zonder koppeling binnen deze tijd; daarna enkel nog met de instellingen open op de tv. */
    private static final int WINDOWS = 5, WINDOW_TIME = 600000;
    /** Zoveel beelden mogen er op weg zijn naar een gsm, een kwart tot een halve seconde. */
    private static final int LATE = 16;

    /** Voor de pagina in de instellingen. */
    static Runnable listener;

    private final Store store;
    private final Handler main;
    private final Host host;
    private final String name;
    private final ServerSocket server;
    private DatagramSocket finder;
    private final List<Client> clients = new CopyOnWriteArrayList<Client>();
    private volatile boolean stopped;
    private String fieldState = "field 0", mirrorState = "mirror 0", fastState = "fast 0", pictureState = "picture 0 0", langState = "lang nl", size;
    private byte[] config;

    private Client pairing;
    private String pin;
    private Pair attempt;
    /** Over alle toestellen en verbindingen heen, enkel op nul na een geslaagde koppeling. Op de hoofdthread. */
    private static int tries, paused;
    private static long pausedUntil;
    private static final java.util.ArrayDeque<Long> windows = new java.util.ArrayDeque<Long>();
    /** Wanneer de uitleg over een te oude gsm-app verscheen. Static: uit- en aanzetten van de afstandsbediening telt niet opnieuw. */
    private static final int OLD_WINDOWS = 3, OLD_WINDOW_TIME = 3600000;
    private static final java.util.ArrayDeque<Long> oldWindows = new java.util.ArrayDeque<Long>();

    /** De gsm-app die DeX TV bij zich heeft, om een oudere bij te werken. */
    private final AssetManager assets;
    private int newestCode;
    private String newestName;

    Remote(Context c, Store store, Handler main, Host host) throws IOException {
        this.store = store;
        this.main = main;
        this.host = host;
        name = Link.deviceName(c);
        assets = c.getAssets();
        try {
            String[] v = new String(bytes("gsm-app.txt"), StandardCharsets.UTF_8).trim().split(" ");
            newestCode = Integer.parseInt(v[0]);
            newestName = v[1];
        } catch (IOException e) {
            Log.w("DexTV", "Geen gsm-app aan boord", e);
        }
        server = listen();
        new Thread("gsm") { @Override public void run() { accept(); } }.start();
        try {
            finder = new DatagramSocket(null);
            finder.setReuseAddress(true);
            finder.bind(new InetSocketAddress(Link.FIND_PORT));
            new Thread("gsm-zoeken") { @Override public void run() { answer(); } }.start();
        } catch (IOException e) { // verbinden met het adres kan dan nog
            Log.w("DexTV", "Gsm's kunnen de tablet niet vanzelf vinden", e);
            if (finder != null) finder.close();
        }
    }

    private byte[] bytes(String asset) throws IOException {
        InputStream in = assets.open(asset);
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toByteArray();
        } finally {
            in.close();
        }
    }

    private static ServerSocket listen() throws IOException {
        IOException last = null;
        for (int i = 0; i < 5; i++) {
            ServerSocket s = new ServerSocket();
            try {
                s.setReuseAddress(true);
                s.bind(new InetSocketAddress(Link.PORT + i));
                return s;
            } catch (IOException e) { // bezet
                last = e;
                s.close();
            }
        }
        throw last;
    }

    String name() { return name; }
    int port() { return server.getLocalPort(); }

    /** Adres om zelf in te geven, of null zonder netwerk. */
    String address() {
        String ip = ip();
        return ip == null || port() == Link.PORT ? ip : ip + ":" + port();
    }

    boolean connected(String id) {
        for (Client c : clients) if (c.known && c.id.equals(id)) return true;
        return false;
    }

    void stop() {
        stopped = true;
        endPairing();
        if (finder != null) finder.close();
        try { server.close(); } catch (IOException e) { Log.w("DexTV", "Sluiten mislukt", e); }
        for (Client c : clients) c.close();
    }

    /** Deze gsm moet opnieuw koppelen. */
    void forget(String id) {
        store.removePhone(id);
        for (Client c : clients) if (id.equals(c.id)) c.close();
    }

    // ---------------------------------------------------------------- netwerk

    /** Het adres van de tablet op de wifi, anders op een netwerkkabel of eigen hotspot. Nooit het mobiele netwerk. */
    static String ip() {
        String best = null;
        int rank = 9;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name = n.getName();
                int r = name.startsWith("wlan") ? 0 : name.startsWith("eth") ? 1 : name.startsWith("swlan") || name.startsWith("ap") ? 2 : 9;
                if (r >= rank || !n.isUp()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (a instanceof Inet4Address && !a.isLinkLocalAddress()) { best = a.getHostAddress(); rank = r; }
                }
            }
        } catch (IOException e) {
            Log.w("DexTV", "Geen netwerkadres", e);
        }
        return best;
    }

    /** Zit dit toestel in hetzelfde lokale netwerk als de tablet? Het mobiele netwerk en VPN's tellen niet. */
    static boolean sameNetwork(InetAddress other) {
        if (!(other instanceof Inet4Address)) return false;
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isPointToPoint() || n.getName().startsWith("rmnet") || n.getName().startsWith("ccmni")) continue;
                for (InterfaceAddress a : n.getInterfaceAddresses()) {
                    if (a.getAddress() instanceof Inet4Address
                            && samePrefix(a.getAddress().getAddress(), other.getAddress(), a.getNetworkPrefixLength())) return true;
                }
            }
        } catch (IOException e) {
            Log.w("DexTV", "Netwerk onbekend", e);
        }
        return false;
    }

    static boolean samePrefix(byte[] a, byte[] b, int bits) {
        if (bits < 8 || bits > 32) return false;
        for (int i = 0; i < bits; i++) if (((a[i / 8] ^ b[i / 8]) >> (7 - i % 8) & 1) != 0) return false;
        return true;
    }

    /** Vreemden mogen de plaatsen van gekoppelde gsm's niet innemen. */
    private boolean full(InetAddress from) {
        int known = 0, strange = 0, here = 0;
        for (Client c : clients) {
            if (c.known) { known++; continue; }
            strange++;
            if (from.equals(c.socket.getInetAddress())) here++;
        }
        return known >= MAX || strange >= ALL_STRANGERS || here >= STRANGERS;
    }

    private void accept() {
        while (!stopped) {
            Socket s = null;
            try {
                s = server.accept();
                if (!sameNetwork(s.getInetAddress()) || full(s.getInetAddress())) { s.close(); continue; }
                final Client c = new Client(s);
                clients.add(c);
                main.postDelayed(new Runnable() { @Override public void run() { if (!c.known && c != pairing) c.close(); } }, STRANGER_TIME);
                if (stopped) c.close();
                new Thread("gsm-toestel") { @Override public void run() { c.serve(); } }.start();
            } catch (IOException e) {
                if (stopped) return;
                Log.w("DexTV", "Verbinding mislukt", e);
                try { if (s != null) s.close(); } catch (IOException x) { /* al dicht */ }
                rest();
            }
        }
    }

    /** Vertelt een zoekende gsm hoe de tablet heet en waar hij luistert. */
    private void answer() {
        byte[] buf = new byte[64];
        while (!stopped) {
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                finder.receive(p);
                if (!Link.ASK.equals(new String(buf, 0, p.getLength(), StandardCharsets.UTF_8)) || !sameNetwork(p.getAddress())) continue;
                byte[] a = (Link.ANSWER + " " + port() + " " + store.tabletId() + " " + name).getBytes(StandardCharsets.UTF_8);
                finder.send(new DatagramPacket(a, a.length, p.getSocketAddress()));
            } catch (IOException e) {
                if (stopped) return;
                Log.w("DexTV", "Zoekvraag mislukt", e);
                rest();
            }
        }
    }

    private static void rest() {
        try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ---------------------------------------------------------------- naar de gsm

    /** 0 = geen tekstveld, 1 = tekstveld, 2 = zoeken in DeX TV, 3 = wachtwoord. */
    void field(int state) { fieldState = tell(fieldState, "field " + state); }

    /** Een ander tekstveld van dezelfde soort: de gsm moet met een leeg vak beginnen. */
    void newField() { fieldState = ""; }

    void mirror(boolean on) {
        mirrorState = tell(mirrorState, "mirror " + (on ? 1 : 0));
        if (!on) for (Client c : clients) c.watching = c.filming = false;
    }

    /** 0 = gewoon beeld, 1 = vlot beeld maar nog te koppelen, 2 = vlot beeld. Een oudere gsm-app negeert dit. */
    void fast(int state) {
        fastState = tell(fastState, "fast " + state);
        if (state != 2) for (Client c : clients) c.filming = false;
    }

    /** Wat er in de instellingen staat, zodat gsm en tablet hetzelfde tonen. Een oudere gsm-app negeert dit. */
    void picture(boolean mirror, boolean fast) {
        pictureState = tell(pictureState, "picture " + (mirror ? 1 : 0) + " " + (fast ? 1 : 0));
    }

    /** De taal van de app is op beide dezelfde. Een oudere gsm-app negeert dit. */
    void language(String code) { langState = tell(langState, "lang " + code); }

    /** Kijkt er iemand naar het vlotte beeld? */
    boolean filmed() {
        for (Client c : clients) if (c.filming) return true;
        return false;
    }

    synchronized void size(int w, int h) {
        size = "size " + w + " " + h;
        config = null;
        for (Client c : clients) if (c.filming) { c.needKey = true; c.text(size); }
    }

    synchronized void video(boolean setup, boolean key, byte[] data) {
        byte[] all = new byte[data.length + 1];
        all[0] = (byte) (setup ? 1 : key ? 2 : 0);
        System.arraycopy(data, 0, all, 1, data.length);
        if (setup) config = all;
        for (Client c : clients) if (c.filming) c.film(all, setup, key);
    }

    /** Het vlotte beeld stopte; de gsm schakelt dan zelf over op het gewone. */
    void noVideo(String why) {
        synchronized (this) { size = null; config = null; }
        for (Client c : clients) if (c.filming) { c.filming = false; c.text("nofast " + why); }
        host.clients(null);
    }

    /** Wie nu begint, krijgt eerst wat de codec nodig heeft en dan het eerstvolgende volledige beeld. */
    private synchronized void film(Client c) {
        c.needKey = true;
        c.filming = true;
        if (size != null) c.text(size);
        if (config != null) c.film(config, true, false);
    }

    private String tell(String old, String now) {
        if (!old.equals(now)) tellAll(now);
        return now;
    }

    void tellAll(String s) { for (Client c : clients) if (c.known) c.text(s); }

    boolean watched() {
        for (Client c : clients) if (c.watching) return true;
        return false;
    }

    /** Kreeg minstens één kijker het vorige beeld al? Zo loopt het beeld op trage wifi niet achter. */
    boolean ready() {
        for (Client c : clients) if (c.watching && !c.busy) return true;
        return false;
    }

    /** De tegels voor de snelknoppen: per app het id, de naam en een klein beeld. */
    void apps(List<byte[]> tiles) {
        tellAll("apps " + tiles.size());
        for (Client c : clients) if (c.known) for (byte[] b : tiles) c.send(Link.APP, b);
    }

    /** Een klein beeld voor de keuzelijst; het vraagteken houdt het uit de snelknoppen. */
    void small(App a) { byte[] b = tile("?" + a.id, a); if (b != null) for (Client c : clients) if (c.known) c.send(Link.APP, b); }

    /** Eén app zoals de gsm ze leest: id, naam en beeld. */
    static byte[] tile(String id, App a) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try {
            java.io.DataOutputStream d = new java.io.DataOutputStream(b);
            d.writeUTF(id);
            d.writeUTF(a.label);
        } catch (IOException e) {
            return null;
        }
        a.card.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, b);
        return b.toByteArray();
    }

    void frame(byte[] jpeg) {
        for (Client c : clients) if (c.watching && !c.busy) { c.busy = true; c.send(Link.IMAGE, jpeg); }
    }

    // ---------------------------------------------------------------- aanmelden en koppelen

    private void welcome(Client c, String first) {
        if (stopped || !clients.contains(c)) return;
        // Dezelfde gsm die net wegviel: de oude verbinding meteen opruimen.
        for (Client o : clients) if (o != c && c.id.equals(o.id)) o.close();
        store.savePhone(c.id, null, c.name);
        c.known = true;
        c.text(first);
        c.text(mirrorState);
        c.text(fastState);
        c.text(pictureState);
        c.text(langState);
        c.text("can open");
        c.text("can choose");
        c.text(fieldState);
        host.clients(c.name);
        if (listener != null) listener.run();
    }

    private void askPin(final Client c) {
        if (stopped || !clients.contains(c)) return;
        long now = SystemClock.elapsedRealtime();
        // Dezelfde gsm die opnieuw begint, neemt zijn eigen plaats over.
        if (pairing != null && c.id.equals(pairing.id)) { Client old = pairing; endPairing(); old.close(); }
        if (pairing != null || now < pausedUntil) { c.last(pairing != null ? "busy" : "wait"); return; }
        while (!windows.isEmpty() && now - windows.peek() > WINDOW_TIME) windows.poll();
        if (windows.size() >= WINDOWS && listener == null) { c.last("menu"); return; }
        windows.add(now);
        pairing = c;
        pin = Link.pin();
        host.pin(c.name, pin);
        c.text("pin");
        main.postDelayed(tooLate, PAIR_TIME);
    }

    private final Runnable tooLate = new Runnable() {
        @Override public void run() {
            Client c = pairing;
            endPairing();
            if (c != null) c.last("late");
        }
    };

    /**
     * "pake": de gsm doet een poging, en die telt meteen, ook als hij daarna verbreekt. "proof": hij bewijst dat hij de pincode
     * kent. Pas dan bewijzen wij het ook en is hij gekoppeld.
     */
    private void prove(Client c, String s) {
        if (c != pairing) return;
        try {
            if (s.startsWith("pake ")) {
                if (tries >= TRIES || attempt != null) { c.close(); return; }
                tries++;
                Pair p = new Pair(false, pin, c.link);
                p.theirs(s.substring(5));
                attempt = p;
                c.text("pake " + p.message());
            } else if (s.startsWith("proof ") && attempt != null) {
                Pair p = attempt;
                attempt = null;
                if (p.proves(true, s.substring(6))) {
                    tries = paused = 0;
                    windows.clear();
                    endPairing();
                    store.savePhone(c.id, Link.hex(p.secret()), c.name);
                    welcome(c, "ok " + p.proof(false) + " " + store.tabletId() + " " + name);
                } else if (tries < TRIES) {
                    c.text("no " + (TRIES - tries));
                } else {
                    endPairing();
                    c.last("wait");
                }
            } else c.close();
        } catch (java.security.GeneralSecurityException e) {
            Log.w("DexTV", "Koppelen afgebroken", e);
            c.close();
        }
    }

    /** Zo lang staat de uitleg op de tv; pas daarna kan ze opnieuw verschijnen. */
    static final int OLD_TIME = 20000;
    String newest() { return newestName; }

    private void old() {
        long now = SystemClock.elapsedRealtime();
        if (stopped || !oldWindows.isEmpty() && now - oldWindows.peekLast() < OLD_TIME) return;
        // Iedereen op de wifi kan zich als een oude app voordoen. Drie keer per uur volstaat, tenzij je zelf bij Instellingen > Gsm staat.
        while (!oldWindows.isEmpty() && now - oldWindows.peek() > OLD_WINDOW_TIME) oldWindows.poll();
        if (oldWindows.size() >= OLD_WINDOWS && listener == null) return;
        if (host.tooOld()) oldWindows.add(now);
    }

    private void endPairing() {
        main.removeCallbacks(tooLate);
        if (pairing == null) return;
        pairing = null;
        pin = null;
        attempt = null;
        // Drie keer fout, ook als de gsm intussen verbrak: even wachten, dan een nieuwe pincode. Zo valt er niets te raden.
        if (tries >= TRIES) {
            tries = 0;
            pausedUntil = SystemClock.elapsedRealtime() + PAUSES[Math.min(paused++, PAUSES.length - 1)];
        }
        host.pin(null, null);
    }

    static byte[] apkForTest;
    static void resetPauseForTest() { pausedUntil = 0; tries = paused = 0; windows.clear(); oldWindows.clear(); }

    private final class Client {
        private final Socket socket;
        /** Eigen thread, zodat een trage gsm niemand ophoudt. */
        private final ExecutorService writer = Executors.newSingleThreadExecutor();
        private volatile Link link;
        volatile String id = "", name = "";
        volatile boolean known, watching, busy, filming, needKey;
        private final java.util.concurrent.atomic.AtomicInteger waiting = new java.util.concurrent.atomic.AtomicInteger();

        Client(Socket s) { socket = s; }

        void close() {
            watching = filming = false;
            writer.shutdownNow();
            try { socket.close(); } catch (IOException e) { /* al dicht */ }
        }

        void serve() {
            try {
                socket.setTcpNoDelay(true);
                socket.setSendBufferSize(128 << 10); // anders stapelt het beeld zich op in het systeem
                socket.setSoTimeout(HELLO);
                link = Link.accept(socket, new Link.Secrets() {
                    @Override public byte[] of(String id) { return store.phoneSecret(id); }
                });
                String hello = link.read().text();
                if (!hello.startsWith("hi ")) return;
                name = Link.cleanName(hello.substring(3));
                id = link.id;
                socket.setSoTimeout(SILENCE);
                main.post(new Runnable() {
                    @Override public void run() { if (link.pairing) askPin(Client.this); else welcome(Client.this, "ok"); }
                });
                for (int words = 0; ; ) {
                    String s = link.read().text();
                    if (!known && (++words > STRANGER_WORDS || !s.equals("o") && !(link.pairing && s.matches("(pake|proof) [0-9a-f]{64}")))) {
                        // Een gekoppelde gsm wacht op "ok" voor hij iets vraagt; dit is dus geen gsm-app van ons.
                        return;
                    }
                    if (s.equals("a")) busy = false;
                    else if (s.equals("o")) text("o");
                    else forward(s);
                }
            } catch (Link.Old e) {
                main.post(new Runnable() { @Override public void run() { old(); } });
            } catch (IOException e) {
                // De gsm ging weg of viel in slaap; hij verbindt zelf opnieuw.
            } catch (RuntimeException e) {
                Log.w("DexTV", "Onbegrijpelijk bericht van de gsm", e);
            } finally {
                clients.remove(this);
                close();
                main.post(new Runnable() { @Override public void run() { gone(); } });
            }
        }

        private void gone() {
            if (stopped) return;
            if (pairing == this) endPairing();
            if (!known) return;
            host.clients(null);
            if (listener != null) listener.run();
        }

        private void forward(final String s) {
            main.post(new Runnable() {
                @Override public void run() {
                    if (stopped) return;
                    if (!known) { prove(Client.this, s); return; }
                    if (s.startsWith("v ")) {
                        watching = s.equals("v 1") && mirrorState.equals("mirror 1");
                        busy = false;
                        filming = false;
                        if (s.equals("v 2") && mirrorState.equals("mirror 1") && fastState.equals("fast 2")) Remote.this.film(Client.this);
                        host.clients(null);
                    } else if (s.matches("adb [0-9]{6}")) {
                        host.fast(s.substring(4), new Fast.Paired() {
                            @Override public void done(String problem) { text(problem == null ? "adb ok" : "adb no " + problem); }
                        });
                    } else if (s.matches("set picture [01] [01]")) {
                        host.picture(s.charAt(12) == '1', s.charAt(14) == '1');
                    } else if (s.startsWith("set lang ") && java.util.Arrays.asList(be.dextv.link.Taal.CODES).contains(s.substring(9))) {
                        host.language(s.substring(9));
                    } else if (s.matches("version [0-9]{1,9}")) {
                        if (Integer.parseInt(s.substring(8)) < newestCode) text("newer " + newestName);
                    } else if (s.equals("update")) {
                        try { send(Link.UPDATE, apkForTest != null ? apkForTest : bytes("gsm-app.apk")); }
                        catch (IOException e) { Log.w("DexTV", "Gsm-app niet te lezen", e); }
                    } else host.command(s);
                }
            });
        }

        void text(String s) { send(Link.TEXT, s.getBytes(StandardCharsets.UTF_8)); }

        /** Op trage wifi slaan we beelden over tot het volgende volledige beeld, zodat de gsm niet achterloopt. */
        void film(final byte[] data, boolean setup, boolean key) {
            if (key && waiting.get() < LATE / 4) needKey = false;
            else if (waiting.get() > LATE) needKey = true;
            if (needKey && !setup) return;
            waiting.incrementAndGet();
            try {
                writer.execute(new Runnable() {
                    @Override public void run() {
                        try { link.write(Link.VIDEO, data); } catch (IOException e) { close(); } finally { waiting.decrementAndGet(); }
                    }
                });
            } catch (RejectedExecutionException e) { /* net gesloten */ }
        }

        /** Laatste bericht, en dan dicht. */
        void last(String s) {
            text(s);
            try {
                writer.execute(new Runnable() { @Override public void run() { close(); } });
            } catch (RejectedExecutionException e) { /* al dicht */ }
        }

        void send(final int type, final byte[] data) {
            try {
                writer.execute(new Runnable() {
                    @Override public void run() {
                        try { link.write(type, data); } catch (IOException e) { close(); }
                    }
                });
            } catch (RejectedExecutionException e) { /* net gesloten */ }
        }
    }
}
