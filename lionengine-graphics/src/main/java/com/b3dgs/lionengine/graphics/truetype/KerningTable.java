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

import java.util.ArrayList;
import java.util.List;

/**
 * The kerning of the older fonts: the {@code kern} table, its sorted lists of pairs of a horizontal text.
 */
final class KerningTable implements KerningSource
{
    /** Offset of the first list. */
    private static final int HEADER = 4;
    /** Offset of the kind of a list. */
    private static final int KIND = 4;
    /** Kind of a sorted list of pairs of a horizontal text, whose amounts add up. */
    private static final int KIND_HORIZONTAL = 1;
    /** Mask of the kind: every bit but the one of an amount that replaces the others. */
    private static final int KIND_MASK = 0xFFF7;
    /** Offset of the number of pairs of a list. */
    private static final int COUNT = 6;
    /** Offset of the first pair of a list. */
    private static final int PAIRS = 14;
    /** Bytes of a pair. */
    private static final int PAIR = 6;
    /** Offset of the amount in a pair. */
    private static final int AMOUNT = 4;
    /** Shift of the first glyph of a pair. */
    private static final int FIRST_SHIFT = 16;

    /**
     * Finds the amount of a pair in a list.
     *
     * @param list The list.
     * @param first The first glyph.
     * @param second The second glyph.
     * @return The amount, {@code 0} if the pair is not in the list.
     */
    private static int find(FontData list, int first, int second)
    {
        final long key = (long) first << FIRST_SHIFT | second;
        int low = 0;
        int high = list.getUnsigned(COUNT);
        int amount = 0;
        while (low < high)
        {
            final int middle = (low + high) / 2;
            final int pair = PAIRS + middle * PAIR;
            final long found = (long) list.getUnsigned(pair) << FIRST_SHIFT | list.getUnsigned(pair + 2);
            if (found == key)
            {
                amount = list.getSigned(pair + AMOUNT);
                low = high;
            }
            else if (found < key)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        return amount;
    }

    /** The lists. */
    private final List<FontData> lists = new ArrayList<>();

    /**
     * Reads the lists of the table; a list of another kind is left out, and so is a table of another version.
     *
     * @param table The table.
     */
    KerningTable(FontData table)
    {
        super();

        final int count = table.getUnsigned(0) == 0 ? table.getUnsigned(2) : 0;
        int offset = HEADER;
        for (int i = 0; i < count; i++)
        {
            final FontData list = table.getRest(offset);
            if ((list.getUnsigned(KIND) & KIND_MASK) == KIND_HORIZONTAL)
            {
                lists.add(list);
            }
            offset += list.getUnsigned(2);
        }
    }

    @Override
    public boolean isFirst(int first)
    {
        return !lists.isEmpty();
    }

    @Override
    public int getKerning(int first, int second)
    {
        int amount = 0;
        for (int i = 0; i < lists.size(); i++)
        {
            amount += find(lists.get(i), first, second);
        }
        return amount;
    }
}
