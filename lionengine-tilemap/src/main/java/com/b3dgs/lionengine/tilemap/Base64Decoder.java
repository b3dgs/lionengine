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
package com.b3dgs.lionengine.tilemap;

import java.util.Arrays;

/**
 * Strict decoder of the standard base64 alphabet of RFC 4648 with padding, the form of Tiled layer data (ADR-0032,
 * ADR-0088). Project code: {@code java.util.Base64} needs Android API 26 and is not used in shared code.
 *
 * <p>
 * The text is a whole number of groups of four characters of {@code A-Z}, {@code a-z}, {@code 0-9}, {@code +} and
 * {@code /}; the last group may end with one or two {@code =}. Anything else, white space and the URL alphabet
 * included, is refused.
 * </p>
 */
final class Base64Decoder
{
    /** Characters of a group. */
    private static final int GROUP = 4;
    /** Bytes of a group. */
    private static final int BYTES = 3;
    /** Bits of a character. */
    private static final int BITS = 6;
    /** Bits of a byte. */
    private static final int BYTE_BITS = 8;
    /** Mask of a byte. */
    private static final int BYTE_MASK = 0xFF;
    /** Padding character. */
    private static final char PAD = '=';
    /** Number of ASCII characters. */
    private static final int ASCII = 128;
    /** The alphabet, by value. */
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    /** Value of each ASCII character, {@code -1} if outside the alphabet. */
    private static final int[] VALUES = new int[ASCII];

    static
    {
        Arrays.fill(VALUES, -1);
        for (int i = 0; i < ALPHABET.length(); i++)
        {
            VALUES[ALPHABET.charAt(i)] = i;
        }
    }

    /**
     * Private constructor.
     */
    private Base64Decoder()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Decodes a text.
     *
     * @param text The base64 text (never {@code null}).
     * @return The decoded bytes, empty for an empty text.
     * @throws IllegalArgumentException If the text is not valid base64, with the reason.
     */
    static byte[] decode(String text)
    {
        final int length = text.length();
        if (length % GROUP != 0)
        {
            throw new IllegalArgumentException("length not a multiple of 4: " + length);
        }
        final int padding = countPadding(text);
        final byte[] bytes = new byte[length / GROUP * BYTES - padding];
        final int end = length - padding;
        for (int start = 0; start < length; start += GROUP)
        {
            int group = 0;
            for (int i = start; i < start + GROUP; i++)
            {
                group = group << BITS | valueAt(text, i, end);
            }
            final int output = start / GROUP * BYTES;
            final int count = Math.min(BYTES, bytes.length - output);
            for (int i = 0; i < count; i++)
            {
                bytes[output + i] = (byte) (group >> (BYTES - 1 - i) * BYTE_BITS & BYTE_MASK);
            }
        }
        return bytes;
    }

    /**
     * Counts the padding characters at the end of a text.
     *
     * @param text The text, its length a multiple of 4.
     * @return The number of padding characters, from {@code 0} to {@code 2}.
     */
    private static int countPadding(String text)
    {
        final int length = text.length();
        int padding = 0;
        if (length > 0 && text.charAt(length - 1) == PAD)
        {
            padding++;
            if (text.charAt(length - 2) == PAD)
            {
                padding++;
            }
        }
        return padding;
    }

    /**
     * Returns the value of a character.
     *
     * @param text The text.
     * @param index The index of the character.
     * @param end The index of the first padding character, the length of the text if none.
     * @return The value, {@code 0} for padding.
     * @throws IllegalArgumentException If the character is outside the alphabet.
     */
    private static int valueAt(String text, int index, int end)
    {
        if (index >= end)
        {
            return 0;
        }
        final char character = text.charAt(index);
        final int value;
        if (character < VALUES.length)
        {
            value = VALUES[character];
        }
        else
        {
            value = -1;
        }
        if (value < 0)
        {
            throw new IllegalArgumentException("invalid character at " + index);
        }
        return value;
    }
}
