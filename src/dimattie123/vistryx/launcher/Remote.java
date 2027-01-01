// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.launcher;

import android.content.Context;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import dimattie123.vistryx.link.Link;
import dimattie123.vistryx.link.Pair;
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
 * Lets the app on your phone control VISTRYX TV. Only answers devices on the same local network; nothing goes over the
 * internet. A new phone has to enter the PIN that appears on the TV. Anything not in a thread runs on the main thread.
 */
final class Remote {
    interface Host {
        void command(String line);
        /** A phone was added (with its name), or something else changed (null). */
        void clients(String joined);
        /** Show this PIN on the TV, or take it away (null). */
        void pin(String name, String pin);
        /** Did it fail to show the last PIN anywhere? */
        boolean pinFailed();
        /** Another language was chosen on the phone. */
        void language(String code);
    }

    private static final int MAX = 8, HELLO = 6000, SILENCE = 10000, TRIES = 3, PAIR_TIME = 90000;
    /** After three wrong PINs, for all devices together; longer every time until a pairing succeeds. */
    private static final int[] PAUSES = {30000, 60000, 300000};
    /** Strangers: this many at once per address and together, this long before pairing begins, and this many messages. */
    private static final int STRANGERS = 2, ALL_STRANGERS = 4, STRANGER_TIME = 10000, STRANGER_WORDS = 100;
    /** This many PINs without a pairing within this time; after that only with the settings open on the TV. */
    private static final int WINDOWS = 5, WINDOW_TIME = 600000;

    /** For the page in the settings. */
    static Runnable listener;

    private final Store store;
    private final Handler main;
    private final Host host;
    private final String name;
    private final ServerSocket server;
    private DatagramSocket finder;
    private final List<Client> clients = new CopyOnWriteArrayList<Client>();
    private volatile boolean stopped;
    private String fieldState = "field 0", langState = "lang nl", doesState = "";

    private Client pairing;
    private String pin;
    private Pair attempt;
    /** Across all devices and connections, only back to zero after a successful pairing. On the main thread. */
    private static int tries, paused;
    private static long pausedUntil;
    private static final java.util.ArrayDeque<Long> windows = new java.util.ArrayDeque<Long>();

    /** The phone app that VISTRYX TV carries with it, to update an older one. */
    private final AssetManager assets;
    private int newestCode;
    private String newestName;
    static byte[] apkForTest;

    Remote(Context c, Store store, Handler main, Host host) throws IOException {
        this.store = store;
        this.main = main;
        this.host = host;
        name = Link.deviceName(c);
        assets = c.getAssets();
        try {
            String[] v = new String(bytes("phone-app.txt"), StandardCharsets.UTF_8).trim().split(" ");
            newestCode = Integer.parseInt(v[0]);
            newestName = v[1];
        } catch (IOException e) {
            Log.w("Vistryx", "No phone app included", e);
        }
        server = listen();
        new Thread("phone") { @Override public void run() { accept(); } }.start();
        try {
            finder = new DatagramSocket(null);
            finder.setReuseAddress(true);
            finder.bind(new InetSocketAddress(Link.FIND_PORT));
            new Thread("phone-search") { @Override public void run() { answer(); } }.start();
        } catch (IOException e) { // connecting with the address is still possible then
            Log.w("Vistryx", "Phones can't find the tablet by themselves", e);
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
            } catch (IOException e) { // in use
                last = e;
                s.close();
            }
        }
        throw last;
    }

    String name() { return name; }
    int port() { return server.getLocalPort(); }

    /** Address to enter yourself, or null without a network. */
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
        try { server.close(); } catch (IOException e) { Log.w("Vistryx", "Could not close", e); }
        for (Client c : clients) c.close();
    }

    /** This phone has to pair again. */
    void forget(String id) {
        store.removePhone(id);
        for (Client c : clients) if (id.equals(c.id)) c.close();
    }

    // ---------------------------------------------------------------- network

    /** The address of the tablet on the Wi-Fi, otherwise on a network cable or your own hotspot. Never the mobile network. */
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
            Log.w("Vistryx", "No network address", e);
        }
        return best;
    }

    /** Is this device in the same local network as the tablet? The mobile network and VPNs don't count. */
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
            Log.w("Vistryx", "Network unknown", e);
        }
        return false;
    }

    static boolean samePrefix(byte[] a, byte[] b, int bits) {
        if (bits < 8 || bits > 32) return false;
        for (int i = 0; i < bits; i++) if (((a[i / 8] ^ b[i / 8]) >> (7 - i % 8) & 1) != 0) return false;
        return true;
    }

    /** Strangers must not take the places of paired phones. */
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
                new Thread("phone-device") { @Override public void run() { c.serve(); } }.start();
            } catch (IOException e) {
                if (stopped) return;
                Log.w("Vistryx", "Connection failed", e);
                try { if (s != null) s.close(); } catch (IOException x) { /* already closed */ }
                rest();
            }
        }
    }

    /** Tells a searching phone what the tablet is called and where it listens. */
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
                Log.w("Vistryx", "Search request failed", e);
                rest();
            }
        }
    }

    private static void rest() {
        try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ---------------------------------------------------------------- to the phone

    /** 0 = no text field, 1 = text field, 2 = search in VISTRYX TV, 3 = password. */
    void field(int state) { fieldState = tell(fieldState, "field " + state); }

    /** Another text field of the same kind: the phone has to start with an empty box. */
    void newField() { fieldState = ""; }

    /** The language of the app is the same on both. An older phone app ignores this. */
    void language(String code) { langState = tell(langState, "lang " + code); }

    /** What this device can do; the phone adapts to that. */
    void does(String s) { doesState = tell(doesState, s); }

    private String tell(String old, String now) {
        if (!old.equals(now)) tellAll(now);
        return now;
    }

    void tellAll(String s) { for (Client c : clients) if (c.known) c.text(s); }

    /** The tiles for the shortcuts: per app the id, the name and a small image. */
    void apps(List<byte[]> tiles) {
        tellAll("apps " + tiles.size());
        for (Client c : clients) if (c.known) for (byte[] b : tiles) c.send(Link.APP, b);
    }

    /** A small image for the list of choices; the question mark keeps it out of the shortcuts. */
    void small(App a) { byte[] b = tile("?" + a.id, a); if (b != null) for (Client c : clients) if (c.known) c.send(Link.APP, b); }

    /** One app as the phone reads it: id, name and image. */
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

    // ---------------------------------------------------------------- signing in and pairing

    private void welcome(Client c, String first) {
        if (stopped || !clients.contains(c)) return;
        // The same phone that just dropped out: clean up the old connection right away.
        for (Client o : clients) if (o != c && c.id.equals(o.id)) o.close();
        store.savePhone(c.id, null, c.name);
        c.known = true;
        c.text(first);
        c.text(langState);
        if (!doesState.isEmpty()) c.text(doesState);
        c.text("can open");
        c.text("can choose");
        c.text("can full");
        c.text(fieldState);
        host.clients(c.name);
        if (listener != null) listener.run();
    }

    private void askPin(final Client c) {
        if (stopped || !clients.contains(c)) return;
        long now = SystemClock.elapsedRealtime();
        // The same phone starting again takes over its own place.
        if (pairing != null && c.id.equals(pairing.id)) { Client old = pairing; endPairing(); old.close(); }
        if (pairing != null || now < pausedUntil) { c.last(pairing != null ? "busy" : "wait"); return; }
        while (!windows.isEmpty() && now - windows.peek() > WINDOW_TIME) windows.poll();
        if (windows.size() >= WINDOWS && listener == null && SetupActivity.open == null) { c.last("menu"); return; }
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
     * "pake": the phone makes an attempt, and that counts right away, also if it disconnects afterwards. "proof": it
     * proves that it knows the PIN. Only then do we prove it too and is it paired.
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
            Log.w("Vistryx", "Pairing stopped", e);
            c.close();
        }
    }

    private void endPairing() {
        main.removeCallbacks(tooLate);
        if (pairing == null) return;
        pairing = null;
        // A PIN that nobody could see doesn't count. Wrong attempts (tries) do keep counting.
        if (host.pinFailed() && !windows.isEmpty()) windows.removeLast();
        pin = null;
        attempt = null;
        // Wrong three times, also if the phone disconnected in the meantime: wait a moment, then a new PIN. That way there is nothing to guess.
        if (tries >= TRIES) {
            tries = 0;
            pausedUntil = SystemClock.elapsedRealtime() + PAUSES[Math.min(paused++, PAUSES.length - 1)];
        }
        host.pin(null, null);
    }

    static void resetPauseForTest() { pausedUntil = 0; tries = paused = 0; windows.clear(); }

    private final class Client {
        private final Socket socket;
        /** Its own thread, so a slow phone holds nobody up. */
        private final ExecutorService writer = Executors.newSingleThreadExecutor();
        private volatile Link link;
        volatile String id = "", name = "";
        volatile boolean known;

        Client(Socket s) { socket = s; }

        void close() {
            writer.shutdownNow();
            try { socket.close(); } catch (IOException e) { /* already closed */ }
        }

        void serve() {
            try {
                socket.setTcpNoDelay(true);
                socket.setSendBufferSize(128 << 10); // otherwise the images pile up in the system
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
                        // A paired phone waits for "ok" before it asks anything; so this is not a phone app of ours.
                        return;
                    }
                    if (s.equals("o")) text("o");
                    else forward(s);
                }
            } catch (Link.Old e) {
                Log.i("Vistryx", "This phone app does not fit this version");
            } catch (IOException e) {
                // The phone went away or fell asleep; it connects again by itself.
            } catch (RuntimeException e) {
                Log.w("Vistryx", "Message from the phone not understood", e);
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
                    if (s.startsWith("set lang ") && java.util.Arrays.asList(dimattie123.vistryx.link.Language.CODES).contains(s.substring(9))) {
                        host.language(s.substring(9));
                    } else if (s.matches("version [0-9]{1,9} fixed")) {
                        // This phone app may not install anything, so we don't offer it anything.
                        Report.phone(s + ", on board " + newestCode);
                    } else if (s.matches("version [0-9]{1,9}")) {
                        Report.phone("version " + s.substring(8) + ", on board " + newestCode);
                        if (Integer.parseInt(s.substring(8)) < newestCode) text("newer " + newestName);
                    } else if (s.equals("update")) {
                        try { send(Link.UPDATE, apkForTest != null ? apkForTest : bytes("phone-app.apk")); }
                        catch (IOException e) { Log.w("Vistryx", "Could not read the phone app", e); }
                    } else host.command(s);
                }
            });
        }

        void text(String s) { send(Link.TEXT, s.getBytes(StandardCharsets.UTF_8)); }

        /** Last message, and then closed. */
        void last(String s) {
            text(s);
            try {
                writer.execute(new Runnable() { @Override public void run() { close(); } });
            } catch (RejectedExecutionException e) { /* already closed */ }
        }

        void send(final int type, final byte[] data) {
            try {
                writer.execute(new Runnable() {
                    @Override public void run() {
                        try { link.write(type, data); } catch (IOException e) { close(); }
                    }
                });
            } catch (RejectedExecutionException e) { /* just closed */ }
        }
    }
}
