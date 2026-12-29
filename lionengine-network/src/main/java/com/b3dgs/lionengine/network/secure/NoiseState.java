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

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

/**
 * Symmetric state of a handshake of the Noise Protocol Framework, revision 34, section 5.2: each message mixes its
 * public keys, its secrets and its encrypted parts in a hash and in a chain of keys, so that both sides end with the
 * same keys only if they saw the same messages.
 *
 * <p>
 * The protocol is {@code Noise_NX_P256_AESGCM_SHA256}: the client has no key of its own, the server sends its own,
 * encrypted. The curve P-256 takes the place of the Curve25519 of the specification, which Android 8 does not provide;
 * its secret is the first coordinate of the agreed point, of 32 bytes, and its public keys have 65 bytes.
 * </p>
 */
final class NoiseState
{
    /** Name of the protocol, shorter than a hash. */
    private static final String PROTOCOL = "Noise_NX_P256_AESGCM_SHA256";
    /** Ends the first output of a derivation. */
    private static final byte[] FIRST =
    {
        1
    };
    /** Ends the second output of a derivation. */
    private static final byte[] SECOND =
    {
        2
    };

    /** Encryption of the parts of a handshake. */
    private final Cipher cipher = Primitives.createCipher();
    /** Chain of keys. */
    private byte[] chain;
    /** Hash of the handshake. */
    private byte[] hash;
    /** Key of the next encrypted part. */
    private byte[] key;
    /** Number of the next encrypted part under the key. */
    private long counter;

    /**
     * Creates the state of a handshake.
     *
     * @param prologue What both sides know before it, which they then have agreed on.
     */
    NoiseState(byte[] prologue)
    {
        hash = Arrays.copyOf(PROTOCOL.getBytes(StandardCharsets.US_ASCII), Primitives.HASH_BYTES);
        chain = hash;
        mixHash(prologue);
    }

    /**
     * Mixes data both sides see in the hash.
     *
     * @param data The data.
     */
    void mixHash(byte[] data)
    {
        hash = Primitives.hash(hash, data);
    }

    /**
     * Mixes a secret both sides computed in the keys.
     *
     * @param secret The secret.
     */
    void mixKey(byte[] secret)
    {
        final byte[] temporary = Primitives.keyedHash(chain, secret);
        chain = Primitives.keyedHash(temporary, FIRST);
        key = Primitives.keyedHash(temporary, chain, SECOND);
        counter = 0L;
    }

    /**
     * Encrypts a part of a message.
     *
     * @param text The part.
     * @return The encrypted part, longer by {@link Primitives#TAG_BYTES}.
     * @throws GeneralSecurityException If the platform refuses.
     */
    byte[] encrypt(byte[] text) throws GeneralSecurityException
    {
        final byte[] encrypted = apply(Cipher.ENCRYPT_MODE, text);
        mixHash(encrypted);
        return encrypted;
    }

    /**
     * Decrypts a part of a message.
     *
     * @param encrypted The encrypted part.
     * @return The part.
     * @throws GeneralSecurityException If the part was not encrypted by the other side of this handshake.
     */
    byte[] decrypt(byte[] encrypted) throws GeneralSecurityException
    {
        final byte[] text = apply(Cipher.DECRYPT_MODE, encrypted);
        mixHash(encrypted);
        return text;
    }

    /**
     * Ends the handshake.
     *
     * @param nonce The number of the session, both sides having it.
     * @param client {@code true} on the side of the client.
     * @return The session, its keys derived from the whole handshake.
     */
    SecureSession split(long nonce, boolean client)
    {
        final byte[] temporary = Primitives.keyedHash(chain);
        final byte[] toServer = Primitives.keyedHash(temporary, FIRST);
        final byte[] toClient = Primitives.keyedHash(temporary, toServer, SECOND);
        final SecureSession session;
        if (client)
        {
            session = new SecureSession(nonce, toServer, toClient);
        }
        else
        {
            session = new SecureSession(nonce, toClient, toServer);
        }
        return session;
    }

    /**
     * Encrypts or decrypts a part, the hash authenticated with it.
     *
     * @param mode The mode of the cipher.
     * @param data The part.
     * @return The result.
     * @throws GeneralSecurityException If the platform refuses, or the part is not authentic.
     */
    private byte[] apply(int mode, byte[] data) throws GeneralSecurityException
    {
        final SecretKeySpec secret = Primitives.createKey(key);
        Primitives.start(cipher, mode, secret, counter);
        counter++;
        cipher.updateAAD(hash);
        return cipher.doFinal(data);
    }
}
