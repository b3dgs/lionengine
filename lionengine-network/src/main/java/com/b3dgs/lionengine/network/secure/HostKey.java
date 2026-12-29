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

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.ECParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Arrays;

import com.b3dgs.lionengine.Checks;

/**
 * Key by which the players know a host (REQ-NET-022, ADR-0613).
 *
 * <p>
 * The host proves to each client that it holds the key; the client recognizes its {@link #getFingerprint()
 * fingerprint} with a {@link HostVerifier}. A host therefore keeps its key: it generates one once, saves
 * {@link #encode()}, and reads it back with {@link #decode(byte[])} the next times. Who gets these bytes can pass for
 * the host: they go to the private files of the game, never in the files it ships, a log or a message. The fingerprint
 * is public.
 * </p>
 *
 * <p>
 * Immutable. {@link #generate()} may take some hundreds of milliseconds the first time, while the platform loads its
 * algorithms: call it while the game loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class HostKey
{
    /** First byte of an encoded key. */
    private static final byte FORMAT = 1;

    /**
     * Generates a new key, from the secure random source of the platform.
     *
     * @return The key.
     */
    public static HostKey generate()
    {
        final KeyPair keys = Curve.generate();
        return new HostKey(keys.getPrivate(), Curve.encode(keys.getPublic()));
    }

    /**
     * Reads a key that was saved.
     *
     * @param data The bytes {@link #encode()} gave.
     * @return The key.
     * @throws IllegalArgumentException If the bytes are missing or no key.
     */
    public static HostKey decode(byte[] data)
    {
        Checks.notNull(data, "Data");
        if (data.length <= 1 + Curve.PUBLIC_BYTES || data[0] != FORMAT)
        {
            throw new IllegalArgumentException("Not the key of a host: " + data.length);
        }
        final byte[] publicKey = Arrays.copyOfRange(data, 1, 1 + Curve.PUBLIC_BYTES);
        final byte[] privateKey = Arrays.copyOfRange(data, 1 + Curve.PUBLIC_BYTES, data.length);
        try
        {
            final KeyFactory factory = KeyFactory.getInstance(Curve.ALGORITHM);
            final HostKey key = new HostKey(factory.generatePrivate(new PKCS8EncodedKeySpec(privateKey)), publicKey);
            key.check();
            return key;
        }
        catch (final GeneralSecurityException exception)
        {
            throw new IllegalArgumentException("Damaged key of a host", exception);
        }
    }

    /** Private key. */
    private final PrivateKey privateKey;
    /** Encoded public key. */
    private final byte[] publicKey;
    /** Fingerprint of the public key. */
    private final String fingerprint;

    /**
     * Creates a key.
     *
     * @param privateKey The private key.
     * @param publicKey The encoded public key, not copied.
     */
    private HostKey(PrivateKey privateKey, byte[] publicKey)
    {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        fingerprint = Fingerprints.of(publicKey);
    }

    /**
     * Writes the key, its private part included, to save it.
     *
     * @return The bytes, a new array at each call.
     */
    public byte[] encode()
    {
        final byte[] encoded = privateKey.getEncoded();
        final byte[] data = new byte[1 + Curve.PUBLIC_BYTES + encoded.length];
        data[0] = FORMAT;
        System.arraycopy(publicKey, 0, data, 1, Curve.PUBLIC_BYTES);
        System.arraycopy(encoded, 0, data, 1 + Curve.PUBLIC_BYTES, encoded.length);
        return data;
    }

    /**
     * Returns the text by which players recognize the key: 128 bits of the SHA-256 of its public part.
     *
     * @return The fingerprint: 32 hexadecimal digits in upper case, a dash between each group of four.
     */
    public String getFingerprint()
    {
        return fingerprint;
    }

    /**
     * Returns the private key.
     *
     * @return The private key.
     */
    PrivateKey getPrivateKey()
    {
        return privateKey;
    }

    /**
     * Returns the encoded public key.
     *
     * @return The bytes, shared, not to be changed.
     */
    byte[] getPublicKey()
    {
        return publicKey;
    }

    /**
     * Returns the curve of the key.
     *
     * @return The curve.
     */
    ECParameterSpec getParameters()
    {
        return ((ECPrivateKey) privateKey).getParams();
    }

    /**
     * Checks that both parts belong together, and to the curve of the engine: they agree with other keys on the same
     * secret.
     *
     * @throws GeneralSecurityException If they do not.
     */
    private void check() throws GeneralSecurityException
    {
        final KeyPair other = Curve.generate();
        final byte[] expected = Curve.agree(privateKey, other.getPublic());
        final ECParameterSpec curve = ((ECPrivateKey) other.getPrivate()).getParams();
        if (!MessageDigest.isEqual(expected, Curve.agree(other.getPrivate(), Curve.decode(publicKey, curve))))
        {
            throw new GeneralSecurityException("Private and public parts of two keys");
        }
    }
}
