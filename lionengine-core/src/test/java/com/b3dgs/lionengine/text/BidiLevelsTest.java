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
package com.b3dgs.lionengine.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.text.Bidi;
import java.util.SplittableRandom;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Test {@link BidiLevels} and {@link TextDirection}: known orders, the same order as the Java library on random texts,
 * and the refusals (REQ-TEXT-007).
 */
final class BidiLevelsTest
{
    /** Characters of the random texts: letters of both directions, digits, signs, spaces, brackets, marks, parts. */
    private static final String CHARACTERS = "ab1 2+-.,/$%()[]<>!\t" + "\u05D0\u05D1\u05B8\u0627\u0628\u064B\u0661\u066B"
                                             + "\u200E\u200F\u061C\u200D\u202A\u202B\u202C\u202D\u202E"
                                             + "\u2066\u2067\u2068\u2069\u2329\u3009\u00A0\u20AC";

    /** Brackets with a mark over them, where the Java library does not follow the note of the rule N0. */
    private static final Pattern MARKED = Pattern.compile("[()\\[\\]<>\u2329\u3009]"
                                                          + "[\u200D\u202A-\u202E]*[\u05B8\u064B]");

    /** The order. */
    private final BidiLevels levels = new BidiLevels();

    /**
     * Returns a line as drawn, from left to right.
     *
     * @param text The paragraph.
     * @param start The first index of the line.
     * @param end The index after its last character.
     * @return The characters in their order.
     */
    private String show(String text, int start, int end)
    {
        levels.order(start, end);
        final StringBuilder shown = new StringBuilder();
        for (int i = 0; i < levels.getCount(); i++)
        {
            final StringBuilder part = new StringBuilder(text.substring(levels.getStart(i), levels.getEnd(i)));
            shown.append(levels.isRightToLeft(i) ? part.reverse() : part);
        }
        return shown.toString();
    }

    /**
     * Returns a paragraph as drawn. Capital letters stand for Hebrew ones.
     *
     * @param text The paragraph.
     * @param direction Its direction.
     * @return The characters in their order.
     */
    private String show(String text, TextDirection direction)
    {
        final StringBuilder hebrew = new StringBuilder(text);
        for (int i = 0; i < text.length(); i++)
        {
            if (Character.isUpperCase(text.charAt(i)))
            {
                hebrew.setCharAt(i, (char) (text.charAt(i) - 'A' + '\u05D0'));
            }
        }
        levels.resolve(hebrew, 0, text.length(), direction);
        return show(text, 0, text.length());
    }

    /**
     * Numbers keep their order inside a right-to-left part, and the paragraph gives the order of the parts.
     */
    @Test
    void testOrder()
    {
        assertEquals("abc", show("abc", TextDirection.AUTO));
        assertFalse(levels.isRightToLeft());
        assertEquals("CBA", show("ABC", TextDirection.AUTO));
        assertTrue(levels.isRightToLeft());
        assertEquals("he said CBA 123.", show("he said ABC 123.", TextDirection.AUTO).replace("123 CBA", "CBA 123"));
        assertEquals("abc FED", show("abc DEF", TextDirection.AUTO));
        assertEquals("abc FED", show("DEF abc", TextDirection.AUTO));
        assertEquals("FED abc", show("DEF abc", TextDirection.LEFT_TO_RIGHT));
        assertEquals("FED abc", show("abc DEF", TextDirection.RIGHT_TO_LEFT));
        assertEquals("a (CB) d", show("a (BC) d", TextDirection.AUTO));
        assertEquals("", show("", TextDirection.AUTO));
    }

    /**
     * A line of a paragraph keeps the direction of the paragraph, and the spaces at its end go to its side.
     */
    @Test
    void testLines()
    {
        final String text = "\u05D0\u05D1 ab \u05D2";
        levels.resolve(text, 0, text.length(), TextDirection.AUTO);

        assertEquals("ab \u05D1\u05D0", show(text, 0, 5));
        assertEquals(" ab", show(text, 3, 6));
        assertEquals("\u05D2", show(text, 6, 7));
        assertThrows(IllegalArgumentException.class, () -> levels.order(0, 8));
        assertThrows(IllegalArgumentException.class, () -> levels.order(3, 2));
    }

    /**
     * On random texts, each character has the direction the Java library gives it.
     */
    @Test
    void testSameAsJava()
    {
        final SplittableRandom random = new SplittableRandom(7L);
        for (int round = 0; round < 40_000; round++)
        {
            final StringBuilder builder = new StringBuilder("..");
            final int length = 1 + random.nextInt(24);
            for (int i = 0; i < length; i++)
            {
                builder.append(CHARACTERS.charAt(random.nextInt(CHARACTERS.length())));
            }
            final String text = MARKED.matcher(builder).replaceAll("a");
            check(text, random.nextInt(3));
        }
    }

    /**
     * Compares the order of a text with the one of the Java library.
     *
     * @param text The text, from its third character.
     * @param kind The direction.
     */
    private void check(String text, int kind)
    {
        final int length = text.length() - 2;
        final int flags = switch (kind)
        {
            case 0 -> Bidi.DIRECTION_DEFAULT_LEFT_TO_RIGHT;
            case 1 -> Bidi.DIRECTION_LEFT_TO_RIGHT;
            default -> Bidi.DIRECTION_RIGHT_TO_LEFT;
        };
        final Bidi expected = new Bidi(text.substring(2), flags);
        levels.resolve(text, 2, text.length(), TextDirection.values()[kind]);
        assertEquals(expected.getBaseLevel(), levels.isRightToLeft() ? 1 : 0, () -> describe(text));

        final Byte[] order = new Byte[length];
        final byte[] own = new byte[length];
        final Integer[] places = new Integer[length];
        for (int i = 0; i < length; i++)
        {
            own[i] = (byte) expected.getLevelAt(i);
            order[i] = own[i];
            places[i] = i;
        }
        Bidi.reorderVisually(own, 0, places, 0, length);
        assertEquals(join(text, places), join(text), () -> describe(text));
    }

    /**
     * Lists the characters that play a part, from left to right.
     *
     * @param text The text, from its third character.
     * @param places The places of the characters.
     * @return The list.
     */
    private static String join(String text, Integer[] places)
    {
        final StringBuilder list = new StringBuilder();
        for (final Integer place : places)
        {
            append(list, text, place + 2);
        }
        return list.toString();
    }

    /**
     * Lists the characters that play a part in the order of this engine, from left to right.
     *
     * @param text The text, from its third character.
     * @return The list.
     */
    private String join(String text)
    {
        levels.order(2, text.length());
        final StringBuilder list = new StringBuilder();
        for (int i = 0; i < levels.getCount(); i++)
        {
            final int start = levels.getStart(i);
            final int end = levels.getEnd(i);
            for (int j = 0; j < end - start; j++)
            {
                append(list, text, levels.isRightToLeft(i) ? end - 1 - j : start + j);
            }
        }
        return list.toString();
    }

    /**
     * Adds a character to a list, if it plays a part: the place of the others is free.
     *
     * @param list The list.
     * @param text The text.
     * @param index The character.
     */
    private static void append(StringBuilder list, String text, int index)
    {
        final int type = BidiClasses.get(text.charAt(index));
        if (type < BidiClasses.LRE && type != BidiClasses.BN)
        {
            list.append(index).append(' ');
        }
    }

    /**
     * Describes a text.
     *
     * @param text The text.
     * @return Its characters.
     */
    private static String describe(String text)
    {
        final StringBuilder description = new StringBuilder();
        text.substring(2).chars().forEach(c -> description.append(Integer.toHexString(c)).append(' '));
        return description.toString();
    }

    /**
     * The classes of the letters are those of the Java library. The other characters are not compared: the class of a few
     * of them changes with the version of Unicode, so with the version of Java.
     */
    @Test
    void testClasses()
    {
        for (int character = 0; character < 0x20000; character++)
        {
            final byte expected = Character.getDirectionality(character);
            if (Character.UnicodeBlock.of(character) == Character.UnicodeBlock.HEBREW && Character.isDefined(character))
            {
                assertEquals(expected == Character.DIRECTIONALITY_RIGHT_TO_LEFT,
                             BidiClasses.get(character) == BidiClasses.R);
            }
            if (Character.isLetter(character) && expected == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC)
            {
                assertEquals(BidiClasses.AL, BidiClasses.get(character), Integer.toHexString(character));
            }
            else if (Character.isLetter(character) && expected == Character.DIRECTIONALITY_LEFT_TO_RIGHT)
            {
                assertEquals(BidiClasses.L, BidiClasses.get(character), Integer.toHexString(character));
            }
        }
    }

    /**
     * The direction of a text is the one of its first letter.
     */
    @Test
    void testDirection()
    {
        assertEquals(TextDirection.RIGHT_TO_LEFT, TextDirection.of("1. \u05D0 a"));
        assertEquals(TextDirection.LEFT_TO_RIGHT, TextDirection.of("1. a \u05D0"));
        assertEquals(TextDirection.LEFT_TO_RIGHT, TextDirection.of("12"));
        assertThrows(IllegalArgumentException.class, () -> TextDirection.of(null));
        assertThrows(IllegalArgumentException.class, () -> levels.resolve("a", 0, 1, null));
        assertThrows(IllegalArgumentException.class, () -> levels.resolve("a", 0, 2, TextDirection.AUTO));
        assertTrue(BidiLevels.isPlain('a'));
        assertTrue(BidiLevels.isPlain('\u2014'));
        assertFalse(BidiLevels.isPlain('\u05D0'));
        assertEquals(')', BidiLevels.getMirror('('));
        assertEquals('a', BidiLevels.getMirror('a'));
    }
}
