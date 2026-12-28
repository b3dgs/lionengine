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
package com.b3dgs.lionengine.classlib.web.java.security;

import java.io.ByteArrayOutputStream;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * {@code java.security.MessageDigest} in the browser, for SHA-256 only: the one the engine asks for.
 *
 * @since 11.0.0
 */
public final class TMessageDigest
{
    /** Name of the only algorithm. */
    private static final String SHA_256 = "SHA-256";
    /** Bytes in a block. */
    private static final int BLOCK = 64;
    /** Bytes of the length at the end of the last block. */
    private static final int LENGTH_BYTES = 8;
    /** Words of the schedule, and rounds. */
    private static final int ROUNDS = 64;
    /** Words of a block. */
    private static final int BLOCK_WORDS = 16;
    /** Words of the state. */
    private static final int STATE_WORDS = 8;
    /** Bits in a byte. */
    private static final int BYTE_BITS = 8;
    /** Bits of the fraction kept for a constant. */
    private static final double FRACTION = 4_294_967_296.0;
    /** Round constants: the fraction of the cube roots of the first primes. */
    private static final int[] CONSTANTS = new int[ROUNDS];
    /** First state: the fraction of the square roots of the first primes. */
    private static final int[] INITIAL = new int[STATE_WORDS];

    static
    {
        int count = 0;
        for (int candidate = 2; count < ROUNDS; candidate++)
        {
            if (isPrime(candidate))
            {
                CONSTANTS[count] = fraction(Math.cbrt(candidate));
                if (count < STATE_WORDS)
                {
                    INITIAL[count] = fraction(Math.sqrt(candidate));
                }
                count++;
            }
        }
    }

    /**
     * Creates the digest of an algorithm.
     *
     * @param algorithm The name of the algorithm.
     * @return The digest.
     * @throws NoSuchAlgorithmException If it is not SHA-256.
     */
    public static TMessageDigest getInstance(String algorithm) throws NoSuchAlgorithmException
    {
        if (!SHA_256.equals(algorithm))
        {
            throw new NoSuchAlgorithmException(algorithm);
        }
        return new TMessageDigest();
    }

    /**
     * Tells whether a number is prime.
     *
     * @param number The number, at least 2.
     * @return {@code true} if it is.
     */
    private static boolean isPrime(int number)
    {
        boolean prime = true;
        for (int divisor = 2; divisor * divisor <= number && prime; divisor++)
        {
            prime = number % divisor != 0;
        }
        return prime;
    }

    /**
     * Returns the first 32 bits of the fraction of a number.
     *
     * @param number The number.
     * @return The bits.
     */
    private static int fraction(double number)
    {
        return (int) (long) ((number - Math.floor(number)) * FRACTION);
    }

    /**
     * Adds a block to a state.
     *
     * @param state The state.
     * @param data The bytes.
     * @param offset The first index of the block.
     */
    private static void add(int[] state, byte[] data, int offset)
    {
        final int[] words = schedule(data, offset);
        final int[] v = state.clone();
        for (int i = 0; i < ROUNDS; i++)
        {
            final int e = v[4];
            final int a = v[0];
            final int first = v[7]
                              + (Integer.rotateRight(e, 6) ^ Integer.rotateRight(e, 11) ^ Integer.rotateRight(e, 25))
                              + (e & v[5] ^ ~e & v[6]) + CONSTANTS[i] + words[i];
            final int second = (Integer.rotateRight(a, 2) ^ Integer.rotateRight(a, 13) ^ Integer.rotateRight(a, 22))
                               + (a & v[1] ^ a & v[2] ^ v[1] & v[2]);
            System.arraycopy(v, 0, v, 1, STATE_WORDS - 1);
            v[4] += first;
            v[0] = first + second;
        }
        for (int i = 0; i < STATE_WORDS; i++)
        {
            state[i] += v[i];
        }
    }

    /**
     * Returns the words of the rounds of a block.
     *
     * @param data The bytes.
     * @param offset The first index of the block.
     * @return The words.
     */
    private static int[] schedule(byte[] data, int offset)
    {
        final int[] words = new int[ROUNDS];
        for (int i = 0; i < BLOCK; i++)
        {
            words[i / Integer.BYTES] = words[i / Integer.BYTES] << BYTE_BITS | data[offset + i] & 0xFF;
        }
        for (int i = BLOCK_WORDS; i < ROUNDS; i++)
        {
            final int a = words[i - 15];
            final int b = words[i - 2];
            words[i] = words[i - 16] + (Integer.rotateRight(a, 7) ^ Integer.rotateRight(a, 18) ^ a >>> 3)
                       + words[i - 7] + (Integer.rotateRight(b, 17) ^ Integer.rotateRight(b, 19) ^ b >>> 10);
        }
        return words;
    }

    /** Bytes given. */
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    /**
     * Private constructor.
     */
    private TMessageDigest()
    {
        super();
    }

    /**
     * Adds bytes.
     *
     * @param data The bytes.
     */
    public void update(byte[] data)
    {
        bytes.write(data, 0, data.length);
    }

    /**
     * Returns the digest of the bytes given and of the last ones, and starts again.
     *
     * @param data The last bytes.
     * @return The digest.
     */
    public byte[] digest(byte[] data)
    {
        update(data);
        return digest();
    }

    /**
     * Returns the digest of the bytes given, and starts again.
     *
     * @return The digest.
     */
    public byte[] digest()
    {
        final int length = bytes.size();
        final int blocks = (length + LENGTH_BYTES) / BLOCK + 1;
        final byte[] padded = Arrays.copyOf(bytes.toByteArray(), blocks * BLOCK);
        bytes.reset();
        padded[length] = (byte) 0x80;
        final long bits = (long) length * BYTE_BITS;
        for (int i = 0; i < LENGTH_BYTES; i++)
        {
            padded[padded.length - 1 - i] = (byte) (bits >>> i * BYTE_BITS);
        }
        final int[] state = INITIAL.clone();
        for (int block = 0; block < blocks; block++)
        {
            add(state, padded, block * BLOCK);
        }
        final byte[] result = new byte[STATE_WORDS * Integer.BYTES];
        for (int i = 0; i < result.length; i++)
        {
            result[i] = (byte) (state[i / Integer.BYTES] >>> (Integer.BYTES - 1 - i % Integer.BYTES) * BYTE_BITS);
        }
        return result;
    }
}
