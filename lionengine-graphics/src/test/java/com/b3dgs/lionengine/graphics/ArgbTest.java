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

import org.junit.jupiter.api.Test;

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
     * A color is written in upper case with all its digits, and read back; a color without alpha is read as opaque.
     */
    @Test
    void testText()
    {
        assertEquals("#80A1B2C3", Argb.toText(COLOR, Argb.ARGB_DIGITS));
        assertEquals("#A1B2C3", Argb.toText(COLOR, Argb.RGB_DIGITS));
        assertEquals("#00000A", Argb.toText(0x0A, Argb.RGB_DIGITS));
        assertEquals("x00000A", Argb.append(new StringBuilder("x"), 0x0A, Argb.RGB_DIGITS).toString());
        assertEquals(COLOR, Argb.parse("#80A1B2C3"));
        assertEquals(0xFFA0B1C2, Argb.parse("#a0B1c2"));
        assertEquals(0x80FFFFFF, Argb.parse("#80FFFFFF"));
    }
}
