// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.adb;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/** Een verbinding met de draadloze foutopsporing van deze tablet, na het koppelen. Kan opdrachten en sockets openen. */
public final class Adb implements Closeable {
    /** Android kent onze sleutel niet (meer): opnieuw koppelen. */
    public static final class NotPaired extends IOException {
        NotPaired(Throwable t) { super("Niet gekoppeld", t); }
    }

    private static final int CNXN = 0x4e584e43, STLS = 0x534c5453, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
    private static final int VERSION = 0x01000001, MAX = 1 << 20, WAIT = 8000;

    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;
    private final Map<Integer, Stream> streams = new HashMap<Integer, Stream>();
    private int next = 1, max;
    private volatile boolean closed;

    public Adb(String host, int port, Identity me) throws IOException {
        Socket s = new Socket();
        boolean ok = false;
        try {
            s.connect(new InetSocketAddress(host, port), 3000);
            s.setTcpNoDelay(true);
            s.setSoTimeout(WAIT);
            write(s.getOutputStream(), CNXN, VERSION, MAX, "host::features=shell_v2,cmd\0".getBytes(StandardCharsets.US_ASCII));
            Packet p = read(new DataInputStream(s.getInputStream()));
            if (p.command != STLS) throw new IOException("Geen draadloze foutopsporing");
            write(s.getOutputStream(), STLS, 0x01000000, 0, new byte[0]);
            try {
                socket = me.secure(s);
                in = new DataInputStream(new java.io.BufferedInputStream(socket.getInputStream(), 65536));
                out = socket.getOutputStream();
                p = read(in); // bij TLS 1.3 blijkt pas hier of onze sleutel aanvaard is
            } catch (java.net.SocketTimeoutException e) {
                throw e;
            } catch (IOException e) {
                throw new NotPaired(e);
            }
            if (p.command != CNXN) throw new IOException("Onverwacht antwoord van adb");
            max = Math.min(MAX, p.b);
            s.setSoTimeout(0);
            socket.setSoTimeout(0);
            ok = true;
        } finally {
            if (!ok) s.close();
        }
        new Thread("adb") { @Override public void run() { loop(); } }.start();
    }

    @Override public void close() {
        closed = true;
        try { socket.close(); } catch (IOException e) { /* al dicht */ }
        synchronized (this) {
            for (Stream s : streams.values()) s.end();
            streams.clear();
        }
    }

    /** Opent een dienst zoals "exec:opdracht" of "localabstract:naam". */
    public Stream open(String service) throws IOException {
        Stream s;
        synchronized (this) {
            if (closed) throw new IOException("adb is dicht");
            s = new Stream(next++);
            streams.put(s.mine, s);
        }
        send(OPEN, s.mine, 0, (service + "\0").getBytes(StandardCharsets.UTF_8));
        s.waitReady();
        return s;
    }

    /** Voert een opdracht uit en geeft alles wat ze schrijft. */
    public String run(String command) throws IOException {
        Stream s = open("exec:" + command);
        try {
            StringBuilder b = new StringBuilder();
            for (byte[] d; (d = s.read()) != null && b.length() < 65536; ) b.append(new String(d, StandardCharsets.UTF_8));
            return b.toString().trim();
        } finally {
            s.close();
        }
    }

    private void loop() {
        try {
            while (!closed) {
                Packet p = read(in);
                Stream s;
                synchronized (this) { s = streams.get(p.b); }
                if (p.command == OKAY && s != null) s.ready(p.a);
                else if (p.command == WRTE) { if (s != null) s.got(p.data); else send(CLSE, 0, p.a, new byte[0]); }
                else if (p.command == CLSE && s != null) { synchronized (this) { streams.remove(p.b); } s.end(); }
            }
        } catch (IOException e) {
            // Foutopsporing ging uit of de wifi viel weg; wie leest, krijgt het einde.
        } finally {
            close();
        }
    }

    private void send(int command, int a, int b, byte[] data) throws IOException {
        synchronized (out) { write(out, command, a, b, data); }
    }

    private static final class Packet { int command, a, b; byte[] data; }

    private static void write(OutputStream out, int command, int a, int b, byte[] data) throws IOException {
        int sum = 0;
        for (byte x : data) sum += x & 255;
        int[] h = {command, a, b, data.length, sum, ~command};
        byte[] all = new byte[24 + data.length];
        for (int i = 0; i < 24; i++) all[i] = (byte) (h[i / 4] >> 8 * (i % 4));
        System.arraycopy(data, 0, all, 24, data.length);
        out.write(all);
        out.flush();
    }

    private static Packet read(DataInputStream in) throws IOException {
        Packet p = new Packet();
        p.command = Integer.reverseBytes(in.readInt());
        p.a = Integer.reverseBytes(in.readInt());
        p.b = Integer.reverseBytes(in.readInt());
        int n = Integer.reverseBytes(in.readInt());
        in.readInt();
        if (Integer.reverseBytes(in.readInt()) != ~p.command || n < 0 || n > MAX) throw new IOException("Onleesbaar adb-bericht");
        p.data = new byte[n];
        in.readFully(p.data);
        return p;
    }

    /** Eén open dienst. Pas na het lezen vragen we het volgende stuk; zo loopt er niets op. */
    public final class Stream implements Closeable {
        private final int mine;
        private int theirs;
        private boolean open, ended, may;
        private final ArrayDeque<byte[]> queue = new ArrayDeque<byte[]>();
        private byte[] rest;
        private int at;

        private Stream(int id) { mine = id; }

        private synchronized void ready(int id) { theirs = id; open = may = true; notifyAll(); }
        private synchronized void got(byte[] d) { queue.add(d); notifyAll(); }
        private synchronized void end() { ended = true; notifyAll(); }

        private synchronized void pause(long until) throws IOException {
            long left = until - System.nanoTime() / 1000000;
            if (until > 0 && left <= 0) throw new java.net.SocketTimeoutException("adb antwoordt niet");
            try { if (until > 0) wait(left); else wait(); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new java.io.InterruptedIOException(); }
        }

        private synchronized void waitReady() throws IOException {
            long until = System.nanoTime() / 1000000 + WAIT;
            while (!may && !ended) pause(until);
            if (!may) throw new EOFException("Dienst geweigerd");
        }

        public void write(byte[] data) throws IOException {
            for (int i = 0; i < data.length; ) {
                int n = Math.min(max, data.length - i);
                waitReady();
                synchronized (this) { may = false; }
                send(WRTE, mine, theirs, java.util.Arrays.copyOfRange(data, i, i + n));
                i += n;
            }
        }

        /** Het volgende stuk, of null op het einde. */
        public byte[] read() throws IOException {
            byte[] d;
            synchronized (this) {
                while (queue.isEmpty() && !ended) pause(0);
                d = queue.poll();
                if (d == null) return null;
                if (ended) return d;
            }
            try { send(OKAY, mine, theirs, new byte[0]); } catch (IOException e) { /* het einde volgt vanzelf */ }
            return d;
        }

        public InputStream input() {
            return new InputStream() {
                @Override public int read() throws IOException {
                    byte[] b = new byte[1];
                    return read(b, 0, 1) < 0 ? -1 : b[0] & 255;
                }
                @Override public int read(byte[] b, int off, int len) throws IOException {
                    while (rest == null || at == rest.length) {
                        rest = Stream.this.read();
                        at = 0;
                        if (rest == null) return -1;
                    }
                    int n = Math.min(len, rest.length - at);
                    System.arraycopy(rest, at, b, off, n);
                    at += n;
                    return n;
                }
            };
        }

        @Override public void close() {
            boolean tell;
            synchronized (this) { tell = open && !ended; ended = true; notifyAll(); }
            synchronized (Adb.this) { streams.remove(mine); }
            if (tell && !closed) try { send(CLSE, mine, theirs, new byte[0]); } catch (IOException e) { /* al dicht */ }
        }
    }
}
