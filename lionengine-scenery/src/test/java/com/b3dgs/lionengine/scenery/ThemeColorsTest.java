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
package com.b3dgs.lionengine.scenery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ColorTransform;

/**
 * Test {@link ThemeColors}: the quantization to a color depth and the interpolation of two colors (ADR-0439).
 */
final class ThemeColorsTest
{
    /**
     * Creates the test.
     */
    ThemeColorsTest()
    {
        super();
    }

    /**
     * At 4 bits a component is rounded to the nearest multiple of 17, at 8 bits it is kept; the alpha is cleared.
     */
    @Test
    void testQuantize()
    {
        assertEquals(0x002222, ThemeColors.quantize(0xFF081A2A, ThemeColors.DEPTH_LOW));
        assertEquals(0x778899, ThemeColors.quantize(0x7F8091, ThemeColors.DEPTH_LOW));
        assertEquals(0xFFFFFF, ThemeColors.quantize(0xFFF7FF, ThemeColors.DEPTH_LOW));
        assertEquals(0x081A2A, ThemeColors.quantize(0xFF081A2A, ThemeColors.DEPTH_FULL));
    }

    /**
     * A mix goes from the first color to the second one, a half rounded up, without the alpha of either.
     */
    @Test
    void testMix()
    {
        assertEquals(0x102030, ThemeColors.mix(0xFF102030, 0xFFFFFF, 0L, 4L));
        assertEquals(0xF0E0D0, ThemeColors.mix(0x102030, 0x80F0E0D0, 4L, 4L));
        assertEquals(0x808080, ThemeColors.mix(0x808080, 0x808080, 1L, 3L));
        assertEquals(0x01FF80, ThemeColors.mix(0x00FF00, 0x01FFFF, 1L, 2L));
    }

    /**
     * A part outside the whole and a whole that is not positive are refused.
     */
    @Test
    void testMixRefused()
    {
        assertThrows(IllegalArgumentException.class, () -> ThemeColors.mix(0, 0, -1L, 4L));
        assertThrows(IllegalArgumentException.class, () -> ThemeColors.mix(0, 0, 5L, 4L));
        assertThrows(IllegalArgumentException.class, () -> ThemeColors.mix(0, 0, 0L, 0L));
    }

    /**
     * A tint to multiply with goes from white to the color by the amount, opaque: a white pixel gets the color a mask
     * of the same color and amount gives it.
     */
    @Test
    void testToTint()
    {
        assertEquals(0xFFFFFFFF, ThemeColors.toTint(0x102030, 0.0));
        assertEquals(0xFF102030, ThemeColors.toTint(0x80102030, 1.0));
        for (int i = 0; i <= 10; i++)
        {
            final int tint = ThemeColors.toTint(0x40A0E7, i / 10.0);
            assertEquals(ColorTransform.NONE.withMask(0x40A0E7, i / 10.0).apply(0xFFFFFFFF), tint);
        }
    }

    /**
     * A light multiplies each component, rounded to the nearest, and keeps the alpha of the color; the product is
     * quantized to the color depth, and white changes nothing, a color that is not a color of 4 bits included.
     */
    @Test
    void testLight()
    {
        assertEquals(0x080806, ThemeColors.light(0x102030, 0xFF804020, ThemeColors.DEPTH_FULL));
        assertEquals(0x40804020, ThemeColors.light(0x40FFFFFF, 0xFF804020, ThemeColors.DEPTH_FULL));
        assertEquals(0xFF884422, ThemeColors.light(0xFFFFFFFF, 0xFF804020, ThemeColors.DEPTH_LOW));
        assertEquals(0xFF102030, ThemeColors.light(0xFF102030, 0xFFFFFFFF, ThemeColors.DEPTH_LOW));
    }
}
