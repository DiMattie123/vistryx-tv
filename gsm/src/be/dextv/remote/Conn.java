package be.dextv.remote;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Network;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import be.dextv.link.Link;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Eén verbinding met één tablet, die zichzelf herstelt tot stop(). Alles op het netwerk gebeurt in eigen threads, en na
 * stop() komt er niets meer binnen; een nieuwe poging begint dus altijd met een schone lei.
 */
final class Conn {
    /** Altijd op de hoofdthread. */
    interface Listener {
        void connecting();
        void connected(Tablets.Tablet t);
        /** Vraag de pincode; left is het aantal pogingen dat overblijft, of 0 bij de eerste vraag. */
        void pin(int left);
        /** Koppelen lukt niet; de tekst zegt waarom. */
        void failed(String why);
        void text(String s);
        void image(Bitmap b);
        void app(String id, String name, Bitmap tile);
        /** De nieuwe versie van deze app, van de tablet. */
        void update(byte[] apk);
        /** Vlot beeld, zie Link.VIDEO. Komt voor de snelheid op de thread van het netwerk. */
        void video(byte[] data);
    }

    private static final int CONNECT = 1500, SILENCE = 7000, BEAT = 2500, PAUSE = 350;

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

    /** Terwijl de verbinding weg is, vervallen opdrachten: anders zou de tv straks een hele reeks inhalen. */
    void send(final String s) {
        if (link == null) return;
        try { writer.execute(new Runnable() { @Override public void run() { write(s); } }); }
        catch (RejectedExecutionException e) { /* net gestopt */ }
    }

    private void write(String s) {
        Link l = link;
        if (l == null) return;
        try { l.write(s); } catch (IOException e) { close(socket); }
    }

    private static void close(Socket s) {
        try { if (s != null) s.close(); } catch (IOException e) { /* al dicht */ }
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
                } catch (Link.Unknown e) { // op de tablet vergeten: opnieuw koppelen
                    tablet = t.with(null);
                    continue;
                } catch (IOException e) {
                    if (!stopped) Log.i("DexTVRemote", "Verbinding weg: " + e);
                } catch (RuntimeException e) {
                    Log.w("DexTVRemote", "Onverwacht bericht", e);
                } finally {
                    up = false;
                    link = null;
                    close(socket);
                }
                if (stopped) return;
                if (t.secret == null && tablet.secret == null) {
                    fail(had ? "De tablet brak het koppelen af. Probeer het opnieuw."
                            : "Geen antwoord van " + t.name + ". Staat DeX aan, en zit je gsm op dezelfde wifi?");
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

    /** Misschien kreeg de tablet een ander adres van de router: zoeken op zijn id terwijl we blijven proberen. */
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

    /** Geeft true als de tablet antwoordde. Komt anders enkel terug met een fout. */
    private boolean session(Tablets.Tablet t) throws IOException {
        Socket s = socket = new Socket();
        if (stopped) return false;
        Network w = Finder.wifi(c);
        if (w != null) {
            try { w.bindSocket(s); } catch (IOException e) { Log.i("DexTVRemote", "Wifi niet te kiezen: " + e); }
        }
        s.connect(new InetSocketAddress(t.host, t.port), CONNECT);
        s.setTcpNoDelay(true);
        s.setSoTimeout(SILENCE);
        Link l = Link.connect(s, store.me(), t.secret);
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
            if (m.type == Link.IMAGE) image(m.data);
            else if (m.type == Link.APP) app(m.data);
            else if (m.type == Link.VIDEO) out.video(m.data);
            else if (m.type == Link.UPDATE) update(m.data);
            else if (up) { if (!m.text().equals("o")) text(m.text()); }
            else if (greeting(t, m.text())) return true;
        }
    }

    /** Berichten voor we verbonden zijn. Geeft true als het hier stopt. */
    private boolean greeting(Tablets.Tablet t, String s) {
        if (s.equals("ok") || s.startsWith("ok ")) {
            if (s.length() > 2) { // net gekoppeld: ok <geheim> <id> <naam>
                String[] f = s.split(" ", 4);
                t = new Tablets.Tablet(f[2], Link.cleanName(f[3]), t.host, t.port, Link.bytes(f[1]));
            }
            tablet = t;
            store.save(t);
            up = true;
            if (finder != null) { finder.stop(); finder = null; }
            final Tablets.Tablet now = t;
            post(new Runnable() { @Override public void run() { out.connected(now); } });
        } else if (s.equals("pin") || s.startsWith("no ")) {
            final int left = s.equals("pin") ? 0 : Integer.parseInt(s.substring(3));
            post(new Runnable() { @Override public void run() { out.pin(left); } });
        } else if (!s.equals("o")) {
            fail(s.equals("busy") ? "Er is al een andere gsm aan het koppelen. Probeer het zo meteen opnieuw."
                    : s.equals("late") ? "De pincode is verlopen. Probeer het opnieuw."
                    : "Te veel foute pincodes. Wacht een halve minuut en probeer het opnieuw.");
            return true;
        }
        return false;
    }

    private void text(final String s) { post(new Runnable() { @Override public void run() { out.text(s); } }); }

    private void update(final byte[] apk) { post(new Runnable() { @Override public void run() { out.update(apk); } }); }

    private void app(byte[] data) throws IOException {
        java.io.ByteArrayInputStream b = new java.io.ByteArrayInputStream(data);
        java.io.DataInputStream d = new java.io.DataInputStream(b);
        final String id = d.readUTF(), name = d.readUTF();
        final Bitmap tile = BitmapFactory.decodeStream(b);
        post(new Runnable() { @Override public void run() { out.app(id, name, tile); } });
    }

    private void image(byte[] jpeg) {
        final Bitmap b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length);
        post(new Runnable() {
            @Override public void run() {
                if (b != null) out.image(b);
                send("a"); // klaar voor het volgende beeld
            }
        });
    }
}
