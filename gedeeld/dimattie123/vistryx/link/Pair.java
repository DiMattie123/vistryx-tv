// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Eén poging om te koppelen met de pincode. De pincode zelf gaat nooit over het netwerk: beide kanten bewijzen met SPAKE2
 * dat ze ze kennen. Het begin van de verbinding telt mee, dus iemand die ertussen zit, valt door de mand. Uit een geslaagde
 * poging komt meteen het geheim voor later; ook dat wordt nooit verstuurd.
 */
public final class Pair {
    private static final byte[] PHONE = "VISTRYX TV gsm".getBytes(StandardCharsets.US_ASCII), TABLET = "VISTRYX TV tablet".getBytes(StandardCharsets.US_ASCII);

    private final Spake spake;
    private byte[] key;

    public Pair(boolean phone, String pin, Link l) throws GeneralSecurityException {
        if (l.start == null) throw new GeneralSecurityException("Geen koppeling bezig");
        byte[] p = pin.getBytes(StandardCharsets.UTF_8), pass = Arrays.copyOf(p, p.length + l.start.length);
        System.arraycopy(l.start, 0, pass, p.length, l.start.length);
        spake = new Spake(phone, phone ? PHONE : TABLET, phone ? TABLET : PHONE, pass);
    }

    /** Wat de andere kant nodig heeft. */
    public String message() { return Link.hex(spake.message); }

    /** Het bericht van de andere kant. Of de pincode klopt, blijkt pas uit het bewijs. */
    public void theirs(String hex) throws GeneralSecurityException {
        if (key != null || !hex.matches("[0-9a-f]{64}")) throw new GeneralSecurityException("Onverwacht bericht");
        key = spake.key(Link.bytes(hex));
    }

    public String proof(boolean phone) throws GeneralSecurityException { return Link.hex(mac(phone ? "bewijs gsm" : "bewijs tablet")); }

    /** Klopt het bewijs van die kant? */
    public boolean proves(boolean phone, String hex) throws GeneralSecurityException {
        return key != null && hex.matches("[0-9a-f]{64}") && MessageDigest.isEqual(mac(phone ? "bewijs gsm" : "bewijs tablet"), Link.bytes(hex));
    }

    /** Het geheim waarmee de gsm voortaan verbindt. */
    public byte[] secret() throws GeneralSecurityException { return mac("geheim"); }

    private byte[] mac(String what) throws GeneralSecurityException {
        if (key == null) throw new GeneralSecurityException("Nog geen sleutel");
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(key, "HmacSHA256"));
        return m.doFinal(what.getBytes(StandardCharsets.US_ASCII));
    }
}
