// Made by DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * One attempt to pair with the PIN. The PIN itself never goes over the network: both sides prove with SPAKE2 that they
 * know it. The start of the connection counts too, so anyone in between is exposed. A successful attempt directly gives
 * the secret for later; that is never sent either.
 */
public final class Pair {
    private static final byte[] PHONE = "VISTRYX TV gsm".getBytes(StandardCharsets.US_ASCII), TABLET = "VISTRYX TV tablet".getBytes(StandardCharsets.US_ASCII);

    private final Spake spake;
    private byte[] key;

    public Pair(boolean phone, String pin, Link l) throws GeneralSecurityException {
        if (l.start == null) throw new GeneralSecurityException("No pairing in progress");
        byte[] p = pin.getBytes(StandardCharsets.UTF_8), pass = Arrays.copyOf(p, p.length + l.start.length);
        System.arraycopy(l.start, 0, pass, p.length, l.start.length);
        spake = new Spake(phone, phone ? PHONE : TABLET, phone ? TABLET : PHONE, pass);
    }

    /** What the other side needs. */
    public String message() { return Link.hex(spake.message); }

    /** The message from the other side. Whether the PIN is right only shows from the proof. */
    public void theirs(String hex) throws GeneralSecurityException {
        if (key != null || !hex.matches("[0-9a-f]{64}")) throw new GeneralSecurityException("Unexpected message");
        key = spake.key(Link.bytes(hex));
    }

    public String proof(boolean phone) throws GeneralSecurityException { return Link.hex(mac(phone ? "bewijs gsm" : "bewijs tablet")); }

    /** Is the proof of that side right? */
    public boolean proves(boolean phone, String hex) throws GeneralSecurityException {
        return key != null && hex.matches("[0-9a-f]{64}") && MessageDigest.isEqual(mac(phone ? "bewijs gsm" : "bewijs tablet"), Link.bytes(hex));
    }

    /** The secret with which the phone connects from now on. */
    public byte[] secret() throws GeneralSecurityException { return mac("geheim"); }

    private byte[] mac(String what) throws GeneralSecurityException {
        if (key == null) throw new GeneralSecurityException("No key yet");
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(key, "HmacSHA256"));
        return m.doFinal(what.getBytes(StandardCharsets.US_ASCII));
    }
}
