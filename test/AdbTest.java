// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.adb;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import javax.net.ssl.*;

/**
 * Kijkt onze adb na zonder tablet, tegen Googles eigen adb. Die speelt de computer en praat met een nagebootste tablet die
 * op dezelfde code draait (Spake, Pairing, Identity). Daarna praat onze Adb met diezelfde nagebootste tablet.
 */
public class AdbTest {
    static final Set<String> known = Collections.synchronizedSet(new HashSet<String>());
    static Identity tablet;
    static int CNXN = 0x4e584e43, STLS = 0x534c5453, OPEN = 0x4e45504f, OKAY = 0x59414b4f, WRTE = 0x45545257, CLSE = 0x45534c43;
    static byte[] big = new byte[3000000]; static ByteArrayOutputStream stored = new ByteArrayOutputStream();

    /** Voor TvTest: de nagebootste tablet, met een scrcpy die vier stukken beeld stuurt en dan blijft wachten. */
    public static final List<String> services = Collections.synchronizedList(new ArrayList<String>());
    public static int pairAt, connectAt;
    public static void start(File dir, String code) throws Exception { tablet = new Identity(new File(dir, "nep-tablet")); known.clear(); services.clear(); stored.reset(); pairAt = pairPort(code); connectAt = adbd(); }
    static String sha() throws Exception { StringBuilder b = new StringBuilder(); for (byte x : MessageDigest.getInstance("SHA-256").digest(stored.toByteArray())) b.append(String.format("%02x", x)); return b.toString(); }
    static byte[] film() throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(); DataOutputStream d = new DataOutputStream(b); d.writeInt(0x68323634); d.writeInt(0x80000000); d.writeInt(960); d.writeInt(540);
        long[] f = {1L << 62, 1L << 61 | 5, 33000, 66000}; for (int i = 0; i < 4; i++) { d.writeLong(f[i]); d.writeInt(100 + i); d.write(new byte[100 + i]); } return b.toByteArray();
    }

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("goed: " + what); }

    static SSLSocket server(Socket s, boolean ask) throws Exception {
        SSLSocket t = (SSLSocket) tablet.context().getSocketFactory().createSocket(s, "localhost", s.getPort(), true);
        t.setUseClientMode(false); if (ask) t.setNeedClientAuth(true); t.setEnabledProtocols(new String[] {"TLSv1.3"}); t.startHandshake(); return t;
    }
    static int pairPort(final String code) throws Exception {
        final ServerSocket ss = new ServerSocket(0);
        new Thread() { public void run() { while (true) try (Socket s = ss.accept()) {
            byte[] info = Pairing.exchange(server(s, true), code, tablet, false); int n = 1; while (info[n] != 0) n++;
            String k = new String(info, 1, n - 1); known.add(k.split(" ")[0]); System.out.println("  tablet kent nu " + k.substring(k.indexOf(' ') + 1));
        } catch (Exception e) { System.out.println("  tablet: " + e); } } }.start();
        return ss.getLocalPort();
    }
    static void out(OutputStream o, int c, int a, int b, byte[] d) throws IOException {
        int sum = 0; for (byte x : d) sum += x & 255; int[] h = {c, a, b, d.length, sum, ~c}; byte[] all = new byte[24 + d.length];
        for (int i = 0; i < 24; i++) all[i] = (byte) (h[i / 4] >> 8 * (i % 4)); System.arraycopy(d, 0, all, 24, d.length); synchronized (o) { o.write(all); o.flush(); }
    }
    static int r(DataInputStream i) throws IOException { return Integer.reverseBytes(i.readInt()); }
    static int adbd() throws Exception {
        final ServerSocket ss = new ServerSocket(0);
        new Thread() { public void run() { while (true) try { final Socket s = ss.accept(); new Thread() { public void run() { try { serve(s); } catch (Exception e) { System.out.println("  adbd: " + e); } } }.start(); } catch (IOException e) { } } }.start();
        return ss.getLocalPort();
    }
    static void serve(Socket s) throws Exception {
        DataInputStream i = new DataInputStream(s.getInputStream()); int c = r(i); i.skipBytes(8); int n = r(i); i.skipBytes(8); i.readFully(new byte[n]); if (c != CNXN) throw new IOException("geen CNXN");
        out(s.getOutputStream(), STLS, 0x01000000, 0, new byte[0]); c = r(i); i.skipBytes(20); if (c != STLS) throw new IOException("geen STLS");
        SSLSocket t = server(s, true);
        java.security.interfaces.RSAPublicKey k = (java.security.interfaces.RSAPublicKey) t.getSession().getPeerCertificates()[0].getPublicKey(); boolean ok = false; String m = "";
        for (String o : known) { byte[] b = Base64.getDecoder().decode(o); byte[] mod = new byte[256]; for (int j = 0; j < 256; j++) mod[j] = b[8 + 255 - j]; if (new java.math.BigInteger(1, mod).equals(k.getModulus())) ok = true; }
        if (!ok) { t.close(); throw new IOException("onbekende sleutel"); }
        final OutputStream o = t.getOutputStream(); i = new DataInputStream(t.getInputStream());
        out(o, CNXN, 0x01000001, 1 << 20, "device::ro.product.name=nep;ro.product.model=Nep;ro.product.device=nep;features=shell_v2,cmd".getBytes());
        final Map<Integer, String> open = new HashMap<>(); final Map<Integer, java.util.concurrent.Semaphore> may = new java.util.concurrent.ConcurrentHashMap<>(); int left = 0;
        while (true) {
            c = r(i); final int a = r(i), b = r(i); n = r(i); i.skipBytes(8); byte[] d = new byte[n]; i.readFully(d);
            if (c == OPEN) {
                final String sv = new String(d).replace("\0", ""); System.out.println("  dienst " + sv); final boolean first = !services.contains(sv); services.add(sv);
                if (sv.startsWith("localabstract:weg") || sv.startsWith("localabstract:scrcpy_") && first) { out(o, CLSE, 0, a, new byte[0]); continue; }
                open.put(a, sv); may.put(a, new java.util.concurrent.Semaphore(0)); out(o, OKAY, a, a, new byte[0]);
                if (sv.startsWith("exec:head -c ")) left = Integer.parseInt(sv.split(" ")[2]);
                else new Thread() { public void run() { try {
                    if (sv.contains("app_process")) return;
                    byte[] all = sv.startsWith("exec:sha256sum") ? (sha() + "  x\n").getBytes() : sv.startsWith("localabstract:scrcpy_") ? film() : sv.contains("groot") ? big : (sv.contains("shell") && sv.contains("v2") ? new byte[] {1, 6, 0, 0, 0, 'h', 'a', 'l', 'l', 'o', '\n', 3, 1, 0, 0, 0, 0} : "hallo\n".getBytes());
                    for (int p = 0; p < all.length; p += 200000) { out(o, WRTE, a, a, Arrays.copyOfRange(all, p, Math.min(all.length, p + 200000))); may.get(a).acquire(); }
                    if (!sv.startsWith("localabstract:scrcpy_")) out(o, CLSE, a, a, new byte[0]); } catch (Exception e) { } } }.start();
            } else if (c == OKAY) { if (may.get(a) != null) may.get(a).release(); }
            else if (c == WRTE) { stored.write(d, 0, d.length); out(o, OKAY, b, a, new byte[0]); left -= d.length; if (left == 0) { out(o, WRTE, b, a, "klaar\n".getBytes()); out(o, CLSE, b, a, new byte[0]); } }
        }
    }
    static String adb(File home, String... c) throws Exception {
        List<String> l = new ArrayList<>(Arrays.asList("adb", "-P", "5099")); l.addAll(Arrays.asList(c));
        ProcessBuilder p = new ProcessBuilder(l).redirectErrorStream(true); p.environment().put("HOME", home.getPath()); p.environment().put("ANDROID_USER_HOME", home.getPath() + "/.android");
        Process x = p.start(); x.getOutputStream().close(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; for (int n; (n = x.getInputStream().read(b)) > 0; ) o.write(b, 0, n); x.waitFor(); return o.toString().trim();
    }

    public static void main(String[] args) throws Exception {
        File dir = java.nio.file.Files.createTempDirectory("adb").toFile(); new File(dir, ".android").mkdirs(); new Random(3).nextBytes(big);
        tablet = new Identity(new File(dir, "tablet")); int pair = pairPort("123456"), port = adbd();
        adb(dir, "start-server"); try {
            // 1. Googles adb koppelt met onze code
            String s = adb(dir, "pair", "127.0.0.1:" + pair, "654321"); System.out.println("  adb: " + s); check(!s.contains("Successfully"), "Googles adb weigert een foute code"); check(known.isEmpty(), "niets onthouden");
            s = adb(dir, "pair", "127.0.0.1:" + pair, "123456"); System.out.println("  adb: " + s); check(s.contains("Successfully paired"), "Googles adb koppelt met onze Spake, Pairing en Identity"); for (int i = 0; i < 100 && known.isEmpty(); i++) Thread.sleep(20); check(known.size() == 1, "sleutel ontvangen");
            s = adb(dir, "connect", "127.0.0.1:" + port); System.out.println("  adb: " + s); Thread.sleep(500); s = adb(dir, "-s", "127.0.0.1:" + port, "exec-out", "echo hallo"); check(s.contains("hallo"), "Googles adb praat met de nagebootste tablet");
        } finally { adb(dir, "kill-server"); }
        // 2. onze app tegen dezelfde nagebootste tablet
        Identity me = new Identity(new File(dir, "app"));
        try { new Adb("127.0.0.1", port, me); check(false, "ongekoppeld"); } catch (Adb.NotPaired e) { check(true, "zonder koppelen: NotPaired"); }
        try { Pairing.pair("127.0.0.1", pair, "000000", me); check(false, "foute code"); } catch (Pairing.WrongCode e) { check(true, "foute code: WrongCode"); }
        Pairing.pair("127.0.0.1", pair, "123456", me); me = new Identity(new File(dir, "app")); // sleutel opnieuw van schijf
        Adb a = new Adb("127.0.0.1", port, me); check(a.run("echo hallo").equals("hallo"), "opdracht");
        try { a.open("localabstract:weg"); check(false, "geweigerd"); } catch (EOFException e) { check(true, "geweigerde dienst"); }
        ByteArrayOutputStream o = new ByteArrayOutputStream(); InputStream in = a.open("exec:groot").input(); byte[] b = new byte[70000]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); check(Arrays.equals(big, o.toByteArray()), "3 MB ontvangen");
        Adb.Stream w = a.open("exec:head -c " + big.length + " > x"); w.write(big); check(new String(w.read()).equals("klaar\n") && w.read() == null, "3 MB verstuurd"); check(Arrays.equals(big, stored.toByteArray()), "bytes gelijk");
        a.close(); try { a.run("x"); check(false, "dicht"); } catch (IOException e) { check(true, "na sluiten een fout"); }
        System.out.println("ALLES GOED"); System.exit(0);
    }
}
