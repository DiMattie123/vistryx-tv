// Gemaakt door DiMattie123 · © 2026
// SPDX-License-Identifier: GPL-3.0-or-later
package dimattie123.vistryx.link;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * SPAKE2 over edwards25519, precies zoals BoringSSL (crypto/curve25519/spake25519.c), omdat Android dat bij het koppelen
 * met een code gebruikt. Het koppelen van een gsm (Pair) gebruikt het ook. Beide kanten bewijzen dat ze de code kennen, zonder ze te versturen.
 */
public final class Spake {
    private static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19));
    private static final BigInteger L = BigInteger.ONE.shiftLeft(252).add(new BigInteger("27742317777372353535851937790883648493"));
    private static final BigInteger D = BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P), D2 = D.shiftLeft(1).mod(P);
    private static final BigInteger ROOT = BigInteger.valueOf(2).modPow(P.subtract(BigInteger.ONE).shiftRight(2), P);
    private static final BigInteger[] BASE = point(new BigInteger("15112221349535400772501151409588531511454012693041857206046113283949847762202"),
            new BigInteger("46316835694926478169428394003475163141307993866256225615783033603165251855960"));
    private static final BigInteger[] M = point(new BigInteger("31406539342727633121250288103050113562375374900226415211311216773867585644232"),
            new BigInteger("21177308356423958466833845032658859666296341766942662650232962324899758529114"));
    private static final BigInteger[] N = point(new BigInteger("49918732221787544735331783592030787422991506689877079631459872391322455579424"),
            new BigInteger("54629554431565467720832445949441049581317094546788069926228343916274969994000"));

    private final boolean alice;
    private final byte[] me, other, hash;
    private final BigInteger secret, password;
    /** Wat naar de andere kant gaat. */
    public final byte[] message;

    /** De gsm of computer die koppelt is alice, het toestel waarmee gekoppeld wordt is bob. */
    public Spake(boolean alice, byte[] me, byte[] other, byte[] pass) throws GeneralSecurityException {
        this.alice = alice;
        this.me = me;
        this.other = other;
        byte[] r = new byte[64];
        new SecureRandom().nextBytes(r);
        secret = number(r).mod(L).shiftLeft(3);
        hash = MessageDigest.getInstance("SHA-512").digest(pass);
        BigInteger w = number(hash).mod(L);
        for (int i = 0; i < 3; i++) if (w.testBit(i)) w = w.add(L.shiftLeft(i));
        password = w;
        message = encode(add(times(BASE, secret), times(alice ? M : N, password)));
    }

    /** De gedeelde sleutel van 64 bytes. Bij een foute code hebben beide kanten een andere. */
    public byte[] key(byte[] theirs) throws GeneralSecurityException {
        BigInteger[] mask = times(alice ? N : M, password);
        mask = new BigInteger[] {P.subtract(mask[0]), mask[1], mask[2], P.subtract(mask[3])};
        byte[] shared = encode(times(add(decode(theirs), mask), secret));
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        for (byte[] b : alice ? new byte[][] {me, other, message, theirs, shared, hash} : new byte[][] {other, me, theirs, message, shared, hash}) {
            for (int i = 0; i < 8; i++) all.write(i < 4 ? b.length >> 8 * i : 0);
            all.write(b, 0, b.length);
        }
        return MessageDigest.getInstance("SHA-512").digest(all.toByteArray());
    }

    // Punten als (X, Y, Z, T) met x = X/Z, y = Y/Z en xy = T/Z.

    private static BigInteger[] point(BigInteger x, BigInteger y) { return new BigInteger[] {x, y, BigInteger.ONE, x.multiply(y).mod(P)}; }

    private static BigInteger[] add(BigInteger[] p, BigInteger[] q) {
        BigInteger a = p[1].subtract(p[0]).multiply(q[1].subtract(q[0])).mod(P), b = p[1].add(p[0]).multiply(q[1].add(q[0])).mod(P);
        BigInteger c = p[3].multiply(D2).mod(P).multiply(q[3]).mod(P), d = p[2].multiply(q[2]).shiftLeft(1).mod(P);
        BigInteger e = b.subtract(a), f = d.subtract(c), g = d.add(c), h = b.add(a);
        return new BigInteger[] {e.multiply(f).mod(P), g.multiply(h).mod(P), f.multiply(g).mod(P), e.multiply(h).mod(P)};
    }

    private static BigInteger[] times(BigInteger[] p, BigInteger n) {
        BigInteger[] r = point(BigInteger.ZERO, BigInteger.ONE);
        for (int i = n.bitLength() - 1; i >= 0; i--) {
            r = add(r, r);
            if (n.testBit(i)) r = add(r, p);
        }
        return r;
    }

    private static BigInteger number(byte[] little) {
        byte[] b = new byte[little.length];
        for (int i = 0; i < b.length; i++) b[i] = little[b.length - 1 - i];
        return new BigInteger(1, b);
    }

    private static byte[] encode(BigInteger[] p) {
        BigInteger z = p[2].modInverse(P), x = p[0].multiply(z).mod(P), y = p[1].multiply(z).mod(P);
        if (x.testBit(0)) y = y.setBit(255);
        byte[] out = new byte[32];
        for (int i = 0; i < 32; i++) out[i] = y.shiftRight(8 * i).byteValue();
        return out;
    }

    private static BigInteger[] decode(byte[] b) throws GeneralSecurityException {
        if (b.length != 32) throw new GeneralSecurityException("Geen punt");
        BigInteger y = number(b);
        boolean odd = y.testBit(255);
        y = y.clearBit(255);
        BigInteger yy = y.multiply(y).mod(P), xx = yy.subtract(BigInteger.ONE).multiply(yy.multiply(D).add(BigInteger.ONE).modInverse(P)).mod(P);
        BigInteger x = xx.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P);
        if (!x.multiply(x).mod(P).equals(xx)) x = x.multiply(ROOT).mod(P);
        if (y.compareTo(P) >= 0 || !x.multiply(x).mod(P).equals(xx)) throw new GeneralSecurityException("Geen punt op de kromme");
        if (x.testBit(0) != odd) x = P.subtract(x).mod(P);
        return point(x, y);
    }
}
