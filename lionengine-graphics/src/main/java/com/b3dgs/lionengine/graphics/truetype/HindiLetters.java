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
package com.b3dgs.lionengine.graphics.truetype;

/**
 * The characters of the Devanagari script, by what they are in a syllable. The classes come from the Unicode Character
 * Database 15.0, with the changes that HarfBuzz makes for the fonts.
 */
final class HindiLetters
{
    /** Class: another character. */
    static final int OTHER = 0;
    /** Class: a consonant. */
    static final int CONSONANT = 1;
    /** Class: a vowel on its own. */
    static final int VOWEL = 2;
    /** Class: the dot under a consonant. */
    static final int NUKTA = 4;
    /** Class: the sign that removes the vowel of a consonant. */
    static final int VIRAMA = 8;
    /** Class: the character that forbids to join. */
    static final int NON_JOINER = 16;
    /** Class: the character that makes join. */
    static final int JOINER = 32;
    /** Class: the sign of a vowel on a consonant. */
    static final int VOWEL_SIGN = 64;
    /** Class: a sign on the whole syllable. */
    static final int SYLLABLE_SIGN = 128;
    /** Class: a mark of chant. */
    static final int CHANT = 256;
    /** Class: a digit, which may take signs. */
    static final int DIGIT = 512;
    /** Class: the consonant {@code ra}, which may be over the next one. */
    static final int RA = 1024;
    /** Class: a symbol. */
    static final int SYMBOL = 2048;

    /** Place: a {@code ra} that goes over the syllable. */
    static final int FIRST_RA = 1;
    /** Place: the sign of a vowel before the consonants. */
    static final int BEFORE = 2;
    /** Place: a consonant before the main one. */
    static final int BEFORE_MAIN = 3;
    /** Place: the main consonant. */
    static final int MAIN = 4;
    /** Place: a consonant under the main one. */
    static final int UNDER = 8;
    /** Place: the sign of a vowel after the consonants under the main one. */
    static final int AFTER_UNDER = 9;
    /** Place: a consonant after the main one. */
    static final int AFTER = 11;
    /** Place: a sign on the whole syllable. */
    static final int SIGN = 13;
    /** Place: the end. */
    static final int LAST = 14;

    /** Classes of the characters in order: the last character of a range, then its class. */
    private static final int[] RANGES =
    {
        0x08FF, OTHER, 0x0903, SYLLABLE_SIGN, 0x0914, VOWEL, 0x092F, CONSONANT, 0x0930, RA, 0x0939, CONSONANT, 0x093B,
        VOWEL_SIGN, 0x093C, NUKTA, 0x093D, SYMBOL, 0x094C, VOWEL_SIGN, 0x094D, VIRAMA, 0x094F, VOWEL_SIGN, 0x0950,
        OTHER, 0x0952, CHANT, 0x0954, SYLLABLE_SIGN, 0x0957, VOWEL_SIGN, 0x095F, CONSONANT, 0x0961, VOWEL, 0x0963,
        VOWEL_SIGN, 0x0965, OTHER, 0x096F, DIGIT, 0x0971, OTHER, 0x0977, VOWEL, 0x097F, CONSONANT, 0x200B, OTHER,
        0x200C, NON_JOINER, 0x200D, JOINER, 0xA8DF,
        OTHER, 0xA8F1, CHANT, 0xA8F7, SYMBOL, 0xA8FD, OTHER, 0xA8FE, VOWEL, 0xA8FF, VOWEL_SIGN, 0xFFFF, OTHER
    };
    /** Sign of the vowel {@code i}, written before the consonants. */
    private static final int SIGN_I = 0x093F;
    /** Sign of the vowel {@code e} of the old texts, written before the consonants. */
    private static final int SIGN_OLD_E = 0x094E;
    /** Classes that make a syllable. */
    private static final int MAINS = CONSONANT | VOWEL | DIGIT | RA;
    /** Classes of the signs on the whole syllable. */
    private static final int SIGNS = SYLLABLE_SIGN | CHANT | SYMBOL;

    /**
     * Returns the class of a character.
     *
     * @param code The character.
     * @return The class.
     */
    static int getClass(int code)
    {
        int i = 0;
        while (RANGES[i] < code)
        {
            i += 2;
        }
        return RANGES[i + 1];
    }

    /**
     * Returns the place of a character in a syllable, before the others are looked at.
     *
     * @param code The character.
     * @param category Its class.
     * @return The place.
     */
    static int getPlace(int code, int category)
    {
        final int place;
        if ((category & MAINS) != 0)
        {
            place = MAIN;
        }
        else if (category == VOWEL_SIGN)
        {
            place = code == SIGN_I || code == SIGN_OLD_E ? BEFORE : AFTER_UNDER;
        }
        else if ((category & SIGNS) != 0)
        {
            place = SIGN;
        }
        else
        {
            place = category == VIRAMA ? UNDER : LAST;
        }
        return place;
    }

    /**
     * Tells whether a class is one that may be the main character of a syllable.
     *
     * @param category The class.
     * @return {@code true} if it is.
     */
    static boolean isMain(int category)
    {
        return (category & MAINS) != 0;
    }

    /**
     * Private constructor.
     */
    private HindiLetters()
    {
        throw new UnsupportedOperationException();
    }
}
