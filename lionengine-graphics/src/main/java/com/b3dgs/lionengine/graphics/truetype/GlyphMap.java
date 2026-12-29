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

import java.util.Arrays;

/**
 * The number of each glyph of a file in the font built from it.
 */
final class GlyphMap
{
    /** Number of a glyph left out. */
    static final int NONE = -1;

    /** The numbers, by glyph of the file. */
    private int[] numbers = new int[0];

    /**
     * Creates an empty map.
     */
    GlyphMap()
    {
        super();
    }

    /**
     * Sets the number of a glyph, unless it has one.
     *
     * @param glyph The glyph of the file.
     * @param number Its number.
     */
    void put(int glyph, int number)
    {
        final int length = numbers.length;
        if (glyph >= length)
        {
            numbers = Arrays.copyOf(numbers, Math.max(glyph + 1, length * 2));
            Arrays.fill(numbers, length, numbers.length, NONE);
        }
        if (numbers[glyph] == NONE)
        {
            numbers[glyph] = number;
        }
    }

    /**
     * Returns the number of a glyph.
     *
     * @param glyph The glyph of the file.
     * @return Its number, {@link #NONE} if it is left out.
     */
    int get(int glyph)
    {
        return glyph < numbers.length ? numbers[glyph] : NONE;
    }
}
