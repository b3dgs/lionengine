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
package com.b3dgs.lionengine.classlib.web.javax.crypto;

import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

import com.b3dgs.lionengine.classlib.web.java.security.TKey;
import com.b3dgs.lionengine.classlib.web.java.security.TMessageDigest;

/**
 * {@code javax.crypto.Mac} in the browser, for HmacSHA256 only (RFC 2104): the one the engine asks for.
 *
 * @since 11.0.0
 */
public class TMac
{
    /** Name of the only algorithm. */
    private static final String HMAC_SHA_256 = "HmacSHA256";
    /** Name of its digest. */
    private static final String SHA_256 = "SHA-256";
    /** Bytes in a block of the digest. */
    private static final int BLOCK = 64;
    /** Mask of the inner digest. */
    private static final int INNER = 0x36;
    /** Mask of the outer digest. */
    private static final int OUTER = 0x5C;

    /**
     * Creates the code of an algorithm.
     *
     * @param algorithm The name of the algorithm.
     * @return The code, without key.
     * @throws NoSuchAlgorithmException If it is not HmacSHA256.
     */
    public static final TMac getInstance(String algorithm) throws NoSuchAlgorithmException
    {
        if (!HMAC_SHA_256.equals(algorithm))
        {
            throw new NoSuchAlgorithmException(algorithm);
        }
        return new TMac(TMessageDigest.getInstance(SHA_256));
    }

    /**
     * Returns the block of a key mixed with a mask.
     *
     * @param key The block of the key.
     * @param mask The mask.
     * @return The block.
     */
    private static byte[] mix(byte[] key, int mask)
    {
        final byte[] mixed = new byte[BLOCK];
        for (int i = 0; i < BLOCK; i++)
        {
            mixed[i] = (byte) (key[i] ^ mask);
        }
        return mixed;
    }

    /** Digest. */
    private final TMessageDigest digest;
    /** Block of the key, {@code null} before the key is given. */
    private byte[] block;

    /**
     * Creates the code.
     *
     * @param digest The digest.
     */
    private TMac(TMessageDigest digest)
    {
        super();
        this.digest = digest;
    }

    /**
     * Gives the key, and starts again.
     *
     * @param key The key.
     */
    public final void init(TKey key)
    {
        final byte[] bytes = key.getEncoded();
        digest.digest();
        block = Arrays.copyOf(bytes.length > BLOCK ? digest.digest(bytes) : bytes, BLOCK);
        digest.update(mix(block, INNER));
    }

    /**
     * Adds bytes.
     *
     * @param data The array that holds the bytes.
     * @param offset The first index.
     * @param length The number of bytes.
     * @throws IllegalStateException If there is no key.
     */
    public final void update(byte[] data, int offset, int length)
    {
        if (block == null)
        {
            throw new IllegalStateException("No key");
        }
        digest.update(Arrays.copyOfRange(data, offset, offset + length));
    }

    /**
     * Returns the code of the bytes given, and starts again with the same key.
     *
     * @return The code.
     * @throws IllegalStateException If there is no key.
     */
    public final byte[] doFinal()
    {
        if (block == null)
        {
            throw new IllegalStateException("No key");
        }
        final byte[] inner = digest.digest();
        digest.update(mix(block, OUTER));
        final byte[] code = digest.digest(inner);
        digest.update(mix(block, INNER));
        return code;
    }
}
