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

import java.util.Locale;

import com.b3dgs.lionengine.Checks;

/**
 * Text of the key of a host: the first 128 bits of its SHA-256, short enough to be read aloud, long enough that nobody
 * makes another key that has them.
 */
final class Fingerprints
{
    /** Bytes of the hash kept. */
    private static final int BYTES = 16;
    /** Hexadecimal digits of a fingerprint. */
    private static final int DIGITS = 2 * BYTES;
    /** Digits of a group. */
    private static final int GROUP = 4;
    /** Between two groups. */
    private static final char SEPARATOR = '-';
    /** Base of the digits. */
    private static final int RADIX = 16;
    /** Bits of a digit. */
    private static final int DIGIT_BITS = 4;
    /** Mask of a digit. */
    private static final int DIGIT_MASK = 0x0F;

    /**
     * Writes the fingerprint of a key.
     *
     * @param publicKey The encoded public key.
     * @return The fingerprint: upper case digits in groups of four.
     */
    static String of(byte[] publicKey)
    {
        final byte[] hash = Primitives.hash(publicKey);
        final StringBuilder digits = new StringBuilder(DIGITS);
        for (int i = 0; i < BYTES; i++)
        {
            digits.append(Character.forDigit((hash[i] >> DIGIT_BITS) & DIGIT_MASK, RADIX));
            digits.append(Character.forDigit(hash[i] & DIGIT_MASK, RADIX));
        }
        return group(digits);
    }

    /**
     * Writes a fingerprint typed or pasted by a player as {@link #of(byte[])} does.
     *
     * @param text The text.
     * @return The fingerprint.
     * @throws IllegalArgumentException If the text is no fingerprint.
     */
    static String normalize(String text)
    {
        Checks.notNull(text, "Fingerprint");
        final StringBuilder digits = new StringBuilder(DIGITS);
        for (int i = 0; i < text.length(); i++)
        {
            final char character = text.charAt(i);
            if (character != SEPARATOR && !Character.isWhitespace(character))
            {
                digits.append(character);
            }
        }
        if (digits.length() != DIGITS || !isHexadecimal(digits))
        {
            throw new IllegalArgumentException("Not the fingerprint of a host: " + text);
        }
        return group(digits);
    }

    /**
     * Checks the digits of a fingerprint.
     *
     * @param digits The digits.
     * @return {@code true} if each is an ASCII hexadecimal digit.
     */
    private static boolean isHexadecimal(CharSequence digits)
    {
        boolean valid = true;
        for (int i = 0; i < digits.length(); i++)
        {
            final char digit = digits.charAt(i);
            valid &= digit <= 'f' && Character.digit(digit, RADIX) >= 0;
        }
        return valid;
    }

    /**
     * Writes digits in groups.
     *
     * @param digits The digits.
     * @return The groups, in upper case.
     */
    private static String group(CharSequence digits)
    {
        final StringBuilder grouped = new StringBuilder(DIGITS + DIGITS / GROUP);
        for (int i = 0; i < DIGITS; i++)
        {
            if (i > 0 && i % GROUP == 0)
            {
                grouped.append(SEPARATOR);
            }
            grouped.append(digits.charAt(i));
        }
        return grouped.toString().toUpperCase(Locale.ROOT);
    }

    /**
     * Private constructor.
     */
    private Fingerprints()
    {
        throw new UnsupportedOperationException();
    }
}
