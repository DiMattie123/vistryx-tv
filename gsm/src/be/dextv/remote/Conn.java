// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.remote;

import static be.dextv.link.Taal.t;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Network;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import be.dextv.link.Link;
import be.dextv.link.Pair;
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
        /** De tablet zegt dat hij deze gsm niet kent. Dat kan ook iemand anders zijn, dus nooit vanzelf opnieuw koppelen. */
        void unknown(Tablets.Tablet t);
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
    /** De poging om te koppelen die nu loopt. */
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

    /** Terwijl de verbinding weg is, vervallen opdrachten: anders zou de tv straks een hele reeks inhalen. */
    void send(final String s) {
        if (link == null) return;
        try { writer.execute(new Runnable() { @Override public void run() { write(s); } }); }
        catch (RejectedExecutionException e) { /* net gestopt */ }
    }

    /** Eén poging met deze pincode. Ze gaat zelf niet over het netwerk, zie Pair. */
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
                        Log.w("DexTVRemote", "Koppelen lukt niet", e);
                        close(socket);
                    }
                }
            });
        } catch (RejectedExecutionException e) { /* net gestopt */ }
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
                } catch (Link.Unknown e) {
                    final Tablets.Tablet who = t;
                    post(new Runnable() { @Override public void run() { stop(); out.unknown(who); } });
                    return;
                } catch (Link.Old e) {
                    fail(t("Koppelen vraagt DeX TV 1.23 of nieuwer op je tablet. Werk DeX TV daar eerst bij."));
                    return;
                } catch (Link.Behind e) {
                    fail(t("Je tablet heeft een nieuwere versie van DeX TV Remote nodig. Installeer die eerst op je gsm."));
                    return;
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
                    fail(had ? t("De tablet brak het koppelen af. Probeer het opnieuw.")
                            : t("Geen antwoord van ") + t.name + t(". Staat DeX aan, en zit je gsm op dezelfde wifi?"));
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
            if (!up && m.type != Link.TEXT) throw new IOException("Onverwacht bericht"); // eerst bewijzen, dan pas beeld of een update
            if (m.type == Link.IMAGE) image(m.data);
            else if (m.type == Link.APP) app(m.data);
            else if (m.type == Link.VIDEO) out.video(m.data);
            else if (m.type == Link.UPDATE) update(m.data);
            else if (up) { if (!m.text().equals("o")) text(m.text()); }
            else if (greeting(t, m.text())) return true;
        }
    }

    /** Berichten voor we verbonden zijn. Geeft true als het hier stopt. */
    private boolean greeting(Tablets.Tablet t, String s) throws IOException {
        boolean pairing = t.secret == null;
        if (pairing && s.startsWith("pake ")) {
            Pair p = attempt;
            if (p == null) throw new IOException("Onverwacht bericht");
            try { p.theirs(s.substring(5)); send("proof " + p.proof(true)); } catch (GeneralSecurityException e) { throw new IOException(e); }
        } else if (pairing ? s.startsWith("ok ") : s.equals("ok")) {
            if (pairing) { // ok <bewijs> <id> <naam>: de tablet kent de pincode ook
                String[] f = s.split(" ", 4);
                Pair p = attempt;
                try {
                    if (p == null || f.length < 4 || !f[2].matches("[0-9a-f]{1,64}") || !p.proves(false, f[1])) throw new IOException("De tablet bewees de pincode niet");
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
            if (!pairing) throw new IOException("Onverwacht antwoord");
            fail(s.equals("busy") ? t("Er is al een andere gsm aan het koppelen. Probeer het zo meteen opnieuw.")
                    : s.equals("menu") ? t("Open eerst op je tv Instellingen > Gsm, en probeer het dan opnieuw.")
                    : s.equals("late") ? t("De pincode is verlopen. Probeer het opnieuw.")
                    : t("Te veel foute pincodes. Wacht enkele minuten en probeer het opnieuw."));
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
