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
 * Reads the lists of glyphs of the {@code GPOS} table: which glyphs a rule is about, and the class of each glyph.
 */
final class GlyphSet
{
    /** Index of a glyph that is not in a list. */
    static final int NOT_COVERED = -1;

    /** Bytes of a range of glyphs. */
    private static final int RANGE = 6;
    /** Offset of the value of a range. */
    private static final int RANGE_VALUE = 4;
    /** Offset of the first item of a list of glyphs or of ranges. */
    private static final int ITEMS = 4;
    /** Offset of the first class of a list of classes. */
    private static final int CLASSES = 6;

    /**
     * Returns the index of a glyph in a coverage table.
     *
     * @param table The table.
     * @param glyph The glyph.
     * @return The index, {@link #NOT_COVERED} if the glyph is not in it.
     */
    static int getCoverage(FontData table, int glyph)
    {
        final boolean glyphs = table.getUnsigned(0) == 1;
        final int size = glyphs ? 2 : RANGE;
        final int item = findLast(table, size, glyph);
        int index = NOT_COVERED;
        if (item >= 0)
        {
            final int offset = ITEMS + item * size;
            final int first = table.getUnsigned(offset);
            if (glyphs)
            {
                index = first == glyph ? item : NOT_COVERED;
            }
            else if (glyph <= table.getUnsigned(offset + 2))
            {
                index = table.getUnsigned(offset + RANGE_VALUE) + glyph - first;
            }
        }
        return index;
    }

    /**
     * Returns the class of a glyph in a table of classes.
     *
     * @param table The table.
     * @param glyph The glyph.
     * @return The class, {@code 0} for a glyph the table does not list.
     */
    static int getClass(FontData table, int glyph)
    {
        int value = 0;
        if (table.getUnsigned(0) == 1)
        {
            final int index = glyph - table.getUnsigned(2);
            if (index >= 0 && index < table.getUnsigned(ITEMS))
            {
                value = table.getUnsigned(CLASSES + index * 2);
            }
        }
        else
        {
            final int item = findLast(table, RANGE, glyph);
            if (item >= 0 && glyph <= table.getUnsigned(ITEMS + item * RANGE + 2))
            {
                value = table.getUnsigned(ITEMS + item * RANGE + RANGE_VALUE);
            }
        }
        return value;
    }

    /**
     * Finds the last item of a sorted list that starts at a glyph or before it.
     *
     * @param table The table, whose number of items is at its second value.
     * @param size The bytes of an item, which starts with a glyph.
     * @param glyph The glyph.
     * @return The item, {@code -1} if none.
     */
    private static int findLast(FontData table, int size, int glyph)
    {
        int low = 0;
        int high = table.getUnsigned(2);
        while (low < high)
        {
            final int middle = (low + high) / 2;
            if (table.getUnsigned(ITEMS + middle * size) <= glyph)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        return low - 1;
    }

    /**
     * Private constructor.
     */
    private GlyphSet()
    {
        throw new UnsupportedOperationException();
    }
}
