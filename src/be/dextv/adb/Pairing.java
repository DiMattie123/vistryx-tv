// Gemaakt door DiMattie123 · © 2026 · Licentie: zie LICENSE
package be.dextv.adb;

import be.dextv.link.Spake;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.SSLSocket;
import org.conscrypt.Conscrypt;

/** Eenmalig koppelen met de code die Android toont bij draadloze foutopsporing. */
public final class Pairing {
    /** De code klopt niet. */
    public static final class WrongCode extends IOException {
        WrongCode() { super("Foute code"); }
    }

    private static final byte[] CLIENT = "adb pair client\0".getBytes(StandardCharsets.US_ASCII), SERVER = "adb pair server\0".getBytes(StandardCharsets.US_ASCII);
    private static final int INFO = 8192, WAIT = 10000;

    private Pairing() {}

    public static void pair(String host, int port, String code, Identity me) throws IOException {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(host, port), 3000);
            s.setSoTimeout(WAIT);
            s.setTcpNoDelay(true);
            exchange(me.secure(s), code, me, true);
        } finally {
            s.close();
        }
    }

    /** Beide kanten doen hetzelfde; de test speelt met client = false de tablet. Geeft de sleutel van de andere kant. */
    static byte[] exchange(SSLSocket t, String code, Identity me, boolean client) throws IOException {
        try {
            byte[] channel = Conscrypt.exportKeyingMaterial(t, "adb-label\0", null, 64), c = code.getBytes(StandardCharsets.US_ASCII);
            byte[] pass = Arrays.copyOf(c, c.length + channel.length);
            System.arraycopy(channel, 0, pass, c.length, channel.length);
            DataInputStream in = new DataInputStream(t.getInputStream());
            DataOutputStream out = new DataOutputStream(t.getOutputStream());
            Spake k = new Spake(client, client ? CLIENT : SERVER, client ? SERVER : CLIENT, pass);
            write(out, 0, k.message);
            SecretKeySpec key = derive(k.key(read(in, 0)));
            byte[] info = new byte[INFO], mine = me.adbKey();
            info[0] = (byte) (client ? 0 : 1);
            System.arraycopy(mine, 0, info, 1, mine.length);
            write(out, 1, cipher(Cipher.ENCRYPT_MODE, key).doFinal(info));
            byte[] theirs;
            // Bij een foute code verbreekt Android hier meteen de verbinding.
            try { theirs = read(in, 1); } catch (java.net.SocketTimeoutException e) { throw e; } catch (IOException e) { throw new WrongCode(); }
            try { return cipher(Cipher.DECRYPT_MODE, key).doFinal(theirs); } catch (GeneralSecurityException e) { throw new WrongCode(); }
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    private static void write(DataOutputStream out, int type, byte[] data) throws IOException {
        byte[] all = new byte[data.length + 6];
        all[0] = 1;
        all[1] = (byte) type;
        for (int i = 0; i < 4; i++) all[2 + i] = (byte) (data.length >> 24 - 8 * i);
        System.arraycopy(data, 0, all, 6, data.length);
        out.write(all);
        out.flush();
    }

    private static byte[] read(DataInputStream in, int type) throws IOException {
        int version = in.readUnsignedByte(), got = in.readUnsignedByte(), n = in.readInt();
        if (version != 1 || got != type || n < 1 || n > 2 * INFO) throw new IOException("Onverwacht antwoord bij het koppelen");
        byte[] b = new byte[n];
        in.readFully(b);
        return b;
    }

    /** HKDF met SHA-256, zonder zout; 16 bytes is één blok. */
    private static SecretKeySpec derive(byte[] shared) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(new byte[32], "HmacSHA256"));
        m.init(new SecretKeySpec(m.doFinal(shared), "HmacSHA256"));
        m.update("adb pairing_auth aes-128-gcm key".getBytes(StandardCharsets.US_ASCII));
        m.update((byte) 1);
        return new SecretKeySpec(Arrays.copyOf(m.doFinal(), 16), "AES");
    }

    /** Elke kant verstuurt maar één versleuteld bericht, dus het volgnummer is altijd 0. */
    private static Cipher cipher(int mode, SecretKeySpec key) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, key, new GCMParameterSpec(128, new byte[12]));
        return c;
    }
}
