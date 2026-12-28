// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.link;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Let op: een oudere gsm-app die al gekoppeld is, moet altijd kunnen verbinden om zichzelf bij te werken. Verander dus
 * niets aan het aanmelden met een geheim (KNOWN, "hi", "ok") en aan "version", "update" en UPDATE.
 *
 * Versleutelde verbinding tussen DeX TV en de gsm-app; beide apps gebruiken dit bestand.
 * Een gekoppelde gsm bewijst met een gedeeld geheim wie hij is. Een nieuwe gsm spreekt eerst een eenmalige sleutel af
 * (ECDH) en bewijst daarover dat hij de pincode kent, zie Pair. Elk bericht is versleuteld en genummerd (AES-GCM).
 */
public final class Link {
    public static final int TEXT = 1, IMAGE = 2, APP = 3, UPDATE = 4;
    /** Een stuk H.264, met ervoor een byte: 1 = instellingen van de codec, 2 = beeld waar je kan beginnen. Enkel na "v 2". */
    public static final int VIDEO = 5;
    /** Voor wie wat luistert, en de vraag en het antwoord waarmee de gsm de tablet vindt. */
    public static final int PORT = 8765, FIND_PORT = 8764;
    public static final String ASK = "DEXTV?1", ANSWER = "DEXTV!1";
    public static final int ID = 16, SECRET = 32;

    private static final int MAGIC = 0x44585431, NONCE = 16, KEY_LIMIT = 200;
    private static final Charset UTF8 = StandardCharsets.UTF_8;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** De tablet kent deze gsm niet (meer): opnieuw koppelen. */
    public static final class Unknown extends IOException {
        Unknown() { super("Niet gekoppeld"); }
    }

    /** De andere kant heeft een versie zonder veilig koppelen (voor DeX TV 1.23 en DeX TV Remote 1.4). */
    public static final class Old extends IOException {
        Old() { super("Te oud om te koppelen"); }
    }

    /** De tablet kent deze manier van koppelen niet meer: de gsm-app is te oud. */
    public static final class Behind extends IOException {
        Behind() { super("Deze app is te oud om te koppelen"); }
    }

    /** Hoe een gsm begint. OLD_PAIR gaf de pincode door aan wie ook antwoordde, en wordt altijd geweigerd. */
    private static final int OLD_PAIR = 0, KNOWN = 1, PAIR = 2;

    /** Zoekt het geheim van een gekoppelde gsm op, of geeft null. */
    public interface Secrets { byte[] of(String id); }

    public static final class Message {
        public final int type;
        public final byte[] data;
        Message(int type, byte[] data) { this.type = type; this.data = data; }
        public String text() { return new String(data, UTF8); }
    }

    private final DataInputStream in;
    private final DataOutputStream out;
    private final int limit;
    private SecretKeySpec sendKey, readKey;
    private long sent, got;
    /** Id van de gsm, en of hij nog moet koppelen. */
    public final String id;
    public final boolean pairing;
    /** Bij het koppelen: SHA-256 van alles wat beide kanten bij het begin zeiden. */
    final byte[] start;

    private Link(DataInputStream in, DataOutputStream out, int limit, String id, byte[] start) {
        this.in = in;
        this.out = out;
        this.limit = limit;
        this.id = id;
        this.pairing = start != null;
        this.start = start;
    }

    /** Kant van de gsm. Zonder geheim begint het koppelen. */
    public static Link connect(Socket s, String id, byte[] secret) throws IOException {
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            boolean pair = secret == null;
            KeyPair mine = pair ? keys() : null;
            ByteArrayOutputStream log = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(log);
            h.writeInt(MAGIC);
            h.writeByte(pair ? PAIR : KNOWN);
            h.write(bytes(id));
            h.write(random(NONCE));
            if (pair) key(h, mine);
            out.write(log.toByteArray());
            out.flush();
            int status;
            try { status = in.readUnsignedByte(); }
            catch (java.io.EOFException e) { if (pair) throw new Old(); throw e; } // zo reageert een oudere DeX TV
            if (status == 1) throw new Unknown();
            if (status == 2 && pair) throw new Behind();
            if (status != 0) throw new IOException("Onverwacht antwoord");
            byte[] nonce = new byte[NONCE];
            in.readFully(nonce);
            h.write(nonce);
            if (pair) {
                byte[] other = key(in);
                h.write(other);
                secret = agree(mine, other);
            }
            Link l = new Link(in, out, 4 << 20, id, pair ? sha(log) : null);
            l.sendKey = derive(secret, "gsm", log.toByteArray());
            l.readKey = derive(secret, "tablet", log.toByteArray());
            return l;
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    /** Kant van de tablet. */
    public static Link accept(Socket s, Secrets secrets) throws IOException {
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            if (in.readInt() != MAGIC) throw new IOException("Geen gsm van DeX TV");
            int mode = in.readUnsignedByte();
            if (mode == OLD_PAIR) { // geen 1, want dan begint die app vanzelf opnieuw
                out.writeByte(2);
                out.flush();
                throw new Old();
            }
            if (mode > PAIR) throw new IOException("Onbekende versie");
            byte[] id = new byte[ID], nonce = new byte[NONCE];
            in.readFully(id);
            in.readFully(nonce);
            boolean pair = mode == PAIR;
            byte[] other = pair ? key(in) : null;
            byte[] secret = pair ? null : secrets.of(hex(id));
            if (!pair && secret == null) {
                out.writeByte(1);
                out.flush();
                throw new Unknown();
            }
            ByteArrayOutputStream log = new ByteArrayOutputStream(), reply = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(log), r = new DataOutputStream(reply);
            h.writeInt(MAGIC);
            h.writeByte(mode);
            h.write(id);
            h.write(nonce);
            if (pair) h.write(other);
            r.write(random(NONCE));
            if (pair) {
                KeyPair mine = keys();
                key(r, mine);
                secret = agree(mine, other);
            }
            h.write(reply.toByteArray());
            out.writeByte(0);
            out.write(reply.toByteArray());
            out.flush();
            Link l = new Link(in, out, 16384, hex(id), pair ? sha(log) : null);
            l.sendKey = derive(secret, "tablet", log.toByteArray());
            l.readKey = derive(secret, "gsm", log.toByteArray());
            return l;
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    public synchronized void write(int type, byte[] data) throws IOException {
        try {
            Cipher c = cipher(Cipher.ENCRYPT_MODE, sendKey, sent++);
            byte[] plain = new byte[data.length + 1];
            plain[0] = (byte) type;
            System.arraycopy(data, 0, plain, 1, data.length);
            byte[] box = c.doFinal(plain), all = new byte[box.length + 4];
            for (int i = 0; i < 4; i++) all[i] = (byte) (box.length >> 24 - 8 * i);
            System.arraycopy(box, 0, all, 4, box.length);
            out.write(all);
            out.flush();
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    public void write(String s) throws IOException { write(TEXT, s.getBytes(UTF8)); }

    public Message read() throws IOException {
        int n = in.readInt();
        if (n < 17 || n > limit) throw new IOException("Onverwachte lengte");
        byte[] box = new byte[n];
        in.readFully(box);
        try {
            byte[] plain = cipher(Cipher.DECRYPT_MODE, readKey, got++).doFinal(box);
            byte[] data = new byte[plain.length - 1];
            System.arraycopy(plain, 1, data, 0, data.length);
            return new Message(plain[0], data);
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    // ---------------------------------------------------------------- sleutels

    private static byte[] sha(ByteArrayOutputStream log) throws GeneralSecurityException {
        return java.security.MessageDigest.getInstance("SHA-256").digest(log.toByteArray());
    }

    private static Cipher cipher(int mode, SecretKeySpec key, long number) throws GeneralSecurityException {
        byte[] iv = new byte[12];
        for (int i = 0; i < 8; i++) iv[11 - i] = (byte) (number >> 8 * i);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, key, new GCMParameterSpec(128, iv));
        return c;
    }

    private static SecretKeySpec derive(byte[] secret, String who, byte[] log) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(secret, "HmacSHA256"));
        m.update(who.getBytes(UTF8));
        m.update((byte) 0);
        return new SecretKeySpec(m.doFinal(log), "AES");
    }

    private static KeyPair keys() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }

    /** Een publieke sleutel, met de lengte ervoor. */
    private static void key(DataOutputStream to, KeyPair k) throws IOException {
        byte[] b = k.getPublic().getEncoded();
        to.writeShort(b.length);
        to.write(b);
    }

    private static byte[] key(DataInputStream in) throws IOException {
        int n = in.readUnsignedShort();
        if (n < 1 || n > KEY_LIMIT) throw new IOException("Onverwachte sleutel");
        byte[] b = new byte[n + 2];
        b[0] = (byte) (n >> 8);
        b[1] = (byte) n;
        in.readFully(b, 2, n);
        return b;
    }

    private static byte[] agree(KeyPair mine, byte[] other) throws GeneralSecurityException {
        byte[] b = new byte[other.length - 2];
        System.arraycopy(other, 2, b, 0, b.length);
        KeyAgreement a = KeyAgreement.getInstance("ECDH");
        a.init(mine.getPrivate());
        a.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(b)), true);
        return a.generateSecret();
    }

    public static byte[] random(int n) {
        byte[] b = new byte[n];
        RANDOM.nextBytes(b);
        return b;
    }

    public static String pin() { return String.format(java.util.Locale.ROOT, "%06d", RANDOM.nextInt(1000000)); }

    public static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
        return s.toString();
    }

    public static byte[] bytes(String hex) {
        byte[] b = new byte[hex.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(2 * i, 2 * i + 2), 16);
        return b;
    }

    /** De naam die je zelf aan het toestel gaf, anders het model. */
    public static String deviceName(android.content.Context c) {
        String s = null;
        try { s = android.provider.Settings.Global.getString(c.getContentResolver(), "device_name"); }
        catch (RuntimeException e) { /* niet leesbaar op dit toestel */ }
        return cleanName(s == null || s.trim().isEmpty() ? android.os.Build.MODEL : s);
    }

    /** Namen komen van een ander toestel: één korte regel, zonder stuurtekens. */
    public static String cleanName(String s) {
        s = s == null ? "" : s.replaceAll("[\\p{C}\\s]+", " ").trim();
        return s.isEmpty() ? "Onbekend toestel" : s.length() > 40 ? s.substring(0, 40) : s;
    }
}
