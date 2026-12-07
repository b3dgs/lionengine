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
package com.b3dgs.lionengine.render.opengl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Tests of the arithmetic of {@link GlRasters} and of the raster program: the sides of the textures of the tables, the
 * byte of a slot, which must select the column of the slot in a line palette without arithmetic in the fragment stage,
 * and the line and the texel of a fragment at the medium precision of OpenGL ES 2.0 (ADR-0245, ADR-0248,
 * REQ-RASTER-005).
 */
final class GlRastersTest
{
    /** Largest number of colors. */
    private static final int MAX_COLORS = 255;
    /** Largest number of colors whose column is exact at medium precision. */
    private static final int MEDIUM_COLORS = 127;
    /** Bits of the mantissa of a medium precision float of OpenGL ES 2.0, at least. */
    private static final int MEDIUM_BITS = 10;

    /**
     * Rounds a value to the precision of a float of a number of mantissa bits, toward zero: the worst case of a
     * device.
     *
     * @param value The value (positive).
     * @param bits The mantissa bits.
     * @return The value kept by such a float.
     */
    private static double truncate(double value, int bits)
    {
        final int exponent = Math.getExponent(value);
        final double unit = Math.scalb(1.0, exponent - bits);
        return Math.floor(value / unit) * unit;
    }

    /**
     * The side of a table is the smallest power of two that holds its values.
     */
    @Test
    void testSide()
    {
        assertEquals(1, GlRasters.side(1));
        assertEquals(2, GlRasters.side(2));
        assertEquals(4, GlRasters.side(3));
        assertEquals(16, GlRasters.side(16));
        assertEquals(32, GlRasters.side(17));
        assertEquals(256, GlRasters.side(240));
        assertEquals(256, GlRasters.side(256));
        assertEquals(1024, GlRasters.side(1000));
    }

    /**
     * For every number of colors and every slot, the byte of the slot read back as a normalized value falls in the
     * column of the slot of the line palette, with the single precision of a desktop or of a device with high
     * precision in its fragment stage; the last column is reached by the clamp of the texture.
     */
    @Test
    void testSlotColumn()
    {
        for (int colors = 1; colors <= MAX_COLORS; colors++)
        {
            final int side = GlRasters.side(colors + 1);
            for (int slot = 0; slot <= colors; slot++)
            {
                final int value = GlRasters.slotByte(slot, side);
                final float coordinate = value / 255.0F;
                final int column = Math.min((int) Math.floor(coordinate * side), side - 1);
                assertEquals(slot, column, "Slot " + slot + " of " + colors + " colors, byte " + value);
            }
        }
    }

    /**
     * Up to 127 colors the column is still the one of the slot when the coordinate keeps only the 10 mantissa bits
     * of a medium precision float.
     */
    @Test
    void testSlotColumnMediumPrecision()
    {
        for (int colors = 1; colors <= MEDIUM_COLORS; colors++)
        {
            final int side = GlRasters.side(colors + 1);
            for (int slot = 0; slot <= colors; slot++)
            {
                final double coordinate = truncate(GlRasters.slotByte(slot, side) / 255.0, MEDIUM_BITS);
                final int column = (int) Math.floor(truncate(coordinate * side, MEDIUM_BITS));
                assertEquals(slot, column, "Slot " + slot + " of " + colors + " colors");
            }
        }
    }

    /**
     * The line of a fragment, its distance from the top of the frame scaled by one over a power of two, falls in the
     * row of its line for every line up to 1,024, with a medium precision float.
     */
    @Test
    void testLineRowMediumPrecision()
    {
        for (int lines = 1; lines <= 1024; lines += 7)
        {
            final int side = GlRasters.side(lines);
            for (int line = 0; line < lines; line++)
            {
                final double fragment = truncate(lines - line - 0.5, MEDIUM_BITS + 1);
                final double coordinate = truncate((lines - fragment) / side, MEDIUM_BITS);
                final int row = (int) Math.floor(truncate(coordinate * side, MEDIUM_BITS));
                assertEquals(line, row, "Line " + line + " of " + lines);
            }
        }
    }

    /**
     * The texel of a fragment, the floor of its texture coordinate times the size of the texture, is the texel under
     * the center of the pixel for an entry drawn texel for pixel, for every texture of up to 1,024 texels on a side,
     * with a medium precision float.
     */
    @Test
    void testTexelMediumPrecision()
    {
        for (int size = 1; size <= 1024; size += size < 64 ? 1 : 13)
        {
            for (int texel = 0; texel < size; texel++)
            {
                final double coordinate = truncate((texel + 0.5) / size, MEDIUM_BITS);
                final int found = (int) Math.floor(truncate(coordinate * size, MEDIUM_BITS));
                assertEquals(texel, found, "Texel " + texel + " of " + size);
            }
        }
    }
}
