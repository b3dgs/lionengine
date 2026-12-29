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
import java.security.MessageDigest;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Algorithms of the platform the encrypted sessions use, each present on Java 21 and on Android 8: SHA-256,
 * HMAC-SHA-256 and AES-256-GCM. The engine implements none.
 */
final class Primitives
{
    /** Bytes of a hash and of a key. */
    static final int HASH_BYTES = 32;
    /** Bytes that authenticate an encrypted text. */
    static final int TAG_BYTES = 16;

    /** Name of the hash. */
    private static final String HASH = "SHA-256";
    /** Name of the keyed hash. */
    private static final String KEYED_HASH = "HmacSHA256";
    /** Name of the encryption. */
    private static final String ENCRYPTION = "AES/GCM/NoPadding";
    /** Name of the algorithm of a key. */
    private static final String KEY = "AES";
    /** Bytes of the number that makes each encryption unique: four zeros, then a counter. */
    private static final int IV_BYTES = 12;

    /**
     * Hashes parts put end to end.
     *
     * @param parts The parts.
     * @return The hash.
     */
    static byte[] hash(byte[]... parts)
    {
        try
        {
            final MessageDigest digest = MessageDigest.getInstance(HASH);
            for (final byte[] part : parts)
            {
                digest.update(part);
            }
            return digest.digest();
        }
        catch (final GeneralSecurityException exception)
        {
            throw missing(exception);
        }
    }

    /**
     * Hashes parts put end to end with a key.
     *
     * @param key The key.
     * @param parts The parts.
     * @return The keyed hash.
     */
    static byte[] keyedHash(byte[] key, byte[]... parts)
    {
        try
        {
            final Mac mac = Mac.getInstance(KEYED_HASH);
            mac.init(new SecretKeySpec(key, KEYED_HASH));
            for (final byte[] part : parts)
            {
                mac.update(part);
            }
            return mac.doFinal();
        }
        catch (final GeneralSecurityException exception)
        {
            throw missing(exception);
        }
    }

    /**
     * Creates the encryption.
     *
     * @return The cipher, to start with {@link #start(Cipher, int, SecretKeySpec, long)}.
     */
    static Cipher createCipher()
    {
        try
        {
            return Cipher.getInstance(ENCRYPTION);
        }
        catch (final GeneralSecurityException exception)
        {
            throw missing(exception);
        }
    }

    /**
     * Creates the key of an encryption.
     *
     * @param key The bytes.
     * @return The key.
     */
    static SecretKeySpec createKey(byte[] key)
    {
        return new SecretKeySpec(key, KEY);
    }

    /**
     * Starts an encryption or a decryption.
     *
     * @param cipher The cipher.
     * @param mode {@link Cipher#ENCRYPT_MODE} or {@link Cipher#DECRYPT_MODE}.
     * @param key The key.
     * @param counter The number of the text, never used twice to encrypt with a key.
     * @throws GeneralSecurityException If the platform refuses.
     */
    static void start(Cipher cipher, int mode, SecretKeySpec key, long counter) throws GeneralSecurityException
    {
        final byte[] iv = new byte[IV_BYTES];
        for (int i = 0; i < Long.BYTES; i++)
        {
            iv[IV_BYTES - 1 - i] = (byte) (counter >>> (i * Byte.SIZE));
        }
        cipher.init(mode, key, new GCMParameterSpec(TAG_BYTES * Byte.SIZE, iv));
    }

    /**
     * Creates the failure of a platform without one of the algorithms.
     *
     * @param cause The cause.
     * @return The failure.
     */
    static IllegalStateException missing(GeneralSecurityException cause)
    {
        return new IllegalStateException("Platform without the encryption of the sessions", cause);
    }

    /**
     * Private constructor.
     */
    private Primitives()
    {
        throw new UnsupportedOperationException();
    }
}
