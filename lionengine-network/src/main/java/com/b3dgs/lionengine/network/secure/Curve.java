/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.network.secure;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECFieldFp;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;

import javax.crypto.KeyAgreement;

/**
 * Key agreement of the platform over the curve P-256, the one that every Java platform and Android 8 provide, and the
 * bytes of its public keys: {@code 4}, then the two coordinates.
 */
final class Curve
{
    /** Name of the algorithm of the keys. */
    static final String ALGORITHM = "EC";
    /** Bytes of a public key. */
    static final int PUBLIC_BYTES = 65;

    /** Name of the curve. */
    private static final String NAME = "secp256r1";
    /** Name of the agreement. */
    private static final String AGREEMENT = "ECDH";
    /** First byte of a public key: both coordinates follow. */
    private static final byte UNCOMPRESSED = 4;
    /** Bytes of a coordinate. */
    private static final int COORDINATE_BYTES = 32;

    /**
     * Generates keys.
     *
     * @return The keys.
     */
    static KeyPair generate()
    {
        try
        {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance(ALGORITHM);
            generator.initialize(new ECGenParameterSpec(NAME));
            return generator.generateKeyPair();
        }
        catch (final GeneralSecurityException exception)
        {
            throw Primitives.missing(exception);
        }
    }

    /**
     * Writes a public key.
     *
     * @param key The key.
     * @return Its bytes.
     */
    static byte[] encode(PublicKey key)
    {
        final ECPoint point = ((ECPublicKey) key).getW();
        final byte[] bytes = new byte[PUBLIC_BYTES];
        bytes[0] = UNCOMPRESSED;
        put(point.getAffineX(), bytes, 1);
        put(point.getAffineY(), bytes, 1 + COORDINATE_BYTES);
        return bytes;
    }

    /**
     * Reads a public key that comes from a peer. A point out of the curve is refused here, whatever the platform
     * checks: an agreement with it would tell about the private key.
     *
     * @param bytes The bytes.
     * @param parameters The curve.
     * @return The key.
     * @throws GeneralSecurityException If the bytes are no point of the curve.
     */
    static PublicKey decode(byte[] bytes, ECParameterSpec parameters) throws GeneralSecurityException
    {
        final BigInteger x = coordinate(bytes, 1);
        final BigInteger y = coordinate(bytes, 1 + COORDINATE_BYTES);
        if (bytes[0] != UNCOMPRESSED || !isOnCurve(x, y, parameters))
        {
            throw new InvalidKeyException("Not a point of the curve");
        }
        return KeyFactory.getInstance(ALGORITHM).generatePublic(new ECPublicKeySpec(new ECPoint(x, y), parameters));
    }

    /**
     * Agrees on a secret.
     *
     * @param own The private key of this side.
     * @param peer The public key of the other side.
     * @return The secret both sides compute.
     * @throws GeneralSecurityException If the platform refuses a key.
     */
    static byte[] agree(PrivateKey own, PublicKey peer) throws GeneralSecurityException
    {
        final KeyAgreement agreement = KeyAgreement.getInstance(AGREEMENT);
        agreement.init(own);
        agreement.doPhase(peer, true);
        return agreement.generateSecret();
    }

    /**
     * Checks that a point satisfies the equation of the curve. Every such point of P-256 is in the group of its keys.
     *
     * @param x The horizontal coordinate, not negative.
     * @param y The vertical coordinate, not negative.
     * @param parameters The curve.
     * @return {@code true} if on the curve.
     */
    private static boolean isOnCurve(BigInteger x, BigInteger y, ECParameterSpec parameters)
    {
        final BigInteger p = ((ECFieldFp) parameters.getCurve().getField()).getP();
        final BigInteger right = x.multiply(x)
                                  .add(parameters.getCurve().getA())
                                  .multiply(x)
                                  .add(parameters.getCurve().getB())
                                  .mod(p);
        return x.compareTo(p) < 0 && y.compareTo(p) < 0 && y.multiply(y).mod(p).equals(right);
    }

    /**
     * Reads a coordinate.
     *
     * @param bytes The public key.
     * @param offset The first byte.
     * @return The coordinate.
     */
    private static BigInteger coordinate(byte[] bytes, int offset)
    {
        final byte[] magnitude = new byte[COORDINATE_BYTES];
        System.arraycopy(bytes, offset, magnitude, 0, COORDINATE_BYTES);
        return new BigInteger(1, magnitude);
    }

    /**
     * Writes a coordinate on its fixed length.
     *
     * @param coordinate The coordinate.
     * @param bytes The public key.
     * @param offset The first byte.
     */
    private static void put(BigInteger coordinate, byte[] bytes, int offset)
    {
        final byte[] magnitude = coordinate.toByteArray();
        final int length = Math.min(magnitude.length, COORDINATE_BYTES);
        System.arraycopy(magnitude,
                         magnitude.length - length,
                         bytes,
                         offset + COORDINATE_BYTES - length,
                         length);
    }

    /**
     * Private constructor.
     */
    private Curve()
    {
        throw new UnsupportedOperationException();
    }
}
