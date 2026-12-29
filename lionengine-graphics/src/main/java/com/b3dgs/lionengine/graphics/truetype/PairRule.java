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
 * One rule of the pairs of glyphs of the {@code GPOS} table: by glyphs (form {@code 1}) or by classes of glyphs (form
 * {@code 2}). Only the advance of the first glyph is read.
 */
final class PairRule
{
    /** Offset of the kind of the first value. */
    private static final int FIRST_KIND = 4;
    /** Offset of the kind of the second value. */
    private static final int SECOND_KIND = 6;
    /** Offset of the first list of pairs of the form by glyphs. */
    private static final int LISTS = 10;
    /** Offset of the classes of the first glyphs. */
    private static final int FIRST_CLASSES = 8;
    /** Offset of the classes of the second glyphs. */
    private static final int SECOND_CLASSES = 10;
    /** Offset of the number of classes of the first glyphs. */
    private static final int FIRST_COUNT = 12;
    /** Offset of the number of classes of the second glyphs. */
    private static final int SECOND_COUNT = 14;
    /** Offset of the first value of the form by classes. */
    private static final int VALUES = 16;
    /** Kind of a value that has an advance. */
    private static final int ADVANCE = 4;

    /** The rule. */
    private final FontData data;
    /** The glyphs that may come first. */
    private final FontData coverage;
    /** {@code true} for the form by glyphs. */
    private final boolean byGlyph;
    /** The classes of the first glyphs, {@code null} for the form by glyphs. */
    private final FontData firstClasses;
    /** The classes of the second glyphs, {@code null} for the form by glyphs. */
    private final FontData secondClasses;
    /** The bytes of the two values of a pair. */
    private final int size;
    /** The offset of the advance in the first value, {@code -1} if it has none. */
    private final int advanceOffset;

    /**
     * Creates a rule.
     *
     * @param data The rule.
     */
    PairRule(FontData data)
    {
        super();

        this.data = data;
        coverage = data.getRest(data.getUnsigned(2));
        byGlyph = data.getUnsigned(0) == 1;
        firstClasses = byGlyph ? null : data.getRest(data.getUnsigned(FIRST_CLASSES));
        secondClasses = byGlyph ? null : data.getRest(data.getUnsigned(SECOND_CLASSES));
        final int kind = data.getUnsigned(FIRST_KIND);
        size = (Integer.bitCount(kind) + Integer.bitCount(data.getUnsigned(SECOND_KIND))) * 2;
        advanceOffset = (kind & ADVANCE) == 0 ? -1 : Integer.bitCount(kind & ADVANCE - 1) * 2;
    }

    /**
     * Tells whether the rule is about the pairs that a glyph starts.
     *
     * @param first The glyph.
     * @return {@code true} if the glyph may come first.
     */
    boolean covers(int first)
    {
        return GlyphSet.getCoverage(coverage, first) != GlyphSet.NOT_COVERED;
    }

    /**
     * Returns the position of the value of a pair.
     *
     * @param first The first glyph.
     * @param second The second glyph.
     * @return The position, {@code -1} if the rule is not about this pair.
     */
    int find(int first, int second)
    {
        final int index = GlyphSet.getCoverage(coverage, first);
        final int position;
        if (index == GlyphSet.NOT_COVERED)
        {
            position = -1;
        }
        else if (byGlyph)
        {
            position = findGlyph(data.getUnsigned(LISTS + index * 2), second);
        }
        else
        {
            position = findClasses(first, second);
        }
        return position;
    }

    /**
     * Returns the advance at the position of a value.
     *
     * @param position The position.
     * @return The advance, in units of the font.
     */
    int getAdvance(int position)
    {
        return advanceOffset < 0 ? 0 : data.getSigned(position + advanceOffset);
    }

    /**
     * Finds the second glyph in the list of a first glyph.
     *
     * @param list The offset of the list.
     * @param second The second glyph.
     * @return The position of the value, {@code -1} if not in the list.
     */
    private int findGlyph(int list, int second)
    {
        final int entry = size + 2;
        int low = 0;
        int high = data.getUnsigned(list);
        int position = -1;
        while (low < high)
        {
            final int middle = (low + high) / 2;
            final int offset = list + 2 + middle * entry;
            final int glyph = data.getUnsigned(offset);
            if (glyph == second)
            {
                position = offset + 2;
                low = high;
            }
            else if (glyph < second)
            {
                low = middle + 1;
            }
            else
            {
                high = middle;
            }
        }
        return position;
    }

    /**
     * Finds the value of the classes of two glyphs.
     *
     * @param first The first glyph, covered.
     * @param second The second glyph.
     * @return The position of the value, {@code -1} if a class is not in the rule.
     */
    private int findClasses(int first, int second)
    {
        final int row = GlyphSet.getClass(firstClasses, first);
        final int column = GlyphSet.getClass(secondClasses, second);
        final int columns = data.getUnsigned(SECOND_COUNT);
        final boolean inside = row < data.getUnsigned(FIRST_COUNT) && column < columns;
        return inside ? VALUES + (row * columns + column) * size : -1;
    }
}
