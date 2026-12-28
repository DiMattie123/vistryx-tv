// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.adb;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.math.BigInteger;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import javax.net.ssl.KeyManager;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509ExtendedKeyManager;
import javax.net.ssl.X509TrustManager;
import org.conscrypt.Conscrypt;

/** Waarmee DeX TV zich bij de foutopsporing van deze tablet bekendmaakt: een eigen sleutel, die de app nooit verlaat. */
public final class Identity {
    private static final String NAME = "DeX TV";
    private static java.security.Provider provider;

    private final PrivateKey secret;
    private final RSAPublicKey open;
    private final X509Certificate card;

    /** Leest de sleutel, of maakt er een als ze nog niet bestaat. */
    public Identity(File f) throws IOException {
        try {
            if (!f.exists()) {
                KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
                g.initialize(2048);
                KeyPair k = g.generateKeyPair();
                File t = new File(f.getPath() + ".nieuw");
                FileOutputStream o = new FileOutputStream(t);
                try {
                    DataOutputStream d = new DataOutputStream(o);
                    for (byte[] b : new byte[][] {k.getPrivate().getEncoded(), k.getPublic().getEncoded()}) { d.writeInt(b.length); d.write(b); }
                    o.getFD().sync();
                } finally {
                    o.close();
                }
                if (!t.renameTo(f)) throw new IOException("Sleutel niet te bewaren");
            }
            byte[][] parts = new byte[2][];
            DataInputStream in = new DataInputStream(new FileInputStream(f));
            try {
                for (int i = 0; i < 2; i++) {
                    int n = in.readInt();
                    if (n < 1 || n > 8192) throw new IOException("Onleesbare sleutel");
                    in.readFully(parts[i] = new byte[n]);
                }
            } finally {
                in.close();
            }
            KeyFactory k = KeyFactory.getInstance("RSA");
            secret = k.generatePrivate(new PKCS8EncodedKeySpec(parts[0]));
            open = (RSAPublicKey) k.generatePublic(new X509EncodedKeySpec(parts[1]));
            card = certificate();
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    // ---------------------------------------------------------------- vormen van de sleutel

    /** De publieke sleutel zoals adb ze schrijft: 64 woorden, -1/n, n en 2^4096 mod n, alles little-endian. */
    byte[] adbKey() {
        BigInteger n = open.getModulus(), word = BigInteger.ONE.shiftLeft(32);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        little(o, BigInteger.valueOf(64), 4);
        little(o, word.subtract(n.modInverse(word)), 4);
        little(o, n, 256);
        little(o, BigInteger.ONE.shiftLeft(4096).mod(n), 256);
        little(o, open.getPublicExponent(), 4);
        return (base64(o.toByteArray()) + " " + NAME.replace(' ', '-') + "@tablet\0").getBytes(StandardCharsets.UTF_8);
    }

    private static void little(ByteArrayOutputStream o, BigInteger v, int size) {
        for (int i = 0; i < size; i++) o.write(v.shiftRight(8 * i).intValue());
    }

    private static String base64(byte[] b) {
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int v = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0);
            s.append(abc.charAt(v >> 18)).append(abc.charAt(v >> 12 & 63)).append(i + 1 < b.length ? abc.charAt(v >> 6 & 63) : '=')
                    .append(i + 2 < b.length ? abc.charAt(v & 63) : '=');
        }
        return s.toString();
    }

    private static byte[] der(int tag, byte[]... parts) {
        ByteArrayOutputStream all = new ByteArrayOutputStream(), o = new ByteArrayOutputStream();
        for (byte[] p : parts) all.write(p, 0, p.length);
        int n = all.size();
        o.write(tag);
        if (n > 255) { o.write(0x82); o.write(n >> 8); } else if (n > 127) o.write(0x81);
        o.write(n);
        o.write(all.toByteArray(), 0, n);
        return o.toByteArray();
    }

    /** Zelf ondertekend certificaat; adb kijkt enkel naar de sleutel erin. */
    private X509Certificate certificate() throws GeneralSecurityException {
        byte[] sha256Rsa = der(0x30, der(6, new byte[] {0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 1, 1, 11}), der(5));
        byte[] name = der(0x30, der(0x31, der(0x30, der(6, new byte[] {0x55, 4, 3}), der(12, NAME.getBytes(StandardCharsets.UTF_8)))));
        byte[] dates = der(0x30, der(23, "200101000000Z".getBytes(StandardCharsets.US_ASCII)), der(23, "491231235959Z".getBytes(StandardCharsets.US_ASCII)));
        byte[] body = der(0x30, der(0xa0, der(2, new byte[] {2})), der(2, new byte[] {1}), sha256Rsa, name, dates, name, open.getEncoded());
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(secret);
        s.update(body);
        byte[] all = der(0x30, body, sha256Rsa, der(3, new byte[] {0}, s.sign()));
        return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(all));
    }

    // ---------------------------------------------------------------- versleutelde verbinding

    static synchronized java.security.Provider provider() {
        if (provider == null) provider = Conscrypt.newProvider();
        return provider;
    }

    SSLContext context() throws GeneralSecurityException {
        SSLContext c = SSLContext.getInstance("TLSv1.3", provider());
        c.init(new KeyManager[] {new Keys()}, new TrustManager[] {new Tablet()}, null);
        return c;
    }

    /** Zet een gewone verbinding met deze tablet om in TLS 1.3. */
    SSLSocket secure(Socket s) throws IOException {
        try {
            SSLSocket t = (SSLSocket) context().getSocketFactory().createSocket(s, "localhost", s.getPort(), true);
            t.setUseClientMode(true);
            t.setEnabledProtocols(new String[] {"TLSv1.3"});
            t.startHandshake();
            return t;
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private final class Keys extends X509ExtendedKeyManager {
        @Override public String chooseClientAlias(String[] t, Principal[] p, Socket s) { return NAME; }
        @Override public String chooseEngineClientAlias(String[] t, Principal[] p, SSLEngine e) { return NAME; }
        @Override public String chooseServerAlias(String t, Principal[] p, Socket s) { return NAME; }
        @Override public String chooseEngineServerAlias(String t, Principal[] p, SSLEngine e) { return NAME; }
        @Override public String[] getClientAliases(String t, Principal[] p) { return new String[] {NAME}; }
        @Override public String[] getServerAliases(String t, Principal[] p) { return new String[] {NAME}; }
        @Override public X509Certificate[] getCertificateChain(String a) { return new X509Certificate[] {card}; }
        @Override public PrivateKey getPrivateKey(String a) { return secret; }
    }

    /**
     * adb heeft geen certificaten om na te kijken: elk toestel tekent zijn eigen. Dat is hier geen gat, want we verbinden
     * enkel met 127.0.0.1, en bij het koppelen bewijst de code wie er aan de andere kant zit.
     */
    private static final class Tablet implements X509TrustManager {
        @Override public void checkClientTrusted(X509Certificate[] c, String a) {}
        @Override public void checkServerTrusted(X509Certificate[] c, String a) {}
        @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
    }
}
