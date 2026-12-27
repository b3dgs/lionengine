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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Test {@link Argb}: the channels, the product and the text of a color.
 */
final class ArgbTest
{
    /** Color of the test. */
    private static final int COLOR = 0x80A1B2C3;

    /**
     * Creates the test.
     */
    ArgbTest()
    {
        super();
    }

    /**
     * Each channel is read at its shift, without sign.
     */
    @Test
    void testChannel()
    {
        assertEquals(0x80, Argb.channel(COLOR, Argb.ALPHA_SHIFT));
        assertEquals(0xA1, Argb.channel(COLOR, Argb.RED_SHIFT));
        assertEquals(0xB2, Argb.channel(COLOR, Argb.GREEN_SHIFT));
        assertEquals(0xC3, Argb.channel(COLOR, 0));
    }

    /**
     * Opaque white changes nothing, and a product is rounded to the nearest.
     */
    @Test
    void testMultiply()
    {
        assertEquals(COLOR, Argb.multiply(COLOR, 0xFFFFFFFF));
        assertEquals(COLOR, Argb.multiply(0xFFFFFFFF, COLOR));
        assertEquals(0x40004000, Argb.multiply(0x80008000, 0x80FF80FF));
        for (int value = 0; value <= Argb.CHANNEL_MAX; value++)
        {
            assertEquals(Math.round(value * 100 / 255.0), Argb.multiply(value, 100));
        }
    }

    /**
     * Two colors are mixed component by component, each rounded to the nearest, a half up; their alpha is ignored and
     * a weight out of the range is the closest bound.
     */
    @Test
    void testMix()
    {
        assertEquals(0x102030, Argb.mix(0x102030, 0xF0E0D0, 0.0));
        assertEquals(0xF0E0D0, Argb.mix(0x102030, 0xF0E0D0, 1.0));
        assertEquals(0x808080, Argb.mix(0x102030, 0xF0E0D0, 0.5));
        assertEquals(0x8080FF, Argb.mix(0xFF00FF, 0x00FFFF, 0.5));
        assertEquals(0x404040, Argb.mix(0x000000, 0xFFFFFF, 0.25));
        assertEquals(0x010203, Argb.mix(0xFF010203, 0x80010203, 0.3));
        assertEquals(0x102030, Argb.mix(0x102030, 0xF0E0D0, -0.5));
        assertEquals(0xF0E0D0, Argb.mix(0x102030, 0xF0E0D0, 1.5));
        assertEquals(0, Argb.mix(0x102030, 0xF0E0D0, Double.NaN));
    }

    /**
     * For every weight the mix is, to the bit, the one the games computed: each component
     * {@code round(first + (second - first) * weight)}.
     */
    @Test
    void testMixFormula()
    {
        final int[] colors =
        {
            0x000000, 0xFFFFFF, 0x102030, 0xF0E0D0, 0x7F8081, 0xFF0001, 0x01FE80
        };
        for (final int from : colors)
        {
            for (final int to : colors)
            {
                for (int i = 0; i <= 1000; i++)
                {
                    final double weight = i / 1000.0;
                    assertEquals(mixAsGames(from, to, weight), Argb.mix(from, to, weight));
                }
            }
        }
    }

    /**
     * Mixes two colors as the games did.
     *
     * @param from The first color.
     * @param to The second color.
     * @param weight The part of the second one.
     * @return The color.
     */
    private static int mixAsGames(int from, int to, double weight)
    {
        int mixed = 0;
        for (int shift = 16; shift >= 0; shift -= 8)
        {
            final int first = from >> shift & 0xFF;
            final int second = to >> shift & 0xFF;
            mixed = mixed << 8 | (int) Math.round(first + (second - first) * weight);
        }
        return mixed;
    }

    /**
     * A color is written in upper case with all its digits, and read back; a color without alpha is read as opaque.
     */
    @Test
    void testText()
    {
        assertEquals("#80A1B2C3", Argb.toArgbText(COLOR));
        assertEquals("#A1B2C3", Argb.toRgbText(COLOR));
        assertEquals("#00000A", Argb.toRgbText(0x0A));
        assertEquals("x00000A", Argb.append(new StringBuilder("x"), 0x0A, Argb.RGB_DIGITS).toString());
        assertEquals("#80A1B2C3", Argb.toText(COLOR));
        assertEquals("#A1B2C3", Argb.toText(0xFFA1B2C3));
        assertEquals("#FFA1B2C3", Argb.toArgbText(0xFFA1B2C3));
        assertEquals("#00000000", Argb.toText(0));
        assertEquals(COLOR, Argb.parse("#80A1B2C3"));
        assertEquals(0xFFA0B1C2, Argb.parse("#a0B1c2"));
        assertEquals(0x80FFFFFF, Argb.parse("#80FFFFFF"));
    }

    /**
     * A text that is not a color is told apart and refused with its text: another length, no prefix, a character that
     * is not a digit, a digit of another alphabet, a sign.
     *
     * @param text The text.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "#", "#1020", "102030", "0x102030", "#10203G", "#10203g", "#1020304", "#102030405", "#+10203", "# 10203",
        "#10203\u0664"
    })
    void testNotColor(String text)
    {
        assertFalse(Argb.isColor(text));
        final Exception error = assertThrows(IllegalArgumentException.class, () -> Argb.parse(text));
        assertEquals("Not a color #RRGGBB or #AARRGGBB: " + text, error.getMessage());
    }

    /**
     * Both lengths and both cases are colors, and a missing text is refused.
     */
    @Test
    void testIsColor()
    {
        assertTrue(Argb.isColor("#09afAF"));
        assertTrue(Argb.isColor("#0009afAF"));
        assertThrows(IllegalArgumentException.class, () -> Argb.isColor(null));
        assertThrows(IllegalArgumentException.class, () -> Argb.parse(null));
    }
}
