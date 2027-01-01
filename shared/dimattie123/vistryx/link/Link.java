// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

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
 * Note: an older phone app that is already paired (from test-6 on) must always be able to connect, to update itself. So
 * change nothing about signing in with a secret (OLD_KNOWN, "hi", "ok") and about "version", "update" and UPDATE. New
 * apps use KNOWN and PAIR, which only differ in the words that are mixed into the keys, see Words.
 *
 * Encrypted connection between VISTRYX TV and the phone app; both apps use this file. A paired phone proves with a
 * shared secret who it is. A new phone first agrees on a one-time key (ECDH) and then proves that it knows the PIN, see
 * Pair. Every message is encrypted and numbered (AES-GCM).
 */
public final class Link {
    public static final int TEXT = 1, APP = 3, UPDATE = 4;
    /**
     * Our own ports and words: the test version and the normal VISTRYX TV don't find each other. For who listens to
     * what, and the question and answer with which the phone finds the tablet.
     */
    public static final int PORT = 8775, FIND_PORT = 8774;
    public static final String ASK = "VISTRYX?1", ANSWER = "VISTRYX!1";
    public static final int ID = 16, SECRET = 32;

    private static final int MAGIC = 0x44585458, NONCE = 16, KEY_LIMIT = 200;
    private static final Charset UTF8 = StandardCharsets.UTF_8;
    private static final SecureRandom RANDOM = new SecureRandom();

    /** The tablet doesn't know this phone (any more): pair again. */
    public static final class Unknown extends IOException {
        Unknown() { super("Not paired"); }
    }

    /** The other side has a version without secure pairing (before VISTRYX TV 1.23 and VISTRYX TV Remote 1.4). */
    public static final class Old extends IOException {
        Old() { super("Too old to pair"); }
    }

    /** The tablet no longer knows this way of pairing: the phone app is too old. */
    public static final class Behind extends IOException {
        Behind() { super("This app is too old to pair"); }
    }

    /** The other side hung up on our greeting: a VISTRYX TV up to beta-22 does that if it doesn't know KNOWN and PAIR yet. */
    public static final class Older extends IOException {
        Older() { super("Doesn't know this greeting"); }
    }

    /**
     * How a phone begins. UNSAFE_PAIR gave the PIN to whoever answered, and is always refused. The phone tries KNOWN or
     * PAIR first, and OLD_KNOWN or OLD_PAIR if the tablet doesn't know those. That is not less safe: the steps are the
     * same, and the number counts in the keys, so nobody in between can change it unnoticed.
     */
    private static final int UNSAFE_PAIR = 0, OLD_KNOWN = 1, OLD_PAIR = 2, KNOWN = 3, PAIR = 4;

    /**
     * The words that are mixed into the keys, so every key only fits its own purpose. They are not secret, but both apps
     * have to use exactly the same ones: never change them, or the apps no longer understand each other.
     */
    static final class Words {
        final String phone, tablet, phoneProof, tabletProof, secret;
        final byte[] phoneName, tabletName;
        private Words(String phone, String tablet, byte[] phoneName, byte[] tabletName, String phoneProof, String tabletProof, String secret) {
            this.phone = phone;
            this.tablet = tablet;
            this.phoneName = phoneName;
            this.tabletName = tabletName;
            this.phoneProof = phoneProof;
            this.tabletProof = tabletProof;
            this.secret = secret;
        }

        // tools/rename.sh skips lines with getBytes(StandardCharsets, so these names stay as they are.
        private static final Words NOW = new Words("phone", "tablet",
                "VISTRYX TV phone".getBytes(StandardCharsets.US_ASCII), "VISTRYX TV tablet".getBytes(StandardCharsets.US_ASCII),
                "proof phone", "proof tablet", "secret");
        /** The Dutch words of the apps up to beta-22. Needed as long as such an app can connect. */
        private static final Words OLD = new Words("gsm", "tablet",
                "VISTRYX TV gsm".getBytes(StandardCharsets.US_ASCII), "VISTRYX TV tablet".getBytes(StandardCharsets.US_ASCII),
                "bewijs gsm", "bewijs tablet", "geheim");
        private static Words of(int mode) { return mode >= KNOWN ? NOW : OLD; }
    }

    /** Looks up the secret of a paired phone, or returns null. */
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
    /** Id of the phone, and whether it still has to pair. */
    public final String id;
    public final boolean pairing;
    /** When pairing: SHA-256 of everything both sides said at the start. */
    final byte[] start;
    final Words words;

    private Link(DataInputStream in, DataOutputStream out, int limit, String id, byte[] start, Words words) {
        this.in = in;
        this.out = out;
        this.limit = limit;
        this.id = id;
        this.pairing = start != null;
        this.start = start;
        this.words = words;
    }

    /** Side of the phone. Without a secret, pairing begins. After Older, try again with connectOld on a new socket. */
    public static Link connect(Socket s, String id, byte[] secret) throws IOException { return connect(s, id, secret, secret == null ? PAIR : KNOWN); }

    /** The same, for a VISTRYX TV up to beta-22. */
    public static Link connectOld(Socket s, String id, byte[] secret) throws IOException { return connect(s, id, secret, secret == null ? OLD_PAIR : OLD_KNOWN); }

    private static Link connect(Socket s, String id, byte[] secret, int mode) throws IOException {
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            boolean pair = secret == null;
            KeyPair mine = pair ? keys() : null;
            ByteArrayOutputStream log = new ByteArrayOutputStream();
            DataOutputStream h = new DataOutputStream(log);
            h.writeInt(MAGIC);
            h.writeByte(mode);
            h.write(bytes(id));
            h.write(random(NONCE));
            if (pair) key(h, mine);
            out.write(log.toByteArray());
            out.flush();
            int status;
            try { status = in.readUnsignedByte(); }
            catch (java.io.EOFException | java.net.SocketException e) { // hung up
                if (mode >= KNOWN) throw new Older();
                if (pair) throw new Old();
                throw e;
            }
            if (status == 1) throw new Unknown();
            if (status == 2 && pair) throw new Behind();
            if (status != 0) throw new IOException("Unexpected answer");
            byte[] nonce = new byte[NONCE];
            in.readFully(nonce);
            h.write(nonce);
            if (pair) {
                byte[] other = key(in);
                h.write(other);
                secret = agree(mine, other);
            }
            Link l = new Link(in, out, 4 << 20, id, pair ? sha(log) : null, Words.of(mode));
            l.sendKey = derive(secret, l.words.phone, log.toByteArray());
            l.readKey = derive(secret, l.words.tablet, log.toByteArray());
            return l;
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    /** Side of the tablet. */
    public static Link accept(Socket s, Secrets secrets) throws IOException {
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
            DataOutputStream out = new DataOutputStream(s.getOutputStream());
            if (in.readInt() != MAGIC) throw new IOException("Not a VISTRYX TV phone");
            int mode = in.readUnsignedByte();
            if (mode == UNSAFE_PAIR) { // not 1, because then that app starts again by itself
                out.writeByte(2);
                out.flush();
                throw new Old();
            }
            if (mode > PAIR) throw new IOException("Unknown version");
            byte[] id = new byte[ID], nonce = new byte[NONCE];
            in.readFully(id);
            in.readFully(nonce);
            boolean pair = mode == PAIR || mode == OLD_PAIR;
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
            Link l = new Link(in, out, 16384, hex(id), pair ? sha(log) : null, Words.of(mode));
            l.sendKey = derive(secret, l.words.tablet, log.toByteArray());
            l.readKey = derive(secret, l.words.phone, log.toByteArray());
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
        if (n < 17 || n > limit) throw new IOException("Unexpected length");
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

    // ---------------------------------------------------------------- keys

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

    /** A public key, preceded by its length. */
    private static void key(DataOutputStream to, KeyPair k) throws IOException {
        byte[] b = k.getPublic().getEncoded();
        to.writeShort(b.length);
        to.write(b);
    }

    private static byte[] key(DataInputStream in) throws IOException {
        int n = in.readUnsignedShort();
        if (n < 1 || n > KEY_LIMIT) throw new IOException("Unexpected key");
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

    /** The name you gave the device yourself, otherwise the model. */
    public static String deviceName(android.content.Context c) {
        String s = null;
        try { s = android.provider.Settings.Global.getString(c.getContentResolver(), "device_name"); }
        catch (RuntimeException e) { /* can't be read on this device */ }
        return cleanName(s == null || s.trim().isEmpty() ? android.os.Build.MODEL : s);
    }

    /** Names come from another device: one short line, without control characters. */
    public static String cleanName(String s) {
        s = s == null ? "" : s.replaceAll("[\\p{C}\\s]+", " ").trim();
        return s.isEmpty() ? "Unknown device" : s.length() > 40 ? s.substring(0, 40) : s;
    }
}
