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
package com.b3dgs.lionengine.render.awt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.BlendMode;

/**
 * Test {@link AwtPixels}: the formulas of ADR-0196 on packed pixels, by hand (the whole range of
 * {@link AwtPixels#over(int, int, int)} is covered by {@link AwtRasterTest}).
 */
final class AwtPixelsTest
{
    /** Frame pixel of the tests. */
    private static final int TARGET = 0x406080;

    /**
     * The channels of a tint are read from blue to red, and its alpha is an opacity.
     */
    @Test
    void testTint()
    {
        final double[] tint = new double[AwtPixels.CHANNELS];
        AwtPixels.readTint(0x33FF8001, tint);

        assertArrayEquals(new double[]
        {
            1.0, 128.0, 255.0
        }, tint);
        assertEquals(0.2, AwtPixels.opacity(0x33FF8001), 1.0E-9);
        assertEquals(1.0, AwtPixels.opacity(0xFF000000));
    }

    /**
     * A color is tinted, faded, then combined by each blend mode, each channel rounded half up.
     */
    @Test
    void testCombine()
    {
        final double[] white = new double[AwtPixels.CHANNELS];
        AwtPixels.readTint(0xFFFFFFFF, white);
        final double[] red = new double[AwtPixels.CHANNELS];
        AwtPixels.readTint(0xFFFF0000, red);

        assertEquals(0x808080, AwtPixels.combine(TARGET, 0xFF808080, white, 1.0, BlendMode.NORMAL));
        assertEquals(0x607080, AwtPixels.combine(TARGET, 0xFF808080, white, 0.5, BlendMode.NORMAL));
        assertEquals(0xC0E0FF, AwtPixels.combine(TARGET, 0xFF808080, white, 1.0, BlendMode.ADDITIVE));
        assertEquals(0x203040, AwtPixels.combine(TARGET, 0xFF808080, white, 1.0, BlendMode.MULTIPLY));
        assertEquals(0x800000, AwtPixels.combine(TARGET, 0xFF808080, red, 1.0, BlendMode.NORMAL));
    }

    /**
     * A premultiplied pixel is added or multiplied with its opacity: the sum stops at the largest value, and a
     * transparent pixel changes nothing.
     */
    @Test
    void testPremultiplied()
    {
        assertEquals(0xC0E0FF, AwtPixels.add(TARGET, 0xFF808080, 1.0));
        assertEquals(0x80A0C0, AwtPixels.add(TARGET, 0xFF808080, 0.5));
        assertEquals(0x203040, AwtPixels.multiply(TARGET, 0xFF808080, 1.0));
        assertEquals(TARGET, AwtPixels.add(TARGET, 0, 1.0));
        assertEquals(TARGET, AwtPixels.multiply(TARGET, 0, 1.0));
    }
}
