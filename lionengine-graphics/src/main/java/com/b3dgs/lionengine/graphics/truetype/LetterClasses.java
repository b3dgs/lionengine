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
 * What the shaping of the scripts needs to know of the characters: how the marks are ordered, and how the Arabic
 * letters join. The tables come from the Unicode Character Database 15.0; the classes of the Hebrew and Arabic marks
 * are in the order the fonts expect, the one of HarfBuzz.
 */
final class LetterClasses
{
    /** Joining: a character that does not join. */
    static final int ALONE = 0;
    /** Joining: a letter that joins the one before it. */
    static final int AFTER = 1;
    /** Joining: a letter that joins those on both sides. */
    static final int BOTH = 2;
    /** Joining: a mark, which the joining goes over. */
    static final int OVER = 3;

    /** First character of the table of the classes. */
    private static final int CLASS_FIRST = 0x0590;
    /** First character of the table of the joinings. */
    private static final int JOINING_FIRST = 0x0600;
    /** Character after the last one of the tables. */
    private static final int END = 0x0900;
    /** Classes of the characters in order: a letter of {@link #LETTERS}, then their count if above one. */
    private static final String CLASSES = "A#&4#&3$#&6#6&2#&2$%&NGHIOJKLMF2PDQAEABCA&#AMA20&8VWXA1cSTUVWXRY&2#2"
                                            + "&5#&2#AgZA2t&7A2&4#&A2&2A#&2#Az!Au&#&2#&2#3&#2&#&3#&#&#&#&2A4g&7#&A9"
                                            + "#Ao&4A&9A&3A&5A17#3A1o&#3&4A16&5#5&eA#&2#&2#&3#3STU&3#&2#2&5";
    /** Letters of the classes. */
    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ!#$%&";
    /** Class of each letter. */
    private static final int[] VALUES =
    {
        0, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 220,
        222, 228, 230
    };
    /** Joinings of the characters in order: a letter of {@link #JOININGS}, then their count if above one. */
    private static final String JOINED = "UgTbUTU3DUR4DRDRD5R4DlRD2TlUeD2TR3UR3DgRiD12RD2R9DRDRD2R2URT7U2T6U2T"
                                            + "2UT4R2UaD3U2DUfTRTD3R5D4RD9RDRDRD2RTrU2RDbR3DfR2D4RDR2D3R2D6U12TbUpD"
                                            + "xT9U6DU2TUoT4UT9UT3UT5UiRD5R2DRDaRDR3T3U4DUD4URDR2U5RjD4U2D5RU9T8DaR"
                                            + "3URD2R2D6RDfUToUTt";
    /** Letters of the joinings. */
    private static final String JOININGS = "URDT";
    /** Hindi marks that are not over a letter, in pairs: the character and its class. */
    private static final int[] HINDI =
    {
        0x093C, 7, 0x094D, 9, 0x0951, 230, 0x0952, 220, 0x0953, 230, 0x0954, 230
    };
    /** First of the Hindi marks of chant. */
    private static final int CHANT_FIRST = 0xA8E0;
    /** Last of the Hindi marks of chant. */
    private static final int CHANT_LAST = 0xA8F1;
    /** Class of the marks over a letter. */
    private static final int ABOVE = 230;
    /** Base of the counts. */
    private static final int BASE = 36;

    /** Class of each character of the table, as a letter. */
    private static final byte[] CLASS_OF = read(CLASSES, LETTERS, END - CLASS_FIRST);
    /** Joining of each character of the table. */
    private static final byte[] JOINING_OF = read(JOINED, JOININGS, END - JOINING_FIRST);

    /**
     * Reads a table.
     *
     * @param code The table: letters, each one with its count if above one.
     * @param letters The letters.
     * @param count The number of characters of the table.
     * @return The number of the letter of each character.
     */
    private static byte[] read(String code, String letters, int count)
    {
        final byte[] values = new byte[count];
        int index = 0;
        int place = 0;
        while (index < code.length())
        {
            final byte value = (byte) letters.indexOf(code.charAt(index));
            index++;
            int length = 0;
            while (index < code.length() && letters.indexOf(code.charAt(index)) < 0)
            {
                length = length * BASE + Character.digit(code.charAt(index), BASE);
                index++;
            }
            final int end = place + Math.max(1, length);
            while (place < end)
            {
                values[place] = value;
                place++;
            }
        }
        return values;
    }

    /**
     * Returns the class of a character, by which the marks of a letter are ordered.
     *
     * @param code The character.
     * @return The class, {@code 0} for a character that starts a letter or is not ordered.
     */
    static int getOrder(int code)
    {
        int order = 0;
        if (code >= CLASS_FIRST && code < END)
        {
            order = VALUES[CLASS_OF[code - CLASS_FIRST]];
        }
        else if (code >= CHANT_FIRST && code <= CHANT_LAST)
        {
            order = ABOVE;
        }
        else
        {
            for (int i = 0; i < HINDI.length; i += 2)
            {
                order = HINDI[i] == code ? HINDI[i + 1] : order;
            }
        }
        return order;
    }

    /**
     * Returns the way a character joins its neighbors.
     *
     * @param code The character.
     * @return The joining.
     */
    static int getJoining(int code)
    {
        final int joining;
        if (code >= JOINING_FIRST && code < END)
        {
            joining = JOINING_OF[code - JOINING_FIRST];
        }
        else
        {
            joining = code == ShapeBuffer.JOINER ? BOTH : ALONE;
        }
        return joining;
    }

    /**
     * Private constructor.
     */
    private LetterClasses()
    {
        throw new UnsupportedOperationException();
    }
}
