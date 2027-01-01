// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.remote;

import static dimattie123.vistryx.link.Language.t;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Network;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import dimattie123.vistryx.link.Link;
import dimattie123.vistryx.link.Pair;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.GeneralSecurityException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * One connection to one tablet, which repairs itself until stop(). Everything on the network happens in its own
 * threads, and after stop() nothing comes in any more; so a new attempt always starts with a clean slate.
 */
final class Conn {
    /** Always on the main thread. */
    interface Listener {
        void connecting();
        void connected(Tablets.Tablet t);
        /** Ask for the PIN; left is the number of attempts that remain, or 0 at the first question. */
        void pin(int left);
        /** The tablet says it doesn't know this phone. That may also be someone else, so never pair again automatically. */
        void unknown(Tablets.Tablet t);
        /** Pairing fails; the text says why. */
        void failed(String why);
        void text(String s);
        void app(String id, String name, Bitmap tile);
        /** The new version of this app, from the DeX device. */
    }

    private static final int CONNECT = 1500, SILENCE = 7000, BEAT = 2500, PAUSE = 350;

    static volatile int ignoredForTest;
    private final Context c;
    private final Tablets store;
    private final Listener out;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService writer = Executors.newSingleThreadScheduledExecutor();
    private final Object wake = new Object();
    private volatile boolean stopped;
    private volatile Tablets.Tablet tablet;
    private volatile Socket socket;
    private volatile Link link;
    private volatile boolean up;
    /** The pairing attempt that is running now. */
    private volatile Pair attempt;
    private Finder finder;
    private boolean moved;

    Conn(Context c, Tablets store, Tablets.Tablet t, Listener out) {
        this.c = c.getApplicationContext();
        this.store = store;
        this.out = out;
        tablet = t;
        writer.scheduleWithFixedDelay(new Runnable() { @Override public void run() { if (link != null) write("o"); } }, BEAT, BEAT, TimeUnit.MILLISECONDS);
        new Thread("tablet") { @Override public void run() { loop(); } }.start();
    }

    boolean up() { return up && !stopped; }

    void stop() {
        if (stopped) return;
        stopped = true;
        up = false;
        main.removeCallbacksAndMessages(null);
        writer.shutdownNow();
        close(socket);
        synchronized (wake) { wake.notifyAll(); }
    }

    /** While the connection is gone, commands are dropped: otherwise the TV would catch up on a whole series later. */
    void send(final String s) {
        if (link == null) return;
        try { writer.execute(new Runnable() { @Override public void run() { write(s); } }); }
        catch (RejectedExecutionException e) { /* just stopped */ }
    }

    /** One attempt with this PIN. The PIN itself doesn't go over the network, see Pair. */
    void pin(final String code) {
        try {
            writer.execute(new Runnable() {
                @Override public void run() {
                    Link l = link;
                    if (l == null || !l.pairing || up) return;
                    try {
                        Pair p = new Pair(true, code, l);
                        attempt = p;
                        write("pake " + p.message());
                    } catch (GeneralSecurityException e) {
                        Log.w("VistryxRemote", "Pairing failed", e);
                        close(socket);
                    }
                }
            });
        } catch (RejectedExecutionException e) { /* just stopped */ }
    }

    private void write(String s) {
        Link l = link;
        if (l == null) return;
        try { l.write(s); } catch (IOException e) { close(socket); }
    }

    private static void close(Socket s) {
        try { if (s != null) s.close(); } catch (IOException e) { /* already closed */ }
    }

    private void post(final Runnable r) {
        main.post(new Runnable() { @Override public void run() { if (!stopped) r.run(); } });
    }

    private void loop() {
        try {
            while (!stopped) {
                post(new Runnable() { @Override public void run() { out.connecting(); } });
                Tablets.Tablet t = tablet;
                boolean had = false;
                try {
                    had = session(t);
                } catch (Link.Unknown e) {
                    final Tablets.Tablet who = t;
                    post(new Runnable() { @Override public void run() { stop(); out.unknown(who); } });
                    return;
                } catch (Link.Old | Link.Behind e) {
                    fail(t("remote.connect.versionsDiffer"));
                    return;
                } catch (IOException e) {
                    if (!stopped) Log.i("VistryxRemote", "Connection lost: " + e);
                } catch (RuntimeException e) {
                    Log.w("VistryxRemote", "Unexpected message", e);
                } finally {
                    up = false;
                    link = null;
                    close(socket);
                }
                if (stopped) return;
                if (t.secret == null && tablet.secret == null) {
                    fail(had ? t("remote.pairing.stopped")
                            : t("remote.connect.noAnswerPrefix") + t.name + t("remote.connect.noAnswerSuffix"));
                    return;
                }
                lookAround();
                synchronized (wake) {
                    if (!moved && !stopped) wake.wait(PAUSE);
                    moved = false;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            Finder f = finder;
            if (f != null) f.stop();
        }
    }

    private void fail(final String why) {
        post(new Runnable() { @Override public void run() { stop(); out.failed(why); } });
    }

    /** Perhaps the router gave the tablet another address: search by its id while we keep trying. */
    private void lookAround() {
        if (finder != null) return;
        finder = new Finder(c, new Finder.Listener() {
            @Override public void found(Tablets.Tablet f) {
                Tablets.Tablet t = tablet;
                if (!f.id.equals(t.id) || up) return;
                tablet = t.at(f.host, f.port);
                synchronized (wake) { moved = true; wake.notifyAll(); }
            }
        });
    }

    /** Returns true if the tablet answered. Otherwise it only comes back with an error. */
    private boolean session(Tablets.Tablet t) throws IOException {
        Link l;
        try {
            Socket s = open(t);
            if (s == null) return false;
            l = Link.connect(s, store.me(), t.secret);
        } catch (Link.Older e) { // perhaps a VISTRYX TV up to beta-22
            close(socket);
            Socket s = open(t);
            if (s == null) return false;
            l = Link.connectOld(s, store.me(), t.secret);
        }
        l.write("hi " + Link.deviceName(c));
        link = l;
        while (true) {
            Link.Message m;
            try {
                m = l.read();
            } catch (IOException e) {
                if (t.secret == null && tablet.secret == null) return true;
                throw e;
            }
            if (stopped) return true;
            if (!up && m.type != Link.TEXT) throw new IOException("Unexpected message"); // first the proof, only then the rest
            if (m.type == Link.APP) app(m.data);
            else if (m.type == Link.UPDATE) ignoredForTest = m.data.length; // this app installs nothing
            else if (up) { if (!m.text().equals("o")) text(m.text()); }
            else if (greeting(t, m.text())) return true;
        }
    }

    /** A new connection with the tablet, or null if we stopped. */
    private Socket open(Tablets.Tablet t) throws IOException {
        Socket s = socket = new Socket();
        if (stopped) return null;
        Network w = Finder.wifi(c);
        if (w != null) {
            try { w.bindSocket(s); } catch (IOException e) { Log.i("VistryxRemote", "Can't choose Wi-Fi: " + e); }
        }
        s.connect(new InetSocketAddress(t.host, t.port), CONNECT);
        s.setTcpNoDelay(true);
        s.setSoTimeout(SILENCE);
        return s;
    }

    /** Messages before we are connected. Returns true if it stops here. */
    private boolean greeting(Tablets.Tablet t, String s) throws IOException {
        boolean pairing = t.secret == null;
        if (pairing && s.startsWith("pake ")) {
            Pair p = attempt;
            if (p == null) throw new IOException("Unexpected message");
            try { p.theirs(s.substring(5)); send("proof " + p.proof(true)); } catch (GeneralSecurityException e) { throw new IOException(e); }
        } else if (pairing ? s.startsWith("ok ") : s.equals("ok")) {
            if (pairing) { // ok <proof> <id> <name>: the tablet knows the PIN too
                String[] f = s.split(" ", 4);
                Pair p = attempt;
                try {
                    if (p == null || f.length < 4 || !f[2].matches("[0-9a-f]{1,64}") || !p.proves(false, f[1])) throw new IOException("The tablet did not prove the PIN");
                    t = new Tablets.Tablet(f[2], Link.cleanName(f[3]), t.host, t.port, p.secret());
                } catch (GeneralSecurityException e) { throw new IOException(e); }
                attempt = null;
            }
            tablet = t;
            store.save(t);
            up = true;
            if (finder != null) { finder.stop(); finder = null; }
            final Tablets.Tablet now = t;
            post(new Runnable() { @Override public void run() { out.connected(now); } });
        } else if (pairing && (s.equals("pin") || s.matches("no [0-9]"))) {
            attempt = null;
            final int left = s.equals("pin") ? 0 : Integer.parseInt(s.substring(3));
            post(new Runnable() { @Override public void run() { out.pin(left); } });
        } else if (!s.equals("o")) {
            if (!pairing) throw new IOException("Unexpected answer");
            fail(s.equals("busy") ? t("remote.pairing.busy")
                    : s.equals("menu") ? t("remote.pairing.openTvSettings")
                    : s.equals("late") ? t("remote.pairing.pinExpired")
                    : t("remote.pairing.tooManyPins"));
            return true;
        }
        return false;
    }

    private void text(final String s) { post(new Runnable() { @Override public void run() { out.text(s); } }); }


    private void app(byte[] data) throws IOException {
        java.io.ByteArrayInputStream b = new java.io.ByteArrayInputStream(data);
        java.io.DataInputStream d = new java.io.DataInputStream(b);
        final String id = d.readUTF(), name = d.readUTF();
        final Bitmap tile = BitmapFactory.decodeStream(b);
        post(new Runnable() { @Override public void run() { out.app(id, name, tile); } });
    }

}
